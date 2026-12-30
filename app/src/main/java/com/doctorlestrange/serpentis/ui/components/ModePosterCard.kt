package com.doctorlestrange.serpentis.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doctorlestrange.serpentis.model.ArenaTheme
import com.doctorlestrange.serpentis.model.GameMode
import com.doctorlestrange.serpentis.model.ScoreMultiplierBreakdown
import com.doctorlestrange.serpentis.model.SnakeSkin

/**
 * Visual arcade mode poster card featuring a miniature Canvas illustration of each mode's
 * signature mechanic (walls, wrap edges, labyrinth fortress, wormholes, or blitz clock).
 */
@Composable
fun ModePosterCard(
    mode: GameMode,
    highScore: Int,
    selected: Boolean,
    skin: SnakeSkin,
    arenaTheme: ArenaTheme,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.0f else 0.94f,
        animationSpec = spring(stiffness = 700f, dampingRatio = 0.78f),
        label = "mode_poster_scale"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (selected) 1.0f else 0.72f,
        label = "mode_poster_alpha"
    )
    val accent = when (mode) {
        GameMode.CLASSIC -> MaterialTheme.colorScheme.primary
        GameMode.ZEN -> Color(0xFF38D9F5)
        GameMode.LABYRINTH -> Color(0xFFFF8C42)
        GameMode.PORTAL_FLUX -> Color(0xFFE040FB)
        GameMode.TIME_BLITZ -> Color(0xFFFFC837)
    }
    val effectiveAccent = calibrateOnSurface(accent)
    val shape = rememberChamferShape(12.dp)

    Box(
        modifier = modifier
            .width(166.dp)
            .height(126.dp)
            .scale(scale)
            .alpha(contentAlpha)
            .clip(shape)
            .background(
                if (selected) MaterialTheme.colorScheme.surfaceVariant
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) effectiveAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .testTag("mode_card_${mode.name.lowercase()}")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Miniature live-theme arena poster illustration
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .padding(start = 6.dp, end = 6.dp, top = 6.dp)
            ) {
                ModeMiniArenaArt(
                    mode = mode,
                    accent = accent,
                    skin = skin,
                    arenaTheme = arenaTheme,
                    modifier = Modifier.fillMaxSize()
                )
                ArcadeBadge(
                    text = ScoreMultiplierBreakdown.formatMultiplier(mode.scoreMultiplier),
                    color = calibrateOnSurface(accent),
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                    borderColor = effectiveAccent.copy(alpha = 0.7f),
                    cut = 4.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = mode.title.uppercase(),
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp, letterSpacing = 0.6.sp),
                    color = if (selected) effectiveAccent else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = mode.subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "★$highScore",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.5.sp),
                        color = MaterialTheme.colorScheme.tertiary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeMiniArenaArt(
    mode: GameMode,
    accent: Color,
    skin: SnakeSkin,
    arenaTheme: ArenaTheme,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

        drawRoundRect(
            brush = Brush.verticalGradient(listOf(arenaTheme.boardBgStart, arenaTheme.boardBgEnd)),
            size = size,
            cornerRadius = corner
        )

        // Subtle miniature grid lines
        val gridC = arenaTheme.gridLineColor.copy(alpha = 0.42f)
        for (i in 1 until 6) {
            val gx = w * (i / 6f)
            drawLine(gridC, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
        }
        for (j in 1 until 3) {
            val gy = h * (j / 3f)
            drawLine(gridC, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
        }

        val snakeC = if (arenaTheme.isRetroLcd) Color(0xFF0F380F) else skin.headColor
        val bodyC = if (arenaTheme.isRetroLcd) Color(0xFF263812) else skin.bodyStartColor

        when (mode) {
            GameMode.CLASSIC -> {
                // Solid armored border + classic straight run toward glowing apple
                drawRoundRect(accent.copy(alpha = 0.85f), size = size, cornerRadius = corner, style = Stroke(width = 2.dp.toPx()))
                drawRoundRect(bodyC, Offset(w * 0.16f, h * 0.45f), Size(w * 0.36f, h * 0.22f), CornerRadius(6f, 6f))
                drawRoundRect(snakeC, Offset(w * 0.45f, h * 0.43f), Size(w * 0.12f, h * 0.26f), CornerRadius(6f, 6f))
                drawCircle(Color(0xFFFF2A6D).copy(alpha = 0.35f), h * 0.24f, Offset(w * 0.78f, h * 0.56f))
                drawCircle(Color(0xFFFF2A6D), h * 0.13f, Offset(w * 0.78f, h * 0.56f))
            }
            GameMode.ZEN -> {
                // Glowing energy wrap rails + serpent emerging on both edges
                drawRoundRect(
                    accent.copy(alpha = 0.8f),
                    size = size,
                    cornerRadius = corner,
                    style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
                )
                drawRoundRect(bodyC, Offset(w * 0.70f, h * 0.42f), Size(w * 0.30f, h * 0.20f), CornerRadius(5f, 5f))
                drawRoundRect(snakeC, Offset(0f, h * 0.42f), Size(w * 0.24f, h * 0.20f), CornerRadius(5f, 5f))
                drawCircle(accent.copy(alpha = 0.35f), h * 0.22f, Offset(w * 0.46f, h * 0.52f))
                drawCircle(accent, h * 0.10f, Offset(w * 0.46f, h * 0.52f))
            }
            GameMode.LABYRINTH -> {
                drawRoundRect(accent.copy(alpha = 0.8f), size = size, cornerRadius = corner, style = Stroke(width = 2.dp.toPx()))
                // Fortified interior pillars
                val wallC = if (arenaTheme.isRetroLcd) Color(0xFF306230) else arenaTheme.obstacleColor
                drawRoundRect(wallC, Offset(w * 0.20f, h * 0.22f), Size(w * 0.12f, h * 0.56f), CornerRadius(4f, 4f))
                drawRoundRect(wallC, Offset(w * 0.62f, h * 0.22f), Size(w * 0.12f, h * 0.56f), CornerRadius(4f, 4f))
                drawRoundRect(bodyC, Offset(w * 0.36f, h * 0.62f), Size(w * 0.20f, h * 0.16f), CornerRadius(4f, 4f))
                drawRoundRect(snakeC, Offset(w * 0.44f, h * 0.26f), Size(w * 0.10f, h * 0.44f), CornerRadius(4f, 4f))
            }
            GameMode.PORTAL_FLUX -> {
                val pA = Offset(w * 0.24f, h * 0.52f)
                val pB = Offset(w * 0.76f, h * 0.52f)
                drawLine(
                    accent.copy(alpha = 0.5f),
                    pA,
                    pB,
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                )
                for (pt in listOf(pA, pB)) {
                    drawCircle(accent.copy(alpha = 0.32f), h * 0.30f, pt)
                    drawCircle(accent, h * 0.20f, pt, style = Stroke(width = 3f))
                    drawCircle(Color.White, h * 0.08f, pt)
                }
            }
            GameMode.TIME_BLITZ -> {
                drawRoundRect(accent.copy(alpha = 0.85f), size = size, cornerRadius = corner, style = Stroke(width = 2.dp.toPx()))
                // Minimal radial stopwatch arc
                val c = Offset(w * 0.50f, h * 0.50f)
                val r = h * 0.30f
                drawCircle(accent.copy(alpha = 0.25f), r, c, style = Stroke(width = 3.dp.toPx()))
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = 250f,
                    useCenter = false,
                    topLeft = Offset(c.x - r, c.y - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = 3.dp.toPx())
                )
                drawLine(accent, c, Offset(c.x, c.y - r * 0.58f), strokeWidth = 2.5f)
                drawLine(accent, c, Offset(c.x + r * 0.45f, c.y + r * 0.2f), strokeWidth = 2.5f)
            }
        }
    }
}
