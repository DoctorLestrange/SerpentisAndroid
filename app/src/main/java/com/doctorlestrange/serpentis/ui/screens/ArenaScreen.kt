package com.doctorlestrange.serpentis.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.doctorlestrange.serpentis.ui.components.GameControlsBar
import com.doctorlestrange.serpentis.ui.components.SnakeBoardCanvas
import kotlin.math.abs

@Composable
fun ArenaScreen(
    gameState: GameState,
    settings: GameSettings,
    tickClock: TickClock,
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
    val isCompactPadding = isNonSquareRun
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(
                horizontal = if (isCompactPadding) 4.dp else 12.dp,
                vertical = if (isCompactPadding) 4.dp else 8.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Fixed-Height Tactical HUD Header (integrates buffs & blitz timer so play grid never shifts or resizes)
        Box(
            modifier = Modifier
                .widthIn(max = 640.dp)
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
                onTogglePause = onTogglePause,
                onRestart = onRestartGame
            )
        }

        // 2. Unified Interactive Play & Outer-Swipe Region
        // Covers the entire space below the header and above the bottom navigation bar.
        // Control buttons and modal cards consume their own pointer events first,
        // so swipes anywhere inside OR outside the play grid steer the snake.
        // Restricted to at most 2 perpendicular moves per continuous gesture (L-swipe)
        // with cross-axis drift filtering so single swipes and L-swipes never trigger a 3rd self-biting turn.
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(top = 4.dp)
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
                                        // 2nd leg of an L-swipe: only accumulate movement perpendicular to firstSwipeDir,
                                        // bleeding off cross-axis drift while moving along the first leg.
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
            // Center Arena Play Area + Status Overlays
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
                    fullAreaGrid = isNonSquareRun,
                    tickClock = tickClock,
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
                    val settingsChangedSinceStart = remember(gameState, settings) {
                        !gameState.matchesSettings(settings)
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
                        onPlayAgain = onRestartGame,
                        onExit = onExitToHome
                    )
                }
            }

            // 3. Bottom Ergonomic Controls (buttons consume their own touches; empty space around them allows swipes)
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
                    modifier = Modifier.padding(
                        top = if (isCompactPadding) 2.dp else 6.dp,
                        bottom = if (isCompactPadding) 2.dp else 4.dp
                    )
                )
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard Current Run?") },
            text = {
                Text(
                    "Your current progress (Score ${gameState.score}, Length ${gameState.snakeLength}) will be permanently discarded and won't be saved to your Records."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardDialog = false
                        onDiscardAndExit()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_discard_run_button")
                ) {
                    Text("Discard")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDiscardDialog = false },
                    modifier = Modifier.testTag("cancel_discard_run_button")
                ) {
                    Text("Cancel")
                }
            }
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
    onTogglePause: () -> Unit,
    onRestart: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("arena_hud_header"),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Top Row: Fixed 46.dp height so score/combo changes never alter header height
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column {
                        Text(
                            text = "SCORE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = "$score",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.testTag("hud_score_text")
                        )
                    }

                    Column {
                        Text(
                            text = "BEST",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = "$highScoreForMode",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    Column {
                        Text(
                            text = "LEN",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = "$snakeLength",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (comboCount > 1) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.border(
                                1.dp,
                                MaterialTheme.colorScheme.tertiary,
                                RoundedCornerShape(8.dp)
                            )
                        ) {
                            Text(
                                text = "${comboCount}x",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onTogglePause,
                        modifier = Modifier.testTag("hud_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.pause_game),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    IconButton(
                        onClick = onRestart,
                        modifier = Modifier.testTag("hud_restart_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.restart_game),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Bottom Strip: Strictly fixed 24.dp height!
            // Displays Active Buffs (e.g., 2x Overdrive, Phase Ghost, Chrono Shard) and/or Blitz Timer
            // without ever shifting or resizing the play grid below!
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp),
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
                    // Ambient tactical telemetry strip when no buffs are active (keeps height 100% constant)
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
                            .padding(horizontal = 8.dp),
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
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (comboCount > 1) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${comboCount}x CHAIN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                LinearProgressIndicator(
                                    progress = { comboRemainingFraction },
                                    modifier = Modifier
                                        .width(56.dp)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp)),
                                    color = MaterialTheme.colorScheme.tertiary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                        } else {
                            val cellsPerSec = 1000f / currentTickIntervalMs.coerceAtLeast(1L).toFloat()
                            Text(
                                text = "${ScoreMultiplierBreakdown.formatMultiplier(scoreMultiplier)} • ${"%.1f".format(cellsPerSec)}/s • ${boardWidth}×${boardHeight}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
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

    Row(
        modifier = modifier
            .height(24.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.75f))
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Timer,
            contentDescription = null,
            tint = barColor,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = "%d:%02d".format(mins, secs),
            style = MaterialTheme.typography.labelSmall,
            color = barColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .weight(1f)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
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

    Row(
        modifier = modifier
            .height(24.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
            .border(1.dp, chipTint.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
            .padding(horizontal = if (compact) 6.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
    ) {
        Text(
            text = if (compact) buff.type.symbol else "${buff.type.symbol} ${buff.type.title}",
            style = MaterialTheme.typography.labelSmall,
            color = chipTint,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (compact) Modifier else Modifier.weight(1f, fill = false)
        )
        LinearProgressIndicator(
            progress = { buff.progress },
            modifier = Modifier
                .width(if (compact) 24.dp else 36.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = chipTint,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
        Text(
            text = "${buff.remainingTicks}t",
            style = MaterialTheme.typography.labelSmall,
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
        ControlScheme.DPAD -> "Tap, swipe, or use D-Pad to start"
        ControlScheme.SPLIT_BUTTONS -> "Tap, swipe, or use Dual Split buttons"
        ControlScheme.RELATIVE_STEER -> "Tap, swipe, or use Turn Left/Right"
        ControlScheme.SWIPE_ONLY -> "Tap or swipe anywhere to start"
    }
    val rating = ScoreMultiplierCalculator.ratingForMultiplier(scoreMultiplier)
    val ratingColor = calibratedRatingColor(rating.color)

    Card(
        modifier = Modifier
            .padding(24.dp)
            .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(22.dp)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
        ),
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = modeTitle.uppercase(),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = difficultyTitle.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    color = ratingColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${ScoreMultiplierBreakdown.formatMultiplier(scoreMultiplier)} ${rating.title.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ratingColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                if (poisonCount > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (poisonCount == 1) "☠" else "☠×$poisonCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Text(
                text = controlHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onLaunch,
                modifier = Modifier.testTag("arena_ready_start_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("ENGAGE SERPENTIS", fontWeight = FontWeight.Bold)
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
    Card(
        modifier = Modifier
            .widthIn(max = 340.dp)
            .padding(20.dp)
            .border(1.5.dp, MaterialTheme.colorScheme.secondary, RoundedCornerShape(24.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            },
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
        ),
        shape = RoundedCornerShape(24.dp)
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
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            val summaryRating = ScoreMultiplierCalculator.ratingForMultiplier(gameState.scoreMultiplier)
            Text(
                text = "${gameState.mode.title} • ${gameState.difficulty.title} • ${ScoreMultiplierBreakdown.formatMultiplier(gameState.scoreMultiplier)} ${summaryRating.title}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (settingsChangedSinceStart) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "New Customize settings ready — tap Start New Run to apply them.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    SummaryStatColumn("SCORE", "${gameState.score}")
                    SummaryStatColumn("LEN", "${gameState.snakeLength}")
                    SummaryStatColumn("COMBO", "${gameState.comboCount}x")
                    SummaryStatColumn("BEST", "${gameState.highScoreForMode}")
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Button(
                onClick = onResume,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pause_resume_button")
            ) {
                Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.resume_game), fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = onRestart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pause_restart_button")
            ) {
                Icon(imageVector = Icons.Filled.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (settingsChangedSinceStart) "Start New Run" else "Restart Run")
            }

            OutlinedButton(
                onClick = onSaveAndExit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pause_exit_button")
            ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save & Exit")
            }

            OutlinedButton(
                onClick = onRequestDiscard,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pause_discard_button")
            ) {
                Icon(imageVector = Icons.Filled.DeleteOutline, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Discard & Exit")
            }
        }
    }
}

@Composable
private fun RunSummaryOverlayCard(
    gameState: GameState,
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

    Card(
        modifier = Modifier
            .widthIn(max = 360.dp)
            .padding(16.dp)
            .border(2.dp, accentColor, RoundedCornerShape(24.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            },
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
        ),
        shape = RoundedCornerShape(24.dp)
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
                style = MaterialTheme.typography.headlineMedium,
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
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = CircleShape
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.new_high_score),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }

            val summaryRating = ScoreMultiplierCalculator.ratingForMultiplier(gameState.scoreMultiplier)
            Text(
                text = "${gameState.mode.title} • ${gameState.difficulty.title} • ${ScoreMultiplierBreakdown.formatMultiplier(gameState.scoreMultiplier)} ${summaryRating.title}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Text(
                text = "${gameState.score}",
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )

            val runSeconds = (gameState.elapsedPlayMillis / 1000L).coerceAtLeast(1L)
            val runTimeText = if (runSeconds >= 60L) {
                "${runSeconds / 60L}m ${runSeconds % 60L}s"
            } else {
                "${runSeconds}s"
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                SummaryStatColumn("APPLES", "${gameState.applesEaten}")
                SummaryStatColumn("COMBO", "${gameState.maxComboReached}x")
                SummaryStatColumn("LEN", "${gameState.snakeLength}")
                SummaryStatColumn("TIME", runTimeText)
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = onPlayAgain,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("game_over_play_again_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(imageVector = Icons.Filled.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.restart_game), fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = onExit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("game_over_exit_button")
            ) {
                Text(stringResource(R.string.quit_to_menu))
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
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
