package com.doctorlestrange.serpentis

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.doctorlestrange.serpentis.data.AppDatabase
import com.doctorlestrange.serpentis.data.GameRepository
import com.doctorlestrange.serpentis.engine.ArcadeFeedbackManager
import com.doctorlestrange.serpentis.model.Direction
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

private data class NavTabItem(
    val destination: AppDestination,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NAV_ITEMS = listOf(
    NavTabItem(
        destination = AppDestination.HOME,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_tab_home"
    ),
    NavTabItem(
        destination = AppDestination.ARENA,
        labelRes = R.string.nav_play,
        selectedIcon = Icons.Filled.PlayCircleFilled,
        unselectedIcon = Icons.Outlined.PlayCircleOutline,
        testTag = "nav_tab_arena"
    ),
    NavTabItem(
        destination = AppDestination.WORKSHOP,
        labelRes = R.string.nav_customize,
        selectedIcon = Icons.Filled.Palette,
        unselectedIcon = Icons.Outlined.Palette,
        testTag = "nav_tab_workshop"
    ),
    NavTabItem(
        destination = AppDestination.RECORDS,
        labelRes = R.string.nav_stats,
        selectedIcon = Icons.Filled.EmojiEvents,
        unselectedIcon = Icons.Outlined.EmojiEvents,
        testTag = "nav_tab_records"
    ),
    NavTabItem(
        destination = AppDestination.SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_tab_settings"
    )
)

@Composable
fun SerpentisApp(
    viewModel: GameViewModel = rememberDefaultGameViewModel()
) {
    val currentDestination by viewModel.currentDestination.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val previewGridDimensions by viewModel.previewGridDimensions.collectAsStateWithLifecycle()
    val careerStats by viewModel.careerStats.collectAsStateWithLifecycle()
    val savedGame by viewModel.savedGame.collectAsStateWithLifecycle()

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
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(focusRequester)
                .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && currentDestination == AppDestination.ARENA) {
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
                        else -> false
                    }
                } else {
                    false
                }
            }
    ) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        NAV_ITEMS.forEach { item ->
                            val selected = currentDestination == item.destination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(item.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(item.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        NAV_ITEMS.forEach { item ->
                            val selected = currentDestination == item.destination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(item.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(item.labelRes),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (currentDestination) {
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
                            onLaunchArena = { viewModel.launchNewRun(autoStart = false) },
                            onResumeSavedGame = { viewModel.resumeFromSavedEntity() },
                            onDiscardSavedGame = viewModel::discardSavedGame
                        )
                        AppDestination.ARENA -> ArenaRoute(
                            viewModel = viewModel,
                            settings = settings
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
                            careerStats = careerStats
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
    }
}

@Composable
private fun ArenaRoute(
    viewModel: GameViewModel,
    settings: com.doctorlestrange.serpentis.model.GameSettings
) {
    // Isolate per-tick gameState & tickClock updates here so root Scaffold/NavigationBar never recompose during gameplay
    val gameState by viewModel.gameState.collectAsStateWithLifecycle()
    val tickClock by viewModel.tickClock.collectAsStateWithLifecycle()
    ArenaScreen(
        gameState = gameState,
        settings = settings,
        tickClock = tickClock,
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
    careerStats: com.doctorlestrange.serpentis.data.CareerStats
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
        onBack = { viewModel.navigateTo(AppDestination.HOME) }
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
