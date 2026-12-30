package com.doctorlestrange.serpentis.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.doctorlestrange.serpentis.ui.components.ArcadeBadge
import com.doctorlestrange.serpentis.ui.components.ArcadeButton
import com.doctorlestrange.serpentis.ui.components.ArcadeChip
import com.doctorlestrange.serpentis.ui.components.ArcadeIconButton
import com.doctorlestrange.serpentis.ui.components.ArcadeMeterBar
import com.doctorlestrange.serpentis.ui.components.ArcadeOutlineButton
import com.doctorlestrange.serpentis.ui.components.ArcadePanel
import com.doctorlestrange.serpentis.ui.components.ArcadeSectionHeader
import com.doctorlestrange.serpentis.ui.components.ArcadeSegmentedSelector
import com.doctorlestrange.serpentis.ui.components.ArcadeToggleRow
import com.doctorlestrange.serpentis.ui.components.HomeDemoCanvas
import com.doctorlestrange.serpentis.ui.components.ModePosterCard
import com.doctorlestrange.serpentis.ui.components.SerpentisEmblem
import com.doctorlestrange.serpentis.ui.components.calibrateOnSurface
import com.doctorlestrange.serpentis.ui.components.computeArcadeRank
import com.doctorlestrange.serpentis.ui.components.rememberChamferShape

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
    onToggleSound: () -> Unit,
    onOpenWorkshop: () -> Unit,
    onOpenRecords: () -> Unit,
    onOpenSettings: () -> Unit,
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
    val rankInfo = remember(careerStats) { computeArcadeRank(careerStats) }
    val bgColor = MaterialTheme.colorScheme.background
    val isLightBg = bgColor.luminance() > 0.5f

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        val isWideLayout = maxWidth >= 680.dp

        // Subtle atmospheric hero illustration silhouette behind top title (skipped on pure light & AMOLED)
        if (!isLightBg && bgColor != Color.Black) {
            Image(
                painter = painterResource(id = R.drawable.img_viper_hero_banner),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .alpha(0.16f)
            )
        }

        // Living autonomous demo serpent canvas using the player's equipped skin & arena theme
        HomeDemoCanvas(
            skin = settings.snakeSkin,
            arenaTheme = settings.arenaTheme,
            backgroundColor = bgColor,
            reducedMotion = settings.reducedMotion,
            modifier = Modifier.fillMaxSize()
        )

        if (isWideLayout) {
            // Two-column arcade cabinet hub for tablets & landscape phones
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                TopUtilityStrip(
                    rankTitle = rankInfo.title,
                    rankColor = calibrateOnSurface(rankInfo.tierColor),
                    rankProgress = rankInfo.progressToNext,
                    bestScore = careerStats.bestScoreOverall,
                    soundEnabled = settings.soundEnabled,
                    onOpenRecords = onOpenRecords,
                    onToggleSound = onToggleSound,
                    onOpenManual = { showManualDialog = true },
                    onOpenSettings = onOpenSettings
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.9f)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        TitleEmblemHeader(
                            primaryColor = MaterialTheme.colorScheme.primary,
                            secondaryColor = MaterialTheme.colorScheme.secondary
                        )
                        HeroPlayBlock(
                            settings = settings,
                            gridW = gridW,
                            gridH = gridH,
                            breakdown = multiplierBreakdown,
                            onLaunch = onLaunchArena
                        )
                        HomeBottomDock(
                            onOpenWorkshop = onOpenWorkshop,
                            onOpenRecords = onOpenRecords,
                            onOpenCustomize = { showCustomizeDialog = true }
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1.1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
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
                        ModeCarouselBlock(
                            settings = settings,
                            careerStats = careerStats,
                            onSelectMode = onSelectMode
                        )
                        SpeedTierBlock(
                            selectedDifficulty = settings.difficulty,
                            onSelectDifficulty = onSelectDifficulty
                        )
                        MultiplierSummaryStrip(
                            settings = settings,
                            gridW = gridW,
                            gridH = gridH,
                            breakdown = multiplierBreakdown,
                            ratingColor = ratingColor,
                            onOpenCustomize = { showCustomizeDialog = true }
                        )
                    }
                }
            }
        } else {
            // Single-screen portrait Game Title Hub
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 8.dp, bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 1. Translucent Top Utility Strip
                TopUtilityStrip(
                    rankTitle = rankInfo.title,
                    rankColor = calibrateOnSurface(rankInfo.tierColor),
                    rankProgress = rankInfo.progressToNext,
                    bestScore = careerStats.bestScoreOverall,
                    soundEnabled = settings.soundEnabled,
                    onOpenRecords = onOpenRecords,
                    onToggleSound = onToggleSound,
                    onOpenManual = { showManualDialog = true },
                    onOpenSettings = onOpenSettings,
                    modifier = Modifier.padding(horizontal = 14.dp)
                )

                // Scrollable middle play-setup area (fits comfortably on standard phones with zero scroll)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly
                ) {
                    // 2. Hero Title Emblem over live animated serpent
                    TitleEmblemHeader(
                        primaryColor = MaterialTheme.colorScheme.primary,
                        secondaryColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )

                    // 3. Saved Run Resume Banner (when a paused run exists)
                    AnimatedVisibility(visible = savedGame != null) {
                        if (savedGame != null) {
                            SavedRunCard(
                                savedGame = savedGame,
                                currentSettings = settings,
                                previewGridDimensions = previewGridDimensions,
                                onResume = onResumeSavedGame,
                                onDiscard = { showDiscardSavedDialog = true },
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // 4. Visual Mode Poster Carousel
                    ModeCarouselBlock(
                        settings = settings,
                        careerStats = careerStats,
                        onSelectMode = onSelectMode,
                        modifier = Modifier.padding(top = 8.dp)
                    )

                    // 5. All-4-visible Tactile Speed Bar + Multiplier/Customize Bar + Hero PLAY Button
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SpeedTierBlock(
                            selectedDifficulty = settings.difficulty,
                            onSelectDifficulty = onSelectDifficulty
                        )

                        MultiplierSummaryStrip(
                            settings = settings,
                            gridW = gridW,
                            gridH = gridH,
                            breakdown = multiplierBreakdown,
                            ratingColor = ratingColor,
                            onOpenCustomize = { showCustomizeDialog = true }
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        HeroPlayBlock(
                            settings = settings,
                            gridW = gridW,
                            gridH = gridH,
                            breakdown = multiplierBreakdown,
                            onLaunch = onLaunchArena
                        )
                    }
                }

                // 6. Compact 3-Button Arcade Bottom Dock (replaces generic M3 NavigationBar)
                HomeBottomDock(
                    onOpenWorkshop = onOpenWorkshop,
                    onOpenRecords = onOpenRecords,
                    onOpenCustomize = { showCustomizeDialog = true },
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .padding(horizontal = 14.dp)
                )
            }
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
        ArcadeConfirmDialog(
            title = "Discard Saved Run?",
            message = run {
                val modeDisplay = runCatching { GameMode.valueOf(savedGame.modeName).title }
                    .getOrDefault(savedGame.modeName)
                "Remove your paused $modeDisplay session (Score ${savedGame.score}) permanently?"
            },
            confirmLabel = "DISCARD",
            isDestructive = true,
            confirmTestTag = "confirm_discard_saved_button",
            onConfirm = {
                showDiscardSavedDialog = false
                onDiscardSavedGame()
            },
            onDismiss = { showDiscardSavedDialog = false }
        )
    }
}

@Composable
private fun TopUtilityStrip(
    rankTitle: String,
    rankColor: Color,
    rankProgress: Float,
    bestScore: Int,
    soundEnabled: Boolean,
    onOpenRecords: () -> Unit,
    onToggleSound: () -> Unit,
    onOpenManual: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Player Rank & Record Pill (tappable -> Records)
        ArcadePanel(
            cut = 8.dp,
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
            borderColor = rankColor.copy(alpha = 0.55f),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier
                .clickable(onClick = onOpenRecords)
                .testTag("home_rank_pill")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.EmojiEvents,
                    contentDescription = null,
                    tint = rankColor,
                    modifier = Modifier.size(16.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = rankTitle,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 0.8.sp
                            ),
                            color = rankColor,
                            maxLines = 1
                        )
                        Text(
                            text = "★$bestScore",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                    ArcadeMeterBar(
                        progress = rankProgress,
                        color = rankColor,
                        segments = 8,
                        height = 3.dp,
                        modifier = Modifier.width(88.dp)
                    )
                }
            }
        }

        // Right Utility Icon Trio
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ArcadeIconButton(
                icon = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                contentDescription = if (soundEnabled) "Mute Audio" else "Unmute Audio",
                onClick = onToggleSound,
                size = 42.dp,
                tint = if (soundEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("home_sound_toggle")
            )
            ArcadeIconButton(
                icon = Icons.AutoMirrored.Filled.HelpOutline,
                contentDescription = "Tactical Manual",
                onClick = onOpenManual,
                size = 42.dp,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.testTag("open_manual_button")
            )
            ArcadeIconButton(
                icon = Icons.Filled.Settings,
                contentDescription = "Settings",
                onClick = onOpenSettings,
                size = 42.dp,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("nav_tab_settings")
            )
        }
    }
}

@Composable
private fun TitleEmblemHeader(
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SerpentisEmblem(
                primaryColor = primaryColor,
                secondaryColor = secondaryColor,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = "SERPENTIS",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 38.sp,
                    letterSpacing = 4.sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(2.dp)
                    .background(primaryColor.copy(alpha = 0.7f))
            )
            Text(
                text = "TACTICAL ARCADE",
                style = MaterialTheme.typography.labelMedium.copy(
                    letterSpacing = 2.6.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = secondaryColor,
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(2.dp)
                    .background(secondaryColor.copy(alpha = 0.7f))
            )
        }
    }
}

@Composable
private fun ModeCarouselBlock(
    settings: GameSettings,
    careerStats: CareerStats,
    onSelectMode: (GameMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ArcadeSectionHeader(
            title = "Select Mode",
            accentColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 14.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(GameMode.entries, key = { it.name }) { mode ->
                ModePosterCard(
                    mode = mode,
                    highScore = careerStats.highScoreByMode[mode] ?: 0,
                    selected = mode == settings.gameMode,
                    skin = settings.snakeSkin,
                    arenaTheme = settings.arenaTheme,
                    onClick = { onSelectMode(mode) }
                )
            }
        }
        Text(
            text = settings.gameMode.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 14.dp)
        )
    }
}

@Composable
private fun SpeedTierBlock(
    selectedDifficulty: Difficulty,
    onSelectDifficulty: (Difficulty) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Speed,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "SPEED ENGINE",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                ),
                color = MaterialTheme.colorScheme.secondary
            )
        }
        ArcadeSegmentedSelector(
            options = Difficulty.entries,
            selected = selectedDifficulty,
            titleFor = { it.title.uppercase() },
            subtitleFor = { ScoreMultiplierBreakdown.formatMultiplier(it.scoreMultiplier) },
            tagFor = { "diff_chip_${it.name.lowercase()}" },
            onSelect = onSelectDifficulty,
            accentColor = MaterialTheme.colorScheme.secondary
        )
    }
}

@Composable
private fun MultiplierSummaryStrip(
    settings: GameSettings,
    gridW: Int,
    gridH: Int,
    breakdown: ScoreMultiplierBreakdown,
    ratingColor: Color,
    onOpenCustomize: () -> Unit
) {
    ArcadePanel(
        cut = 9.dp,
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
        borderColor = ratingColor.copy(alpha = 0.52f),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenCustomize)
            .testTag("home_customize_button")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ArcadeBadge(
                        text = breakdown.rating.title.uppercase(),
                        color = ratingColor
                    )
                    Text(
                        text = "${breakdown.formatTotal()} PTS",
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
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "CUSTOMIZE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            ArcadeMeterBar(
                progress = multiplierProgressSafe(breakdown.normalizedDifficulty),
                color = ratingColor,
                segments = 16,
                height = 5.dp
            )

            val summaryParts = buildList {
                add(if (settings.fullAreaGrid) "FULL ${gridW}×${gridH}" else "${gridW}×${gridH}")
                if (settings.gameMode == GameMode.LABYRINTH) add(settings.labyrinthLayout.title.uppercase())
                add(if (settings.dynamicSpeedScaling) "SCALING ON" else "FLAT SPEED")
                if (settings.poisonMode != PoisonMode.OFF) add("☠ ${settings.poisonMode.shortLabel.uppercase()}")
                if (settings.powerUpsMode != PowerUpsMode.STANDARD) add("PU: ${settings.powerUpsMode.shortLabel.uppercase()}")
                if (settings.foodCountMode != FoodCountMode.ONE) add("${settings.foodCountMode.appleCount} APPLES")
            }
            Text(
                text = summaryParts.joinToString(" • "),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun multiplierProgressSafe(raw: Float): Float = if (raw.isFinite()) raw.coerceIn(0f, 1f) else 0f

@Composable
private fun HeroPlayBlock(
    settings: GameSettings,
    gridW: Int,
    gridH: Int,
    breakdown: ScoreMultiplierBreakdown,
    onLaunch: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        ArcadeButton(
            onClick = onLaunch,
            cut = 12.dp,
            lipHeight = 5.dp,
            showSheen = true,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .testTag("launch_arena_button")
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(30.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "PLAY",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 22.sp,
                    letterSpacing = 3.sp
                ),
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = "${settings.gameMode.title.uppercase()} • ${settings.difficulty.title.uppercase()} • ${gridW}×${gridH} • ${breakdown.formatTotal()}",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HomeBottomDock(
    onOpenWorkshop: () -> Unit,
    onOpenRecords: () -> Unit,
    onOpenCustomize: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HomeDockButton(
            icon = Icons.Filled.Palette,
            label = "WORKSHOP",
            accent = MaterialTheme.colorScheme.primary,
            testTag = "nav_tab_workshop",
            onClick = onOpenWorkshop,
            modifier = Modifier.weight(1f)
        )
        HomeDockButton(
            icon = Icons.Filled.EmojiEvents,
            label = "RECORDS",
            accent = MaterialTheme.colorScheme.tertiary,
            testTag = "nav_tab_records",
            onClick = onOpenRecords,
            modifier = Modifier.weight(1f)
        )
        HomeDockButton(
            icon = Icons.Filled.Tune,
            label = "RULES",
            accent = MaterialTheme.colorScheme.secondary,
            testTag = "home_dock_customize_button",
            onClick = onOpenCustomize,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun HomeDockButton(
    icon: ImageVector,
    label: String,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ArcadeOutlineButton(
        onClick = onClick,
        cut = 9.dp,
        accentColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
        modifier = modifier
            .height(50.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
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
        ArcadePanel(
            cut = 16.dp,
            containerColor = MaterialTheme.colorScheme.surface,
            borderColor = ratingColor.copy(alpha = 0.65f),
            borderWidth = 1.5.dp,
            showCornerTicks = true,
            tickColor = ratingColor,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .heightIn(max = 680.dp)
                .testTag("customize_difficulty_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Pinned Header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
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
                                text = "CUSTOMIZE RUN",
                                style = MaterialTheme.typography.headlineSmall.copy(letterSpacing = 1.4.sp),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Every rule scales your score fairly",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        ArcadeIconButton(
                            icon = Icons.Filled.Close,
                            contentDescription = "Close",
                            onClick = onDismiss,
                            size = 40.dp,
                            modifier = Modifier.testTag("customize_close_button")
                        )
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
                            ArcadeBadge(text = breakdown.rating.title.uppercase(), color = ratingColor)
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

                    ArcadeMeterBar(
                        progress = multiplierProgressSafe(breakdown.normalizedDifficulty),
                        color = ratingColor,
                        segments = 18,
                        height = 7.dp
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                // Scrollable Difficulty Controls
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Breakdown chips kept inside scroll body for short landscape screens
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
                            ArcadeBadge(
                                text = "${factor.label}: ${ScoreMultiplierBreakdown.formatMultiplier(factor.multiplier)}",
                                color = chipColor,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                borderColor = chipColor.copy(alpha = 0.35f),
                                cut = 4.dp
                            )
                        }
                    }

                    // 1. Arena Mode & Labyrinth Layout
                    CustomizeSection(icon = Icons.Filled.Bolt, title = "Arena Mode") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            GameMode.entries.forEach { mode ->
                                ArcadeChip(
                                    label = "${mode.title} (${ScoreMultiplierBreakdown.formatMultiplier(mode.scoreMultiplier)})",
                                    selected = settings.gameMode == mode,
                                    onClick = { onSelectMode(mode) },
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
                                    text = "LABYRINTH SECTOR MAP",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    LabyrinthLayout.entries.forEach { layout ->
                                        ArcadeChip(
                                            label = "${layout.title} (${ScoreMultiplierBreakdown.formatMultiplier(layout.scoreMultiplier)})",
                                            selected = settings.labyrinthLayout == layout,
                                            accentColor = MaterialTheme.colorScheme.secondary,
                                            onClick = { onSelectLabyrinthLayout(layout) },
                                            modifier = Modifier.testTag("layout_chip_${layout.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. Speed & Acceleration
                    CustomizeSection(icon = Icons.Filled.Speed, title = "Speed & Acceleration") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Difficulty.entries.forEach { diff ->
                                ArcadeChip(
                                    label = "${diff.title} (${ScoreMultiplierBreakdown.formatMultiplier(diff.scoreMultiplier)})",
                                    selected = settings.difficulty == diff,
                                    accentColor = MaterialTheme.colorScheme.secondary,
                                    onClick = { onSelectDifficulty(diff) },
                                    modifier = Modifier.testTag("customize_speed_${diff.name.lowercase()}")
                                )
                            }
                        }
                        ArcadeToggleRow(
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

                    // 3. Play Area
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
                                val tileShape = rememberChamferShape(8.dp)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(tileShape)
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                                            shape = tileShape
                                        )
                                        .clickable { onSelectBoardSize(size) }
                                        .padding(horizontal = 8.dp, vertical = 10.dp)
                                        .testTag("board_size_${size.name.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "${size.columns}×${size.rows}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = size.title.uppercase(),
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = ScoreMultiplierBreakdown.formatMultiplier(sizeMult),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        }
                        ArcadeToggleRow(
                            title = "Full-Area Play Grid",
                            subtitle = "Expands grid to fill your screen; scored by true cell count (${gridWidth}×${gridHeight})",
                            checked = settings.fullAreaGrid,
                            testTag = "toggle_full_area_grid",
                            onCheckedChange = onSetFullAreaGrid
                        )
                    }

                    // 4. Poison Skull Hazards
                    CustomizeSection(icon = Icons.Filled.Warning, title = "Poison Skull Hazards (☠)") {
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
                                val isOff = mode == PoisonMode.OFF
                                ArcadeChip(
                                    label = "${mode.shortLabel} (${ScoreMultiplierBreakdown.formatMultiplier(mode.scoreMultiplier)})",
                                    selected = settings.poisonMode == mode,
                                    accentColor = if (isOff) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                                    onClick = { onSetPoisonMode(mode) },
                                    modifier = Modifier.testTag("poison_mode_${mode.name.lowercase()}")
                                )
                            }
                        }
                    }

                    // 5. Food & Power-Ups
                    CustomizeSection(icon = Icons.Filled.LocalFlorist, title = "Food & Power-Ups") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "POWER-UP AVAILABILITY",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PowerUpsMode.entries.forEach { mode ->
                                    ArcadeChip(
                                        label = "${mode.shortLabel} (${ScoreMultiplierBreakdown.formatMultiplier(mode.scoreMultiplier)})",
                                        selected = settings.powerUpsMode == mode,
                                        onClick = { onSetPowerUpsMode(mode) },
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
                                text = "SIMULTANEOUS CYBER APPLES",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FoodCountMode.entries.forEach { mode ->
                                    ArcadeChip(
                                        label = "${mode.title} (${ScoreMultiplierBreakdown.formatMultiplier(mode.scoreMultiplier)})",
                                        selected = settings.foodCountMode == mode,
                                        onClick = { onSetFoodCountMode(mode) },
                                        modifier = Modifier.testTag("food_count_${mode.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "Visuals & feel (grid lines, interpolation, reduced motion, controls, audio, themes) never affect your multiplier.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                // Pinned Footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArcadeOutlineButton(
                        onClick = onResetDefaults,
                        cut = 8.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("customize_reset_button")
                    ) {
                        Text(
                            text = "RESET 1.00×",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    ArcadeButton(
                        onClick = onDismiss,
                        cut = 8.dp,
                        lipHeight = 3.dp,
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("customize_done_button")
                    ) {
                        Text(
                            text = "DONE",
                            style = MaterialTheme.typography.labelLarge
                        )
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
        ArcadeSectionHeader(
            title = title,
            icon = icon,
            accentColor = MaterialTheme.colorScheme.primary
        )
        content()
    }
}

@Composable
internal fun calibratedRatingColor(raw: Color): Color = calibrateOnSurface(raw)

@Composable
private fun SavedRunCard(
    savedGame: SavedGameEntity,
    currentSettings: GameSettings,
    previewGridDimensions: Pair<Int, Int>,
    onResume: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier
) {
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

    ArcadePanel(
        cut = 11.dp,
        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        borderColor = MaterialTheme.colorScheme.secondary,
        borderWidth = 1.5.dp,
        showCornerTicks = true,
        tickColor = MaterialTheme.colorScheme.secondary,
        contentPadding = PaddingValues(12.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Restore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "PAUSED RUN",
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.sp),
                    color = MaterialTheme.colorScheme.secondary
                )
                ArcadeBadge(
                    text = savedMult.formatTotal(),
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Text(
                text = "${modeEnum.title} • ${diffEnum.title} • Score ${savedGame.score} • ${savedGame.applesEaten} Apples",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            val ruleSummary = buildList {
                add("${savedGame.boardWidth}×${savedGame.boardHeight}")
                add("PU: ${powerUpsEnum.shortLabel}")
                if (poisonEnum != PoisonMode.OFF) add("☠ ${poisonEnum.shortLabel}")
                if (foodCountEnum != FoodCountMode.ONE) add(foodCountEnum.title)
            }.joinToString(" • ")
            Text(
                text = if (savedRulesDiffer) {
                    "Locked: $ruleSummary (PLAY uses new rules)"
                } else {
                    "Locked: $ruleSummary"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArcadeOutlineButton(
                    onClick = onDiscard,
                    cut = 7.dp,
                    accentColor = MaterialTheme.colorScheme.error.copy(alpha = 0.65f),
                    contentColor = MaterialTheme.colorScheme.error,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("discard_saved_run_button")
                ) {
                    Text("DISCARD", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                }
                Spacer(modifier = Modifier.width(8.dp))
                ArcadeButton(
                    onClick = onResume,
                    cut = 7.dp,
                    lipHeight = 3.dp,
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("resume_saved_run_button")
                ) {
                    Text("RESUME", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

@Composable
fun ArcadeConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    confirmTestTag: String,
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    cancelTestTag: String = "dialog_cancel_button"
) {
    val accent = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val onAccent = if (isDestructive) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ArcadePanel(
            cut = 14.dp,
            containerColor = MaterialTheme.colorScheme.surface,
            borderColor = accent.copy(alpha = 0.72f),
            borderWidth = 1.5.dp,
            showCornerTicks = true,
            tickColor = accent,
            contentPadding = PaddingValues(20.dp),
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .widthIn(max = 380.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.headlineSmall.copy(letterSpacing = 1.sp),
                    color = accent
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArcadeOutlineButton(
                        onClick = onDismiss,
                        cut = 7.dp,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.testTag(cancelTestTag)
                    ) {
                        Text("CANCEL", style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    ArcadeButton(
                        onClick = onConfirm,
                        cut = 7.dp,
                        lipHeight = 3.dp,
                        containerColor = accent,
                        contentColor = onAccent,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        modifier = Modifier.testTag(confirmTestTag)
                    ) {
                        Text(confirmLabel.uppercase(), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }
        }
    }
}

@Composable
fun TacticalManualDialog(
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ArcadePanel(
            cut = 16.dp,
            containerColor = MaterialTheme.colorScheme.surface,
            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
            borderWidth = 1.5.dp,
            showCornerTicks = true,
            tickColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp)
                .heightIn(max = 620.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "TACTICAL MANUAL",
                        style = MaterialTheme.typography.headlineSmall.copy(letterSpacing = 1.4.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Your score multiplier combines every gameplay-difficulty choice (mode, labyrinth map, speed tier, speed scaling, actual play area, poison skulls, power-up availability, and simultaneous apples). Visual & comfort settings never affect your score. Rules lock when a run begins so every score is completely fair.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Rapidly consume orbs within the combo window to build up to an 8× Chain Combo! Buffered turn inputs prevent accidental 180° self-collisions during tight cornering.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ArcadeSectionHeader(
                        title = "Orbs, Power-Ups & Hazards",
                        accentColor = MaterialTheme.colorScheme.secondary
                    )
                    FoodType.entries.forEach { food ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(food.color),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = food.symbol,
                                    color = if (food.color.luminance() > 0.4f) Color.Black else Color.White,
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
                                    FoodType.SCORE_OVERDRIVE -> "Doubles all score gains (2× Overdrive) while active."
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

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    ArcadeButton(
                        onClick = onDismiss,
                        cut = 8.dp,
                        lipHeight = 3.dp,
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("close_manual_button")
                    ) {
                        Text("GOT IT", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
