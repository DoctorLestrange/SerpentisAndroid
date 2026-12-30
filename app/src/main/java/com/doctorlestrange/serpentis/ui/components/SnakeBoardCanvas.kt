package com.doctorlestrange.serpentis.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.rememberTextMeasurer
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
import kotlin.math.sin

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
private val APPLE_LEAF_DARK = Color(0xFF34D399)
private val APPLE_LEAF_LIGHT = Color(0xFF059669)
private val TONGUE_COLOR = Color(0xFFFF2A6D)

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
 * Caches the entire static arena layer (gradient, alternating micro-checker, tactical crosshairs,
 * edge vignette, portal tethers/bases, beveled obstacles, and armored/energy border) into ONE
 * offscreen ImageBitmap plus reusable dynamic strokes/paths/primitive arrays for native-Hz rendering.
 */
private class BoardDrawCache {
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

    var cachedCellMin = -1f
    var portalDashEffect: PathEffect? = null
    var obstacleStroke: Stroke? = null
    var portalStroke: Stroke? = null
    var portalSwirlStroke: Stroke? = null
    var expiryStroke: Stroke? = null
    var magnetFieldStroke: Stroke? = null
    var magnetRingStroke: Stroke? = null
    var borderStrokeSolid: Stroke? = null
    var borderStrokeInner: Stroke? = null
    var borderStrokeWrap: Stroke? = null
    var edgeFlashStroke: Stroke? = null
    var goldInnerStroke: Stroke? = null
    var boneStroke: Stroke? = null
    var toothStroke: Stroke? = null
    var magnetArcStroke: Stroke? = null
    var magnetTipStroke: Stroke? = null
    var tongueStroke: Stroke? = null

    val diamondPath = Path()
    val magnetDashPath = Path()
    val portalSwirlPath = Path()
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

        val portalDash = PathEffect.dashPathEffect(floatArrayOf(cellMin * 0.28f, cellMin * 0.26f))
        val wrapDash = PathEffect.dashPathEffect(floatArrayOf(cellMin * 0.55f, cellMin * 0.24f), 0f)
        val borderWidth = (cellMin * 0.12f).coerceAtLeast(3f)
        val magnetStrokeW = (cellMin * 0.11f).coerceAtLeast(2f)

        portalDashEffect = portalDash
        obstacleStroke = Stroke(width = (cellMin * 0.055f).coerceAtLeast(1f))
        portalStroke = Stroke(width = (cellMin * 0.085f).coerceAtLeast(1.8f))
        portalSwirlStroke = Stroke(width = (cellMin * 0.055f).coerceAtLeast(1.2f), cap = StrokeCap.Round)
        expiryStroke = Stroke(width = (cellMin * 0.07f).coerceAtLeast(1.6f), cap = StrokeCap.Round)
        magnetFieldStroke = Stroke(width = (cellMin * 0.06f).coerceAtLeast(1.5f), cap = StrokeCap.Round)
        magnetRingStroke = Stroke(width = (cellMin * 0.07f).coerceAtLeast(1.5f))
        borderStrokeSolid = Stroke(width = borderWidth)
        borderStrokeInner = Stroke(width = (borderWidth * 0.35f).coerceAtLeast(1f))
        borderStrokeWrap = Stroke(width = borderWidth * 0.85f, pathEffect = wrapDash)
        edgeFlashStroke = Stroke(width = (cellMin * 0.26f).coerceAtLeast(6f))
        goldInnerStroke = Stroke(width = (cellMin * 0.06f).coerceAtLeast(1.3f))
        boneStroke = Stroke(width = (cellMin * 0.08f).coerceAtLeast(1.5f), cap = StrokeCap.Round)
        toothStroke = Stroke(width = (cellMin * 0.035f).coerceAtLeast(1f))
        magnetArcStroke = Stroke(width = magnetStrokeW, cap = StrokeCap.Butt)
        magnetTipStroke = Stroke(width = magnetStrokeW, cap = StrokeCap.Square)
        tongueStroke = Stroke(width = (cellMin * 0.045f).coerceAtLeast(1.2f), cap = StrokeCap.Round)

        // Pre-build 12-segment dashed magnet ring centered at (0, 0)
        magnetDashPath.reset()
        val r = cellMin * 3.8f
        val rect = Rect(-r, -r, r, r)
        for (i in 0 until 12) {
            magnetDashPath.addArc(rect, i * 30f, 18f)
        }

        // Pre-build 3-arc swirling portal ring centered at (0, 0)
        portalSwirlPath.reset()
        val pr = cellMin * 0.38f
        val pRect = Rect(-pr, -pr, pr, pr)
        for (i in 0 until 3) {
            portalSwirlPath.addArc(pRect, i * 120f, 70f)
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
    val cornerBoard = CornerRadius(cellMin * 0.42f, cellMin * 0.42f)
    val isPureBlack = arenaTheme == ArenaTheme.AMOLED_PURE_BLACK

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

    // 2. Micro-checker tiles + grid lines or Retro LCD matrix (skip checker on pure AMOLED black)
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
            if (!isPureBlack) {
                val checkerColor = if (arenaTheme.isLightBoard) {
                    Color.Black.copy(alpha = 0.032f)
                } else {
                    Color.White.copy(alpha = 0.025f)
                }
                val cellSize = Size(cellW, cellH)
                for (x in 0 until cols) {
                    for (y in 0 until rows) {
                        if ((x + y) % 2 == 0) {
                            drawRect(
                                color = checkerColor,
                                topLeft = Offset(x * cellW, y * cellH),
                                size = cellSize
                            )
                        }
                    }
                }
            }

            val gridColor = arenaTheme.gridLineColor.copy(alpha = if (isPureBlack) 0.55f else 0.42f)
            val strokeW = (cellMin * 0.035f).coerceAtLeast(1f)
            for (x in 1 until cols) {
                val px = x * cellW
                drawLine(gridColor, Offset(px, 0f), Offset(px, size.height), strokeWidth = strokeW)
            }
            for (y in 1 until rows) {
                val py = y * cellH
                drawLine(gridColor, Offset(0f, py), Offset(size.width, py), strokeWidth = strokeW)
            }

            // Subtle tactical intersection crosshair dots every 5 cells
            val dotColor = arenaTheme.wallColor.copy(alpha = if (arenaTheme.isLightBoard) 0.16f else 0.14f)
            val dotR = (cellMin * 0.055f).coerceAtLeast(1.2f)
            for (x in 5 until cols step 5) {
                val px = x * cellW
                for (y in 5 until rows step 5) {
                    drawCircle(dotColor, radius = dotR, center = Offset(px, y * cellH))
                }
            }
        }
    }

    // 3. Soft recessed edge vignette (gives glass-cabinet depth; skipped on pure AMOLED & LCD)
    if (!arenaTheme.isRetroLcd && !isPureBlack) {
        val vignetteColor = if (arenaTheme.isLightBoard) {
            Color(0xFF47433A).copy(alpha = 0.08f)
        } else {
            Color.Black.copy(alpha = 0.34f)
        }
        drawRoundRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.48f to Color.Transparent,
                    1.0f to vignetteColor
                ),
                center = Offset(size.width * 0.5f, size.height * 0.5f),
                radius = max(size.width, size.height) * 0.68f
            ),
            cornerRadius = cornerBoard,
            size = size
        )
    }

    // 4. Portal tether lines & static base glows (dynamic swirling arcs drawn each frame)
    val portalDash = cache.portalDashEffect
    for (portal in portals) {
        val pColor = Color(portal.colorHex)
        val centerA = Offset((portal.entryA.x + 0.5f) * cellW, (portal.entryA.y + 0.5f) * cellH)
        val centerB = Offset((portal.entryB.x + 0.5f) * cellW, (portal.entryB.y + 0.5f) * cellH)

        drawLine(
            color = pColor.copy(alpha = 0.18f),
            start = centerA,
            end = centerB,
            strokeWidth = (cellMin * 0.075f).coerceAtLeast(1.5f),
            pathEffect = portalDash
        )
        for (center in arrayOf(centerA, centerB)) {
            drawCircle(color = pColor.copy(alpha = 0.22f), radius = cellMin * 0.48f, center = center)
            drawCircle(color = pColor.copy(alpha = 0.42f), radius = cellMin * 0.26f, center = center)
            drawCircle(color = Color.White.copy(alpha = 0.90f), radius = cellMin * 0.11f, center = center)
        }
    }

    // 5. Beveled Fortification Obstacles
    val obstacleAlpha = if (phaseGhost) 0.40f else 1.0f
    val obsFill = arenaTheme.obstacleColor.copy(alpha = obstacleAlpha)
    val obsLip = lerp(arenaTheme.obstacleColor, Color.Black, 0.38f).copy(alpha = obstacleAlpha)
    val obsTop = lerp(arenaTheme.obstacleColor, Color.White, 0.24f).copy(alpha = obstacleAlpha)
    val obsBorder = arenaTheme.wallColor.copy(alpha = 0.42f * obstacleAlpha)
    val obsBlockW = cellW * 0.88f
    val obsBlockH = cellH * 0.88f
    val obsCorner = CornerRadius(cellMin * 0.18f, cellMin * 0.18f)
    val obsStroke = cache.obstacleStroke!!
    for (obs in obstacles) {
        val left = obs.x * cellW + cellW * 0.06f
        val top = obs.y * cellH + cellH * 0.06f
        val topLeft = Offset(left, top)
        val blockSize = Size(obsBlockW, obsBlockH)

        drawRoundRect(obsFill, topLeft, blockSize, obsCorner)
        // Bottom bevel lip
        drawLine(
            color = obsLip,
            start = Offset(left + obsBlockW * 0.14f, top + obsBlockH - cellMin * 0.06f),
            end = Offset(left + obsBlockW * 0.86f, top + obsBlockH - cellMin * 0.06f),
            strokeWidth = (cellMin * 0.10f).coerceAtLeast(1.8f),
            cap = StrokeCap.Round
        )
        // Top highlight edge
        drawLine(
            color = obsTop,
            start = Offset(left + obsBlockW * 0.16f, top + cellMin * 0.06f),
            end = Offset(left + obsBlockW * 0.84f, top + cellMin * 0.06f),
            strokeWidth = (cellMin * 0.06f).coerceAtLeast(1.2f),
            cap = StrokeCap.Round
        )
        // Subtle inner diagonal rivet slash
        drawLine(
            color = obsBorder,
            start = Offset(left + obsBlockW * 0.24f, top + obsBlockH * 0.72f),
            end = Offset(left + obsBlockW * 0.72f, top + obsBlockH * 0.24f),
            strokeWidth = (cellMin * 0.045f).coerceAtLeast(1f),
            cap = StrokeCap.Round
        )
        drawRoundRect(obsBorder, topLeft, blockSize, obsCorner, style = obsStroke)
    }

    // 6. Upgraded Containment / Hyperspace Border Frame (inset by half stroke so full width stays crisp inside bitmap)
    val borderStrokeW = cache.borderStrokeSolid!!.width
    val borderHalf = borderStrokeW * 0.5f
    val borderTopLeft = Offset(borderHalf, borderHalf)
    val borderSize = Size(
        (size.width - borderStrokeW).coerceAtLeast(1f),
        (size.height - borderStrokeW).coerceAtLeast(1f)
    )
    if (wrapsWalls) {
        // Subtle outer energy channel behind dashed rails
        drawRoundRect(
            color = arenaTheme.wallColor.copy(alpha = 0.20f),
            topLeft = borderTopLeft,
            size = borderSize,
            cornerRadius = cornerBoard,
            style = cache.borderStrokeSolid!!
        )
        drawRoundRect(
            color = arenaTheme.wallColor.copy(alpha = 0.88f),
            topLeft = borderTopLeft,
            size = borderSize,
            cornerRadius = cornerBoard,
            style = cache.borderStrokeWrap!!
        )
    } else {
        drawRoundRect(
            color = arenaTheme.wallColor,
            topLeft = borderTopLeft,
            size = borderSize,
            cornerRadius = cornerBoard,
            style = cache.borderStrokeSolid!!
        )
        val inset = borderStrokeW + (cellMin * 0.10f).coerceAtLeast(3f)
        if (!arenaTheme.isRetroLcd) {
            drawRoundRect(
                color = arenaTheme.wallColor.copy(alpha = 0.30f),
                topLeft = Offset(inset, inset),
                size = Size((size.width - inset * 2f).coerceAtLeast(1f), (size.height - inset * 2f).coerceAtLeast(1f)),
                cornerRadius = cornerBoard,
                style = cache.borderStrokeInner!!
            )
        }
    }

    // Corner armored bracket ticks
    val bracketLen = (cellMin * 0.85f).coerceAtMost(min(size.width, size.height) * 0.14f)
    val bColor = arenaTheme.wallColor
    val bStroke = (cellMin * 0.16f).coerceAtLeast(3.5f)
    drawLine(bColor, Offset(0f, bracketLen), Offset(0f, 0f), strokeWidth = bStroke, cap = StrokeCap.Square)
    drawLine(bColor, Offset(0f, 0f), Offset(bracketLen, 0f), strokeWidth = bStroke, cap = StrokeCap.Square)
    drawLine(bColor, Offset(size.width - bracketLen, 0f), Offset(size.width, 0f), strokeWidth = bStroke, cap = StrokeCap.Square)
    drawLine(bColor, Offset(size.width, 0f), Offset(size.width, bracketLen), strokeWidth = bStroke, cap = StrokeCap.Square)
    drawLine(bColor, Offset(0f, size.height - bracketLen), Offset(0f, size.height), strokeWidth = bStroke, cap = StrokeCap.Square)
    drawLine(bColor, Offset(0f, size.height), Offset(bracketLen, size.height), strokeWidth = bStroke, cap = StrokeCap.Square)
    drawLine(bColor, Offset(size.width - bracketLen, size.height), Offset(size.width, size.height), strokeWidth = bStroke, cap = StrokeCap.Square)
    drawLine(bColor, Offset(size.width, size.height - bracketLen), Offset(size.width, size.height), strokeWidth = bStroke, cap = StrokeCap.Square)
}

@Composable
fun SnakeBoardCanvas(
    gameState: GameState,
    skin: SnakeSkin,
    arenaTheme: ArenaTheme,
    fullAreaGrid: Boolean,
    showGridLines: Boolean,
    smoothMovement: Boolean,
    reducedMotion: Boolean,
    tickClock: TickClock,
    fxEvent: BoardFxEvent?,
    modifier: Modifier = Modifier,
    runSessionId: Long = 0L
) {
    val aspectRatio = remember(gameState.boardWidth, gameState.boardHeight) {
        gameState.boardWidth.toFloat() / gameState.boardHeight.toFloat().coerceAtLeast(1f)
    }
    val drawCache = remember { BoardDrawCache() }
    val fxState = remember { BoardFxState() }
    val textMeasurer = rememberTextMeasurer()
    val popupStyle = MaterialTheme.typography.labelMedium
    val frameTimeNanos = remember { mutableLongStateOf(tickClock.tickStartNanos + tickClock.tickIntervalNanos) }
    val lastFxFrameNanos = remember { mutableLongStateOf(0L) }
    val isRunning = gameState.status == GameStatus.RUNNING
    val lifecycleOwner = LocalLifecycleOwner.current

    // Clear stale FX deterministically whenever a new/restarted/resumed run session starts
    LaunchedEffect(runSessionId) {
        fxState.clear(skipUpToSeq = fxEvent?.seq ?: 0L)
    }

    // Ingest discrete juice FX events without touching GameState or causing per-frame recompositions
    LaunchedEffect(fxEvent?.seq, gameState.status) {
        val evt = fxEvent ?: return@LaunchedEffect
        if (gameState.status == GameStatus.READY) return@LaunchedEffect
        fxState.ingestEvent(
            event = evt,
            reducedMotion = reducedMotion,
            isRetroLcd = arenaTheme.isRetroLcd
        )
    }

    // Uncapped VSYNC-locked animation driver (60/90/120/144/165Hz+).
    // Stops automatically when paused, backgrounded, or after post-game FX finish to save battery.
    val shouldDriveClock = (isRunning && (smoothMovement || !reducedMotion)) ||
        (gameState.status != GameStatus.PAUSED && fxEvent != null)
    LaunchedEffect(isRunning, smoothMovement, reducedMotion, gameState.status, fxEvent?.seq, lifecycleOwner) {
        if (shouldDriveClock) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                lastFxFrameNanos.longValue = 0L
                var idleFrames = 0
                while (isActive) {
                    withFrameNanos { nowNanos ->
                        val prev = lastFxFrameNanos.longValue
                        val dtSec = if (prev == 0L) 0.016f else ((nowNanos - prev).coerceIn(0L, 50_000_000L)) / 1_000_000_000f
                        lastFxFrameNanos.longValue = nowNanos
                        fxState.step(dtSec)
                        frameTimeNanos.longValue = nowNanos
                    }
                    if ((!isRunning || (reducedMotion && !smoothMovement)) && !fxState.hasActiveFx()) {
                        idleFrames++
                        if (idleFrames >= 2) break
                    } else {
                        idleFrames = 0
                    }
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

            val nowNanos = frameTimeNanos.longValue
            val timeSec = if (reducedMotion) 0f else (nowNanos / 1_000_000_000.0).toFloat()
            if (fxState.needsFoodSeed()) {
                fxState.markInitialFoods(gameState.foods.map { it.id })
            }

            drawCache.ensureCellMetrics(cellMin)
            val phaseGhost = gameState.isPhaseGhostActive
            val effectivePhaseGhost = phaseGhost && gameState.obstacles.isNotEmpty()
            val shakeOffset = fxState.currentShakeOffset(cellMin)

            translate(left = shakeOffset.x, top = shakeOffset.y) {
                // 1. Blit cached static arena layer in ONE GPU texture draw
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
                    drawImage(image = cachedLayer, dstSize = IntSize(wPx, hPx))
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

                // 1b. Animated swirling portal arcs + gentle Blitz low-clock warning border pulse
                if (!reducedMotion && !arenaTheme.isRetroLcd) {
                    val portals = gameState.portals
                    if (portals.isNotEmpty()) {
                        val swirlAngle = (timeSec * 95f) % 360f
                        val swirlStroke = drawCache.portalSwirlStroke!!
                        for (pIdx in 0 until portals.size) {
                            val portal = portals[pIdx]
                            val pColor = Color(portal.colorHex)
                            val cxA = (portal.entryA.x + 0.5f) * cellW
                            val cyA = (portal.entryA.y + 0.5f) * cellH
                            val cxB = (portal.entryB.x + 0.5f) * cellW
                            val cyB = (portal.entryB.y + 0.5f) * cellH
                            translate(cxA, cyA) {
                                rotate(swirlAngle, pivot = Offset.Zero) {
                                    drawPath(drawCache.portalSwirlPath, pColor, style = swirlStroke)
                                }
                            }
                            translate(cxB, cyB) {
                                rotate(-swirlAngle, pivot = Offset.Zero) {
                                    drawPath(drawCache.portalSwirlPath, pColor, style = swirlStroke)
                                }
                            }
                        }
                    }

                    if (gameState.mode.isTimedBlitz && gameState.remainingBlitzMillis in 1L..15_000L && isRunning) {
                        val warnAlpha = 0.20f + 0.28f * (0.5f + 0.5f * sin(timeSec * 10f))
                        val warnCorner = CornerRadius(cellMin * 0.42f, cellMin * 0.42f)
                        drawRoundRect(
                            color = DARK_BOARD_HAZARD.copy(alpha = warnAlpha),
                            topLeft = Offset.Zero,
                            size = size,
                            cornerRadius = warnCorner,
                            style = drawCache.edgeFlashStroke!!
                        )
                    }
                }

                // 2. Draw Collectibles, Power-Ups & Poison Skulls (with breathing pulse & spawn pop-in)
                val expiryStroke = drawCache.expiryStroke!!
                val goldInnerStroke = drawCache.goldInnerStroke!!
                val boneStroke = drawCache.boneStroke!!
                val toothStroke = drawCache.toothStroke!!
                val magnetArcStroke = drawCache.magnetArcStroke!!
                val magnetTipStroke = drawCache.magnetTipStroke!!
                val diamondPath = drawCache.diamondPath
                val headPos = gameState.snake.firstOrNull()

                val foods = gameState.foods
                for (fIdx in 0 until foods.size) {
                    val food = foods[fIdx]
                    val cx = (food.position.x + 0.5f) * cellW
                    val cy = (food.position.y + 0.5f) * cellH
                    val center = Offset(cx, cy)
                    val popScale = fxState.foodSpawnScale(food.id, nowNanos, reducedMotion)
                    val breathe = if (reducedMotion || arenaTheme.isRetroLcd) {
                        1f
                    } else {
                        1f + 0.055f * sin(timeSec * 5.2f + food.id * 1.3f)
                    }
                    val scaledCell = cellMin * popScale
                    val fColor = when {
                        arenaTheme.isRetroLcd -> RETRO_LCD_INK
                        arenaTheme.isLightBoard -> lightBoardFoodColor(food.type)
                        else -> food.type.color
                    }

                    when (food.type) {
                        FoodType.POISON_SKULL -> {
                            val nearHead = headPos != null && headPos.chebyshevTo(food.position) <= 4
                            if (nearHead && !arenaTheme.isRetroLcd && !reducedMotion) {
                                val pulseAlpha = 0.16f + 0.20f * (0.5f + 0.5f * sin(timeSec * 12f))
                                drawCircle(
                                    color = (if (arenaTheme.isLightBoard) LIGHT_BOARD_HAZARD else DARK_BOARD_HAZARD)
                                        .copy(alpha = pulseAlpha),
                                    radius = scaledCell * 0.68f,
                                    center = center
                                )
                            }
                            drawPoisonSkull(
                                center = center,
                                cellMin = scaledCell * breathe,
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
                                cellMin = scaledCell * breathe,
                                isRetroLcd = arenaTheme.isRetroLcd,
                                isLightBoard = arenaTheme.isLightBoard,
                                arcStroke = magnetArcStroke,
                                tipStroke = magnetTipStroke
                            )
                        }
                        FoodType.PHASE_GHOST, FoodType.CHRONO_SHARD -> {
                            if (!arenaTheme.isRetroLcd) {
                                drawCircle(
                                    color = fColor.copy(alpha = (if (arenaTheme.isLightBoard) 0.18f else 0.28f) * breathe),
                                    radius = scaledCell * 0.52f * breathe,
                                    center = center
                                )
                            }
                            val r = scaledCell * 0.37f * breathe
                            diamondPath.reset()
                            diamondPath.moveTo(cx, cy - r)
                            diamondPath.lineTo(cx + r, cy)
                            diamondPath.lineTo(cx, cy + r)
                            diamondPath.lineTo(cx - r, cy)
                            diamondPath.close()
                            drawPath(path = diamondPath, color = fColor)
                            if (!arenaTheme.isRetroLcd) {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.80f),
                                    radius = scaledCell * 0.11f,
                                    center = Offset(cx - scaledCell * 0.08f, cy - scaledCell * 0.08f)
                                )
                            }
                        }
                        FoodType.GOLDEN_CORE -> {
                            if (!arenaTheme.isRetroLcd) {
                                drawCircle(
                                    color = fColor.copy(alpha = 0.28f),
                                    radius = scaledCell * 0.56f * breathe,
                                    center = center
                                )
                                if (!reducedMotion) {
                                    // Subtle rotating 4-point star glint
                                    val glintLen = scaledCell * 0.52f * breathe
                                    val gStroke = (scaledCell * 0.055f).coerceAtLeast(1.2f)
                                    translate(cx, cy) {
                                        rotate((timeSec * 48f) % 360f, Offset.Zero) {
                                            drawLine(fColor.copy(alpha = 0.65f), Offset(-glintLen, 0f), Offset(glintLen, 0f), strokeWidth = gStroke, cap = StrokeCap.Round)
                                            drawLine(fColor.copy(alpha = 0.65f), Offset(0f, -glintLen), Offset(0f, glintLen), strokeWidth = gStroke, cap = StrokeCap.Round)
                                        }
                                    }
                                }
                            }
                            drawCircle(color = fColor, radius = scaledCell * 0.36f * breathe, center = center)
                            drawCircle(
                                color = if (arenaTheme.isLightBoard) GOLD_INNER_LIGHT else Color.White,
                                radius = scaledCell * 0.20f * breathe,
                                center = center,
                                style = goldInnerStroke
                            )
                        }
                        FoodType.CYBER_APPLE -> {
                            // Juicy layered energy apple with crisp halo, gloss crescent, and stem leaf spark
                            if (!arenaTheme.isRetroLcd) {
                                drawCircle(
                                    color = fColor.copy(alpha = if (arenaTheme.isLightBoard) 0.18f else 0.26f),
                                    radius = scaledCell * 0.54f * breathe,
                                    center = center
                                )
                                drawCircle(
                                    color = fColor.copy(alpha = if (arenaTheme.isLightBoard) 0.10f else 0.12f),
                                    radius = scaledCell * 0.70f * breathe,
                                    center = center
                                )
                            }
                            val bodyR = scaledCell * 0.35f * breathe
                            drawCircle(color = fColor, radius = bodyR, center = center)
                            if (!arenaTheme.isRetroLcd) {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.78f),
                                    radius = scaledCell * 0.11f * breathe,
                                    center = Offset(cx - bodyR * 0.34f, cy - bodyR * 0.32f)
                                )
                                // Crisp green energy leaf spark on top
                                drawLine(
                                    color = if (arenaTheme.isLightBoard) APPLE_LEAF_LIGHT else APPLE_LEAF_DARK,
                                    start = Offset(cx, cy - bodyR * 0.85f),
                                    end = Offset(cx + scaledCell * 0.14f, cy - bodyR * 1.26f),
                                    strokeWidth = (scaledCell * 0.08f).coerceAtLeast(1.6f),
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                        else -> {
                            if (!arenaTheme.isRetroLcd) {
                                drawCircle(
                                    color = fColor.copy(alpha = if (arenaTheme.isLightBoard) 0.18f else 0.28f),
                                    radius = scaledCell * 0.52f * breathe,
                                    center = center
                                )
                            }
                            drawCircle(color = fColor, radius = scaledCell * 0.34f * breathe, center = center)
                            if (!arenaTheme.isRetroLcd) {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.78f),
                                    radius = scaledCell * 0.10f,
                                    center = Offset(cx - scaledCell * 0.09f, cy - scaledCell * 0.09f)
                                )
                            }
                        }
                    }

                    if (food.expiresAtTick != null) {
                        val rem = food.remainingFraction(gameState.currentTick)
                        val arcColor = when {
                            food.type == FoodType.POISON_SKULL && !arenaTheme.isRetroLcd ->
                                if (arenaTheme.isLightBoard) LIGHT_BOARD_HAZARD.copy(alpha = 0.92f) else DARK_BOARD_HAZARD.copy(alpha = 0.90f)
                            rem < 0.3f && !arenaTheme.isRetroLcd -> DARK_BOARD_HAZARD.copy(alpha = 0.92f)
                            arenaTheme.isLightBoard -> LIGHT_EXPIRY_RING.copy(alpha = 0.78f)
                            else -> Color.White.copy(alpha = 0.85f)
                        }
                        drawArc(
                            color = arcColor,
                            startAngle = -90f,
                            sweepAngle = 360f * rem,
                            useCenter = false,
                            topLeft = Offset(cx - cellMin * 0.45f, cy - cellMin * 0.45f),
                            size = Size(cellMin * 0.90f, cellMin * 0.90f),
                            style = expiryStroke
                        )
                    }
                }

                // 3. Compute VSYNC-exact sub-tick interpolation + smooth wrap/portal glide
                val snake = gameState.snake
                val prevSnake = gameState.previousSnake
                val snakeSize = snake.size
                val interp = if (smoothMovement && isRunning) {
                    val elapsedNanos = nowNanos - tickClock.tickStartNanos
                    val intervalNanos = tickClock.tickIntervalNanos.coerceAtLeast(1L)
                    (elapsedNanos.toFloat() / intervalNanos.toFloat()).coerceIn(0f, 1f)
                } else {
                    1f
                }
                val ghostShimmer = if (phaseGhost && !reducedMotion) {
                    0.50f + 0.22f * (0.5f + 0.5f * sin(timeSec * 9f))
                } else if (phaseGhost) {
                    0.62f
                } else {
                    1.0f
                }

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
                                1 -> {
                                    wrapOutXs[i] = prevPt.x + interp
                                    wrapOutYs[i] = prevPt.y.toFloat()
                                    drawXs[i] = -1f + interp
                                    drawYs[i] = currPt.y.toFloat()
                                }
                                2 -> {
                                    wrapOutXs[i] = prevPt.x - interp
                                    wrapOutYs[i] = prevPt.y.toFloat()
                                    drawXs[i] = cols - interp
                                    drawYs[i] = currPt.y.toFloat()
                                }
                                3 -> {
                                    wrapOutXs[i] = prevPt.x.toFloat()
                                    wrapOutYs[i] = prevPt.y + interp
                                    drawXs[i] = currPt.x.toFloat()
                                    drawYs[i] = -1f + interp
                                }
                                else -> {
                                    wrapOutXs[i] = prevPt.x.toFloat()
                                    wrapOutYs[i] = prevPt.y - interp
                                    drawXs[i] = currPt.x.toFloat()
                                    drawYs[i] = rows - interp
                                }
                            }
                        } else {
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

                // 4. Active Flux Magnet rotating attraction field
                if (gameState.isMagnetActive && snakeSize > 0) {
                    val headCenterX = (drawXs[0] + 0.5f) * cellW
                    val headCenterY = (drawYs[0] + 0.5f) * cellH
                    val magnetColor = when {
                        arenaTheme.isRetroLcd -> RETRO_LCD_INK
                        arenaTheme.isLightBoard -> LIGHT_MAGNET
                        else -> DARK_MAGNET
                    }
                    val rot = if (reducedMotion) 0f else (timeSec * 36f) % 360f
                    translate(left = headCenterX, top = headCenterY) {
                        rotate(rot, pivot = Offset.Zero) {
                            drawPath(
                                path = drawCache.magnetDashPath,
                                color = magnetColor.copy(alpha = if (arenaTheme.isLightBoard) 0.30f else 0.24f),
                                style = drawCache.magnetFieldStroke!!
                            )
                        }
                    }
                    drawCircle(
                        color = magnetColor.copy(alpha = 0.55f),
                        radius = cellMin * 0.76f,
                        center = Offset(headCenterX, headCenterY),
                        style = drawCache.magnetRingStroke!!
                    )
                }

                // Check if any beneficial food is within 3 tiles so the viper head flicks its forked tongue
                val foodNearby = !arenaTheme.isRetroLcd && headPos != null && run {
                    var near = false
                    for (i in 0 until foods.size) {
                        val f = foods[i]
                        if (!f.type.isHazard && headPos.manhattanTo(f.position) in 1..3) {
                            near = true
                            break
                        }
                    }
                    near
                }
                val showTongue = foodNearby && (reducedMotion || sin(timeSec * 14f) > 0.15f)
                val isPureBlack = arenaTheme == ArenaTheme.AMOLED_PURE_BLACK
                val drawDepthDetails = !arenaTheme.isRetroLcd && !isPureBlack
                val drawScaleHighlight = !arenaTheme.isRetroLcd
                val ridgeColor = Color.White.copy(alpha = if (arenaTheme.isLightBoard) 0.24f else 0.22f)
                val shadowColor = Color.Black.copy(alpha = if (arenaTheme.isLightBoard) 0.18f else 0.32f)
                val shadowOffX = cellMin * 0.06f
                val shadowOffY = cellMin * 0.09f

                // 5. Sculpted Snake rendering (contact shadow + articulated body + dorsal highlight + head/eyes/tongue)
                val renderSnake: DrawScope.() -> Unit = {
                    val jointCornerR = if (arenaTheme.isRetroLcd) cellMin * 0.08f else cellMin * 0.28f
                    val jointCorner = CornerRadius(jointCornerR, jointCornerR)
                    val segCornerR = if (arenaTheme.isRetroLcd) cellMin * 0.08f else cellMin * 0.34f
                    val segCorner = CornerRadius(segCornerR, segCornerR)
                    val eyeColor = if (arenaTheme.isRetroLcd) arenaTheme.boardBgStart else skin.eyeColor
                    val segDenom = (snakeSize - 1).coerceAtLeast(1).toFloat()

                    // Soft contact shadow pass beneath the snake (gives crisp 2.5D separation off board)
                    if (drawDepthDetails && !phaseGhost) {
                        val shInset = 0.09f
                        for (i in (snakeSize - 1) downTo 0) {
                            val drawX = drawXs[i]
                            val drawY = drawYs[i]
                            drawRoundRect(
                                color = shadowColor,
                                topLeft = Offset((drawX + shInset) * cellW + shadowOffX, (drawY + shInset) * cellH + shadowOffY),
                                size = Size(cellW * (1f - shInset * 2f), cellH * (1f - shInset * 2f)),
                                cornerRadius = segCorner
                            )
                        }
                    }

                    // Articulated joints pass
                    if (snakeSize >= 2) {
                        val inset = 0.10f
                        for (i in (snakeSize - 2) downTo 0) {
                            val currA = snake[i]
                            val currB = snake[i + 1]
                            val t = (i + 0.5f) / segDenom
                            val jointBaseColor = if (arenaTheme.isRetroLcd) {
                                RETRO_LCD_INK
                            } else {
                                lerp(skin.bodyStartColor, skin.bodyEndColor, t)
                            }
                            val jointColor = jointBaseColor.copy(alpha = ghostShimmer * min(segAlphas[i], segAlphas[i + 1]))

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

                    // Sculpted segments, dorsal ridge highlight, tapered tail, eyes & reactive tongue
                    for (i in (snakeSize - 1) downTo 0) {
                        val isHead = (i == 0)
                        val t = if (snakeSize <= 1) 0f else i.toFloat() / segDenom
                        val scale = segScales[i]
                        val localAlpha = ghostShimmer * segAlphas[i]

                        val segColor = when {
                            arenaTheme.isRetroLcd -> RETRO_LCD_INK
                            isHead -> skin.headColor
                            else -> lerp(skin.bodyStartColor, skin.bodyEndColor, t)
                        }.copy(alpha = localAlpha)

                        // Progressively taper the last 3 tail segments for a sleek organic viper silhouette
                        val tailOffset = snakeSize - 1 - i
                        val baseInset = when {
                            isHead -> 0.02f
                            snakeSize > 4 && tailOffset == 0 -> 0.24f
                            snakeSize > 4 && tailOffset == 1 -> 0.16f
                            snakeSize > 4 && tailOffset == 2 -> 0.11f
                            tailOffset == 0 && snakeSize > 2 -> 0.17f
                            else -> 0.085f
                        }
                        val insetRatio = 0.5f - (0.5f - baseInset) * scale
                        val segW = cellW * (1f - insetRatio * 2f)
                        val segH = cellH * (1f - insetRatio * 2f)

                        val drawX = drawXs[i]
                        val drawY = drawYs[i]

                        if (isHead && !arenaTheme.isRetroLcd) {
                            val auraColor = when {
                                gameState.isOverdriveActive -> Color(0xFFFFC837)
                                gameState.isSlowMoActive -> Color(0xFF00E5FF)
                                else -> skin.glowColor
                            }
                            val glowAlpha = if (arenaTheme.isLightBoard) 0.16f else 0.28f
                            drawCircle(
                                color = auraColor.copy(alpha = glowAlpha * localAlpha),
                                radius = cellMin * 0.64f * scale,
                                center = Offset((drawX + 0.5f) * cellW, (drawY + 0.5f) * cellH)
                            )
                            if (showTongue) {
                                drawForkedTongue(
                                    headX = drawX,
                                    headY = drawY,
                                    cellW = cellW,
                                    cellH = cellH,
                                    cellMin = cellMin * scale,
                                    direction = gameState.direction,
                                    stroke = drawCache.tongueStroke!!
                                )
                            }
                        }

                        val segLeft = (drawX + insetRatio) * cellW
                        val segTop = (drawY + insetRatio) * cellH
                        drawRoundRect(
                            color = segColor,
                            topLeft = Offset(segLeft, segTop),
                            size = Size(segW, segH),
                            cornerRadius = segCorner
                        )

                        // Dorsal scale highlight tick (every alternate body segment) & head brow sheen
                        if (drawScaleHighlight && scale > 0.7f) {
                            if (isHead) {
                                drawLine(
                                    color = Color.White.copy(alpha = 0.34f * localAlpha),
                                    start = Offset(segLeft + segW * 0.24f, segTop + segH * 0.18f),
                                    end = Offset(segLeft + segW * 0.76f, segTop + segH * 0.18f),
                                    strokeWidth = (cellMin * 0.06f).coerceAtLeast(1.2f),
                                    cap = StrokeCap.Round
                                )
                            } else if (i % 2 == 0 && tailOffset > 0) {
                                drawCircle(
                                    color = ridgeColor.copy(alpha = ridgeColor.alpha * localAlpha),
                                    radius = (cellMin * 0.11f * scale).coerceAtLeast(1.2f),
                                    center = Offset((drawX + 0.5f) * cellW, (drawY + 0.5f) * cellH)
                                )
                            }
                        }

                        if (isHead && scale > 0.5f) {
                            drawSerpentEyes(
                                headX = drawX,
                                headY = drawY,
                                cellW = cellW,
                                cellH = cellH,
                                cellMin = cellMin * scale,
                                direction = gameState.direction,
                                eyeColor = eyeColor,
                                showGlint = !arenaTheme.isRetroLcd
                            )
                        }

                        // Outgoing edge-wrap copy
                        if (wrapDirs[i] != 0) {
                            val outX = wrapOutXs[i]
                            val outY = wrapOutYs[i]
                            if (isHead && !arenaTheme.isRetroLcd) {
                                val auraColor = when {
                                    gameState.isOverdriveActive -> Color(0xFFFFC837)
                                    gameState.isSlowMoActive -> Color(0xFF00E5FF)
                                    else -> skin.glowColor
                                }
                                val glowAlpha = if (arenaTheme.isLightBoard) 0.16f else 0.28f
                                drawCircle(
                                    color = auraColor.copy(alpha = glowAlpha * localAlpha),
                                    radius = cellMin * 0.64f,
                                    center = Offset((outX + 0.5f) * cellW, (outY + 0.5f) * cellH)
                                )
                                if (showTongue) {
                                    drawForkedTongue(
                                        headX = outX,
                                        headY = outY,
                                        cellW = cellW,
                                        cellH = cellH,
                                        cellMin = cellMin,
                                        direction = gameState.direction,
                                        stroke = drawCache.tongueStroke!!
                                    )
                                }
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
                                    eyeColor = eyeColor,
                                    showGlint = !arenaTheme.isRetroLcd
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

                // 6. Multi-particle spark bursts, floating score popups & edge impact flash
                fxState.drawParticles(this, cellW, cellH, cellMin)
                fxState.drawPopups(
                    scope = this,
                    cellW = cellW,
                    cellH = cellH,
                    boardW = size.width,
                    boardH = size.height,
                    isLightBoard = arenaTheme.isLightBoard,
                    isRetroLcd = arenaTheme.isRetroLcd,
                    textMeasurer = textMeasurer,
                    fontStyle = popupStyle
                )
                fxState.drawEdgeFlash(this, size, drawCache.edgeFlashStroke!!)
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
    prev.y == curr.y && prev.x == cols - 1 && curr.x == 0 -> 1
    prev.y == curr.y && prev.x == 0 && curr.x == cols - 1 -> 2
    prev.x == curr.x && prev.y == rows - 1 && curr.y == 0 -> 3
    prev.x == curr.x && prev.y == 0 && curr.y == rows - 1 -> 4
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

private fun DrawScope.drawForkedTongue(
    headX: Float,
    headY: Float,
    cellW: Float,
    cellH: Float,
    cellMin: Float,
    direction: Direction,
    stroke: Stroke
) {
    val cx = (headX + 0.5f) * cellW
    val cy = (headY + 0.5f) * cellH
    val startDist = cellMin * 0.44f
    val stemLen = cellMin * 0.30f
    val forkLen = cellMin * 0.16f
    val forkSpread = cellMin * 0.12f

    val dx = direction.dx.toFloat()
    val dy = direction.dy.toFloat()
    val px = -dy
    val py = dx

    val base = Offset(cx + dx * startDist, cy + dy * startDist)
    val mid = Offset(base.x + dx * stemLen, base.y + dy * stemLen)
    val tip1 = Offset(mid.x + dx * forkLen + px * forkSpread, mid.y + dy * forkLen + py * forkSpread)
    val tip2 = Offset(mid.x + dx * forkLen - px * forkSpread, mid.y + dy * forkLen - py * forkSpread)

    drawLine(TONGUE_COLOR, base, mid, strokeWidth = stroke.width, cap = StrokeCap.Round)
    drawLine(TONGUE_COLOR, mid, tip1, strokeWidth = stroke.width * 0.85f, cap = StrokeCap.Round)
    drawLine(TONGUE_COLOR, mid, tip2, strokeWidth = stroke.width * 0.85f, cap = StrokeCap.Round)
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
            radius = cellMin * 0.50f,
            center = center
        )
    }

    val boneSpan = cellMin * 0.34f
    val boneColor = if (isRetroLcd) skullColor else hazardGlow
    drawLine(boneColor, Offset(center.x - boneSpan, center.y - boneSpan), Offset(center.x + boneSpan, center.y + boneSpan), strokeWidth = boneStroke.width, cap = StrokeCap.Round)
    drawLine(boneColor, Offset(center.x + boneSpan, center.y - boneSpan), Offset(center.x - boneSpan, center.y + boneSpan), strokeWidth = boneStroke.width, cap = StrokeCap.Round)

    drawCircle(skullColor, radius = cellMin * 0.27f, center = Offset(center.x, center.y - cellMin * 0.05f))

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
    drawCircle(socketColor, radius = eyeR, center = Offset(center.x - eyeOffsetX, eyeY))
    drawCircle(socketColor, radius = eyeR, center = Offset(center.x + eyeOffsetX, eyeY))

    if (!isRetroLcd) {
        drawCircle(hazardGlow, radius = eyeR * 0.48f, center = Offset(center.x - eyeOffsetX, eyeY))
        drawCircle(hazardGlow, radius = eyeR * 0.48f, center = Offset(center.x + eyeOffsetX, eyeY))
    }

    for (dxFactor in TOOTH_OFFSETS) {
        val tx = center.x + cellMin * dxFactor
        drawLine(socketColor, Offset(tx, center.y + cellMin * 0.12f), Offset(tx, center.y + cellMin * 0.24f), strokeWidth = toothStroke.width)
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
    drawLine(poleRed, Offset(center.x - uRadius, armTopY), Offset(center.x - uRadius, archCenterY), strokeWidth = strokeW, cap = StrokeCap.Butt)
    drawLine(fieldColor, Offset(center.x + uRadius, armTopY), Offset(center.x + uRadius, archCenterY), strokeWidth = strokeW, cap = StrokeCap.Butt)

    if (!isRetroLcd) {
        val tipHeight = cellMin * 0.07f
        drawLine(poleTip, Offset(center.x - uRadius, armTopY), Offset(center.x - uRadius, armTopY + tipHeight), strokeWidth = tipStroke.width, cap = StrokeCap.Square)
        drawLine(poleTip, Offset(center.x + uRadius, armTopY), Offset(center.x + uRadius, armTopY + tipHeight), strokeWidth = tipStroke.width, cap = StrokeCap.Square)
    }
}

private fun DrawScope.drawSerpentEyes(
    headX: Float,
    headY: Float,
    cellW: Float,
    cellH: Float,
    cellMin: Float,
    direction: Direction,
    eyeColor: Color,
    showGlint: Boolean
) {
    val cx = (headX + 0.5f) * cellW
    val cy = (headY + 0.5f) * cellH
    val fwd = cellMin * 0.16f
    val side = cellMin * 0.19f
    val eyeRadius = (cellMin * 0.105f).coerceAtLeast(2.2f)

    val (eye1, eye2) = when (direction) {
        Direction.RIGHT -> Offset(cx + fwd, cy - side) to Offset(cx + fwd, cy + side)
        Direction.LEFT -> Offset(cx - fwd, cy - side) to Offset(cx - fwd, cy + side)
        Direction.UP -> Offset(cx - side, cy - fwd) to Offset(cx + side, cy - fwd)
        Direction.DOWN -> Offset(cx - side, cy + fwd) to Offset(cx + side, cy + fwd)
    }

    drawCircle(color = eyeColor, radius = eyeRadius, center = eye1)
    drawCircle(color = eyeColor, radius = eyeRadius, center = eye2)
    if (showGlint) {
        val glintR = (eyeRadius * 0.36f).coerceAtLeast(0.9f)
        val glintOff = Offset(-eyeRadius * 0.25f, -eyeRadius * 0.25f)
        drawCircle(color = Color.White.copy(alpha = 0.85f), radius = glintR, center = eye1 + glintOff)
        drawCircle(color = Color.White.copy(alpha = 0.85f), radius = glintR, center = eye2 + glintOff)
    }
}
