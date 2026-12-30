package com.doctorlestrange.serpentis.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.doctorlestrange.serpentis.data.AchievementEntity
import com.doctorlestrange.serpentis.data.CareerStats
import com.doctorlestrange.serpentis.data.GameRepository
import com.doctorlestrange.serpentis.data.RunRecordEntity
import com.doctorlestrange.serpentis.data.SavedGameEntity
import com.doctorlestrange.serpentis.engine.ArcadeFeedbackManager
import com.doctorlestrange.serpentis.engine.GameEvent
import com.doctorlestrange.serpentis.engine.SnakeGameEngine
import com.doctorlestrange.serpentis.ui.components.BoardFxEvent
import com.doctorlestrange.serpentis.model.AppAccent
import com.doctorlestrange.serpentis.model.AppThemeMode
import com.doctorlestrange.serpentis.model.ArenaTheme
import com.doctorlestrange.serpentis.model.BoardSize
import com.doctorlestrange.serpentis.model.ControlScheme
import com.doctorlestrange.serpentis.model.Difficulty
import com.doctorlestrange.serpentis.model.Direction
import com.doctorlestrange.serpentis.model.FoodCountMode
import com.doctorlestrange.serpentis.model.FoodType
import com.doctorlestrange.serpentis.model.GameMode
import com.doctorlestrange.serpentis.model.GameSettings
import com.doctorlestrange.serpentis.model.GameState
import com.doctorlestrange.serpentis.model.GameStatus
import com.doctorlestrange.serpentis.model.LabyrinthLayout
import com.doctorlestrange.serpentis.model.PoisonMode
import com.doctorlestrange.serpentis.model.PowerUpsMode
import com.doctorlestrange.serpentis.model.SnakeSkin
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Immutable
data class TickClock(
    val tickId: Long = 0L,
    val tickStartNanos: Long = 0L,
    val tickIntervalNanos: Long = 135_000_000L
)

enum class AppDestination(val route: String) {
    HOME("home"),
    ARENA("arena"),
    WORKSHOP("workshop"),
    RECORDS("records"),
    SETTINGS("settings")
}

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModel(
    private val repository: GameRepository,
    private val feedbackManager: ArcadeFeedbackManager,
    private val engine: SnakeGameEngine = SnakeGameEngine()
) : ViewModel() {

    val settings: StateFlow<GameSettings> = repository.settingsFlow

    private val _selectedRecordsModeFilter = MutableStateFlow<GameMode?>(null)
    val selectedRecordsModeFilter: StateFlow<GameMode?> = _selectedRecordsModeFilter.asStateFlow()

    private val _recordsLimit = MutableStateFlow(RECORDS_PAGE_SIZE)

    val runsByScore: StateFlow<List<RunRecordEntity>> = combine(
        _selectedRecordsModeFilter,
        _recordsLimit
    ) { mode, limit -> mode to limit }
        .flatMapLatest { (mode, limit) -> repository.getTopRuns(mode, limit) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val filteredRunCount: StateFlow<Int> = _selectedRecordsModeFilter
        .flatMapLatest { mode -> repository.getRunCount(mode) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val careerStats: StateFlow<CareerStats> = repository.careerStatsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, CareerStats())

    val savedGame: StateFlow<SavedGameEntity?> = repository.savedGameFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val achievements: StateFlow<List<AchievementEntity>> = repository.achievementsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _currentDestination = MutableStateFlow(AppDestination.HOME)
    val currentDestination: StateFlow<AppDestination> = _currentDestination.asStateFlow()

    private data class PlayAreaKey(
        val controlScheme: ControlScheme,
        val isLandscape: Boolean
    )

    private var viewportWidthPx: Int = 0
    private var viewportHeightPx: Int = 0
    private var viewportDensity: Float = 2.75f
    private val measuredPlayAreaByKey = mutableMapOf<PlayAreaKey, Pair<Int, Int>>()

    private val _previewGridDimensions = MutableStateFlow(
        resolveTargetGridDimensions(repository.settingsFlow.value)
    )
    val previewGridDimensions: StateFlow<Pair<Int, Int>> = _previewGridDimensions.asStateFlow()

    private val _gameState = MutableStateFlow(
        createInitialGameForCurrentSettings(repository.settingsFlow.value, 0)
    )
    val gameState: StateFlow<GameState> = _gameState.asStateFlow()

    private val _tickClock = MutableStateFlow(TickClock())
    val tickClock: StateFlow<TickClock> = _tickClock.asStateFlow()

    private val _fxEvents = MutableStateFlow<BoardFxEvent?>(null)
    val fxEvents: StateFlow<BoardFxEvent?> = _fxEvents.asStateFlow()

    private val _runSessionId = MutableStateFlow(1L)
    val runSessionId: StateFlow<Long> = _runSessionId.asStateFlow()

    private var fxSequence: Long = 0L
    private var tickSequence: Long = 0L
    private var pendingTurnQueue: List<Direction> = emptyList()
    private var gameLoopJob: Job? = null
    private var activeRunGeneration: Long = repository.currentGenerationValue()

    init {
        viewModelScope.launch {
            careerStats.collectLatest { stats ->
                val current = _gameState.value
                val modeBest = stats.highScoreByMode[current.mode] ?: 0
                if (current.status == GameStatus.READY && current.highScoreForMode != modeBest) {
                    _gameState.value = current.copy(
                        initialHighScoreForMode = modeBest,
                        highScoreForMode = modeBest
                    )
                }
            }
        }
    }

    private fun currentPlayAreaKey(s: GameSettings, isLandscapeOverride: Boolean? = null): PlayAreaKey {
        val isLandscape = isLandscapeOverride ?: (viewportWidthPx > viewportHeightPx && viewportHeightPx > 0)
        return PlayAreaKey(s.controlScheme, isLandscape)
    }

    private fun estimatePlayAreaPx(s: GameSettings): Pair<Int, Int> {
        if (viewportWidthPx <= 0 || viewportHeightPx <= 0) return 0 to 0
        val d = viewportDensity.coerceAtLeast(1f)
        // Mirrors constant ArenaScreen padding (6dp H, 4dp V), HUD (73dp), swipe Column top (2dp), and controls height
        val controlBarDp = when (s.controlScheme) {
            ControlScheme.SWIPE_ONLY -> 0f
            ControlScheme.DPAD -> 188f
            ControlScheme.SPLIT_BUTTONS -> 136f
            ControlScheme.RELATIVE_STEER -> 92f
        }
        val reservedWidthPx = (12f * d).toInt()
        val reservedHeightPx = ((8f + 73f + 2f + controlBarDp) * d).toInt()
        val availW = (viewportWidthPx - reservedWidthPx).coerceAtLeast(1)
        val availH = (viewportHeightPx - reservedHeightPx).coerceAtLeast(1)
        return availW to availH
    }

    private fun resolveTargetGridDimensions(
        s: GameSettings,
        isLandscapeOverride: Boolean? = null
    ): Pair<Int, Int> {
        return if (s.fullAreaGrid) {
            val key = currentPlayAreaKey(s, isLandscapeOverride)
            val measured = measuredPlayAreaByKey[key] ?: estimatePlayAreaPx(s)
            SnakeGameEngine.computeFullAreaDimensions(
                baseBoardSize = s.boardSize,
                areaWidthPx = measured.first,
                areaHeightPx = measured.second
            )
        } else {
            s.boardSize.columns to s.boardSize.rows
        }
    }

    fun onViewportSizeChanged(widthPx: Int, heightPx: Int, density: Float) {
        if (widthPx <= 0 || heightPx <= 0) return
        val changed = (widthPx != viewportWidthPx || heightPx != viewportHeightPx || density != viewportDensity)
        viewportWidthPx = widthPx
        viewportHeightPx = heightPx
        viewportDensity = density.coerceAtLeast(1f)
        if (changed) {
            refreshReadyArenaIfIdle(settings.value)
        }
    }

    private fun createInitialGameForCurrentSettings(
        s: GameSettings,
        highScore: Int
    ): GameState {
        val (w, h) = resolveTargetGridDimensions(s)
        return engine.createNewGame(
            settings = s,
            highScoreForMode = highScore,
            overrideWidth = w,
            overrideHeight = h
        )
    }

    fun onPlayAreaSizeChanged(widthPx: Int, heightPx: Int) {
        if (widthPx <= 0 || heightPx <= 0) return
        val currentSettings = settings.value
        val isLandscape = if (viewportWidthPx > 0 && viewportHeightPx > 0) {
            viewportWidthPx > viewportHeightPx
        } else {
            widthPx > heightPx
        }
        val key = currentPlayAreaKey(currentSettings, isLandscapeOverride = isLandscape)
        val prevMeasured = measuredPlayAreaByKey[key]
        val changed = prevMeasured == null || prevMeasured.first != widthPx || prevMeasured.second != heightPx
        if (!changed) return

        measuredPlayAreaByKey[key] = widthPx to heightPx
        val prevW = prevMeasured?.first ?: 0
        val prevH = prevMeasured?.second ?: 0

        _previewGridDimensions.value = resolveTargetGridDimensions(currentSettings, isLandscapeOverride = isLandscape)

        val current = _gameState.value
        val runIsLandscape = current.boardWidth > current.boardHeight
        val isOrientationFlip = (widthPx > heightPx) != runIsLandscape
        if (current.status == GameStatus.READY && currentSettings.fullAreaGrid) {
            val (targetCols, targetRows) = resolveTargetGridDimensions(currentSettings, isLandscapeOverride = isLandscape)
            if (current.boardWidth != targetCols || current.boardHeight != targetRows) {
                val resized = engine.resizeBoardPreservingState(
                    state = current.copy(queuedDirections = pendingTurnQueue),
                    settings = currentSettings,
                    newWidth = targetCols,
                    newHeight = targetRows
                )
                pendingTurnQueue = resized.queuedDirections
                _gameState.value = resized
            }
        } else if ((current.status == GameStatus.RUNNING || current.status == GameStatus.PAUSED) &&
            current.boardWidth != current.boardHeight &&
            isOrientationFlip
        ) {
            // Only adapt active/paused runs that are already non-square full-area runs,
            // deriving their base density from the run's own dimensions rather than Home settings.
            val activeBaseSize = BoardSize.fromDimensions(current.boardWidth, current.boardHeight)
            val (targetCols, targetRows) = SnakeGameEngine.computeFullAreaDimensions(
                baseBoardSize = activeBaseSize,
                areaWidthPx = widthPx,
                areaHeightPx = heightPx
            )
            if (current.boardWidth != targetCols || current.boardHeight != targetRows) {
                val resized = engine.resizeBoardPreservingState(
                    state = current.copy(queuedDirections = pendingTurnQueue),
                    settings = currentSettings,
                    newWidth = targetCols,
                    newHeight = targetRows
                )
                pendingTurnQueue = resized.queuedDirections
                _gameState.value = resized
            }
        }
    }

    fun navigateTo(destination: AppDestination) {
        if (_currentDestination.value == AppDestination.ARENA && destination != AppDestination.ARENA) {
            if (_gameState.value.status == GameStatus.RUNNING) {
                pauseGame()
            }
        }
        _currentDestination.value = destination
        if (destination == AppDestination.ARENA) {
            val status = _gameState.value.status
            if (status == GameStatus.GAME_OVER || status == GameStatus.VICTORY || status == GameStatus.TIME_UP) {
                prepareFreshArena()
            }
        }
    }

    fun prepareFreshArena(
        modeOverride: GameMode? = null,
        difficultyOverride: Difficulty? = null,
        clearExistingSave: Boolean = false
    ) {
        gameLoopJob?.cancel()
        val prevGen = activeRunGeneration
        activeRunGeneration = repository.beginNewSessionGeneration()
        if (clearExistingSave) {
            viewModelScope.launch {
                repository.clearSavedGame(maxGeneration = prevGen)
            }
        }
        val updatedSettings = repository.updateSettings { current ->
            val newDiff = difficultyOverride ?: current.difficulty
            current.copy(
                gameMode = modeOverride ?: current.gameMode,
                difficulty = newDiff
            )
        }
        _previewGridDimensions.value = resolveTargetGridDimensions(updatedSettings)
        val modeHighScore = careerStats.value.highScoreByMode[updatedSettings.gameMode] ?: 0
        pendingTurnQueue = emptyList()
        _fxEvents.value = null
        _runSessionId.value = _runSessionId.value + 1L
        _gameState.value = createInitialGameForCurrentSettings(updatedSettings, modeHighScore)
        resetTickClock(updatedSettings.difficulty.baseTickMs)
    }

    private fun resetTickClock(intervalMs: Long, startNanos: Long = System.nanoTime()) {
        tickSequence++
        _tickClock.value = TickClock(
            tickId = tickSequence,
            tickStartNanos = startNanos,
            tickIntervalNanos = intervalMs.coerceAtLeast(40L) * 1_000_000L
        )
    }

    fun launchNewRun(
        modeOverride: GameMode? = null,
        difficultyOverride: Difficulty? = null,
        autoStart: Boolean = true
    ) {
        prepareFreshArena(modeOverride, difficultyOverride, clearExistingSave = true)
        _currentDestination.value = AppDestination.ARENA
        if (autoStart) {
            startOrResumeGame()
        }
    }

    fun startOrResumeGame() {
        val current = _gameState.value
        when (current.status) {
            GameStatus.READY, GameStatus.PAUSED -> {
                _gameState.value = current.copy(status = GameStatus.RUNNING)
                startGameLoop()
            }
            GameStatus.GAME_OVER, GameStatus.VICTORY, GameStatus.TIME_UP -> {
                prepareFreshArena(clearExistingSave = true)
                _gameState.value = _gameState.value.copy(status = GameStatus.RUNNING)
                startGameLoop()
            }
            GameStatus.RUNNING -> {
                if (gameLoopJob?.isActive != true) {
                    startGameLoop()
                }
            }
        }
    }

    fun pauseGame() {
        gameLoopJob?.cancel()
        pendingTurnQueue = emptyList()
        val current = _gameState.value
        if (current.status == GameStatus.RUNNING) {
            val paused = current.copy(status = GameStatus.PAUSED, queuedDirections = emptyList())
            val pauseGen = activeRunGeneration
            _gameState.value = paused
            resetTickClock(paused.currentTickIntervalMs)
            viewModelScope.launch {
                repository.saveActiveGame(paused, runGeneration = pauseGen)
            }
        }
    }

    fun discardCurrentAndExitToHome() {
        gameLoopJob?.cancel()
        val prevGen = activeRunGeneration
        activeRunGeneration = repository.beginNewSessionGeneration()
        viewModelScope.launch {
            repository.clearSavedGame(maxGeneration = prevGen)
        }
        val currentSettings = settings.value
        val modeHighScore = careerStats.value.highScoreByMode[currentSettings.gameMode] ?: 0
        pendingTurnQueue = emptyList()
        _fxEvents.value = null
        _runSessionId.value = _runSessionId.value + 1L
        _gameState.value = createInitialGameForCurrentSettings(currentSettings, modeHighScore)
        resetTickClock(currentSettings.difficulty.baseTickMs)
        _currentDestination.value = AppDestination.HOME
    }

    fun togglePauseResume() {
        when (_gameState.value.status) {
            GameStatus.RUNNING -> pauseGame()
            GameStatus.PAUSED, GameStatus.READY -> startOrResumeGame()
            else -> Unit
        }
    }

    fun handleArenaEscape() {
        if (_gameState.value.status == GameStatus.RUNNING) {
            pauseGame()
        } else {
            navigateTo(AppDestination.HOME)
        }
    }

    fun resumeFromSavedEntity(saved: SavedGameEntity? = savedGame.value) {
        val target = saved ?: return
        gameLoopJob?.cancel()
        val mode = runCatching { GameMode.valueOf(target.modeName) }.getOrDefault(GameMode.CLASSIC)
        val highScore = careerStats.value.highScoreByMode[mode] ?: 0
        val restored = repository.restoreSavedGame(target, highScore) ?: return
        engine.syncNextEntityId(restored)

        val isNonSquare = restored.boardWidth != restored.boardHeight
        // Keep user's Home preset intact; the resumed GameState carries its own locked rules & multiplier
        activeRunGeneration = repository.beginNewSessionGeneration()
        pendingTurnQueue = emptyList()
        _fxEvents.value = null
        _runSessionId.value = _runSessionId.value + 1L
        _gameState.value = restored
        resetTickClock(restored.currentTickIntervalMs)
        _currentDestination.value = AppDestination.ARENA
        if (isNonSquare) {
            _previewGridDimensions.value = resolveTargetGridDimensions(settings.value)
        }
    }

    fun discardSavedGame() {
        viewModelScope.launch {
            repository.clearSavedGame()
        }
    }

    fun onDirectionInput(direction: Direction) {
        val current = _gameState.value
        // Ignore directional inputs while paused so brushing arrow/WASD keys cannot cause accidental deaths
        if (current.status == GameStatus.PAUSED) return

        val wasReady = current.status == GameStatus.READY
        val (updated, accepted) = engine.enqueueDirection(
            current.copy(queuedDirections = pendingTurnQueue),
            direction
        )
        pendingTurnQueue = updated.queuedDirections
        if (accepted) {
            feedbackManager.onTurn(settings.value.soundEnabled, settings.value.hapticsEnabled)
        }
        // Only emit to Compose when status changes (READY -> RUNNING); avoid recomposing on every buffered turn
        if (wasReady && updated.status == GameStatus.RUNNING) {
            _gameState.value = updated.copy(queuedDirections = emptyList())
            startGameLoop()
        }
    }

    fun onRelativeTurnInput(clockwise: Boolean) {
        val current = _gameState.value
        if (current.status == GameStatus.PAUSED) return

        val wasReady = current.status == GameStatus.READY
        val (updated, accepted) = engine.enqueueRelativeTurn(
            current.copy(queuedDirections = pendingTurnQueue),
            clockwise
        )
        pendingTurnQueue = updated.queuedDirections
        if (accepted) {
            feedbackManager.onTurn(settings.value.soundEnabled, settings.value.hapticsEnabled)
        }
        // Only emit to Compose when status changes (READY -> RUNNING)
        if (wasReady && updated.status == GameStatus.RUNNING) {
            _gameState.value = updated.copy(queuedDirections = emptyList())
            startGameLoop()
        }
    }

    private fun emitFx(
        gridX: Float,
        gridY: Float,
        color: Color,
        popupText: String? = null,
        particleCount: Int = 10,
        shakeStrength: Float = 0f,
        flashAlpha: Float = 0f
    ) {
        fxSequence++
        _fxEvents.value = BoardFxEvent(
            seq = fxSequence,
            gridX = gridX,
            gridY = gridY,
            color = color,
            popupText = popupText,
            particleCount = particleCount,
            shakeStrength = shakeStrength,
            flashAlpha = flashAlpha
        )
    }

    fun stepOneTick(tickStartNanos: Long = System.nanoTime()) {
        val current = _gameState.value
        if (current.status != GameStatus.RUNNING) return

        val currentSettings = settings.value
        val result = engine.stepTick(
            current.copy(queuedDirections = pendingTurnQueue),
            currentSettings
        )
        pendingTurnQueue = result.state.queuedDirections
        _gameState.value = if (pendingTurnQueue.isEmpty()) {
            result.state
        } else {
            result.state.copy(queuedDirections = emptyList())
        }
        resetTickClock(result.state.currentTickIntervalMs, startNanos = tickStartNanos)

        val sfx = currentSettings.soundEnabled
        val haptics = currentSettings.hapticsEnabled

        for (event in result.events) {
            when (event) {
                is GameEvent.AteFood -> {
                    if (event.foodType == FoodType.CYBER_APPLE) {
                        feedbackManager.onEatApple(event.newCombo, sfx, haptics)
                        val isMilestone = event.newCombo == 4 || event.newCombo == 8
                        emitFx(
                            gridX = event.gridX,
                            gridY = event.gridY,
                            color = if (event.newCombo >= 4) Color(0xFFFFC837) else event.foodType.color,
                            popupText = if (event.newCombo > 1) "+${event.pointsEarned} ×${event.newCombo}" else "+${event.pointsEarned}",
                            particleCount = if (isMilestone) 14 else 9,
                            shakeStrength = if (isMilestone) 0.25f else 0f,
                            flashAlpha = if (isMilestone) 0.16f else 0f
                        )
                    } else {
                        feedbackManager.onEatGoldenOrPowerUp(sfx, haptics)
                        val label = when (event.foodType) {
                            FoodType.GOLDEN_CORE -> "+${event.pointsEarned} ★"
                            FoodType.MAGNET_CORE -> "MAGNET!"
                            FoodType.CHRONO_SHARD -> "SLOW-MO!"
                            FoodType.PHASE_GHOST -> "GHOST!"
                            FoodType.SCORE_OVERDRIVE -> "2× DRIVE!"
                            FoodType.SHRINK_CAPSULE -> "TRIM -3!"
                            else -> "+${event.pointsEarned}"
                        }
                        emitFx(
                            gridX = event.gridX,
                            gridY = event.gridY,
                            color = event.foodType.color,
                            popupText = label,
                            particleCount = 15,
                            shakeStrength = 0.35f,
                            flashAlpha = 0.22f
                        )
                    }
                }
                GameEvent.BonusFoodSpawned -> Unit
                is GameEvent.PortalWarped -> {
                    feedbackManager.onPortalWarp(sfx, haptics)
                    emitFx(
                        gridX = event.gridX,
                        gridY = event.gridY,
                        color = Color(event.colorHex),
                        popupText = "WARP +${event.bonusPoints}",
                        particleCount = 12,
                        shakeStrength = 0.32f,
                        flashAlpha = 0.18f
                    )
                }
                GameEvent.Turned -> Unit
                GameEvent.BlitzWallPenalty -> {
                    feedbackManager.onPortalWarp(sfx, haptics)
                    val head = result.state.snake.firstOrNull()
                    if (head != null) {
                        emitFx(
                            gridX = head.x.toFloat(),
                            gridY = head.y.toFloat(),
                            color = Color(0xFFFF4D6D),
                            popupText = "WALL HIT!",
                            particleCount = 14,
                            shakeStrength = 0.65f,
                            flashAlpha = 0.32f
                        )
                    }
                }
                is GameEvent.GameEnded -> {
                    gameLoopJob?.cancel()
                    pendingTurnQueue = emptyList()
                    resetTickClock(result.state.currentTickIntervalMs)
                    if (event.status == GameStatus.VICTORY) {
                        feedbackManager.onVictory(sfx, haptics)
                        emitFx(
                            gridX = event.gridX,
                            gridY = event.gridY,
                            color = Color(0xFF00F59B),
                            popupText = "CLEARED!",
                            particleCount = 20,
                            shakeStrength = 0.55f,
                            flashAlpha = 0.30f
                        )
                    } else {
                        feedbackManager.onGameOver(sfx, haptics)
                        emitFx(
                            gridX = event.gridX,
                            gridY = event.gridY,
                            color = Color(0xFFFF2A6D),
                            popupText = null,
                            particleCount = 18,
                            shakeStrength = 0.90f,
                            flashAlpha = 0.38f
                        )
                    }
                    val endedGen = activeRunGeneration
                    viewModelScope.launch {
                        repository.recordCompletedRun(result.state, currentSettings, runGeneration = endedGen)
                    }
                }
            }
        }
    }

    private fun startGameLoop() {
        gameLoopJob?.cancel()
        val initialIntervalMs = _gameState.value.currentTickIntervalMs.coerceAtLeast(40L)
        val startNanos = System.nanoTime()
        var nextDeadlineNanos = startNanos + (initialIntervalMs * 1_000_000L)
        resetTickClock(initialIntervalMs, startNanos = startNanos)

        gameLoopJob = viewModelScope.launch {
            while (isActive && _gameState.value.status == GameStatus.RUNNING) {
                val nowNanos = System.nanoTime()
                val waitNanos = nextDeadlineNanos - nowNanos
                if (waitNanos > 0L) {
                    val waitMs = waitNanos / 1_000_000L
                    if (waitMs > 0L) {
                        delay(waitMs)
                    }
                }

                if (!isActive || _gameState.value.status != GameStatus.RUNNING) break

                val wakeNanos = System.nanoTime()
                val currentIntervalNanos = _gameState.value.currentTickIntervalMs.coerceAtLeast(40L) * 1_000_000L
                // Align interpolation anchor with the scheduled deadline on minor jitter so cells/sec stay true;
                // only re-anchor to wakeNanos if stalled >1 full tick behind (avoids burst catch-up crashes).
                val tickAnchorNanos = if (wakeNanos - nextDeadlineNanos > currentIntervalNanos) {
                    wakeNanos
                } else {
                    nextDeadlineNanos
                }

                stepOneTick(tickStartNanos = tickAnchorNanos)

                val updatedIntervalNanos = _gameState.value.currentTickIntervalMs.coerceAtLeast(40L) * 1_000_000L
                nextDeadlineNanos = tickAnchorNanos + updatedIntervalNanos
            }
        }
    }

    fun setRecordsModeFilter(mode: GameMode?) {
        _selectedRecordsModeFilter.value = mode
        _recordsLimit.value = RECORDS_PAGE_SIZE
    }

    fun loadMoreRecords() {
        _recordsLimit.value = (_recordsLimit.value + RECORDS_PAGE_SIZE).coerceAtMost(5_000)
    }

    private fun refreshReadyArenaIfIdle(updated: GameSettings) {
        _previewGridDimensions.value = resolveTargetGridDimensions(updated)
        if (_gameState.value.status == GameStatus.READY) {
            val highScore = careerStats.value.highScoreByMode[updated.gameMode] ?: 0
            _gameState.value = createInitialGameForCurrentSettings(updated, highScore)
        }
    }

    fun setGameMode(mode: GameMode) {
        val updated = repository.updateSettings { it.copy(gameMode = mode) }
        refreshReadyArenaIfIdle(updated)
    }

    fun setDifficulty(difficulty: Difficulty) {
        val updated = repository.updateSettings { it.copy(difficulty = difficulty) }
        refreshReadyArenaIfIdle(updated)
    }

    fun setPoisonMode(mode: PoisonMode) {
        val updated = repository.updateSettings { it.copy(poisonMode = mode) }
        refreshReadyArenaIfIdle(updated)
    }

    fun setPowerUpsMode(mode: PowerUpsMode) {
        val updated = repository.updateSettings { it.copy(powerUpsMode = mode) }
        refreshReadyArenaIfIdle(updated)
    }

    fun setFoodCountMode(mode: FoodCountMode) {
        val updated = repository.updateSettings { it.copy(foodCountMode = mode) }
        refreshReadyArenaIfIdle(updated)
    }

    fun setBoardSize(size: BoardSize) {
        val updated = repository.updateSettings { it.copy(boardSize = size) }
        refreshReadyArenaIfIdle(updated)
    }

    fun setFullAreaGrid(enabled: Boolean) {
        val updated = repository.updateSettings { it.copy(fullAreaGrid = enabled) }
        refreshReadyArenaIfIdle(updated)
    }

    fun setLabyrinthLayout(layout: LabyrinthLayout) {
        val updated = repository.updateSettings { it.copy(labyrinthLayout = layout) }
        refreshReadyArenaIfIdle(updated)
    }

    fun resetDifficultySettings() {
        val updated = repository.updateSettings {
            it.copy(
                gameMode = GameMode.CLASSIC,
                labyrinthLayout = LabyrinthLayout.CROSSHAIR_PILLARS,
                difficulty = Difficulty.ARCADE,
                boardSize = BoardSize.STANDARD,
                fullAreaGrid = false,
                dynamicSpeedScaling = true,
                poisonMode = PoisonMode.OFF,
                powerUpsMode = PowerUpsMode.STANDARD,
                foodCountMode = FoodCountMode.ONE
            )
        }
        refreshReadyArenaIfIdle(updated)
    }

    fun setControlScheme(scheme: ControlScheme) {
        val updated = repository.updateSettings { it.copy(controlScheme = scheme) }
        refreshReadyArenaIfIdle(updated)
    }

    fun setAppThemeMode(mode: AppThemeMode) {
        repository.updateSettings { it.copy(appThemeMode = mode) }
    }

    fun setAppAccent(accent: AppAccent) {
        repository.updateSettings {
            it.copy(
                appAccent = accent,
                useDynamicColors = false
            )
        }
    }

    fun setUseDynamicColors(enabled: Boolean) {
        repository.updateSettings { it.copy(useDynamicColors = enabled) }
    }

    fun setSnakeSkin(skin: SnakeSkin) {
        repository.updateSettings { it.copy(snakeSkin = skin) }
    }

    fun setArenaTheme(theme: ArenaTheme) {
        repository.updateSettings { current ->
            val pairedSkin = when {
                theme.recommendedSkin != null -> theme.recommendedSkin
                !theme.isLightBoard && !theme.isRetroLcd && current.snakeSkin == SnakeSkin.INK_CHARCOAL ->
                    SnakeSkin.CYBER_EMERALD
                else -> current.snakeSkin
            }
            current.copy(
                arenaTheme = theme,
                snakeSkin = pairedSkin
            )
        }
    }

    fun setDynamicSpeedScaling(enabled: Boolean) {
        val updated = repository.updateSettings { it.copy(dynamicSpeedScaling = enabled) }
        refreshReadyArenaIfIdle(updated)
    }

    fun setSoundEnabled(enabled: Boolean) {
        repository.updateSettings { it.copy(soundEnabled = enabled) }
        if (enabled) {
            feedbackManager.onEatApple(2, soundEnabled = true, hapticsEnabled = false)
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        repository.updateSettings { it.copy(hapticsEnabled = enabled) }
        if (enabled) {
            feedbackManager.onTurn(soundEnabled = false, hapticsEnabled = true)
        }
    }

    fun setShowGridLines(enabled: Boolean) {
        repository.updateSettings { it.copy(showGridLines = enabled) }
    }

    fun setSmoothMovement(enabled: Boolean) {
        repository.updateSettings { it.copy(smoothMovement = enabled) }
    }

    fun setSwipeSensitivity(value: Float) {
        repository.updateSettings { it.copy(swipeSensitivity = value.coerceIn(0.5f, 1.5f)) }
    }

    fun setReducedMotion(enabled: Boolean) {
        repository.updateSettings { it.copy(reducedMotion = enabled) }
    }

    fun testAudioAndHaptics() {
        val s = settings.value
        feedbackManager.onEatGoldenOrPowerUp(s.soundEnabled, s.hapticsEnabled)
    }

    fun resetSettingsToDefaults() {
        val defaults = repository.resetSettingsToDefaults()
        refreshReadyArenaIfIdle(defaults)
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearRunHistory()
        }
    }

    override fun onCleared() {
        super.onCleared()
        gameLoopJob?.cancel()
        feedbackManager.release()
    }

    class Factory(
        private val repository: GameRepository,
        private val feedbackManager: ArcadeFeedbackManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GameViewModel(repository, feedbackManager) as T
        }
    }

    companion object {
        const val RECORDS_PAGE_SIZE = 50
    }
}
