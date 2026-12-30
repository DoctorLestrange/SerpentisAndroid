package com.doctorlestrange.serpentis.engine

import com.doctorlestrange.serpentis.model.ActiveBuff
import com.doctorlestrange.serpentis.model.DeathReason
import com.doctorlestrange.serpentis.model.Direction
import com.doctorlestrange.serpentis.model.FoodCountMode
import com.doctorlestrange.serpentis.model.FoodType
import com.doctorlestrange.serpentis.model.GameSettings
import com.doctorlestrange.serpentis.model.GameState
import com.doctorlestrange.serpentis.model.GameStatus
import com.doctorlestrange.serpentis.model.GridPoint
import com.doctorlestrange.serpentis.model.LabyrinthLayout
import com.doctorlestrange.serpentis.model.ParticleBurst
import com.doctorlestrange.serpentis.model.PoisonMode
import com.doctorlestrange.serpentis.model.PortalPair
import com.doctorlestrange.serpentis.model.PowerUpsMode
import com.doctorlestrange.serpentis.model.ScoreMultiplierCalculator
import com.doctorlestrange.serpentis.model.SpawnedFood
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

sealed interface GameEvent {
    data class AteFood(
        val foodType: FoodType,
        val pointsEarned: Int,
        val newCombo: Int,
        val gridX: Float = 0f,
        val gridY: Float = 0f
    ) : GameEvent
    data object BonusFoodSpawned : GameEvent
    data class PortalWarped(
        val bonusPoints: Int,
        val gridX: Float = 0f,
        val gridY: Float = 0f,
        val colorHex: Long = 0xFF00E5FFL
    ) : GameEvent
    data object Turned : GameEvent
    data object BlitzWallPenalty : GameEvent
    data class GameEnded(
        val status: GameStatus,
        val reason: DeathReason,
        val gridX: Float = 0f,
        val gridY: Float = 0f
    ) : GameEvent
}

data class EngineStepResult(
    val state: GameState,
    val events: List<GameEvent>
)

class SnakeGameEngine(
    private val random: Random = Random.Default
) {
    private var nextEntityId = 1L
    private var occupancyBuffer = BooleanArray(0)

    /**
     * Advances the internal ID generator past all IDs present in a restored saved game
     * so newly spawned foods/bursts can never collide with existing ones.
     */
    fun syncNextEntityId(state: GameState) {
        var maxId = nextEntityId - 1L
        for (i in 0 until state.foods.size) {
            val id = state.foods[i].id
            if (id > maxId) maxId = id
        }
        for (i in 0 until state.recentBursts.size) {
            val id = state.recentBursts[i].id
            if (id > maxId) maxId = id
        }
        nextEntityId = (maxId + 1L).coerceAtLeast(1L)
    }

    private fun acquireOccupancyMask(width: Int, height: Int): BooleanArray {
        val needed = width * height
        val buf = occupancyBuffer
        return if (buf.size >= needed) {
            java.util.Arrays.fill(buf, 0, needed, false)
            buf
        } else {
            BooleanArray(needed).also { occupancyBuffer = it }
        }
    }

    private fun markOccupied(mask: BooleanArray, width: Int, height: Int, x: Int, y: Int) {
        if (x in 0 until width && y in 0 until height) {
            mask[y * width + x] = true
        }
    }

    fun createNewGame(
        settings: GameSettings,
        highScoreForMode: Int = 0,
        overrideWidth: Int? = null,
        overrideHeight: Int? = null
    ): GameState {
        val width = (overrideWidth ?: settings.boardSize.columns).coerceIn(10, 48)
        val height = (overrideHeight ?: settings.boardSize.rows).coerceIn(10, 48)
        val centerX = width / 2
        val centerY = height / 2

        val initialSnake = listOf(
            GridPoint(centerX, centerY),
            GridPoint(centerX - 1, centerY),
            GridPoint(centerX - 2, centerY)
        )

        val safeSpawnZone = buildSet {
            for (dx in -4..5) {
                for (dy in -1..1) {
                    add(GridPoint(centerX + dx, centerY + dy))
                }
            }
        }

        val obstacles = if (settings.gameMode.hasObstacles) {
            generateObstacles(width, height, settings.labyrinthLayout, safeSpawnZone)
        } else {
            emptySet()
        }

        val portals = if (settings.gameMode.hasPortals) {
            generatePortals(width, height, obstacles, safeSpawnZone)
        } else {
            emptyList()
        }

        val lockedMultiplier = ScoreMultiplierCalculator.calculate(
            mode = settings.gameMode,
            labyrinthLayout = settings.labyrinthLayout,
            difficulty = settings.difficulty,
            dynamicSpeedScaling = settings.dynamicSpeedScaling,
            boardWidth = width,
            boardHeight = height,
            poisonMode = settings.poisonMode,
            powerUpsMode = settings.powerUpsMode,
            foodCountMode = settings.foodCountMode
        ).totalMultiplier

        val baseState = GameState(
            mode = settings.gameMode,
            difficulty = settings.difficulty,
            boardWidth = width,
            boardHeight = height,
            labyrinthLayout = settings.labyrinthLayout,
            dynamicSpeedScaling = settings.dynamicSpeedScaling,
            poisonMode = settings.poisonMode,
            powerUpsMode = settings.powerUpsMode,
            foodCountMode = settings.foodCountMode,
            scoreMultiplier = lockedMultiplier,
            snake = initialSnake,
            previousSnake = initialSnake,
            direction = Direction.RIGHT,
            queuedDirections = emptyList(),
            obstacles = obstacles,
            portals = portals,
            foods = emptyList(),
            activeBuffs = emptyList(),
            recentBursts = emptyList(),
            lastPoisonPosition = null,
            nextPoisonSpawnTick = 0,
            score = 0,
            initialHighScoreForMode = highScoreForMode,
            highScoreForMode = highScoreForMode,
            applesEaten = 0,
            goldenEaten = 0,
            powerUpsCollected = 0,
            portalsUsed = 0,
            comboCount = 1,
            maxComboReached = 1,
            ticksSinceLastEat = 0,
            comboWindowTicks = max(width, height) + 2,
            currentTick = 0,
            currentTickIntervalMs = settings.difficulty.baseTickMs,
            remainingBlitzMillis = 120_000L,
            elapsedPlayMillis = 0L,
            pendingGrowth = 0,
            status = GameStatus.READY,
            deathReason = DeathReason.NONE,
            isNewHighScore = false
        )

        val initialFoods = mutableListOf<SpawnedFood>()
        repeat(settings.foodCountMode.appleCount) {
            val currentForSpawn = baseState.copy(foods = initialFoods)
            spawnFoodOfType(currentForSpawn, FoodType.CYBER_APPLE)?.let { initialFoods.add(it) }
        }
        repeat(settings.poisonMode.skullCount) {
            val currentForSpawn = baseState.copy(foods = initialFoods)
            spawnPoisonSkull(currentForSpawn)?.let { initialFoods.add(it) }
        }

        return baseState.copy(foods = initialFoods.toList())
    }

    fun resizeBoardPreservingState(
        state: GameState,
        settings: GameSettings,
        newWidth: Int,
        newHeight: Int
    ): GameState {
        val targetW = newWidth.coerceIn(10, 48)
        val targetH = newHeight.coerceIn(10, 48)
        if (state.boardWidth == targetW && state.boardHeight == targetH) {
            return state
        }

        if (state.status == GameStatus.READY) {
            return createNewGame(
                settings = settings,
                highScoreForMode = state.highScoreForMode,
                overrideWidth = targetW,
                overrideHeight = targetH
            )
        }

        // Preserve active/paused run by shifting snake contiguously inside bounds and regenerating out-of-bounds items safely
        val maxX = state.snake.maxOfOrNull { it.x } ?: 0
        val maxY = state.snake.maxOfOrNull { it.y } ?: 0
        val shiftX = if (maxX >= targetW) (targetW - 1 - maxX) else 0
        val shiftY = if (maxY >= targetH) (targetH - 1 - maxY) else 0
        val adjustedSnake = run {
            val shifted = state.snake.map { pt ->
                GridPoint(
                    x = (pt.x + shiftX).coerceIn(0, targetW - 1),
                    y = (pt.y + shiftY).coerceIn(0, targetH - 1)
                )
            }
            // If shrinking clamped segments onto each other, rebuild a safe contiguous horizontal snake
            if (shifted.size < 2 || shifted.size != shifted.distinct().size) {
                val safeLen = state.snake.size.coerceIn(3, (targetW - 2).coerceAtLeast(3))
                val headX = (targetW / 2 + safeLen / 2).coerceIn(safeLen - 1, targetW - 1)
                val headY = targetH / 2
                List(safeLen) { i -> GridPoint((headX - i).coerceIn(0, targetW - 1), headY) }
            } else {
                shifted
            }
        }
        val wasRebuilt = adjustedSnake.size != state.snake.size ||
            adjustedSnake.zip(state.snake).any { (a, b) -> a.x != (b.x + shiftX).coerceIn(0, targetW - 1) || a.y != (b.y + shiftY).coerceIn(0, targetH - 1) }
        val adjustedPrevSnake = if (wasRebuilt) {
            adjustedSnake
        } else {
            state.previousSnake.map { pt ->
                GridPoint(
                    x = (pt.x + shiftX).coerceIn(0, targetW - 1),
                    y = (pt.y + shiftY).coerceIn(0, targetH - 1)
                )
            }
        }
        val adjustedDirection = if (wasRebuilt) Direction.RIGHT else state.direction
        val head = adjustedSnake.firstOrNull() ?: GridPoint(targetW / 2, targetH / 2)
        val safeZone = buildSet {
            addAll(adjustedSnake)
            for (step in 1..3) {
                add(GridPoint(head.x + adjustedDirection.dx * step, head.y + adjustedDirection.dy * step).wrap(targetW, targetH))
            }
        }

        val obstacles = if (state.mode.hasObstacles) {
            generateObstacles(targetW, targetH, state.labyrinthLayout, safeZone)
        } else {
            emptySet()
        }

        val portals = if (state.mode.hasPortals) {
            generatePortals(targetW, targetH, obstacles, safeZone)
        } else {
            emptyList()
        }

        val powerUpsAllowed = state.powerUpsMode != PowerUpsMode.CLASSIC_NONE
        val validFoods = state.foods.filter { f ->
            f.position.isInside(targetW, targetH) &&
                f.position !in adjustedSnake &&
                f.position !in obstacles &&
                portals.none { it.entryA == f.position || it.entryB == f.position } &&
                (f.type != FoodType.POISON_SKULL || (state.poisonMode != PoisonMode.OFF && f.position.manhattanTo(head) >= MIN_POISON_HEAD_MANHATTAN)) &&
                (powerUpsAllowed || !f.type.isSpecialOrb)
        }.toMutableList()

        // Enforce locked poison skull and apple caps after resize
        var keptPoisons = 0
        var keptApples = 0
        validFoods.removeAll { food ->
            when (food.type) {
                FoodType.POISON_SKULL -> {
                    keptPoisons++
                    keptPoisons > state.poisonMode.skullCount
                }
                FoodType.CYBER_APPLE -> {
                    keptApples++
                    keptApples > state.foodCountMode.appleCount
                }
                else -> false
            }
        }

        val newMultiplier = ScoreMultiplierCalculator.calculate(
            mode = state.mode,
            labyrinthLayout = state.labyrinthLayout,
            difficulty = state.difficulty,
            dynamicSpeedScaling = state.dynamicSpeedScaling,
            boardWidth = targetW,
            boardHeight = targetH,
            poisonMode = state.poisonMode,
            powerUpsMode = state.powerUpsMode,
            foodCountMode = state.foodCountMode
        ).totalMultiplier

        val resizedBase = state.copy(
            boardWidth = targetW,
            boardHeight = targetH,
            scoreMultiplier = newMultiplier,
            snake = adjustedSnake,
            previousSnake = adjustedPrevSnake,
            direction = adjustedDirection,
            queuedDirections = if (wasRebuilt) emptyList() else state.queuedDirections,
            obstacles = obstacles,
            portals = portals,
            foods = validFoods,
            lastPoisonPosition = state.lastPoisonPosition?.takeIf { it.isInside(targetW, targetH) },
            comboWindowTicks = max(targetW, targetH) + 2
        )

        var appleCount = validFoods.count { it.type == FoodType.CYBER_APPLE }
        while (appleCount < state.foodCountMode.appleCount) {
            val spawned = spawnFoodOfType(resizedBase.copy(foods = validFoods), FoodType.CYBER_APPLE) ?: break
            validFoods.add(spawned)
            appleCount++
        }
        var poisonCount = validFoods.count { it.type == FoodType.POISON_SKULL }
        while (poisonCount < state.poisonMode.skullCount) {
            val spawned = spawnPoisonSkull(resizedBase.copy(foods = validFoods)) ?: break
            validFoods.add(spawned)
            poisonCount++
        }

        return resizedBase.copy(foods = validFoods)
    }

    fun enqueueDirection(state: GameState, requested: Direction): Pair<GameState, Boolean> {
        if (state.status != GameStatus.RUNNING && state.status != GameStatus.READY) {
            return state to false
        }
        if (state.status == GameStatus.READY && state.queuedDirections.isEmpty() && requested == state.direction) {
            return state.copy(status = GameStatus.RUNNING) to true
        }
        // Restrict buffered turn queue to at most 2 moves so rapid L-swipes never queue a 3rd self-biting turn
        if (state.queuedDirections.size >= 2) {
            return state to false
        }
        val referenceDir = state.queuedDirections.lastOrNull() ?: state.direction
        if (requested == referenceDir || requested.isOpposite(referenceDir)) {
            return state to false
        }
        val updatedQueue = state.queuedDirections + requested
        val updatedStatus = if (state.status == GameStatus.READY) GameStatus.RUNNING else state.status
        return state.copy(
            queuedDirections = updatedQueue,
            status = updatedStatus
        ) to true
    }

    fun enqueueRelativeTurn(state: GameState, clockwise: Boolean): Pair<GameState, Boolean> {
        val referenceDir = state.queuedDirections.lastOrNull() ?: state.direction
        val targetDir = if (clockwise) referenceDir.turnRight() else referenceDir.turnLeft()
        return enqueueDirection(state, targetDir)
    }

    fun stepTick(
        state: GameState,
        settings: GameSettings
    ): EngineStepResult {
        if (state.status != GameStatus.RUNNING) {
            return EngineStepResult(state, emptyList())
        }

        val events = mutableListOf<GameEvent>()
        val nextTick = state.currentTick + 1
        val tickDurationMs = state.currentTickIntervalMs
        val newElapsedMillis = state.elapsedPlayMillis + tickDurationMs

        var updatedBlitzMillis = state.remainingBlitzMillis
        if (state.mode.isTimedBlitz) {
            updatedBlitzMillis = (state.remainingBlitzMillis - tickDurationMs).coerceAtLeast(0L)
            if (updatedBlitzMillis <= 0L) {
                val endedState = state.copy(
                    remainingBlitzMillis = 0L,
                    elapsedPlayMillis = newElapsedMillis,
                    status = GameStatus.TIME_UP,
                    deathReason = DeathReason.TIME_EXPIRED
                )
                events.add(GameEvent.GameEnded(GameStatus.TIME_UP, DeathReason.TIME_EXPIRED))
                return EngineStepResult(endedState, events)
            }
        }

        val activeDirection: Direction
        val remainingQueue: List<Direction>
        if (state.queuedDirections.isNotEmpty()) {
            val candidate = state.queuedDirections.first()
            remainingQueue = state.queuedDirections.drop(1)
            activeDirection = if (!candidate.isOpposite(state.direction)) {
                if (candidate != state.direction) {
                    events.add(GameEvent.Turned)
                }
                candidate
            } else {
                state.direction
            }
        } else {
            activeDirection = state.direction
            remainingQueue = emptyList()
        }

        val currentHead = state.snake.first()
        var candidateHead = currentHead.step(activeDirection)
        var currentSnake = state.snake
        var currentCombo = state.comboCount
        var ticksSinceEat = state.ticksSinceLastEat + 1
        if (ticksSinceEat > state.comboWindowTicks && currentCombo > 1) {
            currentCombo = 1
        }

        val wraps = state.mode.wrapsWalls
        if (!candidateHead.isInside(state.boardWidth, state.boardHeight)) {
            if (wraps) {
                candidateHead = candidateHead.wrap(state.boardWidth, state.boardHeight)
            } else if (state.mode.isTimedBlitz) {
                candidateHead = candidateHead.wrap(state.boardWidth, state.boardHeight)
                if (currentSnake.size > 3) {
                    val trimCount = minOf(2, currentSnake.size - 3)
                    currentSnake = currentSnake.dropLast(trimCount)
                }
                currentCombo = 1
                events.add(GameEvent.BlitzWallPenalty)
            } else {
                val ended = state.copy(
                    direction = activeDirection,
                    queuedDirections = remainingQueue,
                    elapsedPlayMillis = newElapsedMillis,
                    status = GameStatus.GAME_OVER,
                    deathReason = DeathReason.WALL_COLLISION
                )
                events.add(GameEvent.GameEnded(GameStatus.GAME_OVER, DeathReason.WALL_COLLISION, currentHead.x.toFloat(), currentHead.y.toFloat()))
                return EngineStepResult(ended, events)
            }
        }

        var portalsUsedCount = state.portalsUsed
        var portalBonusPoints = 0
        var portalColorHex = 0xFF00E5FFL
        var portalWarpBurst: ParticleBurst? = null
        var newBursts: ArrayList<ParticleBurst>? = null
        if (state.recentBursts.isNotEmpty()) {
            for (i in 0 until state.recentBursts.size) {
                val b = state.recentBursts[i]
                if (nextTick - b.createdAtTick <= 6) {
                    if (newBursts == null) newBursts = ArrayList(state.recentBursts.size)
                    newBursts.add(b)
                }
            }
        }
        for (portal in state.portals) {
            val matchedExit = when (candidateHead) {
                portal.entryA -> portal.entryB
                portal.entryB -> portal.entryA
                else -> null
            }
            if (matchedExit != null) {
                candidateHead = matchedExit
                portalsUsedCount++
                val overdriveMult = if (state.isOverdriveActive) 2.0f else 1.0f
                portalBonusPoints = (15f * state.scoreMultiplier * overdriveMult).roundToInt().coerceAtLeast(5)
                portalColorHex = portal.colorHex
                portalWarpBurst = ParticleBurst(
                    id = nextEntityId++,
                    gridX = matchedExit.x.toFloat(),
                    gridY = matchedExit.y.toFloat(),
                    color = androidx.compose.ui.graphics.Color(portal.colorHex),
                    createdAtTick = nextTick
                )
                break
            }
        }

        val phaseGhostActive = state.isPhaseGhostActive
        if (!phaseGhostActive && candidateHead in state.obstacles) {
            val ended = state.copy(
                direction = activeDirection,
                queuedDirections = remainingQueue,
                elapsedPlayMillis = newElapsedMillis,
                status = GameStatus.GAME_OVER,
                deathReason = DeathReason.OBSTACLE_COLLISION
            )
            events.add(GameEvent.GameEnded(GameStatus.GAME_OVER, DeathReason.OBSTACLE_COLLISION, candidateHead.x.toFloat(), candidateHead.y.toFloat()))
            return EngineStepResult(ended, events)
        }

        // Check if snake stepped onto a Poison Skull hazard
        val steppedOnPoison = state.foods.firstOrNull {
            it.position == candidateHead && it.type == FoodType.POISON_SKULL
        }
        if (steppedOnPoison != null && !phaseGhostActive) {
            val ended = state.copy(
                snake = listOf(candidateHead) + currentSnake.dropLast(1),
                previousSnake = currentSnake,
                direction = activeDirection,
                queuedDirections = remainingQueue,
                currentTick = nextTick,
                elapsedPlayMillis = newElapsedMillis,
                status = GameStatus.GAME_OVER,
                deathReason = DeathReason.POISON_CONSUMED
            )
            events.add(GameEvent.GameEnded(GameStatus.GAME_OVER, DeathReason.POISON_CONSUMED, candidateHead.x.toFloat(), candidateHead.y.toFloat()))
            return EngineStepResult(ended, events)
        }

        val powerUpsAllowed = state.powerUpsMode != PowerUpsMode.CLASSIC_NONE
        var hasDisallowedSpecial = false
        if (!powerUpsAllowed) {
            for (i in 0 until state.foods.size) {
                if (state.foods[i].type.isSpecialOrb) {
                    hasDisallowedSpecial = true
                    break
                }
            }
        }
        val foodsForStep = if (!hasDisallowedSpecial) {
            state.foods
        } else {
            state.foods.filterNot { it.type.isSpecialOrb }
        }

        // Apply Flux Magnet attraction (pulls non-poison orbs within 4 tiles 1 step closer to candidateHead)
        val magnetActiveNow = state.isMagnetActive ||
            foodsForStep.any { it.position == candidateHead && it.type == FoodType.MAGNET_CORE }

        val foodsAfterMagnet = if (magnetActiveNow) {
            pullFoodsTowardHead(
                foods = foodsForStep,
                head = candidateHead,
                snakeBody = currentSnake,
                obstacles = state.obstacles,
                portals = state.portals,
                boardWidth = state.boardWidth,
                boardHeight = state.boardHeight
            )
        } else {
            foodsForStep
        }

        val eatenFood = foodsAfterMagnet.firstOrNull {
            it.position == candidateHead && !it.type.isHazard
        }
        val growthDelta = eatenFood?.type?.growthAmount ?: 0
        val totalPendingGrowth = if (growthDelta < 0) 0 else state.pendingGrowth + growthDelta
        val willGrowThisStep = totalPendingGrowth > 0

        if (!phaseGhostActive) {
            val bodyCheckCount = if (willGrowThisStep) currentSnake.size else (currentSnake.size - 1).coerceAtLeast(0)
            for (i in 0 until bodyCheckCount) {
                if (currentSnake[i] == candidateHead) {
                    val ended = state.copy(
                        direction = activeDirection,
                        queuedDirections = remainingQueue,
                        elapsedPlayMillis = newElapsedMillis,
                        status = GameStatus.GAME_OVER,
                        deathReason = DeathReason.SELF_COLLISION
                    )
                    events.add(GameEvent.GameEnded(GameStatus.GAME_OVER, DeathReason.SELF_COLLISION, candidateHead.x.toFloat(), candidateHead.y.toFloat()))
                    return EngineStepResult(ended, events)
                }
            }
        }

        // Only emit portal warp event & burst after verifying the exit does not cause a fatal collision
        if (portalWarpBurst != null) {
            events.add(GameEvent.PortalWarped(portalBonusPoints, portalWarpBurst.gridX, portalWarpBurst.gridY, portalColorHex))
            if (newBursts == null) newBursts = ArrayList(4)
            newBursts.add(portalWarpBurst)
        }

        val nextPendingGrowth: Int
        val updatedSnake: List<GridPoint>
        if (growthDelta < 0) {
            val targetSize = max(3, currentSnake.size + growthDelta)
            val next = ArrayList<GridPoint>(targetSize)
            next.add(candidateHead)
            val copyCount = (targetSize - 1).coerceAtMost((currentSnake.size - 1).coerceAtLeast(0))
            for (i in 0 until copyCount) next.add(currentSnake[i])
            updatedSnake = next
            nextPendingGrowth = 0
        } else if (willGrowThisStep) {
            val next = ArrayList<GridPoint>(currentSnake.size + 1)
            next.add(candidateHead)
            next.addAll(currentSnake)
            updatedSnake = next
            nextPendingGrowth = totalPendingGrowth - 1
        } else {
            val next = ArrayList<GridPoint>(currentSnake.size)
            next.add(candidateHead)
            val copyCount = (currentSnake.size - 1).coerceAtLeast(0)
            for (i in 0 until copyCount) next.add(currentSnake[i])
            updatedSnake = next
            nextPendingGrowth = 0
        }

        val updatedBuffs = if (state.activeBuffs.isEmpty()) {
            mutableListOf()
        } else {
            val buffsList = ArrayList<ActiveBuff>(state.activeBuffs.size)
            for (bIdx in 0 until state.activeBuffs.size) {
                val buff = state.activeBuffs[bIdx]
                val left = buff.remainingTicks - 1
                if (left > 0) buffsList.add(buff.copy(remainingTicks = left))
            }
            buffsList
        }

        var newScore = state.score + portalBonusPoints
        var newApplesEaten = state.applesEaten
        var newGoldenEaten = state.goldenEaten
        var newPowerUps = state.powerUpsCollected
        var maxCombo = state.maxComboReached

        // Track if an existing Poison Skull expired on this tick so it can relocate after a brief cooldown
        val expiredPoison = foodsAfterMagnet.firstOrNull { food ->
            food.type == FoodType.POISON_SKULL && food.expiresAtTick != null && food.expiresAtTick <= nextTick
        }
        var updatedLastPoisonPos = state.lastPoisonPosition
        var updatedNextPoisonTick = state.nextPoisonSpawnTick
        if (expiredPoison != null) {
            updatedLastPoisonPos = expiredPoison.position
            updatedNextPoisonTick = nextTick + POISON_RESPAWN_COOLDOWN_TICKS
        }

        val poisonAllowed = state.poisonMode != PoisonMode.OFF
        var keptPoisonsCheck = 0
        var needsFoodFilter = false
        for (i in 0 until foodsAfterMagnet.size) {
            val f = foodsAfterMagnet[i]
            val expired = f.expiresAtTick != null && f.expiresAtTick <= nextTick
            val eaten = f.id == eatenFood?.id
            val badSpecial = !powerUpsAllowed && f.type.isSpecialOrb
            val badPoison = if (f.type == FoodType.POISON_SKULL) {
                if (!poisonAllowed) {
                    true
                } else {
                    keptPoisonsCheck++
                    keptPoisonsCheck > state.poisonMode.skullCount
                }
            } else {
                false
            }
            if (expired || eaten || badSpecial || badPoison) {
                needsFoodFilter = true
                break
            }
        }
        val remainingFoods: MutableList<SpawnedFood> = if (!needsFoodFilter) {
            ArrayList(foodsAfterMagnet)
        } else {
            var keptPoisons = 0
            ArrayList<SpawnedFood>(foodsAfterMagnet.size).also { out ->
                for (i in 0 until foodsAfterMagnet.size) {
                    val food = foodsAfterMagnet[i]
                    val allowedByPoison = when {
                        food.type != FoodType.POISON_SKULL -> true
                        !poisonAllowed -> false
                        else -> {
                            keptPoisons++
                            keptPoisons <= state.poisonMode.skullCount
                        }
                    }
                    if (food.id != eatenFood?.id &&
                        (food.expiresAtTick == null || food.expiresAtTick > nextTick) &&
                        allowedByPoison &&
                        (powerUpsAllowed || !food.type.isSpecialOrb)
                    ) {
                        out.add(food)
                    }
                }
            }
        }

        if (eatenFood != null) {
            val hasEatenBefore = (state.applesEaten + state.goldenEaten + state.powerUpsCollected) > 0
            currentCombo = if (hasEatenBefore && ticksSinceEat <= state.comboWindowTicks) {
                (currentCombo + 1).coerceAtMost(8)
            } else {
                1
            }
            ticksSinceEat = 0
            maxCombo = max(maxCombo, currentCombo)

            val overdriveMult = if (state.isOverdriveActive || eatenFood.type == FoodType.SCORE_OVERDRIVE) 2.0f else 1.0f
            val rawPoints = eatenFood.type.basePoints *
                currentCombo *
                state.scoreMultiplier *
                overdriveMult
            val earnedPoints = max(5, rawPoints.roundToInt())
            newScore += earnedPoints

            when (eatenFood.type) {
                FoodType.CYBER_APPLE -> {
                    newApplesEaten++
                    if (state.mode.isTimedBlitz) {
                        updatedBlitzMillis = (updatedBlitzMillis + 2_000L).coerceAtMost(120_000L)
                    }
                }
                FoodType.GOLDEN_CORE -> {
                    newGoldenEaten++
                    if (state.mode.isTimedBlitz) {
                        updatedBlitzMillis = (updatedBlitzMillis + 5_000L).coerceAtMost(120_000L)
                    }
                }
                FoodType.MAGNET_CORE,
                FoodType.CHRONO_SHARD,
                FoodType.PHASE_GHOST,
                FoodType.SCORE_OVERDRIVE -> {
                    newPowerUps++
                    val duration = eatenFood.type.buffDurationTicks
                    val existingIdx = updatedBuffs.indexOfFirst { it.type == eatenFood.type }
                    if (existingIdx >= 0) {
                        updatedBuffs[existingIdx] = ActiveBuff(
                            type = eatenFood.type,
                            remainingTicks = duration,
                            totalTicks = duration
                        )
                    } else {
                        updatedBuffs.add(
                            ActiveBuff(
                                type = eatenFood.type,
                                remainingTicks = duration,
                                totalTicks = duration
                            )
                        )
                    }
                }
                FoodType.SHRINK_CAPSULE -> {
                    newPowerUps++
                }
                FoodType.POISON_SKULL -> Unit
            }

            if (newBursts == null) newBursts = ArrayList(4)
            newBursts.add(
                ParticleBurst(
                    id = nextEntityId++,
                    gridX = candidateHead.x.toFloat(),
                    gridY = candidateHead.y.toFloat(),
                    color = eatenFood.type.color,
                    createdAtTick = nextTick
                )
            )
            events.add(GameEvent.AteFood(eatenFood.type, earnedPoints, currentCombo, candidateHead.x.toFloat(), candidateHead.y.toFloat()))
        }

        val updatedHighScore = max(state.highScoreForMode, newScore)
        val achievedNewHigh = state.isNewHighScore || (newScore > state.initialHighScoreForMode && newScore > 0)

        val intermediateState = state.copy(
            snake = updatedSnake,
            previousSnake = if (updatedSnake.size >= currentSnake.size) currentSnake else currentSnake.take(updatedSnake.size),
            direction = activeDirection,
            queuedDirections = remainingQueue,
            foods = remainingFoods,
            activeBuffs = if (updatedBuffs.isEmpty()) emptyList() else updatedBuffs,
            recentBursts = if (newBursts.isNullOrEmpty()) emptyList() else newBursts,
            lastPoisonPosition = updatedLastPoisonPos,
            nextPoisonSpawnTick = updatedNextPoisonTick,
            score = newScore,
            highScoreForMode = updatedHighScore,
            isNewHighScore = achievedNewHigh,
            applesEaten = newApplesEaten,
            goldenEaten = newGoldenEaten,
            powerUpsCollected = newPowerUps,
            portalsUsed = portalsUsedCount,
            comboCount = currentCombo,
            maxComboReached = maxCombo,
            ticksSinceLastEat = ticksSinceEat,
            currentTick = nextTick,
            remainingBlitzMillis = updatedBlitzMillis,
            elapsedPlayMillis = newElapsedMillis,
            pendingGrowth = nextPendingGrowth
        )

        // Keep target number of simultaneous Cyber Apples on the grid
        var appleCount = remainingFoods.count { it.type == FoodType.CYBER_APPLE }
        val targetApples = state.foodCountMode.appleCount
        while (appleCount < targetApples) {
            val spawnedApple = spawnFoodOfType(intermediateState.copy(foods = remainingFoods), FoodType.CYBER_APPLE)
            if (spawnedApple == null) {
                break
            } else {
                remainingFoods.add(spawnedApple)
                appleCount++
            }
        }
        if (appleCount == 0) {
            val victoryBonus = (1000f * state.scoreMultiplier).roundToInt().coerceAtLeast(300)
            val victoryScore = intermediateState.score + victoryBonus
            val victoryState = intermediateState.copy(
                status = GameStatus.VICTORY,
                deathReason = DeathReason.BOARD_CLEARED,
                score = victoryScore,
                highScoreForMode = max(intermediateState.highScoreForMode, victoryScore),
                isNewHighScore = true
            )
            events.add(GameEvent.GameEnded(GameStatus.VICTORY, DeathReason.BOARD_CLEARED, candidateHead.x.toFloat(), candidateHead.y.toFloat()))
            return EngineStepResult(victoryState, events)
        }

        // Spawn bonus Golden Core (every 5 apples) or Power-Up strictly according to locked powerUpsMode.
        // In CLASSIC_NONE ("No Power-Ups"), zero special orbs (including Golden Cores) ever spawn.
        if (powerUpsAllowed && eatenFood?.type == FoodType.CYBER_APPLE) {
            val specialFoodsCount = remainingFoods.count { it.type.isSpecialOrb }
            val hasGolden = remainingFoods.any { it.type == FoodType.GOLDEN_CORE }
            if (newApplesEaten % 5 == 0 && !hasGolden && specialFoodsCount < state.powerUpsMode.maxSpecialFoods) {
                val golden = spawnFoodOfType(
                    intermediateState.copy(foods = remainingFoods),
                    FoodType.GOLDEN_CORE
                )
                if (golden != null) {
                    remainingFoods.add(golden)
                    events.add(GameEvent.BonusFoodSpawned)
                }
            } else if (specialFoodsCount < state.powerUpsMode.maxSpecialFoods &&
                ((state.powerUpsMode.applesPerGuaranteedSpawn > 0 &&
                    newApplesEaten % state.powerUpsMode.applesPerGuaranteedSpawn == 0) ||
                    random.nextFloat() < state.powerUpsMode.spawnChance)
            ) {
                val powerUpOptions = buildList {
                    add(FoodType.MAGNET_CORE)
                    add(FoodType.CHRONO_SHARD)
                    add(FoodType.PHASE_GHOST)
                    add(FoodType.SCORE_OVERDRIVE)
                    if (updatedSnake.size >= 10) {
                        add(FoodType.SHRINK_CAPSULE)
                    }
                }
                val chosenType = powerUpOptions[random.nextInt(powerUpOptions.size)]
                val spawnedPowerUp = spawnFoodOfType(
                    intermediateState.copy(foods = remainingFoods),
                    chosenType
                )
                if (spawnedPowerUp != null) {
                    remainingFoods.add(spawnedPowerUp)
                    events.add(GameEvent.BonusFoodSpawned)
                }
            }
        }

        // Manage Poison Skull spawning up to state.poisonMode.skullCount
        if (state.poisonMode != PoisonMode.OFF) {
            val poisonCount = remainingFoods.count { it.type == FoodType.POISON_SKULL }
            if (poisonCount < state.poisonMode.skullCount && nextTick >= updatedNextPoisonTick) {
                val spawnedPoison = spawnPoisonSkull(
                    intermediateState.copy(
                        foods = remainingFoods,
                        lastPoisonPosition = updatedLastPoisonPos
                    )
                )
                if (spawnedPoison != null) {
                    remainingFoods.add(spawnedPoison)
                }
            }
        }

        val slowMoActive = updatedBuffs.any { it.type == FoodType.CHRONO_SHARD && it.remainingTicks > 0 }
        val baseInterval = if (state.dynamicSpeedScaling) {
            val extraSegments = (updatedSnake.size - 3).coerceAtLeast(0)
            val reduction = (extraSegments / 2) * state.difficulty.speedStepMs
            (state.difficulty.baseTickMs - reduction).coerceAtLeast(state.difficulty.minTickMs)
        } else {
            state.difficulty.baseTickMs
        }
        val effectiveInterval = if (slowMoActive) {
            (baseInterval * 1.45f).roundToInt().toLong()
        } else {
            baseInterval
        }

        return EngineStepResult(
            state = intermediateState.copy(
                foods = remainingFoods,
                currentTickIntervalMs = effectiveInterval
            ),
            events = events
        )
    }

    private fun pullFoodsTowardHead(
        foods: List<SpawnedFood>,
        head: GridPoint,
        snakeBody: List<GridPoint>,
        obstacles: Set<GridPoint>,
        portals: List<PortalPair>,
        boardWidth: Int,
        boardHeight: Int
    ): List<SpawnedFood> {
        if (foods.isEmpty()) return foods
        var hasPullable = false
        for (i in 0 until foods.size) {
            val f = foods[i]
            if (!f.type.isHazard && f.position != head && f.position.chebyshevTo(head) in 1..MAGNET_PULL_RADIUS) {
                hasPullable = true
                break
            }
        }
        if (!hasPullable) return foods

        val occupiedPositions = foods.mapTo(HashSet()) { it.position }
        val portalPositions = HashSet<GridPoint>(portals.size * 2).apply {
            portals.forEach {
                add(it.entryA)
                add(it.entryB)
            }
        }
        val bodySet = snakeBody.toHashSet()

        return foods.map { food ->
            // CRITICAL: Never pull Poison Skull or any hazard under any circumstances
            if (food.type == FoodType.POISON_SKULL || food.type.isHazard) {
                return@map food
            }
            val pos = food.position
            if (pos == head) {
                return@map food
            }

            val chebyshevDist = pos.chebyshevTo(head)
            if (chebyshevDist !in 1..MAGNET_PULL_RADIUS) {
                return@map food
            }

            val dx = head.x - pos.x
            val dy = head.y - pos.y
            val stepX = if (dx != 0) GridPoint(pos.x + dx.coerceIn(-1, 1), pos.y) else null
            val stepY = if (dy != 0) GridPoint(pos.x, pos.y + dy.coerceIn(-1, 1)) else null

            val candidates = if (abs(dx) >= abs(dy)) {
                listOfNotNull(stepX, stepY)
            } else {
                listOfNotNull(stepY, stepX)
            }

            val chosenStep = candidates.firstOrNull { candidate ->
                candidate.isInside(boardWidth, boardHeight) &&
                    candidate !in obstacles &&
                    candidate !in portalPositions &&
                    candidate !in occupiedPositions &&
                    (candidate == head || candidate !in bodySet)
            }

            if (chosenStep != null) {
                occupiedPositions.remove(pos)
                occupiedPositions.add(chosenStep)
                food.copy(position = chosenStep)
            } else {
                food
            }
        }
    }

    fun spawnPoisonSkull(state: GameState): SpawnedFood? {
        if (state.poisonMode == PoisonMode.OFF) return null
        var existingPoisons = 0
        for (i in 0 until state.foods.size) {
            if (state.foods[i].type == FoodType.POISON_SKULL) {
                existingPoisons++
                if (existingPoisons >= state.poisonMode.skullCount) return null
            }
        }

        val w = state.boardWidth
        val h = state.boardHeight
        val head = state.snake.firstOrNull() ?: GridPoint(w / 2, h / 2)
        val occupied = acquireOccupancyMask(w, h)
        for (i in 0 until state.snake.size) {
            val pt = state.snake[i]
            markOccupied(occupied, w, h, pt.x, pt.y)
        }
        for (obs in state.obstacles) {
            markOccupied(occupied, w, h, obs.x, obs.y)
        }
        for (i in 0 until state.foods.size) {
            val pt = state.foods[i].position
            markOccupied(occupied, w, h, pt.x, pt.y)
        }
        for (i in 0 until state.portals.size) {
            val portal = state.portals[i]
            markOccupied(occupied, w, h, portal.entryA.x, portal.entryA.y)
            markOccupied(occupied, w, h, portal.entryB.x, portal.entryB.y)
        }
        // Exclude previous poison location so it always reappears at a different tile
        state.lastPoisonPosition?.let { markOccupied(occupied, w, h, it.x, it.y) }

        // Exclude immediate forward line of travel in front of the snake head
        for (step in 1..5) {
            val fx = (((head.x + state.direction.dx * step) % w) + w) % w
            val fy = (((head.y + state.direction.dy * step) % h) + h) % h
            markOccupied(occupied, w, h, fx, fy)
        }

        // Uniform reservoir sampling — allocates at most 1 GridPoint instead of thousands
        var chosenX = -1
        var chosenY = -1
        var candidateCount = 0
        for (x in 0 until w) {
            val dx = abs(x - head.x)
            for (y in 0 until h) {
                if (!occupied[y * w + x]) {
                    val dy = abs(y - head.y)
                    if (dx + dy >= MIN_POISON_HEAD_MANHATTAN &&
                        maxOf(dx, dy) >= MIN_POISON_HEAD_CHEBYSHEV
                    ) {
                        candidateCount++
                        if (random.nextInt(candidateCount) == 0) {
                            chosenX = x
                            chosenY = y
                        }
                    }
                }
            }
        }

        if (candidateCount == 0) return null
        val expiresAt = FoodType.POISON_SKULL.lifespanTicks?.let { state.currentTick + it }
        return SpawnedFood(
            id = nextEntityId++,
            position = GridPoint(chosenX, chosenY),
            type = FoodType.POISON_SKULL,
            spawnedAtTick = state.currentTick,
            expiresAtTick = expiresAt
        )
    }

    fun spawnFoodOfType(state: GameState, type: FoodType): SpawnedFood? {
        if (type == FoodType.POISON_SKULL) {
            return spawnPoisonSkull(state)
        }

        val w = state.boardWidth
        val h = state.boardHeight
        val occupied = acquireOccupancyMask(w, h)
        for (i in 0 until state.snake.size) {
            val pt = state.snake[i]
            markOccupied(occupied, w, h, pt.x, pt.y)
        }
        for (obs in state.obstacles) {
            markOccupied(occupied, w, h, obs.x, obs.y)
        }
        for (i in 0 until state.foods.size) {
            val pt = state.foods[i].position
            markOccupied(occupied, w, h, pt.x, pt.y)
        }
        for (i in 0 until state.portals.size) {
            val portal = state.portals[i]
            markOccupied(occupied, w, h, portal.entryA.x, portal.entryA.y)
            markOccupied(occupied, w, h, portal.entryB.x, portal.entryB.y)
        }

        // Uniform reservoir sampling — allocates at most 1 GridPoint instead of thousands
        var chosenX = -1
        var chosenY = -1
        var availableCount = 0
        for (x in 0 until w) {
            for (y in 0 until h) {
                if (!occupied[y * w + x]) {
                    availableCount++
                    if (random.nextInt(availableCount) == 0) {
                        chosenX = x
                        chosenY = y
                    }
                }
            }
        }

        if (availableCount == 0) return null
        val expiresAt = type.lifespanTicks?.let { state.currentTick + it }
        return SpawnedFood(
            id = nextEntityId++,
            position = GridPoint(chosenX, chosenY),
            type = type,
            spawnedAtTick = state.currentTick,
            expiresAtTick = expiresAt
        )
    }

    companion object {
        const val MAGNET_PULL_RADIUS = 4
        const val MIN_POISON_HEAD_MANHATTAN = 5
        const val MIN_POISON_HEAD_CHEBYSHEV = 4
        const val POISON_RESPAWN_COOLDOWN_TICKS = 5

        fun computeFullAreaDimensions(
            baseBoardSize: com.doctorlestrange.serpentis.model.BoardSize,
            areaWidthPx: Int,
            areaHeightPx: Int
        ): Pair<Int, Int> {
            val baseDim = baseBoardSize.columns
            if (areaWidthPx <= 0 || areaHeightPx <= 0) {
                return baseDim to (baseDim * 1.3f).roundToInt().coerceIn(12, 46)
            }
            return if (areaHeightPx >= areaWidthPx) {
                val cols = baseDim
                val rows = ((baseDim.toFloat() * areaHeightPx.toFloat()) / areaWidthPx.toFloat())
                    .roundToInt()
                    .coerceIn(10, 48)
                cols to rows
            } else {
                val rows = baseDim
                val cols = ((baseDim.toFloat() * areaWidthPx.toFloat()) / areaHeightPx.toFloat())
                    .roundToInt()
                    .coerceIn(10, 48)
                cols to rows
            }
        }

        fun generateObstacles(
            width: Int,
            height: Int,
            layout: LabyrinthLayout,
            safeZone: Set<GridPoint>
        ): Set<GridPoint> {
            val raw = mutableSetOf<GridPoint>()
            val midX = width / 2
            val midY = height / 2

            when (layout) {
                LabyrinthLayout.CROSSHAIR_PILLARS -> {
                    val offsetX = max(3, width / 4)
                    val offsetY = max(3, height / 4)
                    for (dx in -1..1) {
                        raw.add(GridPoint(offsetX + dx, offsetY))
                        raw.add(GridPoint(width - 1 - offsetX + dx, offsetY))
                        raw.add(GridPoint(offsetX + dx, height - 1 - offsetY))
                        raw.add(GridPoint(width - 1 - offsetX + dx, height - 1 - offsetY))
                    }
                    for (dy in -1..1) {
                        raw.add(GridPoint(offsetX, offsetY + dy))
                        raw.add(GridPoint(width - 1 - offsetX, offsetY + dy))
                        raw.add(GridPoint(offsetX, height - 1 - offsetY + dy))
                        raw.add(GridPoint(width - 1 - offsetX, height - 1 - offsetY + dy))
                    }
                }
                LabyrinthLayout.TWIN_GATES -> {
                    val gateYTop = max(3, height / 4)
                    val gateYBot = height - 1 - gateYTop
                    for (x in 3 until (width - 3)) {
                        if (x !in (midX - 2)..(midX + 1)) {
                            raw.add(GridPoint(x, gateYTop))
                            raw.add(GridPoint(x, gateYBot))
                        }
                    }
                }
                LabyrinthLayout.CENTRAL_VAULT -> {
                    val leftX = max(3, width / 4)
                    val rightX = width - 1 - leftX
                    for (y in 3 until (height - 3)) {
                        if (y !in (midY - 2)..(midY + 2)) {
                            raw.add(GridPoint(leftX, y))
                            raw.add(GridPoint(rightX, y))
                        }
                    }
                    for (x in (leftX + 2)..(rightX - 2)) {
                        raw.add(GridPoint(x, 3))
                        raw.add(GridPoint(x, height - 4))
                    }
                }
                LabyrinthLayout.CORNER_BUNKERS -> {
                    val inset = 2
                    val arm = max(3, minOf(width, height) / 5)
                    for (i in 0 until arm) {
                        raw.add(GridPoint(inset + i, inset))
                        raw.add(GridPoint(inset, inset + i))
                        raw.add(GridPoint(width - 1 - inset - i, inset))
                        raw.add(GridPoint(width - 1 - inset, inset + i))
                        raw.add(GridPoint(inset + i, height - 1 - inset))
                        raw.add(GridPoint(inset, height - 1 - inset - i))
                        raw.add(GridPoint(width - 1 - inset - i, height - 1 - inset))
                        raw.add(GridPoint(width - 1 - inset, height - 1 - inset - i))
                    }
                }
            }

            return raw.filterTo(mutableSetOf()) { pt ->
                pt.isInside(width, height) && pt !in safeZone
            }
        }

        fun generatePortals(
            width: Int,
            height: Int,
            obstacles: Set<GridPoint>,
            safeZone: Set<GridPoint>
        ): List<PortalPair> {
            val marginX = max(2, width / 5)
            val marginY = max(2, height / 5)

            val candidateA1 = GridPoint(marginX, marginY)
            val candidateB1 = GridPoint(width - 1 - marginX, height - 1 - marginY)

            val candidateA2 = GridPoint(width - 1 - marginX, marginY)
            val candidateB2 = GridPoint(marginX, height - 1 - marginY)

            val pairs = mutableListOf<PortalPair>()
            if (candidateA1 !in obstacles && candidateB1 !in obstacles &&
                candidateA1 !in safeZone && candidateB1 !in safeZone
            ) {
                pairs.add(
                    PortalPair(
                        id = 1,
                        entryA = candidateA1,
                        entryB = candidateB1,
                        colorHex = 0xFF00E5FFL
                    )
                )
            }
            if (candidateA2 !in obstacles && candidateB2 !in obstacles &&
                candidateA2 !in safeZone && candidateB2 !in safeZone
            ) {
                pairs.add(
                    PortalPair(
                        id = 2,
                        entryA = candidateA2,
                        entryB = candidateB2,
                        colorHex = 0xFFFF2A85L
                    )
                )
            }
            return pairs
        }
    }
}
