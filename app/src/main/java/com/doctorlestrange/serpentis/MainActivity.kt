package com.doctorlestrange.serpentis

import android.app.Activity
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.doctorlestrange.serpentis.data.AppDatabase
import com.doctorlestrange.serpentis.data.GameRepository
import com.doctorlestrange.serpentis.engine.ArcadeFeedbackManager
import com.doctorlestrange.serpentis.model.Direction
import com.doctorlestrange.serpentis.model.GameSettings
import com.doctorlestrange.serpentis.model.GameStatus
import com.doctorlestrange.serpentis.ui.AppDestination
import com.doctorlestrange.serpentis.ui.GameViewModel
import com.doctorlestrange.serpentis.ui.screens.ArenaScreen
import com.doctorlestrange.serpentis.ui.screens.HomeScreen
import com.doctorlestrange.serpentis.ui.screens.RecordsScreen
import com.doctorlestrange.serpentis.ui.screens.SettingsScreen
import com.doctorlestrange.serpentis.ui.screens.WorkshopScreen
import com.doctorlestrange.serpentis.ui.theme.SerpentisTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        enableHighRefreshRate()
        setContent {
            SerpentisApp()
        }
    }

    private fun enableHighRefreshRate() {
        runCatching {
            val activeDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            } ?: return

            val currentMode = activeDisplay.mode ?: return
            // Pick the highest supported refresh rate at the exact same physical resolution
            val bestMode = activeDisplay.supportedModes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate } ?: return

            if (bestMode.refreshRate > currentMode.refreshRate + 0.5f) {
                val params = window.attributes
                params.preferredDisplayModeId = bestMode.modeId
                window.attributes = params
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SerpentisApp(
    viewModel: GameViewModel = rememberDefaultGameViewModel()
) {
    val currentDestination by viewModel.currentDestination.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val previewGridDimensions by viewModel.previewGridDimensions.collectAsStateWithLifecycle()
    val careerStats by viewModel.careerStats.collectAsStateWithLifecycle()
    val savedGame by viewModel.savedGame.collectAsStateWithLifecycle()
    val density = LocalDensity.current

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                viewModel.pauseGame()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(currentDestination) {
        runCatching { focusRequester.requestFocus() }
    }

    SerpentisTheme(
        themeMode = settings.appThemeMode,
        accent = settings.appAccent,
        useDynamicColors = settings.useDynamicColors
    ) {
        // Full-screen game container with zero persistent Material bottom navigation chrome.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .focusRequester(focusRequester)
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown) {
                        if (currentDestination == AppDestination.ARENA) {
                            when (event.key) {
                                Key.DirectionUp, Key.W -> {
                                    viewModel.onDirectionInput(Direction.UP)
                                    true
                                }
                                Key.DirectionDown, Key.S -> {
                                    viewModel.onDirectionInput(Direction.DOWN)
                                    true
                                }
                                Key.DirectionLeft, Key.A -> {
                                    viewModel.onDirectionInput(Direction.LEFT)
                                    true
                                }
                                Key.DirectionRight, Key.D -> {
                                    viewModel.onDirectionInput(Direction.RIGHT)
                                    true
                                }
                                Key.Spacebar, Key.P -> {
                                    viewModel.togglePauseResume()
                                    true
                                }
                                Key.Escape -> {
                                    viewModel.handleArenaEscape()
                                    true
                                }
                                else -> false
                            }
                        } else if (event.key == Key.Escape && currentDestination != AppDestination.HOME) {
                            viewModel.navigateTo(AppDestination.HOME)
                            true
                        } else {
                            false
                        }
                    } else {
                        false
                    }
                }
        ) {
            val stableInsets = WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout)
            AnimatedContent(
                targetState = currentDestination,
                transitionSpec = {
                    if (settings.reducedMotion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        (fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.97f)) togetherWith
                            fadeOut(tween(120))
                    }
                },
                label = "serpentis_screen_transition",
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(stableInsets)
                    .onSizeChanged { size ->
                        viewModel.onViewportSizeChanged(size.width, size.height, density.density)
                    }
            ) { destination ->
                when (destination) {
                    AppDestination.HOME -> HomeScreen(
                        settings = settings,
                        previewGridDimensions = previewGridDimensions,
                        careerStats = careerStats,
                        savedGame = savedGame,
                        onSelectMode = viewModel::setGameMode,
                        onSelectDifficulty = viewModel::setDifficulty,
                        onSelectLabyrinthLayout = viewModel::setLabyrinthLayout,
                        onSelectBoardSize = viewModel::setBoardSize,
                        onSetFullAreaGrid = viewModel::setFullAreaGrid,
                        onSetDynamicSpeedScaling = viewModel::setDynamicSpeedScaling,
                        onSetPoisonMode = viewModel::setPoisonMode,
                        onSetPowerUpsMode = viewModel::setPowerUpsMode,
                        onSetFoodCountMode = viewModel::setFoodCountMode,
                        onResetDifficultyDefaults = viewModel::resetDifficultySettings,
                        onToggleSound = { viewModel.setSoundEnabled(!settings.soundEnabled) },
                        onOpenWorkshop = { viewModel.navigateTo(AppDestination.WORKSHOP) },
                        onOpenRecords = { viewModel.navigateTo(AppDestination.RECORDS) },
                        onOpenSettings = { viewModel.navigateTo(AppDestination.SETTINGS) },
                        onLaunchArena = { viewModel.launchNewRun(autoStart = false) },
                        onResumeSavedGame = { viewModel.resumeFromSavedEntity() },
                        onDiscardSavedGame = viewModel::discardSavedGame
                    )
                    AppDestination.ARENA -> ArenaRoute(
                        viewModel = viewModel,
                        settings = settings,
                        previewGridDimensions = previewGridDimensions
                    )
                    AppDestination.WORKSHOP -> WorkshopScreen(
                        settings = settings,
                        onSelectAppThemeMode = viewModel::setAppThemeMode,
                        onSelectAppAccent = viewModel::setAppAccent,
                        onSetUseDynamicColors = viewModel::setUseDynamicColors,
                        onSelectSkin = viewModel::setSnakeSkin,
                        onSelectArenaTheme = viewModel::setArenaTheme,
                        onBack = { viewModel.navigateTo(AppDestination.HOME) }
                    )
                    AppDestination.RECORDS -> RecordsRoute(
                        viewModel = viewModel,
                        careerStats = careerStats,
                        onBack = { viewModel.navigateTo(AppDestination.HOME) }
                    )
                    AppDestination.SETTINGS -> SettingsScreen(
                        settings = settings,
                        onSelectAppThemeMode = viewModel::setAppThemeMode,
                        onSelectAppAccent = viewModel::setAppAccent,
                        onSetUseDynamicColors = viewModel::setUseDynamicColors,
                        onSelectControlScheme = viewModel::setControlScheme,
                        onSetSwipeSensitivity = viewModel::setSwipeSensitivity,
                        onSetSmoothMovement = viewModel::setSmoothMovement,
                        onSetShowGridLines = viewModel::setShowGridLines,
                        onSetReducedMotion = viewModel::setReducedMotion,
                        onSetSoundEnabled = viewModel::setSoundEnabled,
                        onSetHapticsEnabled = viewModel::setHapticsEnabled,
                        onTestFeedback = viewModel::testAudioAndHaptics,
                        onResetDefaults = viewModel::resetSettingsToDefaults,
                        onBack = { viewModel.navigateTo(AppDestination.HOME) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ArenaRoute(
    viewModel: GameViewModel,
    settings: GameSettings,
    previewGridDimensions: Pair<Int, Int>
) {
    // Isolate per-tick gameState, tickClock, fxEvents, and runSessionId here so root app never recomposes during gameplay
    val gameState by viewModel.gameState.collectAsStateWithLifecycle()
    val tickClock by viewModel.tickClock.collectAsStateWithLifecycle()
    val fxEvent by viewModel.fxEvents.collectAsStateWithLifecycle()
    val runSessionId by viewModel.runSessionId.collectAsStateWithLifecycle()

    // Enter sticky immersive mode strictly during active gameplay so the arena feels truly full-screen
    val view = LocalView.current
    val isRunning = gameState.status == GameStatus.RUNNING
    DisposableEffect(view, isRunning) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (controller != null && isRunning) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    ArenaScreen(
        gameState = gameState,
        settings = settings,
        previewGridDimensions = previewGridDimensions,
        tickClock = tickClock,
        fxEvent = fxEvent,
        runSessionId = runSessionId,
        onDirectionInput = viewModel::onDirectionInput,
        onRelativeTurnInput = viewModel::onRelativeTurnInput,
        onStartOrResume = viewModel::startOrResumeGame,
        onTogglePause = viewModel::togglePauseResume,
        onRestartGame = {
            viewModel.prepareFreshArena(clearExistingSave = true)
            viewModel.startOrResumeGame()
        },
        onPlayAreaSizeChanged = viewModel::onPlayAreaSizeChanged,
        onDiscardAndExit = viewModel::discardCurrentAndExitToHome,
        onExitToHome = { viewModel.navigateTo(AppDestination.HOME) }
    )
}

@Composable
private fun RecordsRoute(
    viewModel: GameViewModel,
    careerStats: com.doctorlestrange.serpentis.data.CareerStats,
    onBack: () -> Unit
) {
    val runsByScore by viewModel.runsByScore.collectAsStateWithLifecycle()
    val filteredRunCount by viewModel.filteredRunCount.collectAsStateWithLifecycle()
    val achievements by viewModel.achievements.collectAsStateWithLifecycle()
    val selectedModeFilter by viewModel.selectedRecordsModeFilter.collectAsStateWithLifecycle()
    RecordsScreen(
        runsByScore = runsByScore,
        totalFilteredCount = filteredRunCount,
        careerStats = careerStats,
        achievements = achievements,
        selectedModeFilter = selectedModeFilter,
        onSelectModeFilter = viewModel::setRecordsModeFilter,
        onLoadMore = viewModel::loadMoreRecords,
        onClearHistory = viewModel::clearAllHistory,
        onBack = onBack
    )
}

@Composable
private fun rememberDefaultGameViewModel(): GameViewModel {
    val context = LocalContext.current.applicationContext
    val factory = remember(context) {
        val db = AppDatabase.getInstance(context)
        val repo = GameRepository(db.gameDao(), context)
        val feedback = ArcadeFeedbackManager(context)
        GameViewModel.Factory(repo, feedback)
    }
    return viewModel(factory = factory)
}
