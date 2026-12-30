package com.doctorlestrange.serpentis.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.doctorlestrange.serpentis.model.ArenaTheme
import com.doctorlestrange.serpentis.model.SnakeSkin
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ambient autonomous demo serpent gliding smoothly behind the Home Title Hub.
 * Reads animation clock ONLY inside the Canvas draw lambda (zero recompositions),
 * respects AMOLED pure black (#000000), and freezes cleanly when reducedMotion is enabled.
 */
@Composable
fun HomeDemoCanvas(
    skin: SnakeSkin,
    arenaTheme: ArenaTheme,
    backgroundColor: Color,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val frameTimeNanos = remember { mutableLongStateOf(0L) }
    val isPureBlack = backgroundColor == Color.Black
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(reducedMotion, lifecycleOwner) {
        if (!reducedMotion) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (isActive) {
                    withFrameNanos { now ->
                        frameTimeNanos.longValue = now
                    }
                }
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val timeSec = if (reducedMotion) 2.2f else (frameTimeNanos.longValue / 1_000_000_000.0).toFloat()

        // 1. Subtle atmospheric grid (ultra-low alpha so UI stays razor-legible & AMOLED stays dark)
        val cellSize = (w / 14f).coerceIn(28f, 68f)
        val cols = (w / cellSize).toInt() + 1
        val rows = (h / cellSize).toInt() + 1
        val gridLineColor = if (isPureBlack) {
            skin.glowColor.copy(alpha = 0.06f)
        } else {
            arenaTheme.gridLineColor.copy(alpha = if (arenaTheme.isLightBoard) 0.24f else 0.22f)
        }
        val driftY = if (reducedMotion) 0f else (timeSec * 8f) % cellSize

        for (c in 0..cols) {
            val x = c * cellSize
            drawLine(gridLineColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
        }
        for (r in -1..rows) {
            val y = r * cellSize + driftY
            drawLine(gridLineColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
        }

        // 2. Gentle ambient energy glow orbiting softly behind the title area
        val glowAlpha = if (isPureBlack) 0.09f else if (arenaTheme.isLightBoard) 0.08f else 0.14f
        val orbCenter = Offset(
            x = w * (0.5f + 0.18f * cos(timeSec * 0.28f)),
            y = h * (0.28f + 0.08f * sin(timeSec * 0.36f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(skin.glowColor.copy(alpha = glowAlpha), Color.Transparent),
                center = orbCenter,
                radius = w * 0.65f
            ),
            radius = w * 0.65f,
            center = orbCenter
        )

        // 3. Autonomous Lissajous-path demo serpent gliding cleanly across the background
        val segCount = 14
        val snakeAlpha = if (arenaTheme.isLightBoard) 0.24f else if (isPureBlack) 0.30f else 0.28f
        val ampX = w * 0.38f
        val ampY = h * 0.22f
        val centerX = w * 0.5f
        val centerY = h * 0.29f
        val segR = (cellSize * 0.30f).coerceIn(8f, 16f)
        val corner = CornerRadius(segR * 0.7f, segR * 0.7f)

        // Subtle ambient collectible target ahead of the demo snake
        val targetT = timeSec * 0.55f + 0.45f
        val targetX = centerX + ampX * sin(targetT)
        val targetY = centerY + ampY * sin(2f * targetT)
        val pulse = 1f + 0.14f * sin(timeSec * 4.5f)
        drawCircle(
            color = Color(0xFFFF2A6D).copy(alpha = snakeAlpha * 0.45f),
            radius = segR * 1.6f * pulse,
            center = Offset(targetX, targetY)
        )
        drawCircle(
            color = Color(0xFFFF2A6D).copy(alpha = snakeAlpha * 1.35f),
            radius = segR * 0.65f * pulse,
            center = Offset(targetX, targetY)
        )

        for (i in (segCount - 1) downTo 0) {
            val lagT = timeSec * 0.55f - i * 0.068f
            val px = centerX + ampX * sin(lagT)
            val py = centerY + ampY * sin(2f * lagT)
            val isHead = i == 0
            val t = i.toFloat() / (segCount - 1).toFloat()
            val scale = when {
                isHead -> 1.15f
                i >= segCount - 2 -> 0.70f - (i - (segCount - 2)) * 0.18f
                else -> 1f - t * 0.18f
            }
            val color = (if (isHead) skin.headColor else lerp(skin.bodyStartColor, skin.bodyEndColor, t))
                .copy(alpha = snakeAlpha * (1f - t * 0.35f))

            val drawW = segR * 2f * scale
            drawRoundRect(
                color = color,
                topLeft = Offset(px - drawW / 2f, py - drawW / 2f),
                size = Size(drawW, drawW),
                cornerRadius = corner
            )
            if (isHead) {
                val dx = (ampX * cos(lagT))
                val dy = (ampY * 2f * cos(2f * lagT))
                val angle = kotlin.math.atan2(dy, dx)
                val fwdX = cos(angle) * segR * 0.42f
                val fwdY = sin(angle) * segR * 0.42f
                val sideX = -sin(angle) * segR * 0.38f
                val sideY = cos(angle) * segR * 0.38f
                val eyeColor = (if (arenaTheme.isLightBoard) Color(0xFF191B1F) else skin.eyeColor)
                    .copy(alpha = (snakeAlpha * 2.2f).coerceAtMost(0.9f))
                drawCircle(eyeColor, radius = segR * 0.18f, center = Offset(px + fwdX + sideX, py + fwdY + sideY))
                drawCircle(eyeColor, radius = segR * 0.18f, center = Offset(px + fwdX - sideX, py + fwdY - sideY))
            }
        }

        // 4. Soft bottom vignette fading seamlessly into the exact app background color
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to backgroundColor.copy(alpha = 0.28f),
                    0.32f to Color.Transparent,
                    0.66f to backgroundColor.copy(alpha = 0.72f),
                    1.0f to backgroundColor
                ),
                startY = 0f,
                endY = h
            ),
            size = size
        )
    }
}
