package com.doctorlestrange.serpentis.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import com.doctorlestrange.serpentis.model.AchievementCatalog
import com.doctorlestrange.serpentis.model.ActiveBuff
import com.doctorlestrange.serpentis.model.AppAccent
import com.doctorlestrange.serpentis.model.AppThemeMode
import com.doctorlestrange.serpentis.model.ArenaTheme
import com.doctorlestrange.serpentis.model.BoardSize
import com.doctorlestrange.serpentis.model.ControlScheme
import com.doctorlestrange.serpentis.model.DeathReason
import com.doctorlestrange.serpentis.model.Difficulty
import com.doctorlestrange.serpentis.model.Direction
import com.doctorlestrange.serpentis.model.FoodCountMode
import com.doctorlestrange.serpentis.model.FoodType
import com.doctorlestrange.serpentis.model.GameMode
import com.doctorlestrange.serpentis.model.GameSettings
import com.doctorlestrange.serpentis.model.GameState
import com.doctorlestrange.serpentis.model.GameStatus
import com.doctorlestrange.serpentis.model.GridPoint
import com.doctorlestrange.serpentis.model.LabyrinthLayout
import com.doctorlestrange.serpentis.model.PoisonMode
import com.doctorlestrange.serpentis.model.PortalPair
import com.doctorlestrange.serpentis.model.PowerUpsMode
import com.doctorlestrange.serpentis.model.ScoreMultiplierCalculator
import com.doctorlestrange.serpentis.model.SnakeSkin
import com.doctorlestrange.serpentis.model.SpawnedFood
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max

@Immutable
data class CareerStats(
    val totalRuns: Int = 0,
    val bestScoreOverall: Int = 0,
    val totalApplesEaten: Int = 0,
    val totalGoldenEaten: Int = 0,
    val longestSnakeEver: Int = 3,
    val highestComboEver: Int = 1,
    val totalPlayTimeMillis: Long = 0L,
    val highScoreByMode: Map<GameMode, Int> = emptyMap()
)

class GameRepository(
    private val gameDao: GameDao,
    context: Context
) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("serpentis_prefs", Context.MODE_PRIVATE)

    private val persistenceMutex = Mutex()
    private val currentGeneration = AtomicLong(1L)
    private var lastPersistedGeneration: Long = 0L

    private val _settingsFlow = MutableStateFlow(loadSettingsFromPrefs())
    val settingsFlow: StateFlow<GameSettings> = _settingsFlow.asStateFlow()

    val careerStatsFlow: Flow<CareerStats> = combine(
        gameDao.getCareerStatsAggregateFlow(),
        gameDao.getHighScoresByModeFlow()
    ) { agg, modeRows ->
        val byMode = GameMode.entries.associateWith { mode ->
            modeRows.firstOrNull { it.gameMode == mode.name }?.bestScore ?: 0
        }
        CareerStats(
            totalRuns = agg.totalRuns,
            bestScoreOverall = agg.bestScoreOverall,
            totalApplesEaten = agg.totalApplesEaten,
            totalGoldenEaten = agg.totalGoldenEaten,
            longestSnakeEver = agg.longestSnakeEver.coerceAtLeast(3),
            highestComboEver = agg.highestComboEver.coerceAtLeast(1),
            totalPlayTimeMillis = agg.totalPlayTimeMillis,
            highScoreByMode = byMode
        )
    }.flowOn(Dispatchers.Default)

    val savedGameFlow: Flow<SavedGameEntity?> = gameDao.getSavedGameFlow()
    val achievementsFlow: Flow<List<AchievementEntity>> = gameDao.getAllAchievementsFlow()

    fun getTopRuns(mode: GameMode?, limit: Int): Flow<List<RunRecordEntity>> {
        val safeLimit = limit.coerceIn(1, 5_000)
        return if (mode == null) {
            gameDao.getTopRunsFlow(safeLimit)
        } else {
            gameDao.getTopRunsByModeFlow(mode.name, safeLimit)
        }
    }

    fun getRunCount(mode: GameMode?): Flow<Int> {
        return if (mode == null) {
            gameDao.getTotalRunCountFlow()
        } else {
            gameDao.getRunCountByModeFlow(mode.name)
        }
    }

    fun currentGenerationValue(): Long = currentGeneration.get()

    fun beginNewSessionGeneration(): Long = currentGeneration.incrementAndGet()

    fun updateSettings(transform: (GameSettings) -> GameSettings): GameSettings {
        var result = _settingsFlow.value
        _settingsFlow.update { current ->
            transform(current).also { result = it }
        }
        saveSettingsToPrefs(result)
        return result
    }

    fun resetSettingsToDefaults(): GameSettings {
        val defaults = GameSettings()
        _settingsFlow.value = defaults
        saveSettingsToPrefs(defaults)
        return defaults
    }

    suspend fun recordCompletedRun(
        state: GameState,
        settings: GameSettings,
        runGeneration: Long? = null
    ) = persistenceMutex.withLock {
        val resolvedBoardSize = BoardSize.fromDimensions(state.boardWidth, state.boardHeight)
        val rating = ScoreMultiplierCalculator.ratingForMultiplier(state.scoreMultiplier)
        val record = RunRecordEntity(
            score = state.score.coerceAtLeast(0),
            gameMode = state.mode.name,
            difficulty = state.difficulty.name,
            boardSize = resolvedBoardSize.name,
            snakeSkin = settings.snakeSkin.name,
            applesEaten = state.applesEaten.coerceAtLeast(0),
            goldenEaten = state.goldenEaten.coerceAtLeast(0),
            powerUpsCollected = state.powerUpsCollected.coerceAtLeast(0),
            portalsUsed = state.portalsUsed.coerceAtLeast(0),
            maxCombo = state.maxComboReached.coerceIn(1, 8),
            finalLength = state.snake.size.coerceAtLeast(1),
            durationMillis = state.elapsedPlayMillis.coerceAtLeast(0L),
            deathReason = state.deathReason.name,
            isVictory = state.status == GameStatus.VICTORY,
            scoreMultiplier = state.scoreMultiplier,
            difficultyRating = rating.title
        )
        gameDao.insertRunRecord(record)
        evaluateAchievementsOnRunEnd(state)
        // Never wipe a newer paused run's save if this completion coroutine finishes late
        if (runGeneration == null || (lastPersistedGeneration <= runGeneration && currentGeneration.get() <= runGeneration)) {
            gameDao.clearSavedGame()
            lastPersistedGeneration = 0L
        }
    }

    suspend fun saveActiveGame(state: GameState, runGeneration: Long? = null) = persistenceMutex.withLock {
        if (state.status != GameStatus.RUNNING && state.status != GameStatus.PAUSED) return@withLock
        if (state.snake.size < 2) return@withLock
        // Drop stale pause saves from a run that was already restarted, resumed, or discarded
        if (runGeneration != null && runGeneration < currentGeneration.get()) return@withLock

        val entity = SavedGameEntity(
            slotId = 1,
            modeName = state.mode.name,
            difficultyName = state.difficulty.name,
            boardWidth = state.boardWidth,
            boardHeight = state.boardHeight,
            labyrinthLayoutName = state.labyrinthLayout.name,
            snakeEncoded = encodePoints(state.snake),
            directionName = state.direction.name,
            obstaclesEncoded = encodePoints(state.obstacles),
            portalsEncoded = encodePortals(state.portals),
            foodsEncoded = encodeFoods(state.foods),
            buffsEncoded = encodeBuffs(state.activeBuffs),
            score = state.score,
            applesEaten = state.applesEaten,
            goldenEaten = state.goldenEaten,
            powerUpsCollected = state.powerUpsCollected,
            portalsUsed = state.portalsUsed,
            comboCount = state.comboCount,
            maxComboReached = state.maxComboReached,
            ticksSinceLastEat = state.ticksSinceLastEat,
            currentTick = state.currentTick,
            currentTickIntervalMs = state.currentTickIntervalMs,
            remainingBlitzMillis = state.remainingBlitzMillis,
            elapsedPlayMillis = state.elapsedPlayMillis,
            pendingGrowth = state.pendingGrowth,
            lastPoisonEncoded = state.lastPoisonPosition?.let { "${it.x},${it.y}" } ?: "",
            nextPoisonSpawnTick = state.nextPoisonSpawnTick,
            dynamicSpeedScaling = state.dynamicSpeedScaling,
            poisonModeName = state.poisonMode.name,
            powerUpsModeName = state.powerUpsMode.name,
            foodCountModeName = state.foodCountMode.name
        )
        gameDao.upsertSavedGame(entity)
        lastPersistedGeneration = runGeneration ?: currentGeneration.get()
    }

    suspend fun clearSavedGame(maxGeneration: Long? = null) = persistenceMutex.withLock {
        if (maxGeneration == null || lastPersistedGeneration <= maxGeneration) {
            gameDao.clearSavedGame()
            lastPersistedGeneration = 0L
        }
    }

    suspend fun clearRunHistory() = persistenceMutex.withLock {
        gameDao.clearAllRuns()
    }

    fun restoreSavedGame(saved: SavedGameEntity, highScoreForMode: Int): GameState? {
        val width = saved.boardWidth.coerceIn(10, 48)
        val height = saved.boardHeight.coerceIn(10, 48)

        val snake = decodePoints(saved.snakeEncoded).filter { it.isInside(width, height) }
        if (snake.size < 2 || snake.size != snake.distinct().size) return null

        val mode = runCatching { GameMode.valueOf(saved.modeName) }.getOrDefault(GameMode.CLASSIC)
        val difficulty = runCatching { Difficulty.valueOf(saved.difficultyName) }.getOrDefault(Difficulty.ARCADE)
        val layout = runCatching { LabyrinthLayout.valueOf(saved.labyrinthLayoutName) }
            .getOrDefault(LabyrinthLayout.CROSSHAIR_PILLARS)
        val direction = runCatching { Direction.valueOf(saved.directionName) }.getOrDefault(Direction.RIGHT)

        val obstacles = decodePoints(saved.obstaclesEncoded)
            .filterTo(mutableSetOf()) { it.isInside(width, height) }
        val portals = decodePortals(saved.portalsEncoded)
            .filter { it.entryA.isInside(width, height) && it.entryB.isInside(width, height) }
        val foods = decodeFoods(saved.foodsEncoded)
            .filter { it.position.isInside(width, height) }
        val buffs = decodeBuffs(saved.buffsEncoded)
            .filter { it.remainingTicks > 0 && it.totalTicks > 0 }

        val safeScore = saved.score.coerceAtLeast(0)
        val safeHigh = max(highScoreForMode.coerceAtLeast(0), safeScore)

        val lastPoisonPos = decodePoints(saved.lastPoisonEncoded)
            .firstOrNull { it.isInside(width, height) }
        val poisonFromSave = runCatching { PoisonMode.valueOf(saved.poisonModeName) }.getOrNull()
        val hasSavedPoison = foods.any { it.type == FoodType.POISON_SKULL }
        val restoredPoisonMode = when {
            poisonFromSave == null -> if (hasSavedPoison) PoisonMode.SINGLE else PoisonMode.OFF
            // Preserve poison skulls on v2 -> v3 upgraded saves where poisonModeName defaulted to 'OFF'
            poisonFromSave == PoisonMode.OFF && hasSavedPoison -> PoisonMode.SINGLE
            else -> poisonFromSave
        }
        val restoredPowerUpsMode = runCatching { PowerUpsMode.valueOf(saved.powerUpsModeName) }
            .getOrDefault(PowerUpsMode.STANDARD)
        val restoredFoodCountMode = runCatching { FoodCountMode.valueOf(saved.foodCountModeName) }
            .getOrDefault(FoodCountMode.ONE)
        var restoredPoisons = 0
        var restoredApples = 0
        val sanitizedFoods = foods.filter { food ->
            when {
                restoredPowerUpsMode == PowerUpsMode.CLASSIC_NONE && food.type.isSpecialOrb -> false
                food.type == FoodType.POISON_SKULL -> {
                    restoredPoisons++
                    restoredPoisons <= restoredPoisonMode.skullCount
                }
                food.type == FoodType.CYBER_APPLE -> {
                    restoredApples++
                    restoredApples <= restoredFoodCountMode.appleCount
                }
                else -> true
            }
        }
        val restoredMultiplier = ScoreMultiplierCalculator.calculate(
            mode = mode,
            labyrinthLayout = layout,
            difficulty = difficulty,
            dynamicSpeedScaling = saved.dynamicSpeedScaling,
            boardWidth = width,
            boardHeight = height,
            poisonMode = restoredPoisonMode,
            powerUpsMode = restoredPowerUpsMode,
            foodCountMode = restoredFoodCountMode
        ).totalMultiplier

        return GameState(
            mode = mode,
            difficulty = difficulty,
            boardWidth = width,
            boardHeight = height,
            labyrinthLayout = layout,
            dynamicSpeedScaling = saved.dynamicSpeedScaling,
            poisonMode = restoredPoisonMode,
            powerUpsMode = restoredPowerUpsMode,
            foodCountMode = restoredFoodCountMode,
            scoreMultiplier = restoredMultiplier,
            snake = snake,
            previousSnake = snake,
            direction = direction,
            queuedDirections = emptyList(),
            obstacles = obstacles,
            portals = portals,
            foods = sanitizedFoods,
            activeBuffs = buffs,
            recentBursts = emptyList(),
            lastPoisonPosition = lastPoisonPos,
            nextPoisonSpawnTick = saved.nextPoisonSpawnTick.coerceAtLeast(0),
            score = safeScore,
            initialHighScoreForMode = highScoreForMode.coerceAtLeast(0),
            highScoreForMode = safeHigh,
            applesEaten = saved.applesEaten.coerceAtLeast(0),
            goldenEaten = saved.goldenEaten.coerceAtLeast(0),
            powerUpsCollected = saved.powerUpsCollected.coerceAtLeast(0),
            portalsUsed = saved.portalsUsed.coerceAtLeast(0),
            comboCount = saved.comboCount.coerceIn(1, 8),
            maxComboReached = saved.maxComboReached.coerceIn(1, 8),
            ticksSinceLastEat = saved.ticksSinceLastEat.coerceAtLeast(0),
            comboWindowTicks = max(width, height) + 2,
            currentTick = saved.currentTick.coerceAtLeast(0),
            currentTickIntervalMs = saved.currentTickIntervalMs.coerceIn(40L, 400L),
            remainingBlitzMillis = saved.remainingBlitzMillis.coerceIn(1_000L, 120_000L),
            elapsedPlayMillis = saved.elapsedPlayMillis.coerceAtLeast(0L),
            pendingGrowth = saved.pendingGrowth.coerceIn(0, 20),
            status = GameStatus.PAUSED,
            deathReason = DeathReason.NONE,
            isNewHighScore = safeScore > highScoreForMode && safeScore > 0
        )
    }

    private suspend fun evaluateAchievementsOnRunEnd(state: GameState) {
        val existingMap = gameDao.getAllAchievementsSnapshot().associateBy { it.id }
        val now = System.currentTimeMillis()
        val updated = AchievementCatalog.ALL.map { def ->
            val prev = existingMap[def.id]
            val prevVal = prev?.currentValue ?: 0
            val newVal = when (def.id) {
                "first_byte" -> prevVal + state.applesEaten
                "combo_striker" -> max(prevVal, state.maxComboReached)
                "golden_hunter" -> prevVal + state.goldenEaten
                "serpent_centurion" -> max(prevVal, state.snake.size)
                "labyrinth_master" -> if (state.mode == GameMode.LABYRINTH) max(prevVal, state.score) else prevVal
                "portal_jumper" -> prevVal + state.portalsUsed
                "hyper_survivor" -> if (state.difficulty == Difficulty.HYPER || state.difficulty == Difficulty.OVERCLOCKED) {
                    max(prevVal, state.score)
                } else prevVal
                "blitz_sprinter" -> if (state.mode == GameMode.TIME_BLITZ) max(prevVal, state.score) else prevVal
                "arcade_veteran" -> prevVal + 1
                "high_roller" -> max(prevVal, state.score)
                else -> prevVal
            }
            val unlocked = (prev?.isUnlocked == true) || (newVal >= def.targetValue)
            AchievementEntity(
                id = def.id,
                currentValue = newVal,
                isUnlocked = unlocked,
                unlockedAtTimestamp = if (unlocked) (prev?.unlockedAtTimestamp ?: now) else null
            )
        }
        gameDao.upsertAchievements(updated)
    }

    private fun loadSettingsFromPrefs(): GameSettings {
        val mode = prefs.getString("gameMode", null)?.let {
            runCatching { GameMode.valueOf(it) }.getOrNull()
        } ?: GameMode.CLASSIC
        val difficulty = prefs.getString("difficulty", null)?.let {
            runCatching { Difficulty.valueOf(it) }.getOrNull()
        } ?: Difficulty.ARCADE
        val boardSize = prefs.getString("boardSize", null)?.let {
            runCatching { BoardSize.valueOf(it) }.getOrNull()
        } ?: BoardSize.STANDARD
        val controlScheme = prefs.getString("controlScheme", null)?.let {
            runCatching { ControlScheme.valueOf(it) }.getOrNull()
        } ?: ControlScheme.SWIPE_ONLY
        val appThemeMode = prefs.getString("appThemeMode", null)?.let {
            runCatching { AppThemeMode.valueOf(it) }.getOrNull()
        } ?: AppThemeMode.DARK_GRAPHITE
        val appAccent = prefs.getString("appAccent", null)?.let {
            runCatching { AppAccent.valueOf(it) }.getOrNull()
        } ?: AppAccent.EMERALD_CYAN
        val snakeSkin = prefs.getString("snakeSkin", null)?.let {
            runCatching { SnakeSkin.valueOf(it) }.getOrNull()
        } ?: SnakeSkin.CYBER_EMERALD
        val arenaTheme = prefs.getString("arenaTheme", null)?.let {
            runCatching { ArenaTheme.valueOf(it) }.getOrNull()
        } ?: ArenaTheme.GRAPHITE_MINIMAL
        val labyrinthLayout = prefs.getString("labyrinthLayout", null)?.let {
            runCatching { LabyrinthLayout.valueOf(it) }.getOrNull()
        } ?: LabyrinthLayout.CROSSHAIR_PILLARS

        // Migrate legacy boolean poisonEnabled smoothly when poisonMode key isn't set yet
        val poisonMode = prefs.getString("poisonMode", null)?.let {
            runCatching { PoisonMode.valueOf(it) }.getOrNull()
        } ?: if (prefs.getBoolean("poisonEnabled", difficulty.defaultPoisonEnabled)) {
            PoisonMode.SINGLE
        } else {
            PoisonMode.OFF
        }
        val powerUpsMode = prefs.getString("powerUpsMode", null)?.let {
            runCatching { PowerUpsMode.valueOf(it) }.getOrNull()
        } ?: PowerUpsMode.STANDARD
        val foodCountMode = prefs.getString("foodCountMode", null)?.let {
            runCatching { FoodCountMode.valueOf(it) }.getOrNull()
        } ?: FoodCountMode.ONE

        return GameSettings(
            gameMode = mode,
            difficulty = difficulty,
            boardSize = boardSize,
            fullAreaGrid = prefs.getBoolean("fullAreaGrid", false),
            poisonMode = poisonMode,
            powerUpsMode = powerUpsMode,
            foodCountMode = foodCountMode,
            controlScheme = controlScheme,
            appThemeMode = appThemeMode,
            appAccent = appAccent,
            useDynamicColors = prefs.getBoolean("useDynamicColors", false),
            snakeSkin = snakeSkin,
            arenaTheme = arenaTheme,
            labyrinthLayout = labyrinthLayout,
            dynamicSpeedScaling = prefs.getBoolean("dynamicSpeedScaling", true),
            soundEnabled = prefs.getBoolean("soundEnabled", true),
            hapticsEnabled = prefs.getBoolean("hapticsEnabled", true),
            showGridLines = prefs.getBoolean("showGridLines", true),
            smoothMovement = prefs.getBoolean("smoothMovement", true),
            swipeSensitivity = prefs.getFloat("swipeSensitivity", 1.0f).coerceIn(0.5f, 1.5f),
            reducedMotion = prefs.getBoolean("reducedMotion", false)
        )
    }

    private fun saveSettingsToPrefs(s: GameSettings) {
        prefs.edit()
            .putString("gameMode", s.gameMode.name)
            .putString("difficulty", s.difficulty.name)
            .putString("boardSize", s.boardSize.name)
            .putBoolean("fullAreaGrid", s.fullAreaGrid)
            .putString("poisonMode", s.poisonMode.name)
            .putBoolean("poisonEnabled", s.poisonEnabled)
            .putString("powerUpsMode", s.powerUpsMode.name)
            .putString("foodCountMode", s.foodCountMode.name)
            .putString("controlScheme", s.controlScheme.name)
            .putString("appThemeMode", s.appThemeMode.name)
            .putString("appAccent", s.appAccent.name)
            .putBoolean("useDynamicColors", s.useDynamicColors)
            .putString("snakeSkin", s.snakeSkin.name)
            .putString("arenaTheme", s.arenaTheme.name)
            .putString("labyrinthLayout", s.labyrinthLayout.name)
            .putBoolean("dynamicSpeedScaling", s.dynamicSpeedScaling)
            .putBoolean("soundEnabled", s.soundEnabled)
            .putBoolean("hapticsEnabled", s.hapticsEnabled)
            .putBoolean("showGridLines", s.showGridLines)
            .putBoolean("smoothMovement", s.smoothMovement)
            .putFloat("swipeSensitivity", s.swipeSensitivity)
            .putBoolean("reducedMotion", s.reducedMotion)
            .apply()
    }

    companion object {
        private fun encodePoints(points: Collection<GridPoint>): String =
            points.joinToString(";") { "${it.x},${it.y}" }

        private fun decodePoints(encoded: String): List<GridPoint> {
            if (encoded.isBlank()) return emptyList()
            return encoded.split(";").mapNotNull { token ->
                val parts = token.split(",")
                if (parts.size == 2) {
                    val x = parts[0].toIntOrNull()
                    val y = parts[1].toIntOrNull()
                    if (x != null && y != null) GridPoint(x, y) else null
                } else null
            }
        }

        private fun encodePortals(portals: List<PortalPair>): String =
            portals.joinToString(";") { p ->
                "${p.id},${p.entryA.x},${p.entryA.y},${p.entryB.x},${p.entryB.y},${p.colorHex}"
            }

        private fun decodePortals(encoded: String): List<PortalPair> {
            if (encoded.isBlank()) return emptyList()
            return encoded.split(";").mapNotNull { token ->
                val parts = token.split(",")
                if (parts.size == 6) {
                    val id = parts[0].toIntOrNull() ?: return@mapNotNull null
                    val ax = parts[1].toIntOrNull() ?: return@mapNotNull null
                    val ay = parts[2].toIntOrNull() ?: return@mapNotNull null
                    val bx = parts[3].toIntOrNull() ?: return@mapNotNull null
                    val by = parts[4].toIntOrNull() ?: return@mapNotNull null
                    val color = parts[5].toLongOrNull() ?: return@mapNotNull null
                    val entryA = GridPoint(ax, ay)
                    val entryB = GridPoint(bx, by)
                    if (entryA == entryB) null else PortalPair(id, entryA, entryB, color)
                } else null
            }
        }

        private fun encodeFoods(foods: List<SpawnedFood>): String =
            foods.joinToString(";") { f ->
                "${f.id},${f.position.x},${f.position.y},${f.type.name},${f.spawnedAtTick},${f.expiresAtTick ?: -1}"
            }

        private fun decodeFoods(encoded: String): List<SpawnedFood> {
            if (encoded.isBlank()) return emptyList()
            return encoded.split(";").mapNotNull { token ->
                val parts = token.split(",")
                if (parts.size == 6) {
                    val id = parts[0].toLongOrNull() ?: return@mapNotNull null
                    val x = parts[1].toIntOrNull() ?: return@mapNotNull null
                    val y = parts[2].toIntOrNull() ?: return@mapNotNull null
                    val type = runCatching { FoodType.valueOf(parts[3]) }.getOrNull() ?: return@mapNotNull null
                    val spawnTick = (parts[4].toIntOrNull() ?: 0).coerceAtLeast(0)
                    val expRaw = parts[5].toIntOrNull() ?: -1
                    SpawnedFood(id, GridPoint(x, y), type, spawnTick, if (expRaw >= 0) expRaw else null)
                } else null
            }
        }

        private fun encodeBuffs(buffs: List<ActiveBuff>): String =
            buffs.joinToString(";") { b ->
                "${b.type.name},${b.remainingTicks},${b.totalTicks}"
            }

        private fun decodeBuffs(encoded: String): List<ActiveBuff> {
            if (encoded.isBlank()) return emptyList()
            return encoded.split(";").mapNotNull { token ->
                val parts = token.split(",")
                if (parts.size == 3) {
                    val type = runCatching { FoodType.valueOf(parts[0]) }.getOrNull() ?: return@mapNotNull null
                    val rem = parts[1].toIntOrNull() ?: return@mapNotNull null
                    val tot = parts[2].toIntOrNull() ?: return@mapNotNull null
                    if (rem <= 0 || tot <= 0) return@mapNotNull null
                    ActiveBuff(type, rem.coerceAtMost(tot), tot)
                } else null
            }
        }
    }
}
