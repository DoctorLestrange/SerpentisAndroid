package com.doctorlestrange.serpentis.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MilitaryTech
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doctorlestrange.serpentis.R
import com.doctorlestrange.serpentis.data.AchievementEntity
import com.doctorlestrange.serpentis.data.CareerStats
import com.doctorlestrange.serpentis.data.RunRecordEntity
import com.doctorlestrange.serpentis.model.AchievementCatalog
import com.doctorlestrange.serpentis.model.AchievementDef
import com.doctorlestrange.serpentis.model.Difficulty
import com.doctorlestrange.serpentis.model.GameMode
import com.doctorlestrange.serpentis.model.ScoreMultiplierBreakdown
import com.doctorlestrange.serpentis.ui.components.ArcadeBadge
import com.doctorlestrange.serpentis.ui.components.ArcadeChip
import com.doctorlestrange.serpentis.ui.components.ArcadeHeaderBar
import com.doctorlestrange.serpentis.ui.components.ArcadeIconButton
import com.doctorlestrange.serpentis.ui.components.ArcadeMeterBar
import com.doctorlestrange.serpentis.ui.components.ArcadeOutlineButton
import com.doctorlestrange.serpentis.ui.components.ArcadePanel
import com.doctorlestrange.serpentis.ui.components.ArcadeSectionHeader
import com.doctorlestrange.serpentis.ui.components.calibrateOnSurface
import com.doctorlestrange.serpentis.ui.components.computeArcadeRank
import com.doctorlestrange.serpentis.ui.components.rememberChamferShape
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ACHIEVEMENT_ROWS: List<List<AchievementDef>> = AchievementCatalog.ALL.chunked(2)
private val MODE_TITLES: Map<String, String> = GameMode.entries.associate { it.name to it.title }
private val DIFFICULTY_TITLES: Map<String, String> = Difficulty.entries.associate { it.name to it.title }

private var cachedDateFormatLocale: Locale? = null
private var cachedDateFormat: SimpleDateFormat? = null

private fun mainThreadDateFormat(): SimpleDateFormat {
    val currentLocale = Locale.getDefault()
    val existing = cachedDateFormat
    if (existing != null && cachedDateFormatLocale == currentLocale) {
        return existing
    }
    return SimpleDateFormat("MMM d, HH:mm", currentLocale).also {
        cachedDateFormatLocale = currentLocale
        cachedDateFormat = it
    }
}

@Composable
fun RecordsScreen(
    runsByScore: List<RunRecordEntity>,
    totalFilteredCount: Int,
    careerStats: CareerStats,
    achievements: List<AchievementEntity>,
    selectedModeFilter: GameMode?,
    onSelectModeFilter: (GameMode?) -> Unit,
    onLoadMore: () -> Unit,
    onClearHistory: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var showClearDialog by remember { mutableStateOf(false) }

    val dateFormat = remember { mainThreadDateFormat() }
    val rankInfo = remember(careerStats) { computeArcadeRank(careerStats) }
    val rankColor = calibrateOnSurface(rankInfo.tierColor)

    val (achievementMap, unlockedCount) = remember(achievements) {
        var unlocked = 0
        val map = HashMap<String, AchievementEntity>(achievements.size)
        for (i in 0 until achievements.size) {
            val a = achievements[i]
            map[a.id] = a
            if (a.isUnlocked) unlocked++
        }
        map to unlocked
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ArcadeHeaderBar(
            title = "Records",
            subtitle = "${rankInfo.title} TIER • ${careerStats.totalRuns} RUNS",
            trailingBadge = "$unlockedCount/${AchievementCatalog.ALL.size}",
            onBack = onBack,
            backTestTag = "records_back_button"
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("records_lazy_column"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "overview_card", contentType = "overview") {
                Spacer(modifier = Modifier.height(4.dp))
                // Trophy & Career Overview Panel
                ArcadePanel(
                    cut = 14.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    borderColor = rankColor.copy(alpha = 0.6f),
                    borderWidth = 1.5.dp,
                    showCornerTicks = true,
                    tickColor = rankColor,
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.EmojiEvents,
                                    contentDescription = null,
                                    tint = rankColor
                                )
                                Text(
                                    text = "HALL OF FAME & TELEMETRY",
                                    style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 1.sp),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (careerStats.totalRuns > 0) {
                                ArcadeIconButton(
                                    icon = Icons.Filled.DeleteSweep,
                                    contentDescription = stringResource(R.string.clear_history),
                                    onClick = { showClearDialog = true },
                                    size = 38.dp,
                                    tint = MaterialTheme.colorScheme.error,
                                    borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.55f),
                                    modifier = Modifier.testTag("clear_history_button")
                                )
                            }
                        }

                        // Rank progression meter
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ArcadeBadge(text = rankInfo.title, color = rankColor)
                            ArcadeMeterBar(
                                progress = rankInfo.progressToNext,
                                color = rankColor,
                                segments = 12,
                                height = 6.dp,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            CareerMetricItem("RUNS", "${careerStats.totalRuns}")
                            CareerMetricItem("BEST", "${careerStats.bestScoreOverall}")
                            CareerMetricItem("MAX LEN", "${careerStats.longestSnakeEver}")
                            CareerMetricItem("COMBO", "×${careerStats.highestComboEver}")
                        }

                        if (careerStats.totalRuns > 0) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GameMode.entries.forEach { mode ->
                                    val best = careerStats.highScoreByMode[mode] ?: 0
                                    ArcadePanel(
                                        cut = 6.dp,
                                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                        showTopHighlight = false,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = mode.title.uppercase(),
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = "$best",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.tertiary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Achievements Section Header
            item(key = "achievements_header", contentType = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArcadeSectionHeader(
                        title = "Arcade Milestones",
                        icon = Icons.Filled.MilitaryTech,
                        modifier = Modifier.weight(1f)
                    )
                    ArcadeBadge(
                        text = "$unlockedCount / ${AchievementCatalog.ALL.size}",
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Achievement Cards (2 per row, precomputed list)
            items(
                items = ACHIEVEMENT_ROWS,
                key = { pair -> pair.first().id },
                contentType = { "achievement_row" }
            ) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { def ->
                        val state = achievementMap[def.id]
                        AchievementCard(
                            def = def,
                            currentValue = state?.currentValue ?: 0,
                            isUnlocked = state?.isUnlocked == true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            // Run History Filter Bar
            item(key = "leaderboard_header", contentType = "header") {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ArcadeSectionHeader(
                        title = "Leaderboard & Logs",
                        icon = Icons.Filled.History,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    if (totalFilteredCount > 0) {
                        Text(
                            text = "${runsByScore.size}/$totalFilteredCount",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ArcadeChip(
                        label = "All Modes",
                        selected = selectedModeFilter == null,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        onClick = { onSelectModeFilter(null) },
                        modifier = Modifier.testTag("filter_mode_all")
                    )
                    GameMode.entries.forEach { mode ->
                        ArcadeChip(
                            label = mode.title,
                            selected = selectedModeFilter == mode,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            onClick = { onSelectModeFilter(mode) },
                            modifier = Modifier.testTag("filter_mode_${mode.name.lowercase()}")
                        )
                    }
                }
            }

            if (runsByScore.isEmpty()) {
                item(key = "empty_runs", contentType = "empty") {
                    val emptyMsg = if (selectedModeFilter == null) {
                        stringResource(R.string.empty_runs_message)
                    } else {
                        "No completed runs in ${selectedModeFilter.title} yet."
                    }
                    ArcadePanel(
                        cut = 12.dp,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        contentPadding = PaddingValues(28.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = emptyMsg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = runsByScore,
                    key = { _, item -> item.id },
                    contentType = { _, _ -> "run_record" }
                ) { index, run ->
                    RunRecordItemCard(
                        rank = index + 1,
                        record = run,
                        dateFormat = dateFormat
                    )
                }

                if (runsByScore.size < totalFilteredCount) {
                    item(key = "load_more", contentType = "load_more") {
                        val remaining = totalFilteredCount - runsByScore.size
                        ArcadeOutlineButton(
                            onClick = onLoadMore,
                            cut = 9.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("records_load_more_button")
                        ) {
                            Text("LOAD MORE ($remaining REMAINING)", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            item(key = "bottom_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showClearDialog) {
        ArcadeConfirmDialog(
            title = "Clear Run History?",
            message = "This will permanently remove all recorded run logs from your local Hall of Fame. Unlocked achievements will be preserved.",
            confirmLabel = "CLEAR LOGS",
            isDestructive = true,
            confirmTestTag = "confirm_clear_history_button",
            onConfirm = {
                onClearHistory()
                showClearDialog = false
            },
            onDismiss = { showClearDialog = false }
        )
    }
}

@Composable
private fun CareerMetricItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AchievementCard(
    def: AchievementDef,
    currentValue: Int,
    isUnlocked: Boolean,
    modifier: Modifier = Modifier
) {
    val progress = (currentValue.toFloat() / def.targetValue.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val accent = if (isUnlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)

    ArcadePanel(
        cut = 10.dp,
        containerColor = if (isUnlocked) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
        },
        borderColor = accent,
        borderWidth = if (isUnlocked) 1.5.dp else 1.dp,
        contentPadding = PaddingValues(12.dp),
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(
                            if (isUnlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = def.badgeSymbol,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isUnlocked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${currentValue.coerceAtMost(def.targetValue)}/${def.targetValue}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isUnlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = def.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = def.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                minLines = 2
            )
            ArcadeMeterBar(
                progress = progress,
                color = if (isUnlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                segments = 10,
                height = 5.dp
            )
        }
    }
}

@Composable
private fun RunRecordItemCard(
    rank: Int,
    record: RunRecordEntity,
    dateFormat: SimpleDateFormat
) {
    val dateText = remember(record.timestamp, dateFormat) { dateFormat.format(Date(record.timestamp)) }
    val seconds = (record.durationMillis / 1000L).coerceAtLeast(1L)
    val durationText = if (seconds >= 60L) {
        "${seconds / 60L}m ${seconds % 60L}s"
    } else {
        "${seconds}s"
    }
    val modeLabel = MODE_TITLES[record.gameMode] ?: record.gameMode
    val difficultyLabel = DIFFICULTY_TITLES[record.difficulty] ?: record.difficulty

    val rankColor = when (rank) {
        1 -> calibrateOnSurface(Color(0xFFFFC837))
        2 -> calibrateOnSurface(Color(0xFFCBD5E1))
        3 -> calibrateOnSurface(Color(0xFFCD7F32))
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val rankShape = rememberChamferShape(5.dp)

    ArcadePanel(
        cut = 9.dp,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        borderColor = if (rank <= 3) rankColor.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
        borderWidth = if (rank == 1) 1.5.dp else 1.dp,
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Arcade podium rank badge (#1 Gold, #2 Silver, #3 Bronze)
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(rankShape)
                    .background(rankColor.copy(alpha = if (rank <= 3) 0.22f else 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "#$rank",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = if (rank >= 100) 9.sp else 11.sp
                    ),
                    color = rankColor,
                    maxLines = 1
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${record.score} PTS",
                        style = MaterialTheme.typography.headlineSmall,
                        color = if (rank == 1) rankColor else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                // Single-pass Row keeps scrolling buttery smooth on budget phones
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArcadeBadge(
                        text = modeLabel,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f),
                        cut = 4.dp,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    ArcadeBadge(
                        text = difficultyLabel,
                        color = MaterialTheme.colorScheme.tertiary,
                        containerColor = MaterialTheme.colorScheme.surface,
                        borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f),
                        cut = 4.dp
                    )
                    ArcadeBadge(
                        text = ScoreMultiplierBreakdown.formatMultiplier(record.scoreMultiplier),
                        color = MaterialTheme.colorScheme.primary,
                        cut = 4.dp
                    )
                }
                Text(
                    text = "LEN ${record.finalLength} • ${record.applesEaten} APPLES • ×${record.maxCombo} • $durationText",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
