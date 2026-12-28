package com.doctorlestrange.serpentis.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.doctorlestrange.serpentis.R
import com.doctorlestrange.serpentis.data.CareerStats
import com.doctorlestrange.serpentis.data.SavedGameEntity
import com.doctorlestrange.serpentis.model.BoardSize
import com.doctorlestrange.serpentis.model.Difficulty
import com.doctorlestrange.serpentis.model.FoodCountMode
import com.doctorlestrange.serpentis.model.FoodType
import com.doctorlestrange.serpentis.model.GameMode
import com.doctorlestrange.serpentis.model.GameSettings
import com.doctorlestrange.serpentis.model.LabyrinthLayout
import com.doctorlestrange.serpentis.model.PoisonMode
import com.doctorlestrange.serpentis.model.PowerUpsMode
import com.doctorlestrange.serpentis.model.ScoreMultiplierBreakdown
import com.doctorlestrange.serpentis.model.ScoreMultiplierCalculator

@Composable
fun HomeScreen(
    settings: GameSettings,
    previewGridDimensions: Pair<Int, Int>,
    careerStats: CareerStats,
    savedGame: SavedGameEntity?,
    onSelectMode: (GameMode) -> Unit,
    onSelectDifficulty: (Difficulty) -> Unit,
    onSelectLabyrinthLayout: (LabyrinthLayout) -> Unit,
    onSelectBoardSize: (BoardSize) -> Unit,
    onSetFullAreaGrid: (Boolean) -> Unit,
    onSetDynamicSpeedScaling: (Boolean) -> Unit,
    onSetPoisonMode: (PoisonMode) -> Unit,
    onSetPowerUpsMode: (PowerUpsMode) -> Unit,
    onSetFoodCountMode: (FoodCountMode) -> Unit,
    onResetDifficultyDefaults: () -> Unit,
    onLaunchArena: () -> Unit,
    onResumeSavedGame: () -> Unit,
    onDiscardSavedGame: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showManualDialog by remember { mutableStateOf(false) }
    var showCustomizeDialog by remember { mutableStateOf(false) }
    var showDiscardSavedDialog by remember { mutableStateOf(false) }

    val (gridW, gridH) = previewGridDimensions
    val multiplierBreakdown = remember(settings, gridW, gridH) {
        ScoreMultiplierCalculator.calculate(settings, gridW, gridH)
    }
    val ratingColor = calibratedRatingColor(multiplierBreakdown.rating.color)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Hero Marquee Banner
            HeroBannerCard(
                onOpenManual = { showManualDialog = true }
            )

            // 2. Saved Game Resume Banner (if active paused game exists)
            AnimatedVisibility(visible = savedGame != null) {
                if (savedGame != null) {
                    SavedRunCard(
                        savedGame = savedGame,
                        currentSettings = settings,
                        previewGridDimensions = previewGridDimensions,
                        onResume = onResumeSavedGame,
                        onDiscard = { showDiscardSavedDialog = true }
                    )
                }
            }

            // 3. Primary Launch Card (clean & uncluttered)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SELECT ARENA MODE",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = settings.gameMode.title,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Surface(
                            color = ratingColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .border(1.dp, ratingColor.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                .clickable { showCustomizeDialog = true }
                                .testTag("home_multiplier_badge")
                        ) {
                            Text(
                                text = "${multiplierBreakdown.formatTotal()} PTS",
                                style = MaterialTheme.typography.labelLarge,
                                color = ratingColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // Horizontal Mode Cards
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GameMode.entries.forEach { mode ->
                            val selected = mode == settings.gameMode
                            val modeHigh = careerStats.highScoreByMode[mode] ?: 0
                            ModeSelectionCard(
                                mode = mode,
                                highScore = modeHigh,
                                selected = selected,
                                onClick = { onSelectMode(mode) }
                            )
                        }
                    }

                    Text(
                        text = settings.gameMode.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Speed Engine Tier Quick Selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Speed,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "SPEED ENGINE TIER",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Difficulty.entries.forEach { diff ->
                                val isSelected = settings.difficulty == diff
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onSelectDifficulty(diff) },
                                    label = {
                                        Text(
                                            text = "${diff.title} (${ScoreMultiplierBreakdown.formatMultiplier(diff.scoreMultiplier)})",
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    ),
                                    modifier = Modifier.testTag("diff_chip_${diff.name.lowercase()}")
                                )
                            }
                        }
                    }

                    // Compact Difficulty & Multiplier Summary Bar (opens Customize Popup)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                width = 1.dp,
                                color = ratingColor.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { showCustomizeDialog = true }
                            .testTag("home_customize_button"),
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = multiplierBreakdown.rating.title.uppercase(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ratingColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = multiplierBreakdown.formatTotal(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Tune,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Customize",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            LinearProgressIndicator(
                                progress = { multiplierBreakdown.normalizedDifficulty },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = ratingColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )

                            val summaryParts = buildList {
                                add(if (settings.fullAreaGrid) "Full ${gridW}×${gridH}" else "${gridW}×${gridH}")
                                if (settings.gameMode == GameMode.LABYRINTH) add(settings.labyrinthLayout.title)
                                add(if (settings.dynamicSpeedScaling) "Scaling On" else "Flat Speed")
                                if (settings.poisonMode != PoisonMode.OFF) add("☠ ${settings.poisonMode.shortLabel}")
                                if (settings.powerUpsMode != PowerUpsMode.STANDARD) add("Power-Ups: ${settings.powerUpsMode.shortLabel}")
                                if (settings.foodCountMode != FoodCountMode.ONE) add(settings.foodCountMode.title)
                            }
                            Text(
                                text = summaryParts.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Primary Launch CTA
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = onLaunchArena,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("launch_arena_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.start_new_run),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "${settings.gameMode.title} • ${settings.difficulty.title} • ${multiplierBreakdown.formatTotal()} ${multiplierBreakdown.rating.title}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 4. Career Telemetry Summary
            CareerTelemetrySection(careerStats = careerStats)
        }
    }

    if (showCustomizeDialog) {
        CustomizeDifficultyDialog(
            settings = settings,
            gridWidth = gridW,
            gridHeight = gridH,
            breakdown = multiplierBreakdown,
            onSelectMode = onSelectMode,
            onSelectLabyrinthLayout = onSelectLabyrinthLayout,
            onSelectDifficulty = onSelectDifficulty,
            onSetDynamicSpeedScaling = onSetDynamicSpeedScaling,
            onSelectBoardSize = onSelectBoardSize,
            onSetFullAreaGrid = onSetFullAreaGrid,
            onSetPoisonMode = onSetPoisonMode,
            onSetPowerUpsMode = onSetPowerUpsMode,
            onSetFoodCountMode = onSetFoodCountMode,
            onResetDefaults = onResetDifficultyDefaults,
            onDismiss = { showCustomizeDialog = false }
        )
    }

    if (showManualDialog) {
        TacticalManualDialog(onDismiss = { showManualDialog = false })
    }

    if (showDiscardSavedDialog && savedGame != null) {
        AlertDialog(
            onDismissRequest = { showDiscardSavedDialog = false },
            title = { Text("Discard Saved Run?") },
            text = {
                val modeDisplay = runCatching { GameMode.valueOf(savedGame.modeName).title }
                    .getOrDefault(savedGame.modeName)
                Text("Remove your paused $modeDisplay session (Score ${savedGame.score}) permanently?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardSavedDialog = false
                        onDiscardSavedGame()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_discard_saved_button")
                ) {
                    Text("Discard")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardSavedDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomizeDifficultyDialog(
    settings: GameSettings,
    gridWidth: Int,
    gridHeight: Int,
    breakdown: ScoreMultiplierBreakdown,
    onSelectMode: (GameMode) -> Unit,
    onSelectLabyrinthLayout: (LabyrinthLayout) -> Unit,
    onSelectDifficulty: (Difficulty) -> Unit,
    onSetDynamicSpeedScaling: (Boolean) -> Unit,
    onSelectBoardSize: (BoardSize) -> Unit,
    onSetFullAreaGrid: (Boolean) -> Unit,
    onSetPoisonMode: (PoisonMode) -> Unit,
    onSetPowerUpsMode: (PowerUpsMode) -> Unit,
    onSetFoodCountMode: (FoodCountMode) -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit
) {
    val ratingColor = calibratedRatingColor(breakdown.rating.color)
    val areaMult = remember(gridWidth, gridHeight) {
        ScoreMultiplierCalculator.computeAreaMultiplier(gridWidth, gridHeight)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .heightIn(max = 680.dp)
                .border(1.5.dp, ratingColor.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                .testTag("customize_difficulty_dialog"),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 0.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Pinned Header with Live Multiplier & Difficulty Meter
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Customize Run",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Every rule below scales your score fairly",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("customize_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = ratingColor.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = breakdown.rating.title.uppercase(),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ratingColor,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = "DIFFICULTY",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${breakdown.formatTotal()} PTS",
                            style = MaterialTheme.typography.headlineMedium,
                            color = ratingColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("customize_total_multiplier")
                        )
                    }

                    LinearProgressIndicator(
                        progress = { breakdown.normalizedDifficulty },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = ratingColor,
                        trackColor = MaterialTheme.colorScheme.surface
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                // Scrollable Difficulty Options
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Live factor breakdown chips kept in the scroll body so short landscape dialogs stay spacious
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        breakdown.factors.forEach { factor ->
                            val isNeutral = kotlin.math.abs(factor.multiplier - 1.0f) < 0.005f
                            val isBoost = factor.multiplier > 1.005f
                            val chipColor = when {
                                isNeutral -> MaterialTheme.colorScheme.onSurfaceVariant
                                isBoost -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.secondary
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "${factor.label}: ${ScoreMultiplierBreakdown.formatMultiplier(factor.multiplier)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = chipColor,
                                    fontWeight = if (isNeutral) FontWeight.Normal else FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    // 1. Arena Mode & Labyrinth Layout
                    CustomizeSection(
                        icon = Icons.Filled.Bolt,
                        title = "Arena Mode"
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            GameMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.gameMode == mode,
                                    onClick = { onSelectMode(mode) },
                                    label = {
                                        Text(
                                            text = "${mode.title} (${ScoreMultiplierBreakdown.formatMultiplier(mode.scoreMultiplier)})",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    modifier = Modifier.testTag("customize_mode_${mode.name.lowercase()}")
                                )
                            }
                        }
                        AnimatedVisibility(visible = settings.gameMode == GameMode.LABYRINTH) {
                            Column(
                                modifier = Modifier.padding(top = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Labyrinth Sector Map",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    LabyrinthLayout.entries.forEach { layout ->
                                        FilterChip(
                                            selected = settings.labyrinthLayout == layout,
                                            onClick = { onSelectLabyrinthLayout(layout) },
                                            label = {
                                                Text(
                                                    text = "${layout.title} (${ScoreMultiplierBreakdown.formatMultiplier(layout.scoreMultiplier)})",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            },
                                            modifier = Modifier.testTag("layout_chip_${layout.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. Speed Tier & Dynamic Speed Scaling
                    CustomizeSection(
                        icon = Icons.Filled.Speed,
                        title = "Speed & Acceleration"
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Difficulty.entries.forEach { diff ->
                                FilterChip(
                                    selected = settings.difficulty == diff,
                                    onClick = { onSelectDifficulty(diff) },
                                    label = {
                                        Text(
                                            text = "${diff.title} (${ScoreMultiplierBreakdown.formatMultiplier(diff.scoreMultiplier)})",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    modifier = Modifier.testTag("customize_speed_${diff.name.lowercase()}")
                                )
                            }
                        }
                        CustomizeToggleRow(
                            title = "Dynamic Speed Scaling",
                            subtitle = if (settings.dynamicSpeedScaling) {
                                "Accelerates as serpent grows (1.00× baseline)"
                            } else {
                                "Constant flat speed — easier late game (0.85×)"
                            },
                            checked = settings.dynamicSpeedScaling,
                            testTag = "toggle_dynamic_speed",
                            onCheckedChange = onSetDynamicSpeedScaling
                        )
                    }

                    // 3. Play Area (Grid Density + Full-Area Grid)
                    CustomizeSection(
                        icon = Icons.Filled.GridOn,
                        title = "Play Area (${gridWidth}×${gridHeight} → ${ScoreMultiplierBreakdown.formatMultiplier(areaMult)})"
                    ) {
                        Text(
                            text = "Tighter arenas leave less room to turn and earn higher multipliers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BoardSize.entries.forEach { size ->
                                val selected = settings.boardSize == size
                                val sizeMult = ScoreMultiplierCalculator.computeAreaMultiplier(size.columns, size.rows)
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onSelectBoardSize(size) }
                                        .testTag("board_size_${size.name.lowercase()}"),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "${size.columns}×${size.rows}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = size.title,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = ScoreMultiplierBreakdown.formatMultiplier(sizeMult),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                        CustomizeToggleRow(
                            title = "Full-Area Play Grid",
                            subtitle = "Expands grid to fill your screen; scored by true cell count (${gridWidth}×${gridHeight})",
                            checked = settings.fullAreaGrid,
                            testTag = "toggle_full_area_grid",
                            onCheckedChange = onSetFullAreaGrid
                        )
                    }

                    // 4. Poison Skull Hazards
                    CustomizeSection(
                        icon = Icons.Filled.Warning,
                        title = "Poison Skull Hazards (☠)"
                    ) {
                        Text(
                            text = "Fatal relocating skulls spawned safely away from the head. Never pulled by magnets.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PoisonMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.poisonMode == mode,
                                    onClick = { onSetPoisonMode(mode) },
                                    label = {
                                        Text(
                                            text = "${mode.shortLabel} (${ScoreMultiplierBreakdown.formatMultiplier(mode.scoreMultiplier)})",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = if (mode == PoisonMode.OFF) {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.errorContainer
                                        },
                                        selectedLabelColor = if (mode == PoisonMode.OFF) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onErrorContainer
                                        }
                                    ),
                                    modifier = Modifier.testTag("poison_mode_${mode.name.lowercase()}")
                                )
                            }
                        }
                    }

                    // 5. Food & Power-Ups
                    CustomizeSection(
                        icon = Icons.Filled.LocalFlorist,
                        title = "Food & Power-Ups"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Power-Up Availability",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PowerUpsMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = settings.powerUpsMode == mode,
                                        onClick = { onSetPowerUpsMode(mode) },
                                        label = {
                                            Text(
                                                text = "${mode.shortLabel} (${ScoreMultiplierBreakdown.formatMultiplier(mode.scoreMultiplier)})",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        modifier = Modifier.testTag("powerups_mode_${mode.name.lowercase()}")
                                    )
                                }
                            }
                            Text(
                                text = settings.powerUpsMode.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Simultaneous Cyber Apples",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FoodCountMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = settings.foodCountMode == mode,
                                        onClick = { onSetFoodCountMode(mode) },
                                        label = {
                                            Text(
                                                text = "${mode.title} (${ScoreMultiplierBreakdown.formatMultiplier(mode.scoreMultiplier)})",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        modifier = Modifier.testTag("food_count_${mode.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "Visuals & feel (grid lines, smooth interpolation, controls, audio, themes) never affect your multiplier and stay in Settings / Workshop.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                // Pinned Footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onResetDefaults,
                        modifier = Modifier.testTag("customize_reset_button")
                    ) {
                        Text("Reset 1.00×")
                    }
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("customize_done_button")
                    ) {
                        Text("Done", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomizeSection(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        }
        content()
    }
}

@Composable
private fun CustomizeToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
internal fun calibratedRatingColor(raw: Color): Color {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    return if (isLight) lerp(raw, Color(0xFF14161A), 0.36f) else raw
}

@Composable
private fun HeroBannerCard(
    onOpenManual: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(164.dp),
        shape = RoundedCornerShape(22.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = R.drawable.img_viper_hero_banner),
                contentDescription = "Serpentis Arena Banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x44070B19),
                                Color(0xDD070B19)
                            )
                        )
                    )
            )
            val bannerPrimary = lerp(MaterialTheme.colorScheme.primary, Color.White, 0.35f)
            val bannerSecondary = lerp(MaterialTheme.colorScheme.secondary, Color.White, 0.42f)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    color = Color(0x88121418),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.border(
                        1.dp,
                        bannerPrimary.copy(alpha = 0.7f),
                        RoundedCornerShape(8.dp)
                    )
                ) {
                    Text(
                        text = "ARCADE EDITION",
                        style = MaterialTheme.typography.labelSmall,
                        color = bannerPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                IconButton(
                    onClick = onOpenManual,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0x99121418))
                        .testTag("open_manual_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                        contentDescription = stringResource(R.string.how_to_play),
                        tint = bannerPrimary
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp)
            ) {
                Text(
                    text = "SERPENTIS",
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.hero_subtitle),
                    style = MaterialTheme.typography.labelMedium,
                    color = bannerSecondary
                )
            }
        }
    }
}

@Composable
private fun SavedRunCard(
    savedGame: SavedGameEntity,
    currentSettings: GameSettings,
    previewGridDimensions: Pair<Int, Int>,
    onResume: () -> Unit,
    onDiscard: () -> Unit
) {
    val modeDisplay = runCatching { GameMode.valueOf(savedGame.modeName).title }
        .getOrDefault(savedGame.modeName)
    val diffDisplay = runCatching { Difficulty.valueOf(savedGame.difficultyName).title }
        .getOrDefault(savedGame.difficultyName)
    val modeEnum = runCatching { GameMode.valueOf(savedGame.modeName) }.getOrDefault(GameMode.CLASSIC)
    val diffEnum = runCatching { Difficulty.valueOf(savedGame.difficultyName) }.getOrDefault(Difficulty.ARCADE)
    val layoutEnum = runCatching { LabyrinthLayout.valueOf(savedGame.labyrinthLayoutName) }
        .getOrDefault(LabyrinthLayout.CROSSHAIR_PILLARS)
    val poisonEnum = runCatching { PoisonMode.valueOf(savedGame.poisonModeName) }.getOrDefault(PoisonMode.OFF)
    val powerUpsEnum = runCatching { PowerUpsMode.valueOf(savedGame.powerUpsModeName) }
        .getOrDefault(PowerUpsMode.STANDARD)
    val foodCountEnum = runCatching { FoodCountMode.valueOf(savedGame.foodCountModeName) }
        .getOrDefault(FoodCountMode.ONE)
    val savedMult = remember(savedGame) {
        ScoreMultiplierCalculator.calculate(
            mode = modeEnum,
            labyrinthLayout = layoutEnum,
            difficulty = diffEnum,
            dynamicSpeedScaling = savedGame.dynamicSpeedScaling,
            boardWidth = savedGame.boardWidth,
            boardHeight = savedGame.boardHeight,
            poisonMode = poisonEnum,
            powerUpsMode = powerUpsEnum,
            foodCountMode = foodCountEnum
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.5.dp,
                MaterialTheme.colorScheme.secondary,
                RoundedCornerShape(18.dp)
            ),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        ),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Restore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "PAUSED • ${savedMult.formatTotal()}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Text(
                    text = "$modeDisplay • $diffDisplay • Score ${savedGame.score} • ${savedGame.applesEaten} Apples",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium
                )
                val savedRulesDiffer = remember(savedGame, currentSettings, previewGridDimensions) {
                    modeEnum != currentSettings.gameMode ||
                        (modeEnum == GameMode.LABYRINTH && layoutEnum != currentSettings.labyrinthLayout) ||
                        diffEnum != currentSettings.difficulty ||
                        savedGame.dynamicSpeedScaling != currentSettings.dynamicSpeedScaling ||
                        poisonEnum != currentSettings.poisonMode ||
                        powerUpsEnum != currentSettings.powerUpsMode ||
                        foodCountEnum != currentSettings.foodCountMode ||
                        savedGame.boardWidth != previewGridDimensions.first ||
                        savedGame.boardHeight != previewGridDimensions.second
                }
                val ruleSummary = buildList {
                    add("${savedGame.boardWidth}×${savedGame.boardHeight}")
                    add("Power-Ups: ${powerUpsEnum.shortLabel}")
                    if (poisonEnum != PoisonMode.OFF) add("☠ ${poisonEnum.shortLabel}")
                    if (foodCountEnum != FoodCountMode.ONE) add(foodCountEnum.title)
                }.joinToString(" • ")
                Text(
                    text = if (savedRulesDiffer) {
                        "Locked: $ruleSummary (Launch Arena uses new rules)"
                    } else {
                        "Locked: $ruleSummary"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDiscard,
                    modifier = Modifier.testTag("discard_saved_run_button")
                ) {
                    Text(stringResource(R.string.discard_saved_run))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    modifier = Modifier.testTag("resume_saved_run_button")
                ) {
                    Text("RESUME")
                }
            }
        }
    }
}

@Composable
private fun ModeSelectionCard(
    mode: GameMode,
    highScore: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    }
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Surface(
        modifier = Modifier
            .width(152.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(if (selected) 2.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("mode_card_${mode.name.lowercase()}"),
        color = containerColor,
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = mode.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = mode.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "BEST: $highScore • ${ScoreMultiplierBreakdown.formatMultiplier(mode.scoreMultiplier)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
    }
}

@Composable
private fun CareerTelemetrySection(
    careerStats: CareerStats
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TelemetryStatCard(
            label = "RECORD SCORE",
            value = "${careerStats.bestScoreOverall}",
            accent = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.weight(1f)
        )
        TelemetryStatCard(
            label = "MAX LENGTH",
            value = "${careerStats.longestSnakeEver}",
            accent = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        TelemetryStatCard(
            label = "ORBS EATEN",
            value = "${careerStats.totalApplesEaten}",
            accent = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun TelemetryStatCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun TacticalManualDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Bolt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "SERPENTIS TACTICAL MANUAL",
                    style = MaterialTheme.typography.headlineSmall
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Your score multiplier combines every gameplay-difficulty choice (mode, labyrinth map, speed tier, speed scaling, actual play area, poison skulls, power-up availability, and simultaneous apples). Visual & comfort settings never affect your score. Rules lock when a run begins so every score is completely fair.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "Rapidly consume orbs within the combo window to build up to an 8x Chain Combo! Buffered turn inputs prevent accidental 180° self-collisions during tight cornering.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "ARENA ORBS, MAGNET & HAZARDS",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                FoodType.entries.forEach { food ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(food.color),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = food.symbol,
                                color = Color.Black,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column {
                            val headerLabel = if (food.isHazard) {
                                "${food.title} (HAZARD — FATAL)"
                            } else {
                                "${food.title} (+${food.basePoints} base pts)"
                            }
                            Text(
                                text = headerLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (food.isHazard) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                            )
                            val desc = when (food) {
                                FoodType.CYBER_APPLE -> "Primary energy core. Grows serpent by +1 segment."
                                FoodType.GOLDEN_CORE -> "Timed high-value orb. Grants +50 base pts & +5s in Blitz."
                                FoodType.MAGNET_CORE -> "Pulls beneficial orbs within a 4-tile radius 1 step closer each tick!"
                                FoodType.CHRONO_SHARD -> "Slows movement speed by ~31% (45% longer tick interval) for tactical precision."
                                FoodType.PHASE_GHOST -> "Turns serpent spectral—pass safely through tail, obstacles & hazards!"
                                FoodType.SCORE_OVERDRIVE -> "Doubles all score gains (2x Overdrive) while active."
                                FoodType.SHRINK_CAPSULE -> "Trims 3 tail segments to free up crowded arena space."
                                FoodType.POISON_SKULL -> "Toxic skull hazard! Vanishes & relocates periodically. Instant Game Over on contact; never pulled by magnets."
                            }
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_manual_button")
            ) {
                Text("GOT IT")
            }
        }
    )
}
