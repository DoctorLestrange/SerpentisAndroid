package com.doctorlestrange.serpentis.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.doctorlestrange.serpentis.model.AppAccent
import com.doctorlestrange.serpentis.model.AppThemeMode
import com.doctorlestrange.serpentis.model.ArenaTheme
import com.doctorlestrange.serpentis.model.GameSettings
import com.doctorlestrange.serpentis.model.SnakeSkin
import com.doctorlestrange.serpentis.ui.components.ArcadeHeaderBar
import com.doctorlestrange.serpentis.ui.components.ArcadePanel
import com.doctorlestrange.serpentis.ui.components.ArcadeSectionHeader
import com.doctorlestrange.serpentis.ui.components.rememberChamferShape
import com.doctorlestrange.serpentis.ui.theme.AmoledBlack
import com.doctorlestrange.serpentis.ui.theme.AmoledCard
import com.doctorlestrange.serpentis.ui.theme.GraphiteCard
import com.doctorlestrange.serpentis.ui.theme.GraphiteDeep
import com.doctorlestrange.serpentis.ui.theme.ObsidianCard
import com.doctorlestrange.serpentis.ui.theme.ObsidianDeep
import com.doctorlestrange.serpentis.ui.theme.PaperBg
import com.doctorlestrange.serpentis.ui.theme.PaperCard

@Composable
fun WorkshopScreen(
    settings: GameSettings,
    onSelectAppThemeMode: (AppThemeMode) -> Unit,
    onSelectAppAccent: (AppAccent) -> Unit,
    onSetUseDynamicColors: (Boolean) -> Unit,
    onSelectSkin: (SnakeSkin) -> Unit,
    onSelectArenaTheme: (ArenaTheme) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val systemDark = isSystemInDarkTheme()
    val effectiveIsDark = when (settings.appThemeMode) {
        AppThemeMode.DARK_GRAPHITE, AppThemeMode.MIDNIGHT_CYBER, AppThemeMode.AMOLED_BLACK -> true
        AppThemeMode.SOFT_LIGHT -> false
        AppThemeMode.SYSTEM -> systemDark
    }
    val supportsDynamicColors = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ArcadeHeaderBar(
            title = "Workshop",
            subtitle = "${settings.snakeSkin.title} × ${settings.arenaTheme.title}",
            onBack = onBack,
            backTestTag = "workshop_back_button"
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Live Sculpted Arena Preview
            ArcadePanel(
                cut = 14.dp,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                showCornerTicks = true,
                tickColor = MaterialTheme.colorScheme.primary,
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "LIVE ARENA PREVIEW",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${settings.snakeSkin.title} × ${settings.arenaTheme.title}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    LiveSkinArenaPreview(
                        skin = settings.snakeSkin,
                        arenaTheme = settings.arenaTheme,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(116.dp)
                            .clip(rememberChamferShape(8.dp))
                    )
                }
            }

            // 2. App Interface Theme Studio
            ArcadeSectionHeader(
                title = "App Interface Theme",
                icon = Icons.Filled.ColorLens,
                subtitle = "Dark Graphite, Midnight Cyber, AMOLED Black, Soft Light, or match device"
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppThemeMode.entries.chunked(2).forEach { rowModes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowModes.forEach { mode ->
                            AppThemeModeCard(
                                mode = mode,
                                selected = settings.appThemeMode == mode,
                                onClick = { onSelectAppThemeMode(mode) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowModes.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // Material You Dynamic Colors toggle
            ArcadePanel(
                cut = 10.dp,
                containerColor = if (settings.useDynamicColors) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                borderColor = if (settings.useDynamicColors) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                },
                borderWidth = if (settings.useDynamicColors) 1.5.dp else 1.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSetUseDynamicColors(!settings.useDynamicColors) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "Follow Device Theme Colors",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (supportsDynamicColors) {
                                    "Syncs Material You accent & surface palette with your wallpaper"
                                } else {
                                    "Requires Android 12+ (falls back gracefully to selected accent)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = settings.useDynamicColors,
                        onCheckedChange = onSetUseDynamicColors,
                        modifier = Modifier.testTag("workshop_dynamic_colors_toggle")
                    )
                }
            }

            // Custom Accent Palette Picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CUSTOM ACCENT COLORS",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    if (settings.useDynamicColors && supportsDynamicColors) {
                        Text(
                            text = "Tap any accent to override",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                AppAccent.entries.chunked(2).forEach { rowAccents ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowAccents.forEach { accent ->
                            AccentOptionCard(
                                accent = accent,
                                isDark = effectiveIsDark,
                                selected = !settings.useDynamicColors && settings.appAccent == accent,
                                onClick = { onSelectAppAccent(accent) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 3. Play Arena Themes Section
            ArcadeSectionHeader(
                title = "Play Arena Themes",
                icon = Icons.Filled.Wallpaper,
                subtitle = "Applied separately — includes AMOLED Black, Soft Paper, Graphite, Cyber & Retro LCD"
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ArenaTheme.entries.chunked(2).forEach { rowThemes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowThemes.forEach { theme ->
                            ArenaThemeCard(
                                theme = theme,
                                selected = settings.arenaTheme == theme,
                                onClick = { onSelectArenaTheme(theme) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowThemes.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // 4. Serpentis Chassis Skins
            ArcadeSectionHeader(
                title = "Serpentis Chassis Skins",
                icon = Icons.Filled.Palette,
                subtitle = "Customize head, scales gradient, and aura glow"
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SnakeSkin.entries.chunked(2).forEach { rowSkins ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowSkins.forEach { skin ->
                            SkinOptionCard(
                                skin = skin,
                                selected = settings.snakeSkin == skin,
                                onClick = { onSelectSkin(skin) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Text(
                text = "Looking for play area, board size, or difficulty rules? Open Rules / Customize on the Title Screen.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun AppThemeModeCard(
    mode: AppThemeMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (bgSwatch, surfaceSwatch) = when (mode) {
        AppThemeMode.DARK_GRAPHITE -> GraphiteDeep to GraphiteCard
        AppThemeMode.MIDNIGHT_CYBER -> ObsidianDeep to ObsidianCard
        AppThemeMode.AMOLED_BLACK -> AmoledBlack to AmoledCard
        AppThemeMode.SOFT_LIGHT -> PaperBg to PaperCard
        AppThemeMode.SYSTEM -> GraphiteDeep to PaperBg
    }

    ArcadePanel(
        cut = 10.dp,
        containerColor = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
        borderWidth = if (selected) 2.dp else 1.dp,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("app_theme_${mode.name.lowercase()}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SwatchCircle(bgSwatch)
                    SwatchCircle(surfaceSwatch)
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column {
                Text(
                    text = mode.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = mode.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AccentOptionCard(
    accent: AppAccent,
    isDark: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryColor = if (isDark) accent.darkPrimary else accent.lightPrimary
    val secondaryColor = if (isDark) accent.darkSecondary else accent.lightSecondary
    val tertiaryColor = if (isDark) accent.darkTertiary else accent.lightTertiary

    ArcadePanel(
        cut = 8.dp,
        containerColor = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        borderColor = if (selected) primaryColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
        borderWidth = if (selected) 2.dp else 1.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("accent_card_${accent.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    SwatchCircle(primaryColor)
                    SwatchCircle(secondaryColor)
                    SwatchCircle(tertiaryColor)
                }
                Text(
                    text = accent.title,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Selected",
                    tint = primaryColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun LiveSkinArenaPreview(
    skin: SnakeSkin,
    arenaTheme: ArenaTheme,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val isPureBlack = arenaTheme == ArenaTheme.AMOLED_PURE_BLACK
        drawRect(
            brush = Brush.verticalGradient(listOf(arenaTheme.boardBgStart, arenaTheme.boardBgEnd)),
            size = size
        )

        val cols = 12
        val rows = 4
        val cellW = size.width / cols
        val cellH = size.height / rows
        val cellMin = minOf(cellW, cellH)

        if (!isPureBlack && !arenaTheme.isRetroLcd) {
            val checkerColor = if (arenaTheme.isLightBoard) Color.Black.copy(alpha = 0.03f) else Color.White.copy(alpha = 0.025f)
            for (x in 0 until cols) {
                for (y in 0 until rows) {
                    if ((x + y) % 2 == 0) {
                        drawRect(checkerColor, Offset(x * cellW, y * cellH), Size(cellW, cellH))
                    }
                }
            }
        }

        for (x in 1 until cols) {
            drawLine(arenaTheme.gridLineColor.copy(alpha = 0.50f), Offset(x * cellW, 0f), Offset(x * cellW, size.height), strokeWidth = 1.2f)
        }
        for (y in 1 until rows) {
            drawLine(arenaTheme.gridLineColor.copy(alpha = 0.50f), Offset(0f, y * cellH), Offset(size.width, y * cellH), strokeWidth = 1.2f)
        }

        val segCount = 6
        val corner = CornerRadius(cellMin * 0.28f, cellMin * 0.28f)
        // Contact shadow
        if (!arenaTheme.isRetroLcd && !isPureBlack) {
            for (i in (segCount - 1) downTo 0) {
                val gx = 7 - i
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.28f),
                    topLeft = Offset(gx * cellW + cellW * 0.08f + cellMin * 0.06f, 1.5f * cellH + cellH * 0.08f + cellMin * 0.09f),
                    size = Size(cellW * 0.84f, cellH * 0.84f),
                    cornerRadius = corner
                )
            }
        }

        // Forked tongue preview
        if (!arenaTheme.isRetroLcd) {
            val hx = 7.5f * cellW
            val hy = 2f * cellH
            val base = Offset(hx + cellMin * 0.42f, hy)
            val mid = Offset(base.x + cellMin * 0.26f, hy)
            drawLine(Color(0xFFFF2A6D), base, mid, strokeWidth = 2.5f, cap = StrokeCap.Round)
            drawLine(Color(0xFFFF2A6D), mid, Offset(mid.x + cellMin * 0.14f, hy - cellMin * 0.10f), strokeWidth = 2f, cap = StrokeCap.Round)
            drawLine(Color(0xFFFF2A6D), mid, Offset(mid.x + cellMin * 0.14f, hy + cellMin * 0.10f), strokeWidth = 2f, cap = StrokeCap.Round)
        }

        // Sculpted preview serpent with dorsal highlights & tapered tail
        for (i in (segCount - 1) downTo 0) {
            val gx = 7 - i
            val isHead = (i == 0)
            val tailOff = segCount - 1 - i
            val t = i.toFloat() / (segCount - 1).toFloat()
            val c = when {
                arenaTheme.isRetroLcd -> Color(0xFF0F380F)
                isHead -> skin.headColor
                else -> lerp(skin.bodyStartColor, skin.bodyEndColor, t)
            }
            val inset = when {
                isHead -> 0.04f
                tailOff == 0 -> 0.22f
                tailOff == 1 -> 0.14f
                else -> 0.09f
            }
            val topLeft = Offset((gx + inset) * cellW, (1.5f + inset) * cellH)
            val segSize = Size(cellW * (1f - inset * 2f), cellH * (1f - inset * 2f))
            if (isHead && !arenaTheme.isRetroLcd) {
                drawCircle(skin.glowColor.copy(alpha = 0.26f), cellMin * 0.62f, Offset((gx + 0.5f) * cellW, 2f * cellH))
            }
            drawRoundRect(c, topLeft, segSize, corner)
            if (!arenaTheme.isRetroLcd && !isHead && i % 2 == 0 && tailOff > 0) {
                drawCircle(Color.White.copy(alpha = 0.22f), cellMin * 0.10f, Offset((gx + 0.5f) * cellW, 2f * cellH))
            }
            if (isHead) {
                val eyeColor = if (arenaTheme.isRetroLcd) arenaTheme.boardBgStart else skin.eyeColor
                val cx = (gx + 0.5f) * cellW
                val cy = 2f * cellH
                val e1 = Offset(cx + cellMin * 0.16f, cy - cellMin * 0.17f)
                val e2 = Offset(cx + cellMin * 0.16f, cy + cellMin * 0.17f)
                val er = (cellMin * 0.10f).coerceAtLeast(2.2f)
                drawCircle(eyeColor, er, e1)
                drawCircle(eyeColor, er, e2)
                if (!arenaTheme.isRetroLcd) {
                    drawCircle(Color.White.copy(alpha = 0.85f), er * 0.36f, e1 + Offset(-er * 0.2f, -er * 0.2f))
                    drawCircle(Color.White.copy(alpha = 0.85f), er * 0.36f, e2 + Offset(-er * 0.2f, -er * 0.2f))
                }
            }
        }

        // Juicy apple preview with leaf spark
        val orbCenter = Offset(9.5f * cellW, 2f * cellH)
        val orbColor = when {
            arenaTheme.isRetroLcd -> Color(0xFF0F380F)
            arenaTheme.isLightBoard -> Color(0xFFD91E48)
            else -> Color(0xFFFF2A6D)
        }
        if (!arenaTheme.isRetroLcd) {
            drawCircle(orbColor.copy(alpha = 0.26f), cellMin * 0.52f, orbCenter)
        }
        val r = cellMin * 0.34f
        drawCircle(orbColor, r, orbCenter)
        if (!arenaTheme.isRetroLcd) {
            drawCircle(Color.White.copy(alpha = 0.78f), r * 0.30f, Offset(orbCenter.x - r * 0.32f, orbCenter.y - r * 0.30f))
            drawLine(
                color = if (arenaTheme.isLightBoard) Color(0xFF059669) else Color(0xFF34D399),
                start = Offset(orbCenter.x, orbCenter.y - r * 0.85f),
                end = Offset(orbCenter.x + r * 0.42f, orbCenter.y - r * 1.25f),
                strokeWidth = 3f,
                cap = StrokeCap.Round
            )
        }

        // Double border frame
        drawRect(arenaTheme.wallColor, size = size, style = Stroke(width = 4f))
    }
}

@Composable
private fun SkinOptionCard(
    skin: SnakeSkin,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ArcadePanel(
        cut = 10.dp,
        containerColor = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
        borderWidth = if (selected) 2.dp else 1.dp,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("skin_card_${skin.name.lowercase()}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SwatchCircle(skin.headColor)
                    SwatchCircle(skin.bodyStartColor)
                    SwatchCircle(skin.bodyEndColor)
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column {
                Text(
                    text = skin.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = skin.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ArenaThemeCard(
    theme: ArenaTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ArcadePanel(
        cut = 10.dp,
        containerColor = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        borderColor = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
        borderWidth = if (selected) 2.dp else 1.dp,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("theme_card_${theme.name.lowercase()}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SwatchCircle(theme.boardBgStart)
                    SwatchCircle(theme.recommendedSkin?.headColor ?: theme.wallColor)
                    SwatchCircle(theme.obstacleColor)
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column {
                Text(
                    text = theme.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = theme.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (theme.recommendedSkin != null) {
                    Text(
                        text = "Auto-pairs ${theme.recommendedSkin.title}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@Composable
private fun SwatchCircle(color: Color) {
    Box(
        modifier = Modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), CircleShape)
    )
}
