package com.doctorlestrange.serpentis.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doctorlestrange.serpentis.R
import com.doctorlestrange.serpentis.model.ActiveBuff
import com.doctorlestrange.serpentis.model.ControlScheme
import com.doctorlestrange.serpentis.model.Direction
import com.doctorlestrange.serpentis.model.GameSettings
import com.doctorlestrange.serpentis.model.GameState
import com.doctorlestrange.serpentis.model.GameStatus
import com.doctorlestrange.serpentis.model.ScoreMultiplierBreakdown
import com.doctorlestrange.serpentis.model.ScoreMultiplierCalculator
import com.doctorlestrange.serpentis.ui.TickClock
import com.doctorlestrange.serpentis.ui.components.ArcadeBadge
import com.doctorlestrange.serpentis.ui.components.ArcadeButton
import com.doctorlestrange.serpentis.ui.components.ArcadeIconButton
import com.doctorlestrange.serpentis.ui.components.ArcadeMeterBar
import com.doctorlestrange.serpentis.ui.components.ArcadeOutlineButton
import com.doctorlestrange.serpentis.ui.components.ArcadePanel
import com.doctorlestrange.serpentis.ui.components.BoardFxEvent
import com.doctorlestrange.serpentis.ui.components.GameControlsBar
import com.doctorlestrange.serpentis.ui.components.SnakeBoardCanvas
import com.doctorlestrange.serpentis.ui.components.rememberChamferShape
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ArenaScreen(
    gameState: GameState,
    settings: GameSettings,
    previewGridDimensions: Pair<Int, Int>,
    tickClock: TickClock,
    fxEvent: BoardFxEvent?,
    runSessionId: Long,
    onDirectionInput: (Direction) -> Unit,
    onRelativeTurnInput: (Boolean) -> Unit,
    onStartOrResume: () -> Unit,
    onTogglePause: () -> Unit,
    onRestartGame: () -> Unit,
    onPlayAreaSizeChanged: (Int, Int) -> Unit,
    onDiscardAndExit: () -> Unit,
    onExitToHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showDiscardDialog by remember { mutableStateOf(false) }
    BackHandler {
        if (gameState.status == GameStatus.RUNNING) {
            onTogglePause()
        } else {
            onExitToHome()
        }
    }

    val density = LocalDensity.current
    val sensitivityFactor = settings.swipeSensitivity.coerceIn(0.5f, 1.5f)
    val firstThresholdPx = with(density) { (18.dp * sensitivityFactor).toPx() }
    val secondThresholdPx = with(density) { (22.dp * sensitivityFactor).toPx() }

    val currentStatus by rememberUpdatedState(gameState.status)
    val currentOnDirectionInput by rememberUpdatedState(onDirectionInput)
    val currentOnStartOrResume by rememberUpdatedState(onStartOrResume)

    val isNonSquareRun = gameState.boardWidth != gameState.boardHeight
    // Keep outer Arena padding constant across square and non-square runs so full-area grid
    // dimensions and multipliers never oscillate based on previous mode/padding state.
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Minimalist Floating Diegetic Arcade HUD (no bulky grey card, no duplicate combo readout)
        Box(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
        ) {
            ArenaHudHeader(
                score = gameState.score,
                highScoreForMode = gameState.highScoreForMode,
                snakeLength = gameState.snakeLength,
                comboCount = gameState.comboCount,
                comboRemainingFraction = if (gameState.comboCount > 1) {
                    (1f - (gameState.ticksSinceLastEat.toFloat() / gameState.comboWindowTicks.coerceAtLeast(1).toFloat()))
                        .coerceIn(0f, 1f)
                } else {
                    0f
                },
                isRunning = gameState.status == GameStatus.RUNNING,
                modeTitle = gameState.mode.title,
                difficultyTitle = gameState.difficulty.title,
                scoreMultiplier = gameState.scoreMultiplier,
                isTimedBlitz = gameState.mode.isTimedBlitz,
                remainingBlitzMillis = gameState.remainingBlitzMillis,
                boardWidth = gameState.boardWidth,
                boardHeight = gameState.boardHeight,
                currentTickIntervalMs = gameState.currentTickIntervalMs,
                activeBuffs = gameState.activeBuffs,
                poisonCount = gameState.poisonMode.skullCount,
                reducedMotion = settings.reducedMotion,
                onTogglePause = onTogglePause,
                onRestart = onRestartGame
            )
        }

        // 2. Unified Interactive Play & Outer-Swipe Region (full remaining screen height!)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(top = 2.dp)
                .testTag("arena_swipe_region")
                .pointerInput(firstThresholdPx, secondThresholdPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        var accumDx = 0f
                        var accumDy = 0f
                        var totalMove = 0f
                        var swipesInGesture = 0
                        var firstSwipeDir: Direction? = null

                        do {
                            val event = awaitPointerEvent()
                            if (event.changes.any { it.isConsumed }) {
                                break
                            }
                            val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                            if (change != null && change.pressed) {
                                val delta = change.positionChange()
                                totalMove += abs(delta.x) + abs(delta.y)

                                if ((currentStatus == GameStatus.RUNNING || currentStatus == GameStatus.READY) &&
                                    swipesInGesture < 2
                                ) {
                                    if (swipesInGesture == 0) {
                                        accumDx += delta.x
                                        accumDy += delta.y
                                        if (abs(accumDx) >= firstThresholdPx || abs(accumDy) >= firstThresholdPx) {
                                            val dir1 = if (abs(accumDx) > abs(accumDy)) {
                                                if (accumDx > 0f) Direction.RIGHT else Direction.LEFT
                                            } else {
                                                if (accumDy > 0f) Direction.DOWN else Direction.UP
                                            }
                                            currentOnDirectionInput(dir1)
                                            firstSwipeDir = dir1
                                            swipesInGesture = 1
                                            accumDx = 0f
                                            accumDy = 0f
                                            change.consume()
                                        }
                                    } else {
                                        val firstWasVertical =
                                            firstSwipeDir == Direction.UP || firstSwipeDir == Direction.DOWN
                                        if (firstWasVertical) {
                                            if (abs(delta.x) >= abs(delta.y) * 0.85f) {
                                                accumDx += delta.x
                                            } else {
                                                accumDx *= 0.3f
                                            }
                                            if (abs(accumDx) >= secondThresholdPx) {
                                                val dir2 = if (accumDx > 0f) Direction.RIGHT else Direction.LEFT
                                                currentOnDirectionInput(dir2)
                                                swipesInGesture = 2
                                                accumDx = 0f
                                                accumDy = 0f
                                                change.consume()
                                            }
                                        } else {
                                            if (abs(delta.y) >= abs(delta.x) * 0.85f) {
                                                accumDy += delta.y
                                            } else {
                                                accumDy *= 0.3f
                                            }
                                            if (abs(accumDy) >= secondThresholdPx) {
                                                val dir2 = if (accumDy > 0f) Direction.DOWN else Direction.UP
                                                currentOnDirectionInput(dir2)
                                                swipesInGesture = 2
                                                accumDx = 0f
                                                accumDy = 0f
                                                change.consume()
                                            }
                                        }
                                    }
                                }
                            }
                        } while (event.changes.any { it.pressed })

                        if (swipesInGesture == 0 && totalMove < viewConfiguration.touchSlop) {
                            if (currentStatus == GameStatus.READY) {
                                currentOnStartOrResume()
                            }
                        }
                    }
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Center Arena Play Area + Arcade Status Overlays
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onSizeChanged { size ->
                        onPlayAreaSizeChanged(size.width, size.height)
                    },
                contentAlignment = Alignment.Center
            ) {
                SnakeBoardCanvas(
                    gameState = gameState,
                    skin = settings.snakeSkin,
                    arenaTheme = settings.arenaTheme,
                    showGridLines = settings.showGridLines,
                    smoothMovement = settings.smoothMovement,
                    reducedMotion = settings.reducedMotion,
                    fullAreaGrid = isNonSquareRun,
                    tickClock = tickClock,
                    fxEvent = fxEvent,
                    runSessionId = runSessionId,
                    modifier = Modifier.fillMaxSize()
                )

                // Ready Banner Overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = gameState.status == GameStatus.READY,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    ReadyLaunchOverlay(
                        modeTitle = gameState.mode.title,
                        difficultyTitle = gameState.difficulty.title,
                        scoreMultiplier = gameState.scoreMultiplier,
                        controlScheme = settings.controlScheme,
                        poisonCount = gameState.poisonMode.skullCount,
                        onLaunch = onStartOrResume
                    )
                }

                // Pause Modal Overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = gameState.status == GameStatus.PAUSED,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    val settingsChangedSinceStart = remember(gameState, settings, previewGridDimensions) {
                        !gameState.matchesSettings(settings, previewGridDimensions)
                    }
                    PausedOverlayCard(
                        gameState = gameState,
                        settingsChangedSinceStart = settingsChangedSinceStart,
                        onResume = onStartOrResume,
                        onRestart = onRestartGame,
                        onSaveAndExit = onExitToHome,
                        onRequestDiscard = { showDiscardDialog = true }
                    )
                }

                // Game Over / Victory / Time Up Overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = gameState.status == GameStatus.GAME_OVER ||
                        gameState.status == GameStatus.VICTORY ||
                        gameState.status == GameStatus.TIME_UP,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    RunSummaryOverlayCard(
                        gameState = gameState,
                        reducedMotion = settings.reducedMotion,
                        onPlayAgain = onRestartGame,
                        onExit = onExitToHome
                    )
                }
            }

            // 3. Bottom Tactile Arcade Controls
            Box(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
            ) {
                GameControlsBar(
                    controlScheme = settings.controlScheme,
                    isRunning = gameState.status == GameStatus.RUNNING,
                    onDirection = onDirectionInput,
                    onRelativeTurn = onRelativeTurnInput,
                    onTogglePause = onTogglePause,
                    modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                )
            }
        }
    }

    if (showDiscardDialog) {
        ArcadeConfirmDialog(
            title = "Discard Current Run?",
            message = "Your current progress (Score ${gameState.score}, Length ${gameState.snakeLength}) will be permanently discarded and won't be saved to your Records.",
            confirmLabel = "DISCARD",
            isDestructive = true,
            confirmTestTag = "confirm_discard_run_button",
            cancelTestTag = "cancel_discard_run_button",
            onConfirm = {
                showDiscardDialog = false
                onDiscardAndExit()
            },
            onDismiss = { showDiscardDialog = false }
        )
    }
}

@Composable
private fun ArenaHudHeader(
    score: Int,
    highScoreForMode: Int,
    snakeLength: Int,
    comboCount: Int,
    comboRemainingFraction: Float,
    isRunning: Boolean,
    modeTitle: String,
    difficultyTitle: String,
    scoreMultiplier: Float,
    isTimedBlitz: Boolean,
    remainingBlitzMillis: Long,
    boardWidth: Int,
    boardHeight: Int,
    currentTickIntervalMs: Long,
    activeBuffs: List<ActiveBuff>,
    poisonCount: Int,
    reducedMotion: Boolean,
    onTogglePause: () -> Unit,
    onRestart: () -> Unit
) {
    // Pop animation on combo increase
    val comboScale = remember { Animatable(1f) }
    LaunchedEffect(comboCount, reducedMotion) {
        if (comboCount > 1 && !reducedMotion) {
            comboScale.snapTo(1.26f)
            comboScale.animateTo(1f, animationSpec = spring(stiffness = 700f, dampingRatio = 0.55f))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .testTag("arena_hud_header"),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        // Top Floating Row (fixed 46dp height, transparent backdrop — feels like a true game HUD)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Score + Best + Length
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column {
                    Text(
                        text = "SCORE",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = "$score",
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.testTag("hud_score_text")
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "★",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        Text(
                            text = "$highScoreForMode",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.tertiary,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = "LEN $snakeLength",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            // Right: Single dramatic Combo badge + Pause / Restart chamfered icons
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (comboCount > 1) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.scale(comboScale.value)
                    ) {
                        ArcadeBadge(
                            text = "×$comboCount",
                            color = MaterialTheme.colorScheme.tertiary,
                            cut = 5.dp,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        )
                        ArcadeMeterBar(
                            progress = comboRemainingFraction,
                            color = MaterialTheme.colorScheme.tertiary,
                            segments = 6,
                            height = 3.dp,
                            modifier = Modifier.width(40.dp)
                        )
                    }
                }

                ArcadeIconButton(
                    icon = if (isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isRunning) stringResource(R.string.pause_game) else stringResource(R.string.resume_game),
                    onClick = onTogglePause,
                    size = 40.dp,
                    modifier = Modifier.testTag("hud_pause_button")
                )

                ArcadeIconButton(
                    icon = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.restart_game),
                    onClick = onRestart,
                    size = 40.dp,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("hud_restart_button")
                )
            }
        }

        // Fixed 20dp Telemetry Strip (active buffs / Blitz clock / whisper-quiet stats — zero layout shifts)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            val hasBuffs = activeBuffs.isNotEmpty()
            val isBlitz = isTimedBlitz

            if (hasBuffs || isBlitz) {
                val isCrowded = activeBuffs.size + (if (isBlitz) 1 else 0) >= 3
                Row(
                    modifier = if (isCrowded) {
                        Modifier
                            .fillMaxSize()
                            .horizontalScroll(rememberScrollState())
                    } else {
                        Modifier.fillMaxSize()
                    },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isBlitz) {
                        CompactBlitzTimerChip(
                            remainingMillis = remainingBlitzMillis,
                            modifier = if (isCrowded) Modifier else Modifier.weight(if (hasBuffs) 0.9f else 1f)
                        )
                    }
                    activeBuffs.forEach { buff ->
                        CompactBuffChip(
                            buff = buff,
                            compact = isCrowded,
                            modifier = if (isCrowded) Modifier else Modifier.weight(1f)
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val poisonBadge = when {
                        poisonCount <= 0 -> ""
                        poisonCount == 1 -> " • ☠"
                        else -> " • ☠×$poisonCount"
                    }
                    Text(
                        text = "${modeTitle.uppercase()} • ${difficultyTitle.uppercase()}$poisonBadge",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, letterSpacing = 0.8.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    val cellsPerSec = 1000f / currentTickIntervalMs.coerceAtLeast(1L).toFloat()
                    Text(
                        text = "${ScoreMultiplierBreakdown.formatMultiplier(scoreMultiplier)} • ${"%.1f".format(cellsPerSec)}/s • ${boardWidth}×${boardHeight}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactBlitzTimerChip(
    remainingMillis: Long,
    modifier: Modifier = Modifier
) {
    val totalSeconds = (remainingMillis / 1000L).coerceAtLeast(0L)
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    val progress = (remainingMillis.toFloat() / 120_000f).coerceIn(0f, 1f)
    val barColor = if (totalSeconds <= 15) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
    val shape = rememberChamferShape(4.dp)

    Row(
        modifier = modifier
            .height(20.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f))
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Timer,
            contentDescription = null,
            tint = barColor,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = "%d:%02d".format(mins, secs),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
            color = barColor,
            maxLines = 1
        )
        ArcadeMeterBar(
            progress = progress,
            color = barColor,
            segments = 10,
            height = 4.dp,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CompactBuffChip(
    buff: ActiveBuff,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isLightSurface = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val chipTint = if (isLightSurface) {
        lerp(buff.type.color, Color(0xFF14161A), 0.42f)
    } else {
        buff.type.color
    }
    val shape = rememberChamferShape(4.dp)

    Row(
        modifier = modifier
            .height(20.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
            .border(1.dp, chipTint.copy(alpha = 0.65f), shape)
            .padding(horizontal = if (compact) 5.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp)
    ) {
        Text(
            text = if (compact) buff.type.symbol else "${buff.type.symbol} ${buff.type.title.uppercase()}",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.5.sp),
            color = chipTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (compact) Modifier else Modifier.weight(1f, fill = false)
        )
        ArcadeMeterBar(
            progress = buff.progress,
            color = chipTint,
            segments = 6,
            height = 4.dp,
            modifier = Modifier.width(if (compact) 22.dp else 32.dp)
        )
        Text(
            text = "${buff.remainingTicks}t",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun ReadyLaunchOverlay(
    modeTitle: String,
    difficultyTitle: String,
    scoreMultiplier: Float,
    controlScheme: ControlScheme,
    poisonCount: Int,
    onLaunch: () -> Unit
) {
    val controlHint = when (controlScheme) {
        ControlScheme.DPAD -> "TAP, SWIPE, OR USE D-PAD"
        ControlScheme.SPLIT_BUTTONS -> "TAP, SWIPE, OR DUAL SPLIT"
        ControlScheme.RELATIVE_STEER -> "TAP, SWIPE, OR TURN L/R"
        ControlScheme.SWIPE_ONLY -> "TAP OR SWIPE ANYWHERE"
    }
    val rating = ScoreMultiplierCalculator.ratingForMultiplier(scoreMultiplier)
    val ratingColor = calibratedRatingColor(rating.color)

    ArcadePanel(
        cut = 16.dp,
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
        borderWidth = 1.5.dp,
        showCornerTicks = true,
        tickColor = MaterialTheme.colorScheme.primary,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
        modifier = Modifier.padding(24.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = modeTitle.uppercase(),
                style = MaterialTheme.typography.headlineSmall.copy(letterSpacing = 1.8.sp),
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArcadeBadge(text = difficultyTitle.uppercase(), color = MaterialTheme.colorScheme.secondary)
                ArcadeBadge(
                    text = "${ScoreMultiplierBreakdown.formatMultiplier(scoreMultiplier)} ${rating.title.uppercase()}",
                    color = ratingColor
                )
                if (poisonCount > 0) {
                    ArcadeBadge(
                        text = if (poisonCount == 1) "☠" else "☠×$poisonCount",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            Text(
                text = controlHint,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            ArcadeButton(
                onClick = onLaunch,
                cut = 10.dp,
                lipHeight = 4.dp,
                showSheen = true,
                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 10.dp),
                modifier = Modifier.testTag("arena_ready_start_button")
            ) {
                Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "START",
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 2.sp)
                )
            }
        }
    }
}

@Composable
private fun PausedOverlayCard(
    gameState: GameState,
    settingsChangedSinceStart: Boolean,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onSaveAndExit: () -> Unit,
    onRequestDiscard: () -> Unit
) {
    ArcadePanel(
        cut = 16.dp,
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        borderColor = MaterialTheme.colorScheme.secondary,
        borderWidth = 1.5.dp,
        showCornerTicks = true,
        tickColor = MaterialTheme.colorScheme.secondary,
        modifier = Modifier
            .widthIn(max = 340.dp)
            .padding(20.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "PAUSED",
                style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 2.4.sp),
                color = MaterialTheme.colorScheme.secondary
            )
            val summaryRating = ScoreMultiplierCalculator.ratingForMultiplier(gameState.scoreMultiplier)
            Text(
                text = "${gameState.mode.title.uppercase()} • ${gameState.difficulty.title.uppercase()} • ${ScoreMultiplierBreakdown.formatMultiplier(gameState.scoreMultiplier)} ${summaryRating.title.uppercase()}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (settingsChangedSinceStart) {
                ArcadePanel(
                    cut = 6.dp,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                    borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f),
                    showTopHighlight = false,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "New Customize settings ready — tap Start New Run to apply them.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            ArcadePanel(
                cut = 8.dp,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                showTopHighlight = false,
                contentPadding = PaddingValues(vertical = 10.dp, horizontal = 8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    SummaryStatColumn("SCORE", "${gameState.score}")
                    SummaryStatColumn("LEN", "${gameState.snakeLength}")
                    SummaryStatColumn("COMBO", "×${gameState.comboCount}")
                    SummaryStatColumn("BEST", "${gameState.highScoreForMode}")
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            ArcadeButton(
                onClick = onResume,
                cut = 9.dp,
                lipHeight = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("pause_resume_button")
            ) {
                Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.resume_game).uppercase(), style = MaterialTheme.typography.labelLarge)
            }

            ArcadeOutlineButton(
                onClick = onRestart,
                cut = 9.dp,
                accentColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.75f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pause_restart_button")
            ) {
                Icon(imageVector = Icons.Filled.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (settingsChangedSinceStart) "START NEW RUN" else "RESTART RUN",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            ArcadeOutlineButton(
                onClick = onSaveAndExit,
                cut = 9.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pause_exit_button")
            ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("SAVE & EXIT", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
            }

            ArcadeOutlineButton(
                onClick = onRequestDiscard,
                cut = 9.dp,
                accentColor = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                contentColor = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pause_discard_button")
            ) {
                Icon(imageVector = Icons.Filled.DeleteOutline, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("DISCARD & EXIT", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}

@Composable
private fun RunSummaryOverlayCard(
    gameState: GameState,
    reducedMotion: Boolean,
    onPlayAgain: () -> Unit,
    onExit: () -> Unit
) {
    val isVictory = gameState.status == GameStatus.VICTORY
    val isTimeUp = gameState.status == GameStatus.TIME_UP
    val accentColor = when {
        isVictory -> MaterialTheme.colorScheme.primary
        isTimeUp -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.error
    }
    val headerTitle = when {
        isVictory -> stringResource(R.string.board_clear_title)
        isTimeUp -> stringResource(R.string.time_up_title)
        else -> stringResource(R.string.game_over_title)
    }

    // Crisp arcade score roll-up on result card (skipped when reducedMotion is enabled)
    val animatedScore = remember { Animatable(if (reducedMotion) gameState.score.toFloat() else 0f) }
    LaunchedEffect(gameState.score, reducedMotion) {
        if (reducedMotion || gameState.score <= 0) {
            animatedScore.snapTo(gameState.score.toFloat())
        } else {
            animatedScore.snapTo(0f)
            animatedScore.animateTo(
                targetValue = gameState.score.toFloat(),
                animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
            )
        }
    }

    ArcadePanel(
        cut = 16.dp,
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        borderColor = accentColor,
        borderWidth = 2.dp,
        showCornerTicks = true,
        tickColor = accentColor,
        modifier = Modifier
            .widthIn(max = 360.dp)
            .padding(16.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = headerTitle,
                style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 1.6.sp),
                color = accentColor,
                textAlign = TextAlign.Center
            )

            if (gameState.deathReason.message.isNotEmpty()) {
                Text(
                    text = gameState.deathReason.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            if (gameState.isNewHighScore) {
                ArcadeBadge(
                    text = "★ ${stringResource(R.string.new_high_score)}",
                    color = MaterialTheme.colorScheme.tertiary,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    borderColor = MaterialTheme.colorScheme.tertiary,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            val summaryRating = ScoreMultiplierCalculator.ratingForMultiplier(gameState.scoreMultiplier)
            Text(
                text = "${gameState.mode.title.uppercase()} • ${gameState.difficulty.title.uppercase()} • ${ScoreMultiplierBreakdown.formatMultiplier(gameState.scoreMultiplier)} ${summaryRating.title.uppercase()}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Text(
                text = "${animatedScore.value.roundToInt()}",
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )

            val runSeconds = (gameState.elapsedPlayMillis / 1000L).coerceAtLeast(1L)
            val runTimeText = if (runSeconds >= 60L) {
                "${runSeconds / 60L}m ${runSeconds % 60L}s"
            } else {
                "${runSeconds}s"
            }

            ArcadePanel(
                cut = 8.dp,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                showTopHighlight = false,
                contentPadding = PaddingValues(vertical = 10.dp, horizontal = 8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    SummaryStatColumn("APPLES", "${gameState.applesEaten}")
                    SummaryStatColumn("COMBO", "×${gameState.maxComboReached}")
                    SummaryStatColumn("LEN", "${gameState.snakeLength}")
                    SummaryStatColumn("TIME", runTimeText)
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            ArcadeButton(
                onClick = onPlayAgain,
                cut = 10.dp,
                lipHeight = 4.dp,
                showSheen = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("game_over_play_again_button")
            ) {
                Icon(imageVector = Icons.Filled.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.restart_game).uppercase(), style = MaterialTheme.typography.labelLarge)
            }

            ArcadeOutlineButton(
                onClick = onExit,
                cut = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("game_over_exit_button")
            ) {
                Text(stringResource(R.string.quit_to_menu).uppercase(), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun SummaryStatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.secondary,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
