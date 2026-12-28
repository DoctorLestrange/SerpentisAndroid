package com.doctorlestrange.serpentis.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.doctorlestrange.serpentis.model.ArenaTheme
import com.doctorlestrange.serpentis.model.Direction
import com.doctorlestrange.serpentis.model.FoodType
import com.doctorlestrange.serpentis.model.GameState
import com.doctorlestrange.serpentis.model.GameStatus
import com.doctorlestrange.serpentis.model.GridPoint
import com.doctorlestrange.serpentis.model.PortalPair
import com.doctorlestrange.serpentis.model.SnakeSkin
import com.doctorlestrange.serpentis.ui.TickClock
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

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
 * Single-pass aspect-ratio fitter that avoids BoxWithConstraints / SubcomposeLayout overhead.
 */
private fun Modifier.aspectFit(aspectRatio: Float): Modifier = this.layout { measurable, constraints ->
    if (!constraints.hasBoundedWidth || !constraints.hasBoundedHeight ||
        constraints.maxWidth <= 0 || constraints.maxHeight <= 0 ||
        !aspectRatio.isFinite() || aspectRatio <= 0f
    ) {
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    } else {
        val maxW = constraints.maxWidth
        val maxH = constraints.maxHeight
        val widthFromHeight = (maxH * aspectRatio).toInt()
        val (targetW, targetH) = if (widthFromHeight <= maxW) {
            widthFromHeight to maxH
        } else {
            maxW to (maxW / aspectRatio).toInt()
        }
        val placeable = measurable.measure(
            Constraints.fixed(targetW.coerceAtLeast(1), targetH.coerceAtLeast(1))
        )
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
}

/**
 * Caches both the entire static arena layer (background gradient, grid/LCD cells, portal tethers,
 * portal rings, obstacles, and outer border) into one offscreen ImageBitmap AND reusable dynamic
 * draw objects (Path, Stroke, FloatArray) so budget GPUs render at full native Hz with minimal overdraw.
 */
private class BoardDrawCache {
    // Offscreen static layer cache
    private val offscreenScope = CanvasDrawScope()
    private var staticBitmap: ImageBitmap? = null
    private var staticW = -1
    private var staticH = -1
    private var staticCols = -1
    private var staticRows = -1
    private var staticTheme: ArenaTheme? = null
    private var staticShowGrid = false
    private var staticWraps = false
    private var staticPhaseGhost = false
    private var staticObstaclesRef: Set<GridPoint>? = null
    private var staticPortalsRef: List<PortalPair>? = null

    // Metric-dependent cached draw objects
    var cachedCellMin = -1f
    var portalDashEffect: PathEffect? = null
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
    val magnetDashPath = Path()
    var drawXs = FloatArray(32)
    var drawYs = FloatArray(32)
    var wrapOutXs = FloatArray(32)
    var wrapOutYs = FloatArray(32)
    var wrapDirs = IntArray(32)
    var segScales = FloatArray(32)
    var segAlphas = FloatArray(32)

    fun ensureCellMetrics(cellMin: Float) {
        if (cachedCellMin == cellMin) return
        cachedCellMin = cellMin

        val portalDash = PathEffect.dashPathEffect(floatArrayOf(cellMin * 0.3f, cellMin * 0.3f))
        val wrapDash = PathEffect.dashPathEffect(floatArrayOf(cellMin * 0.45f, cellMin * 0.28f), 0f)
        val borderWidth = (cellMin * 0.11f).coerceAtLeast(3f)
        val magnetStrokeW = (cellMin * 0.11f).coerceAtLeast(2f)

        portalDashEffect = portalDash
        obstacleStroke = Stroke(width = cellMin * 0.06f)
        burstStroke = Stroke(width = cellMin * 0.08f)
        portalStroke = Stroke(width = cellMin * 0.09f)
        expiryStroke = Stroke(width = cellMin * 0.07f, cap = StrokeCap.Round)
        magnetFieldStroke = Stroke(width = (cellMin * 0.06f).coerceAtLeast(1.5f), cap = StrokeCap.Round)
        magnetRingStroke = Stroke(width = (cellMin * 0.07f).coerceAtLeast(1.5f))
        borderStrokeSolid = Stroke(width = borderWidth)
        borderStrokeWrap = Stroke(width = borderWidth, pathEffect = wrapDash)
        goldInnerStroke = Stroke(width = cellMin * 0.06f)
        boneStroke = Stroke(width = (cellMin * 0.08f).coerceAtLeast(1.5f), cap = StrokeCap.Round)
        toothStroke = Stroke(width = (cellMin * 0.035f).coerceAtLeast(1f))
        magnetArcStroke = Stroke(width = magnetStrokeW, cap = StrokeCap.Butt)
        magnetTipStroke = Stroke(width = magnetStrokeW, cap = StrokeCap.Square)

        // Pre-build 12-segment dashed magnet ring centered at (0, 0) to avoid CPU dash tessellation every frame
        magnetDashPath.reset()
        val r = cellMin * 3.8f
        val rect = Rect(-r, -r, r, r)
        for (i in 0 until 12) {
            magnetDashPath.addArc(rect, i * 30f, 18f)
        }
    }

    fun ensureStaticLayer(
        widthPx: Int,
        heightPx: Int,
        cols: Int,
        rows: Int,
        arenaTheme: ArenaTheme,
        showGridLines: Boolean,
        wrapsWalls: Boolean,
        phaseGhost: Boolean,
        obstacles: Set<GridPoint>,
        portals: List<PortalPair>,
        density: Density,
        layoutDirection: LayoutDirection
    ): ImageBitmap? {
        val existing = staticBitmap
        if (existing != null &&
            staticW == widthPx &&
            staticH == heightPx &&
            staticCols == cols &&
            staticRows == rows &&
            staticTheme == arenaTheme &&
            staticShowGrid == showGridLines &&
            staticWraps == wrapsWalls &&
            staticPhaseGhost == phaseGhost &&
            staticObstaclesRef === obstacles &&
            staticPortalsRef === portals
        ) {
            return existing
        }

        return runCatching {
            val bitmap = if (existing != null && staticW == widthPx && staticH == heightPx) {
                existing
            } else {
                ImageBitmap(widthPx, heightPx, ImageBitmapConfig.Argb8888)
            }
            val canvas = ComposeCanvas(bitmap)
            // Clear existing bitmap cleanly if reused
            if (bitmap === existing) {
                canvas.drawRect(
                    left = 0f,
                    top = 0f,
                    right = widthPx.toFloat(),
                    bottom = heightPx.toFloat(),
                    paint = CLEAR_PAINT
                )
            }

            offscreenScope.draw(
                density = density,
                layoutDirection = layoutDirection,
                canvas = canvas,
                size = Size(widthPx.toFloat(), heightPx.toFloat())
            ) {
                drawStaticBoardLayer(
                    cols = cols,
                    rows = rows,
                    arenaTheme = arenaTheme,
                    showGridLines = showGridLines,
                    wrapsWalls = wrapsWalls,
                    phaseGhost = phaseGhost,
                    obstacles = obstacles,
                    portals = portals,
                    cache = this@BoardDrawCache
                )
            }

            staticBitmap = bitmap
            staticW = widthPx
            staticH = heightPx
            staticCols = cols
            staticRows = rows
            staticTheme = arenaTheme
            staticShowGrid = showGridLines
            staticWraps = wrapsWalls
            staticPhaseGhost = phaseGhost
            staticObstaclesRef = obstacles
            staticPortalsRef = portals
            bitmap
        }.getOrNull()
    }

    fun ensureCoordCapacity(size: Int) {
        if (drawXs.size < size) {
            val newCap = max(size, drawXs.size * 2)
            drawXs = FloatArray(newCap)
            drawYs = FloatArray(newCap)
            wrapOutXs = FloatArray(newCap)
            wrapOutYs = FloatArray(newCap)
            wrapDirs = IntArray(newCap)
            segScales = FloatArray(newCap)
            segAlphas = FloatArray(newCap)
        }
    }

    private companion object {
        val CLEAR_PAINT = androidx.compose.ui.graphics.Paint().apply {
            blendMode = androidx.compose.ui.graphics.BlendMode.Clear
        }
    }
}

private fun DrawScope.drawStaticBoardLayer(
    cols: Int,
    rows: Int,
    arenaTheme: ArenaTheme,
    showGridLines: Boolean,
    wrapsWalls: Boolean,
    phaseGhost: Boolean,
    obstacles: Set<GridPoint>,
    portals: List<PortalPair>,
    cache: BoardDrawCache
) {
    val cellW = size.width / cols
    val cellH = size.height / rows
    val cellMin = min(cellW, cellH)
    if (cellMin <= 0f) return
    val cornerBoard = CornerRadius(cellMin * 0.45f, cellMin * 0.45f)

    // 1. Background gradient
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(arenaTheme.boardBgStart, arenaTheme.boardBgEnd),
            startY = 0f,
            endY = size.height
        ),
        cornerRadius = cornerBoard,
        size = size
    )

    // 2. Grid lines or Retro LCD pixel cells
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

    // 3. Portals & dashed tether lines
    val portalStroke = cache.portalStroke!!
    val portalDash = cache.portalDashEffect
    for (portal in portals) {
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

    // 4. Obstacles
    val obstacleAlpha = if (phaseGhost) 0.42f else 1.0f
    val obsFillColor = arenaTheme.obstacleColor.copy(alpha = obstacleAlpha)
    val obsBorderColor = arenaTheme.wallColor.copy(alpha = 0.45f * obstacleAlpha)
    val obsBlockSize = Size(cellW * 0.88f, cellH * 0.88f)
    val obsCorner = CornerRadius(cellMin * 0.2f, cellMin * 0.2f)
    val obsStroke = cache.obstacleStroke!!
    for (obs in obstacles) {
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

    // 5. Outer Arena Containment / Wrap Border
    drawRoundRect(
        color = arenaTheme.wallColor,
        cornerRadius = cornerBoard,
        size = size,
        style = if (wrapsWalls) cache.borderStrokeWrap!! else cache.borderStrokeSolid!!
    )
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
        val canvasModifier = if (fullAreaGrid) {
            Modifier
                .fillMaxSize()
                .padding(2.dp)
                .testTag("snake_board_canvas")
        } else {
            Modifier
                .padding(4.dp)
                .aspectFit(aspectRatio)
                .testTag("snake_board_canvas")
        }

        Canvas(modifier = canvasModifier) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val cols = gameState.boardWidth.coerceAtLeast(1)
            val rows = gameState.boardHeight.coerceAtLeast(1)
            val cellW = size.width / cols
            val cellH = size.height / rows
            val cellMin = min(cellW, cellH)
            if (cellMin <= 0f) return@Canvas

            drawCache.ensureCellMetrics(cellMin)
            val phaseGhost = gameState.isPhaseGhostActive
            // Only rebuild the cached static layer for Phase Ghost when obstacles exist on the board
            val effectivePhaseGhost = phaseGhost && gameState.obstacles.isNotEmpty()

            // 1. Blit cached static arena layer in ONE GPU texture draw (or fallback directly on low-mem failure)
            val wPx = size.width.roundToInt().coerceAtLeast(1)
            val hPx = size.height.roundToInt().coerceAtLeast(1)
            val cachedLayer = drawCache.ensureStaticLayer(
                widthPx = wPx,
                heightPx = hPx,
                cols = cols,
                rows = rows,
                arenaTheme = arenaTheme,
                showGridLines = showGridLines,
                wrapsWalls = gameState.mode.wrapsWalls,
                phaseGhost = effectivePhaseGhost,
                obstacles = gameState.obstacles,
                portals = gameState.portals,
                density = this,
                layoutDirection = layoutDirection
            )
            if (cachedLayer != null) {
                drawImage(
                    image = cachedLayer,
                    dstSize = IntSize(wPx, hPx)
                )
            } else {
                drawStaticBoardLayer(
                    cols = cols,
                    rows = rows,
                    arenaTheme = arenaTheme,
                    showGridLines = showGridLines,
                    wrapsWalls = gameState.mode.wrapsWalls,
                    phaseGhost = effectivePhaseGhost,
                    obstacles = gameState.obstacles,
                    portals = gameState.portals,
                    cache = drawCache
                )
            }

            // 2. Draw Food, Magnet Power-Up & Poison Skull Hazard
            val expiryStroke = drawCache.expiryStroke!!
            val goldInnerStroke = drawCache.goldInnerStroke!!
            val boneStroke = drawCache.boneStroke!!
            val toothStroke = drawCache.toothStroke!!
            val magnetArcStroke = drawCache.magnetArcStroke!!
            val magnetTipStroke = drawCache.magnetTipStroke!!
            val expirySize = Size(cellMin * 0.90f, cellMin * 0.90f)
            val diamondPath = drawCache.diamondPath

            val foods = gameState.foods
            for (fIdx in 0 until foods.size) {
                val food = foods[fIdx]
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

            // 3. Draw Particle Bursts
            val bursts = gameState.recentBursts
            if (bursts.isNotEmpty()) {
                val burstStroke = drawCache.burstStroke!!
                for (bIdx in 0 until bursts.size) {
                    val burst = bursts[bIdx]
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
            }

            // 4. Compute VSYNC-exact sub-tick interpolation (read ONLY in draw phase)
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
            val wrapOutXs = drawCache.wrapOutXs
            val wrapOutYs = drawCache.wrapOutYs
            val wrapDirs = drawCache.wrapDirs
            val segScales = drawCache.segScales
            val segAlphas = drawCache.segAlphas
            var hasEdgeWrap = false
            for (i in 0 until snakeSize) {
                val currPt = snake[i]
                val prevPt = if (i < prevSnake.size) prevSnake[i] else currPt
                val dist = currPt.manhattanTo(prevPt)
                if (dist <= 1) {
                    wrapDirs[i] = 0
                    segScales[i] = 1f
                    segAlphas[i] = 1f
                    drawXs[i] = prevPt.x + (currPt.x - prevPt.x) * interp
                    drawYs[i] = prevPt.y + (currPt.y - prevPt.y) * interp
                } else if (interp < 1f) {
                    val edgeWrap = detectEdgeWrap(prevPt, currPt, cols, rows)
                    if (edgeWrap != 0) {
                        hasEdgeWrap = true
                        wrapDirs[i] = edgeWrap
                        segScales[i] = 1f
                        segAlphas[i] = 1f
                        when (edgeWrap) {
                            1 -> { // RIGHT edge -> LEFT edge
                                wrapOutXs[i] = prevPt.x + interp
                                wrapOutYs[i] = prevPt.y.toFloat()
                                drawXs[i] = -1f + interp
                                drawYs[i] = currPt.y.toFloat()
                            }
                            2 -> { // LEFT edge -> RIGHT edge
                                wrapOutXs[i] = prevPt.x - interp
                                wrapOutYs[i] = prevPt.y.toFloat()
                                drawXs[i] = cols - interp
                                drawYs[i] = currPt.y.toFloat()
                            }
                            3 -> { // BOTTOM edge -> TOP edge
                                wrapOutXs[i] = prevPt.x.toFloat()
                                wrapOutYs[i] = prevPt.y + interp
                                drawXs[i] = currPt.x.toFloat()
                                drawYs[i] = -1f + interp
                            }
                            else -> { // TOP edge -> BOTTOM edge
                                wrapOutXs[i] = prevPt.x.toFloat()
                                wrapOutYs[i] = prevPt.y - interp
                                drawXs[i] = currPt.x.toFloat()
                                drawYs[i] = rows - interp
                            }
                        }
                    } else {
                        // Portal warp: shrink/fade into entry portal (0..0.5), emerge from exit portal (0.5..1.0)
                        wrapDirs[i] = 0
                        if (interp < 0.5f) {
                            val p = interp * 2f
                            drawXs[i] = prevPt.x.toFloat()
                            drawYs[i] = prevPt.y.toFloat()
                            segScales[i] = 1f - p * 0.65f
                            segAlphas[i] = 1f - p * 0.72f
                        } else {
                            val p = (interp - 0.5f) * 2f
                            drawXs[i] = currPt.x.toFloat()
                            drawYs[i] = currPt.y.toFloat()
                            segScales[i] = 0.35f + p * 0.65f
                            segAlphas[i] = 0.28f + p * 0.72f
                        }
                    }
                } else {
                    wrapDirs[i] = 0
                    segScales[i] = 1f
                    segAlphas[i] = 1f
                    drawXs[i] = currPt.x.toFloat()
                    drawYs[i] = currPt.y.toFloat()
                }
            }

            // 5. Draw active Flux Magnet field using pre-built cached Path (zero dash tessellation)
            if (gameState.isMagnetActive && snakeSize > 0) {
                val headCenterX = (drawXs[0] + 0.5f) * cellW
                val headCenterY = (drawYs[0] + 0.5f) * cellH
                val magnetColor = when {
                    arenaTheme.isRetroLcd -> RETRO_LCD_INK
                    arenaTheme.isLightBoard -> LIGHT_MAGNET
                    else -> DARK_MAGNET
                }
                translate(left = headCenterX, top = headCenterY) {
                    drawPath(
                        path = drawCache.magnetDashPath,
                        color = magnetColor.copy(alpha = if (arenaTheme.isLightBoard) 0.28f else 0.22f),
                        style = drawCache.magnetFieldStroke!!
                    )
                }
                drawCircle(
                    color = magnetColor.copy(alpha = 0.50f),
                    radius = cellMin * 0.74f,
                    center = Offset(headCenterX, headCenterY),
                    style = drawCache.magnetRingStroke!!
                )
            }

            // 6 & 7. Draw articulated joints + snake segments (clip to board bounds only on edge-wrapping frames)
            val renderSnake: DrawScope.() -> Unit = {
                if (snakeSize >= 2) {
                    val inset = 0.10f
                    val jointCornerR = if (arenaTheme.isRetroLcd) cellMin * 0.08f else cellMin * 0.28f
                    val jointCorner = CornerRadius(jointCornerR, jointCornerR)
                    val denom = (snakeSize - 1).coerceAtLeast(1).toFloat()
                    for (i in (snakeSize - 2) downTo 0) {
                        val currA = snake[i]
                        val currB = snake[i + 1]
                        val t = (i + 0.5f) / denom
                        val jointBaseColor = if (arenaTheme.isRetroLcd) {
                            RETRO_LCD_INK
                        } else {
                            lerp(skin.bodyStartColor, skin.bodyEndColor, t)
                        }
                        val jointColor = jointBaseColor.copy(alpha = snakeAlpha * min(segAlphas[i], segAlphas[i + 1]))

                        val wrapA = wrapDirs[i]
                        val wrapB = wrapDirs[i + 1]
                        if (wrapA == 0 && wrapB == 0 && currA.manhattanTo(currB) == 1 &&
                            segScales[i] > 0.99f && segScales[i + 1] > 0.99f
                        ) {
                            val c1x = drawXs[i]
                            val c1y = drawYs[i]
                            val c2x = drawXs[i + 1]
                            val c2y = drawYs[i + 1]
                            val isCollinear = abs(c1x - c2x) < 0.005f || abs(c1y - c2y) < 0.005f
                            if (isCollinear) {
                                if (abs(c1x - c2x) + abs(c1y - c2y) <= 1.05f) {
                                    val minX = min(c1x, c2x) + inset
                                    val minY = min(c1y, c2y) + inset
                                    val maxX = max(c1x, c2x) + 1f - inset
                                    val maxY = max(c1y, c2y) + 1f - inset
                                    drawRoundRect(
                                        color = jointColor,
                                        topLeft = Offset(minX * cellW, minY * cellH),
                                        size = Size((maxX - minX) * cellW, (maxY - minY) * cellH),
                                        cornerRadius = jointCorner
                                    )
                                }
                            } else {
                                val pivotX = currB.x.toFloat()
                                val pivotY = currB.y.toFloat()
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
                        } else if (wrapA != 0 && wrapB == 0) {
                            // Bridge segment i's outgoing edge copy to trailing segment i+1 cleanly
                            val ox = wrapOutXs[i]
                            val oy = wrapOutYs[i]
                            val c2x = drawXs[i + 1]
                            val c2y = drawYs[i + 1]
                            if (abs(ox - c2x) + abs(oy - c2y) <= 1.15f) {
                                val minX = min(ox, c2x) + inset
                                val minY = min(oy, c2y) + inset
                                val maxX = max(ox, c2x) + 1f - inset
                                val maxY = max(oy, c2y) + 1f - inset
                                drawRoundRect(
                                    color = jointColor,
                                    topLeft = Offset(minX * cellW, minY * cellH),
                                    size = Size((maxX - minX) * cellW, (maxY - minY) * cellH),
                                    cornerRadius = jointCorner
                                )
                            }
                        } else if (wrapA == 0 && wrapB != 0) {
                            // Bridge leading segment i cleanly to segment i+1's incoming edge copy
                            val c1x = drawXs[i]
                            val c1y = drawYs[i]
                            val ix = drawXs[i + 1]
                            val iy = drawYs[i + 1]
                            if (abs(c1x - ix) + abs(c1y - iy) <= 1.15f) {
                                val minX = min(c1x, ix) + inset
                                val minY = min(c1y, iy) + inset
                                val maxX = max(c1x, ix) + 1f - inset
                                val maxY = max(c1y, iy) + 1f - inset
                                drawRoundRect(
                                    color = jointColor,
                                    topLeft = Offset(minX * cellW, minY * cellH),
                                    size = Size((maxX - minX) * cellW, (maxY - minY) * cellH),
                                    cornerRadius = jointCorner
                                )
                            }
                        }
                    }
                }

                val segCornerR = if (arenaTheme.isRetroLcd) cellMin * 0.08f else cellMin * 0.32f
                val segCorner = CornerRadius(segCornerR, segCornerR)
                val segDenom = (snakeSize - 1).coerceAtLeast(1).toFloat()
                val eyeColor = if (arenaTheme.isRetroLcd) arenaTheme.boardBgStart else skin.eyeColor
                for (i in (snakeSize - 1) downTo 0) {
                    val isHead = (i == 0)
                    val isTail = (i == snakeSize - 1 && snakeSize > 2)
                    val t = if (snakeSize <= 1) 0f else i.toFloat() / segDenom
                    val scale = segScales[i]
                    val localAlpha = snakeAlpha * segAlphas[i]

                    val segColor = when {
                        arenaTheme.isRetroLcd -> RETRO_LCD_INK
                        isHead -> skin.headColor
                        else -> lerp(skin.bodyStartColor, skin.bodyEndColor, t)
                    }.copy(alpha = localAlpha)

                    val baseInset = when {
                        isHead -> 0.04f
                        isTail -> 0.15f
                        else -> 0.09f
                    }
                    val insetRatio = 0.5f - (0.5f - baseInset) * scale
                    val segW = cellW * (1f - insetRatio * 2f)
                    val segH = cellH * (1f - insetRatio * 2f)

                    val drawX = drawXs[i]
                    val drawY = drawYs[i]
                    if (isHead && !arenaTheme.isRetroLcd) {
                        val glowAlpha = if (arenaTheme.isLightBoard) 0.14f else 0.25f
                        drawCircle(
                            color = skin.glowColor.copy(alpha = glowAlpha * localAlpha),
                            radius = cellMin * 0.58f * scale,
                            center = Offset((drawX + 0.5f) * cellW, (drawY + 0.5f) * cellH)
                        )
                    }
                    drawRoundRect(
                        color = segColor,
                        topLeft = Offset((drawX + insetRatio) * cellW, (drawY + insetRatio) * cellH),
                        size = Size(segW, segH),
                        cornerRadius = segCorner
                    )
                    if (isHead && scale > 0.5f) {
                        drawSerpentEyes(
                            headX = drawX,
                            headY = drawY,
                            cellW = cellW,
                            cellH = cellH,
                            cellMin = cellMin * scale,
                            direction = gameState.direction,
                            eyeColor = eyeColor
                        )
                    }

                    // On edge-wrap frames, also draw the outgoing segment gliding smoothly off the departure edge
                    if (wrapDirs[i] != 0) {
                        val outX = wrapOutXs[i]
                        val outY = wrapOutYs[i]
                        if (isHead && !arenaTheme.isRetroLcd) {
                            val glowAlpha = if (arenaTheme.isLightBoard) 0.14f else 0.25f
                            drawCircle(
                                color = skin.glowColor.copy(alpha = glowAlpha * localAlpha),
                                radius = cellMin * 0.58f,
                                center = Offset((outX + 0.5f) * cellW, (outY + 0.5f) * cellH)
                            )
                        }
                        drawRoundRect(
                            color = segColor,
                            topLeft = Offset((outX + insetRatio) * cellW, (outY + insetRatio) * cellH),
                            size = Size(segW, segH),
                            cornerRadius = segCorner
                        )
                        if (isHead) {
                            drawSerpentEyes(
                                headX = outX,
                                headY = outY,
                                cellW = cellW,
                                cellH = cellH,
                                cellMin = cellMin,
                                direction = gameState.direction,
                                eyeColor = eyeColor
                            )
                        }
                    }
                }
            }

            if (hasEdgeWrap) {
                clipRect(left = 0f, top = 0f, right = size.width, bottom = size.height) {
                    renderSnake()
                }
            } else {
                renderSnake()
            }
        }
    }
}

private fun detectEdgeWrap(
    prev: GridPoint,
    curr: GridPoint,
    cols: Int,
    rows: Int
): Int = when {
    prev.y == curr.y && prev.x == cols - 1 && curr.x == 0 -> 1 // RIGHT -> LEFT
    prev.y == curr.y && prev.x == 0 && curr.x == cols - 1 -> 2 // LEFT -> RIGHT
    prev.x == curr.x && prev.y == rows - 1 && curr.y == 0 -> 3 // BOTTOM -> TOP
    prev.x == curr.x && prev.y == 0 && curr.y == rows - 1 -> 4 // TOP -> BOTTOM
    else -> 0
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
