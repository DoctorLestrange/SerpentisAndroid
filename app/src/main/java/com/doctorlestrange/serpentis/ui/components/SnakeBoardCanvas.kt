package com.doctorlestrange.serpentis.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.doctorlestrange.serpentis.model.ArenaTheme
import com.doctorlestrange.serpentis.model.Direction
import com.doctorlestrange.serpentis.model.FoodType
import com.doctorlestrange.serpentis.model.GameState
import com.doctorlestrange.serpentis.model.GameStatus
import com.doctorlestrange.serpentis.model.SnakeSkin
import com.doctorlestrange.serpentis.ui.TickClock
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private val TOOTH_OFFSETS = floatArrayOf(-0.06f, 0f, 0.06f)
private val RETRO_LCD_INK = Color(0xFF0F380F)
private val RETRO_LCD_SKULL_GLOW = Color(0xFF306230)
private val LIGHT_BOARD_SKULL = Color(0xFF23262B)
private val DARK_BOARD_SKULL = Color(0xFFD9F99D)
private val LIGHT_BOARD_HAZARD = Color(0xFFD90429)
private val DARK_BOARD_HAZARD = Color(0xFFFF1744)
private val LIGHT_BOARD_SOCKET = Color(0xFFF2EFE9)
private val DARK_BOARD_SOCKET = Color(0xFF1F0910)
private val GOLD_INNER_LIGHT = Color(0xFFFFF8E1)
private val LIGHT_EXPIRY_RING = Color(0xFF1F2329)
private val LIGHT_MAGNET = Color(0xFF0284C7)
private val DARK_MAGNET = Color(0xFF38BDF8)
private val LIGHT_MAGNET_ARCH = Color(0xFF0369A1)
private val LIGHT_MAGNET_POLE = Color(0xFFD91E48)
private val DARK_MAGNET_POLE = Color(0xFFFF2A6D)
private val LIGHT_MAGNET_TIP = Color(0xFF334155)

/**
 * Reusable per-Canvas draw cache so high-refresh-rate frames (90/120/144/165Hz+)
 * perform zero Brush, Path, PathEffect, Stroke, or coordinate-array allocations.
 */
private class BoardDrawCache {
    var cachedW = -1f
    var cachedH = -1f
    var cachedTheme: ArenaTheme? = null
    var bgBrush: Brush? = null

    var cachedCellMin = -1f
    var portalDashEffect: PathEffect? = null
    var magnetDashEffect: PathEffect? = null
    var wrapBorderEffect: PathEffect? = null

    var obstacleStroke: Stroke? = null
    var burstStroke: Stroke? = null
    var portalStroke: Stroke? = null
    var expiryStroke: Stroke? = null
    var magnetFieldStroke: Stroke? = null
    var magnetRingStroke: Stroke? = null
    var borderStrokeSolid: Stroke? = null
    var borderStrokeWrap: Stroke? = null
    var goldInnerStroke: Stroke? = null
    var boneStroke: Stroke? = null
    var toothStroke: Stroke? = null
    var magnetArcStroke: Stroke? = null
    var magnetTipStroke: Stroke? = null

    val diamondPath = Path()
    var drawXs = FloatArray(32)
    var drawYs = FloatArray(32)

    fun ensureBackground(width: Float, height: Float, theme: ArenaTheme): Brush {
        val current = bgBrush
        if (current != null && cachedW == width && cachedH == height && cachedTheme == theme) {
            return current
        }
        val brush = Brush.verticalGradient(
            colors = listOf(theme.boardBgStart, theme.boardBgEnd),
            startY = 0f,
            endY = height
        )
        cachedW = width
        cachedH = height
        cachedTheme = theme
        bgBrush = brush
        return brush
    }

    fun ensureCellMetrics(cellMin: Float) {
        if (cachedCellMin == cellMin) return
        cachedCellMin = cellMin

        val portalDash = PathEffect.dashPathEffect(floatArrayOf(cellMin * 0.3f, cellMin * 0.3f))
        val magnetDash = PathEffect.dashPathEffect(floatArrayOf(cellMin * 0.35f, cellMin * 0.25f))
        val wrapDash = PathEffect.dashPathEffect(floatArrayOf(cellMin * 0.45f, cellMin * 0.28f), 0f)
        val borderWidth = (cellMin * 0.11f).coerceAtLeast(3f)
        val magnetStrokeW = (cellMin * 0.11f).coerceAtLeast(2f)

        portalDashEffect = portalDash
        magnetDashEffect = magnetDash
        wrapBorderEffect = wrapDash

        obstacleStroke = Stroke(width = cellMin * 0.06f)
        burstStroke = Stroke(width = cellMin * 0.08f)
        portalStroke = Stroke(width = cellMin * 0.09f)
        expiryStroke = Stroke(width = cellMin * 0.07f, cap = StrokeCap.Round)
        magnetFieldStroke = Stroke(width = (cellMin * 0.06f).coerceAtLeast(1.5f), pathEffect = magnetDash)
        magnetRingStroke = Stroke(width = (cellMin * 0.07f).coerceAtLeast(1.5f))
        borderStrokeSolid = Stroke(width = borderWidth)
        borderStrokeWrap = Stroke(width = borderWidth, pathEffect = wrapDash)
        goldInnerStroke = Stroke(width = cellMin * 0.06f)
        boneStroke = Stroke(width = (cellMin * 0.08f).coerceAtLeast(1.5f), cap = StrokeCap.Round)
        toothStroke = Stroke(width = (cellMin * 0.035f).coerceAtLeast(1f))
        magnetArcStroke = Stroke(width = magnetStrokeW, cap = StrokeCap.Butt)
        magnetTipStroke = Stroke(width = magnetStrokeW, cap = StrokeCap.Square)
    }

    fun ensureCoordCapacity(size: Int) {
        if (drawXs.size < size) {
            val newCap = max(size, drawXs.size * 2)
            drawXs = FloatArray(newCap)
            drawYs = FloatArray(newCap)
        }
    }
}

@Composable
fun SnakeBoardCanvas(
    gameState: GameState,
    skin: SnakeSkin,
    arenaTheme: ArenaTheme,
    fullAreaGrid: Boolean,
    showGridLines: Boolean,
    smoothMovement: Boolean,
    tickClock: TickClock,
    modifier: Modifier = Modifier
) {
    val aspectRatio = remember(gameState.boardWidth, gameState.boardHeight) {
        gameState.boardWidth.toFloat() / gameState.boardHeight.toFloat().coerceAtLeast(1f)
    }
    val drawCache = remember { BoardDrawCache() }
    val frameTimeNanos = remember { mutableLongStateOf(tickClock.tickStartNanos + tickClock.tickIntervalNanos) }
    val isRunning = gameState.status == GameStatus.RUNNING

    // Uncapped VSYNC-locked animation driver: runs at the display's native refresh rate (60/90/120/144/165Hz+).
    // Read ONLY inside Canvas's draw lambda so zero Compose recompositions occur per frame.
    LaunchedEffect(isRunning, smoothMovement) {
        if (isRunning && smoothMovement) {
            while (isActive) {
                withFrameNanos { nowNanos ->
                    frameTimeNanos.longValue = nowNanos
                }
            }
        } else {
            frameTimeNanos.longValue = tickClock.tickStartNanos + tickClock.tickIntervalNanos
        }
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val containerAspect = if (maxHeight > 0.dp) maxWidth / maxHeight else 1f
            val fittedCanvasModifier = if (fullAreaGrid) {
                Modifier
                    .fillMaxSize()
                    .padding(2.dp)
                    .testTag("snake_board_canvas")
            } else {
                Modifier
                    .aspectRatio(
                        ratio = aspectRatio,
                        matchHeightConstraintsFirst = containerAspect > aspectRatio
                    )
                    .fillMaxSize()
                    .padding(4.dp)
                    .testTag("snake_board_canvas")
            }

            Canvas(modifier = fittedCanvasModifier) {
                if (size.width <= 0f || size.height <= 0f) return@Canvas
                val cols = gameState.boardWidth.coerceAtLeast(1)
                val rows = gameState.boardHeight.coerceAtLeast(1)
                val cellW = size.width / cols
                val cellH = size.height / rows
                val cellMin = min(cellW, cellH)
                if (cellMin <= 0f) return@Canvas

                drawCache.ensureCellMetrics(cellMin)
                val cornerBoard = CornerRadius(cellMin * 0.45f, cellMin * 0.45f)

                // 1. Draw Arena Background (cached Brush)
                drawRoundRect(
                    brush = drawCache.ensureBackground(size.width, size.height, arenaTheme),
                    cornerRadius = cornerBoard,
                    size = size
                )

                // 2. Draw Grid Lines or LCD Matrix Cells
                if (showGridLines) {
                    if (arenaTheme.isRetroLcd) {
                        val lcdCellColor = arenaTheme.gridLineColor.copy(alpha = 0.28f)
                        val lcdCellSize = Size(cellW * 0.84f, cellH * 0.84f)
                        for (x in 0 until cols) {
                            val left = x * cellW + cellW * 0.08f
                            for (y in 0 until rows) {
                                drawRect(
                                    color = lcdCellColor,
                                    topLeft = Offset(left, y * cellH + cellH * 0.08f),
                                    size = lcdCellSize
                                )
                            }
                        }
                    } else {
                        val gridColor = arenaTheme.gridLineColor.copy(alpha = 0.55f)
                        val strokeW = (cellMin * 0.04f).coerceAtLeast(1f)
                        for (x in 1 until cols) {
                            val px = x * cellW
                            drawLine(
                                color = gridColor,
                                start = Offset(px, 0f),
                                end = Offset(px, size.height),
                                strokeWidth = strokeW
                            )
                        }
                        for (y in 1 until rows) {
                            val py = y * cellH
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, py),
                                end = Offset(size.width, py),
                                strokeWidth = strokeW
                            )
                        }
                    }
                }

                // 3. Draw Portals & Tether Lines
                val portalStroke = drawCache.portalStroke!!
                val portalDash = drawCache.portalDashEffect
                for (portal in gameState.portals) {
                    val pColor = Color(portal.colorHex)
                    val centerA = Offset((portal.entryA.x + 0.5f) * cellW, (portal.entryA.y + 0.5f) * cellH)
                    val centerB = Offset((portal.entryB.x + 0.5f) * cellW, (portal.entryB.y + 0.5f) * cellH)

                    drawLine(
                        color = pColor.copy(alpha = 0.16f),
                        start = centerA,
                        end = centerB,
                        strokeWidth = cellMin * 0.08f,
                        pathEffect = portalDash
                    )
                    drawPortalNode(centerA, cellMin, pColor, portalStroke)
                    drawPortalNode(centerB, cellMin, pColor, portalStroke)
                }

                // 4. Draw Obstacles
                val phaseGhost = gameState.isPhaseGhostActive
                val obstacleAlpha = if (phaseGhost) 0.42f else 1.0f
                val obsFillColor = arenaTheme.obstacleColor.copy(alpha = obstacleAlpha)
                val obsBorderColor = arenaTheme.wallColor.copy(alpha = 0.45f * obstacleAlpha)
                val obsBlockSize = Size(cellW * 0.88f, cellH * 0.88f)
                val obsCorner = CornerRadius(cellMin * 0.2f, cellMin * 0.2f)
                val obsStroke = drawCache.obstacleStroke!!
                for (obs in gameState.obstacles) {
                    val topLeft = Offset(obs.x * cellW + cellW * 0.06f, obs.y * cellH + cellH * 0.06f)
                    drawRoundRect(
                        color = obsFillColor,
                        topLeft = topLeft,
                        size = obsBlockSize,
                        cornerRadius = obsCorner
                    )
                    drawRoundRect(
                        color = obsBorderColor,
                        topLeft = topLeft,
                        size = obsBlockSize,
                        cornerRadius = obsCorner,
                        style = obsStroke
                    )
                }

                // 5. Draw Food, Magnet Power-Up & Poison Skull Hazard
                val expiryStroke = drawCache.expiryStroke!!
                val goldInnerStroke = drawCache.goldInnerStroke!!
                val boneStroke = drawCache.boneStroke!!
                val toothStroke = drawCache.toothStroke!!
                val magnetArcStroke = drawCache.magnetArcStroke!!
                val magnetTipStroke = drawCache.magnetTipStroke!!
                val expirySize = Size(cellMin * 0.90f, cellMin * 0.90f)
                val diamondPath = drawCache.diamondPath

                for (food in gameState.foods) {
                    val cx = (food.position.x + 0.5f) * cellW
                    val cy = (food.position.y + 0.5f) * cellH
                    val center = Offset(cx, cy)
                    val fColor = when {
                        arenaTheme.isRetroLcd -> RETRO_LCD_INK
                        arenaTheme.isLightBoard -> lightBoardFoodColor(food.type)
                        else -> food.type.color
                    }

                    when (food.type) {
                        FoodType.POISON_SKULL -> {
                            drawPoisonSkull(
                                center = center,
                                cellMin = cellMin,
                                isRetroLcd = arenaTheme.isRetroLcd,
                                isLightBoard = arenaTheme.isLightBoard,
                                boardBg = arenaTheme.boardBgStart,
                                boneStroke = boneStroke,
                                toothStroke = toothStroke
                            )
                        }
                        FoodType.MAGNET_CORE -> {
                            drawMagnetOrb(
                                center = center,
                                cellMin = cellMin,
                                isRetroLcd = arenaTheme.isRetroLcd,
                                isLightBoard = arenaTheme.isLightBoard,
                                arcStroke = magnetArcStroke,
                                tipStroke = magnetTipStroke
                            )
                        }
                        FoodType.PHASE_GHOST, FoodType.CHRONO_SHARD -> {
                            if (!arenaTheme.isRetroLcd) {
                                drawCircle(
                                    color = fColor.copy(alpha = if (arenaTheme.isLightBoard) 0.16f else 0.25f),
                                    radius = cellMin * 0.48f,
                                    center = center
                                )
                            }
                            val r = cellMin * 0.38f
                            diamondPath.reset()
                            diamondPath.moveTo(cx, cy - r)
                            diamondPath.lineTo(cx + r, cy)
                            diamondPath.lineTo(cx, cy + r)
                            diamondPath.lineTo(cx - r, cy)
                            diamondPath.close()
                            drawPath(path = diamondPath, color = fColor)
                            if (!arenaTheme.isRetroLcd) {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.7f),
                                    radius = cellMin * 0.10f,
                                    center = Offset(cx - cellMin * 0.09f, cy - cellMin * 0.09f)
                                )
                            }
                        }
                        FoodType.GOLDEN_CORE -> {
                            if (!arenaTheme.isRetroLcd) {
                                drawCircle(
                                    color = fColor.copy(alpha = if (arenaTheme.isLightBoard) 0.18f else 0.25f),
                                    radius = cellMin * 0.48f,
                                    center = center
                                )
                            }
                            drawCircle(color = fColor, radius = cellMin * 0.36f, center = center)
                            drawCircle(
                                color = if (arenaTheme.isLightBoard) GOLD_INNER_LIGHT else Color.White,
                                radius = cellMin * 0.20f,
                                center = center,
                                style = goldInnerStroke
                            )
                        }
                        else -> {
                            if (!arenaTheme.isRetroLcd) {
                                drawCircle(
                                    color = fColor.copy(alpha = if (arenaTheme.isLightBoard) 0.16f else 0.25f),
                                    radius = cellMin * 0.48f,
                                    center = center
                                )
                            }
                            drawCircle(
                                color = fColor,
                                radius = cellMin * 0.34f,
                                center = center
                            )
                            if (!arenaTheme.isRetroLcd) {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.7f),
                                    radius = cellMin * 0.10f,
                                    center = Offset(cx - cellMin * 0.09f, cy - cellMin * 0.09f)
                                )
                            }
                        }
                    }

                    if (food.expiresAtTick != null) {
                        val rem = food.remainingFraction(gameState.currentTick)
                        val arcColor = when {
                            food.type == FoodType.POISON_SKULL && !arenaTheme.isRetroLcd ->
                                if (arenaTheme.isLightBoard) LIGHT_BOARD_HAZARD.copy(alpha = 0.90f) else DARK_BOARD_HAZARD.copy(alpha = 0.88f)
                            arenaTheme.isLightBoard -> LIGHT_EXPIRY_RING.copy(alpha = 0.78f)
                            else -> Color.White.copy(alpha = 0.85f)
                        }
                        drawArc(
                            color = arcColor,
                            startAngle = -90f,
                            sweepAngle = 360f * rem,
                            useCenter = false,
                            topLeft = Offset(cx - cellMin * 0.45f, cy - cellMin * 0.45f),
                            size = expirySize,
                            style = expiryStroke
                        )
                    }
                }

                // 6. Draw Particle Bursts
                val burstStroke = drawCache.burstStroke!!
                for (burst in gameState.recentBursts) {
                    val age = (gameState.currentTick - burst.createdAtTick).coerceAtLeast(0)
                    val progress = (age.toFloat() / 6f).coerceIn(0f, 1f)
                    val center = Offset((burst.gridX + 0.5f) * cellW, (burst.gridY + 0.5f) * cellH)
                    drawCircle(
                        color = burst.color.copy(alpha = (1f - progress) * 0.65f),
                        radius = cellMin * (0.35f + progress * 0.85f),
                        center = center,
                        style = burstStroke
                    )
                }

                // 7. Compute VSYNC-exact sub-tick interpolation (read ONLY in draw phase)
                val snake = gameState.snake
                val prevSnake = gameState.previousSnake
                val snakeSize = snake.size
                val interp = if (smoothMovement && isRunning) {
                    val nowNanos = frameTimeNanos.longValue
                    val elapsedNanos = nowNanos - tickClock.tickStartNanos
                    val intervalNanos = tickClock.tickIntervalNanos.coerceAtLeast(1L)
                    (elapsedNanos.toFloat() / intervalNanos.toFloat()).coerceIn(0f, 1f)
                } else {
                    1f
                }
                val snakeAlpha = if (phaseGhost) 0.62f else 1.0f

                drawCache.ensureCoordCapacity(snakeSize)
                val drawXs = drawCache.drawXs
                val drawYs = drawCache.drawYs
                for (i in 0 until snakeSize) {
                    val currPt = snake[i]
                    val prevPt = if (i < prevSnake.size) prevSnake[i] else currPt
                    if (currPt.manhattanTo(prevPt) <= 1) {
                        drawXs[i] = prevPt.x + (currPt.x - prevPt.x) * interp
                        drawYs[i] = prevPt.y + (currPt.y - prevPt.y) * interp
                    } else {
                        drawXs[i] = currPt.x.toFloat()
                        drawYs[i] = currPt.y.toFloat()
                    }
                }

                // Draw active Flux Magnet field around snake head
                if (gameState.isMagnetActive && snakeSize > 0) {
                    val headCenter = Offset((drawXs[0] + 0.5f) * cellW, (drawYs[0] + 0.5f) * cellH)
                    val magnetColor = when {
                        arenaTheme.isRetroLcd -> RETRO_LCD_INK
                        arenaTheme.isLightBoard -> LIGHT_MAGNET
                        else -> DARK_MAGNET
                    }
                    drawCircle(
                        color = magnetColor.copy(alpha = if (arenaTheme.isLightBoard) 0.28f else 0.22f),
                        radius = cellMin * 3.8f,
                        center = headCenter,
                        style = drawCache.magnetFieldStroke!!
                    )
                    drawCircle(
                        color = magnetColor.copy(alpha = 0.50f),
                        radius = cellMin * 0.74f,
                        center = headCenter,
                        style = drawCache.magnetRingStroke!!
                    )
                }

                // Draw articulated corner joints using zero-allocation primitive arrays
                if (snakeSize >= 2) {
                    val inset = 0.10f
                    val jointCornerR = if (arenaTheme.isRetroLcd) cellMin * 0.08f else cellMin * 0.28f
                    val jointCorner = CornerRadius(jointCornerR, jointCornerR)
                    val denom = (snakeSize - 1).coerceAtLeast(1).toFloat()
                    for (i in (snakeSize - 2) downTo 0) {
                        val currA = snake[i]
                        val currB = snake[i + 1]
                        if (currA.manhattanTo(currB) == 1) {
                            val c1x = drawXs[i]
                            val c1y = drawYs[i]
                            val c2x = drawXs[i + 1]
                            val c2y = drawYs[i + 1]
                            val pivotX = currB.x.toFloat()
                            val pivotY = currB.y.toFloat()
                            val t = (i + 0.5f) / denom
                            val jointColor = if (arenaTheme.isRetroLcd) {
                                RETRO_LCD_INK
                            } else {
                                lerp(skin.bodyStartColor, skin.bodyEndColor, t)
                            }.copy(alpha = snakeAlpha)

                            if (abs(c1x - pivotX) + abs(c1y - pivotY) <= 1.05f) {
                                val minXA = min(c1x, pivotX) + inset
                                val minYA = min(c1y, pivotY) + inset
                                val maxXA = max(c1x, pivotX) + 1f - inset
                                val maxYA = max(c1y, pivotY) + 1f - inset
                                drawRoundRect(
                                    color = jointColor,
                                    topLeft = Offset(minXA * cellW, minYA * cellH),
                                    size = Size((maxXA - minXA) * cellW, (maxYA - minYA) * cellH),
                                    cornerRadius = jointCorner
                                )
                            }

                            if (abs(c2x - pivotX) + abs(c2y - pivotY) <= 1.05f) {
                                val minXB = min(c2x, pivotX) + inset
                                val minYB = min(c2y, pivotY) + inset
                                val maxXB = max(c2x, pivotX) + 1f - inset
                                val maxYB = max(c2y, pivotY) + 1f - inset
                                drawRoundRect(
                                    color = jointColor,
                                    topLeft = Offset(minXB * cellW, minYB * cellH),
                                    size = Size((maxXB - minXB) * cellW, (maxYB - minYB) * cellH),
                                    cornerRadius = jointCorner
                                )
                            }
                        }
                    }
                }

                val segCornerR = if (arenaTheme.isRetroLcd) cellMin * 0.08f else cellMin * 0.32f
                val segCorner = CornerRadius(segCornerR, segCornerR)
                val segDenom = (snakeSize - 1).coerceAtLeast(1).toFloat()
                for (i in (snakeSize - 1) downTo 0) {
                    val drawX = drawXs[i]
                    val drawY = drawYs[i]
                    val isHead = (i == 0)
                    val isTail = (i == snakeSize - 1 && snakeSize > 2)
                    val t = if (snakeSize <= 1) 0f else i.toFloat() / segDenom

                    val segColor = when {
                        arenaTheme.isRetroLcd -> RETRO_LCD_INK
                        isHead -> skin.headColor
                        else -> lerp(skin.bodyStartColor, skin.bodyEndColor, t)
                    }.copy(alpha = snakeAlpha)

                    val insetRatio = when {
                        isHead -> 0.04f
                        isTail -> 0.15f
                        else -> 0.09f
                    }
                    val segLeft = (drawX + insetRatio) * cellW
                    val segTop = (drawY + insetRatio) * cellH
                    val segW = cellW * (1f - insetRatio * 2f)
                    val segH = cellH * (1f - insetRatio * 2f)

                    if (isHead && !arenaTheme.isRetroLcd) {
                        val glowAlpha = if (arenaTheme.isLightBoard) 0.14f else 0.25f
                        drawCircle(
                            color = skin.glowColor.copy(alpha = glowAlpha * snakeAlpha),
                            radius = cellMin * 0.58f,
                            center = Offset((drawX + 0.5f) * cellW, (drawY + 0.5f) * cellH)
                        )
                    }

                    drawRoundRect(
                        color = segColor,
                        topLeft = Offset(segLeft, segTop),
                        size = Size(segW, segH),
                        cornerRadius = segCorner
                    )

                    if (isHead) {
                        drawSerpentEyes(
                            headX = drawX,
                            headY = drawY,
                            cellW = cellW,
                            cellH = cellH,
                            cellMin = cellMin,
                            direction = gameState.direction,
                            eyeColor = if (arenaTheme.isRetroLcd) arenaTheme.boardBgStart else skin.eyeColor
                        )
                    }
                }

                // 8. Draw Outer Arena Containment / Wrap Border (cached Stroke)
                drawRoundRect(
                    color = arenaTheme.wallColor,
                    cornerRadius = cornerBoard,
                    size = size,
                    style = if (gameState.mode.wrapsWalls) {
                        drawCache.borderStrokeWrap!!
                    } else {
                        drawCache.borderStrokeSolid!!
                    }
                )
            }
        }
    }
}

private fun lightBoardFoodColor(type: FoodType): Color = when (type) {
    FoodType.CYBER_APPLE -> Color(0xFFD91E48)
    FoodType.GOLDEN_CORE -> Color(0xFFD97706)
    FoodType.CHRONO_SHARD -> Color(0xFF0284C7)
    FoodType.PHASE_GHOST -> Color(0xFF7C3AED)
    FoodType.SCORE_OVERDRIVE -> Color(0xFF059669)
    FoodType.MAGNET_CORE -> Color(0xFF0284C7)
    FoodType.SHRINK_CAPSULE -> Color(0xFFEA580C)
    FoodType.POISON_SKULL -> LIGHT_BOARD_SKULL
}

private fun DrawScope.drawPoisonSkull(
    center: Offset,
    cellMin: Float,
    isRetroLcd: Boolean,
    isLightBoard: Boolean,
    boardBg: Color,
    boneStroke: Stroke,
    toothStroke: Stroke
) {
    val skullColor = when {
        isRetroLcd -> RETRO_LCD_INK
        isLightBoard -> LIGHT_BOARD_SKULL
        else -> DARK_BOARD_SKULL
    }
    val hazardGlow = when {
        isRetroLcd -> RETRO_LCD_SKULL_GLOW
        isLightBoard -> LIGHT_BOARD_HAZARD
        else -> DARK_BOARD_HAZARD
    }
    val socketColor = when {
        isRetroLcd -> boardBg
        isLightBoard -> LIGHT_BOARD_SOCKET
        else -> DARK_BOARD_SOCKET
    }

    if (!isRetroLcd) {
        drawCircle(
            color = hazardGlow.copy(alpha = if (isLightBoard) 0.16f else 0.26f),
            radius = cellMin * 0.48f,
            center = center
        )
    }

    val boneSpan = cellMin * 0.34f
    val boneColor = if (isRetroLcd) skullColor else hazardGlow
    drawLine(
        color = boneColor,
        start = Offset(center.x - boneSpan, center.y - boneSpan),
        end = Offset(center.x + boneSpan, center.y + boneSpan),
        strokeWidth = boneStroke.width,
        cap = StrokeCap.Round
    )
    drawLine(
        color = boneColor,
        start = Offset(center.x + boneSpan, center.y - boneSpan),
        end = Offset(center.x - boneSpan, center.y + boneSpan),
        strokeWidth = boneStroke.width,
        cap = StrokeCap.Round
    )

    drawCircle(
        color = skullColor,
        radius = cellMin * 0.27f,
        center = Offset(center.x, center.y - cellMin * 0.05f)
    )

    val jawW = cellMin * 0.30f
    val jawH = cellMin * 0.20f
    drawRoundRect(
        color = skullColor,
        topLeft = Offset(center.x - jawW / 2f, center.y + cellMin * 0.06f),
        size = Size(jawW, jawH),
        cornerRadius = CornerRadius(cellMin * 0.06f, cellMin * 0.06f)
    )

    val eyeOffsetX = cellMin * 0.10f
    val eyeY = center.y - cellMin * 0.06f
    val eyeR = (cellMin * 0.065f).coerceAtLeast(1.5f)
    drawCircle(color = socketColor, radius = eyeR, center = Offset(center.x - eyeOffsetX, eyeY))
    drawCircle(color = socketColor, radius = eyeR, center = Offset(center.x + eyeOffsetX, eyeY))

    if (!isRetroLcd) {
        drawCircle(color = hazardGlow, radius = eyeR * 0.48f, center = Offset(center.x - eyeOffsetX, eyeY))
        drawCircle(color = hazardGlow, radius = eyeR * 0.48f, center = Offset(center.x + eyeOffsetX, eyeY))
    }

    for (dxFactor in TOOTH_OFFSETS) {
        val tx = center.x + cellMin * dxFactor
        drawLine(
            color = socketColor,
            start = Offset(tx, center.y + cellMin * 0.12f),
            end = Offset(tx, center.y + cellMin * 0.24f),
            strokeWidth = toothStroke.width
        )
    }
}

private fun DrawScope.drawMagnetOrb(
    center: Offset,
    cellMin: Float,
    isRetroLcd: Boolean,
    isLightBoard: Boolean,
    arcStroke: Stroke,
    tipStroke: Stroke
) {
    val fieldColor = when {
        isRetroLcd -> RETRO_LCD_INK
        isLightBoard -> LIGHT_MAGNET
        else -> DARK_MAGNET
    }
    val archColor = when {
        isRetroLcd -> RETRO_LCD_INK
        isLightBoard -> LIGHT_MAGNET_ARCH
        else -> LIGHT_MAGNET
    }
    val poleRed = when {
        isRetroLcd -> RETRO_LCD_INK
        isLightBoard -> LIGHT_MAGNET_POLE
        else -> DARK_MAGNET_POLE
    }
    val poleTip = if (isLightBoard) LIGHT_MAGNET_TIP else Color.White

    if (!isRetroLcd) {
        drawCircle(
            color = fieldColor.copy(alpha = if (isLightBoard) 0.16f else 0.26f),
            radius = cellMin * 0.48f,
            center = center
        )
    }

    val uRadius = cellMin * 0.22f
    val strokeW = arcStroke.width
    val archCenterY = center.y + cellMin * 0.02f

    drawArc(
        color = archColor,
        startAngle = 0f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(center.x - uRadius, archCenterY - uRadius),
        size = Size(uRadius * 2f, uRadius * 2f),
        style = arcStroke
    )

    val armTopY = center.y - cellMin * 0.20f
    drawLine(
        color = poleRed,
        start = Offset(center.x - uRadius, armTopY),
        end = Offset(center.x - uRadius, archCenterY),
        strokeWidth = strokeW,
        cap = StrokeCap.Butt
    )
    drawLine(
        color = fieldColor,
        start = Offset(center.x + uRadius, armTopY),
        end = Offset(center.x + uRadius, archCenterY),
        strokeWidth = strokeW,
        cap = StrokeCap.Butt
    )

    if (!isRetroLcd) {
        val tipHeight = cellMin * 0.07f
        drawLine(
            color = poleTip,
            start = Offset(center.x - uRadius, armTopY),
            end = Offset(center.x - uRadius, armTopY + tipHeight),
            strokeWidth = tipStroke.width,
            cap = StrokeCap.Square
        )
        drawLine(
            color = poleTip,
            start = Offset(center.x + uRadius, armTopY),
            end = Offset(center.x + uRadius, armTopY + tipHeight),
            strokeWidth = tipStroke.width,
            cap = StrokeCap.Square
        )
    }
}

private fun DrawScope.drawPortalNode(
    center: Offset,
    cellMin: Float,
    color: Color,
    stroke: Stroke
) {
    drawCircle(
        color = color.copy(alpha = 0.22f),
        radius = cellMin * 0.46f,
        center = center
    )
    drawCircle(
        color = color,
        radius = cellMin * 0.36f,
        center = center,
        style = stroke
    )
    drawCircle(
        color = Color.White,
        radius = cellMin * 0.14f,
        center = center
    )
}

private fun DrawScope.drawSerpentEyes(
    headX: Float,
    headY: Float,
    cellW: Float,
    cellH: Float,
    cellMin: Float,
    direction: Direction,
    eyeColor: Color
) {
    val cx = (headX + 0.5f) * cellW
    val cy = (headY + 0.5f) * cellH
    val fwd = cellMin * 0.16f
    val side = cellMin * 0.18f
    val eyeRadius = (cellMin * 0.09f).coerceAtLeast(2f)

    val (eye1, eye2) = when (direction) {
        Direction.RIGHT -> Offset(cx + fwd, cy - side) to Offset(cx + fwd, cy + side)
        Direction.LEFT -> Offset(cx - fwd, cy - side) to Offset(cx - fwd, cy + side)
        Direction.UP -> Offset(cx - side, cy - fwd) to Offset(cx + side, cy - fwd)
        Direction.DOWN -> Offset(cx - side, cy + fwd) to Offset(cx + side, cy + fwd)
    }

    drawCircle(color = eyeColor, radius = eyeRadius, center = eye1)
    drawCircle(color = eyeColor, radius = eyeRadius, center = eye2)
}
