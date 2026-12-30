package com.doctorlestrange.serpentis.ui.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

@Immutable
data class BoardFxEvent(
    val seq: Long,
    val gridX: Float,
    val gridY: Float,
    val color: Color,
    val popupText: String? = null,
    val particleCount: Int = 10,
    val shakeStrength: Float = 0f,
    val flashAlpha: Float = 0f
)

/**
 * Zero-allocation, fixed-capacity visual effects ring buffer (particles, floating score popups,
 * micro screen-shake, edge flash, and food spawn pop-in) driven purely in the Canvas draw phase.
 */
class BoardFxState {
    // Particle ring buffer (primitive parallel arrays -> 0 heap allocs per frame)
    private val pActive = BooleanArray(MAX_PARTICLES)
    private val pX = FloatArray(MAX_PARTICLES)
    private val pY = FloatArray(MAX_PARTICLES)
    private val pVx = FloatArray(MAX_PARTICLES)
    private val pVy = FloatArray(MAX_PARTICLES)
    private val pAge = FloatArray(MAX_PARTICLES)
    private val pLife = FloatArray(MAX_PARTICLES)
    private val pSize = FloatArray(MAX_PARTICLES)
    private val pColor = Array(MAX_PARTICLES) { Color.White }
    private var pCursor = 0

    // Floating score / status popup ring buffer
    private val popActive = BooleanArray(MAX_POPUPS)
    private val popX = FloatArray(MAX_POPUPS)
    private val popY = FloatArray(MAX_POPUPS)
    private val popAge = FloatArray(MAX_POPUPS)
    private val popLife = FloatArray(MAX_POPUPS)
    private val popColor = Array(MAX_POPUPS) { Color.White }
    private val popText = Array(MAX_POPUPS) { "" }
    private var popCursor = 0

    // Bounded text-layout cache so common popups like "+10", "+20", "WARP +15" never re-measure
    private val textLayoutCache = LinkedHashMap<String, TextLayoutResult>(32, 0.75f, true)
    private var lastFontStyle: TextStyle? = null

    // Food spawn pop-in tracker (foodId -> spawnTimestampNanos; Long.MIN_VALUE = already settled)
    private val seenFoodIds = LongArray(MAX_SEEN_FOODS)
    private val seenFoodStartNanos = LongArray(MAX_SEEN_FOODS)
    private var seenFoodCursor = 0
    private var hasSeededFoods = false

    // Screen shake & edge flash state
    private var shakeStrength = 0f
    private var shakeTimeLeft = 0f
    private var shakePhase = 0f
    private var edgeFlashAlpha = 0f
    private var edgeFlashColor = Color.White

    var lastConsumedSeq: Long = 0L
        private set

    fun clear(skipUpToSeq: Long = 0L) {
        pActive.fill(false)
        popActive.fill(false)
        seenFoodIds.fill(0L)
        seenFoodStartNanos.fill(0L)
        hasSeededFoods = false
        shakeStrength = 0f
        shakeTimeLeft = 0f
        edgeFlashAlpha = 0f
        lastConsumedSeq = skipUpToSeq
    }

    fun hasActiveFx(): Boolean {
        if (shakeTimeLeft > 0f || edgeFlashAlpha > 0.01f) return true
        for (i in 0 until MAX_PARTICLES) if (pActive[i]) return true
        for (i in 0 until MAX_POPUPS) if (popActive[i]) return true
        return false
    }

    fun ingestEvent(event: BoardFxEvent, reducedMotion: Boolean, isRetroLcd: Boolean) {
        if (event.seq <= lastConsumedSeq) return
        lastConsumedSeq = event.seq

        if (!isRetroLcd && event.particleCount > 0) {
            spawnBurst(
                gridX = event.gridX,
                gridY = event.gridY,
                color = event.color,
                count = event.particleCount
            )
        }
        if (!event.popupText.isNullOrEmpty()) {
            spawnPopup(
                gridX = event.gridX,
                gridY = event.gridY,
                text = event.popupText,
                color = event.color
            )
        }
        if (!reducedMotion && event.shakeStrength > 0f) {
            shakeStrength = maxOf(shakeStrength, event.shakeStrength.coerceIn(0f, 1f))
            shakeTimeLeft = SHAKE_DURATION_SEC
        }
        if (!reducedMotion && !isRetroLcd && event.flashAlpha > 0f) {
            edgeFlashAlpha = maxOf(edgeFlashAlpha, event.flashAlpha.coerceIn(0f, 0.45f))
            edgeFlashColor = event.color
        }
    }

    private fun spawnBurst(gridX: Float, gridY: Float, color: Color, count: Int) {
        val safeCount = count.coerceIn(1, 20)
        val angleStep = (2.0 * PI) / safeCount.toDouble()
        val jitterBase = Random.nextFloat() * 0.4f
        for (i in 0 until safeCount) {
            val idx = pCursor
            pCursor = (pCursor + 1) % MAX_PARTICLES
            val angle = angleStep * i + jitterBase + (Random.nextFloat() - 0.5f) * 0.35f
            val speed = 2.6f + Random.nextFloat() * 4.4f // cells per second
            pActive[idx] = true
            pX[idx] = gridX + 0.5f
            pY[idx] = gridY + 0.5f
            pVx[idx] = (cos(angle) * speed).toFloat()
            pVy[idx] = (sin(angle) * speed).toFloat()
            pAge[idx] = 0f
            pLife[idx] = 0.28f + Random.nextFloat() * 0.22f
            pSize[idx] = 0.08f + Random.nextFloat() * 0.09f
            pColor[idx] = color
        }
    }

    private fun spawnPopup(gridX: Float, gridY: Float, text: String, color: Color) {
        val idx = popCursor
        popCursor = (popCursor + 1) % MAX_POPUPS
        popActive[idx] = true
        popX[idx] = gridX + 0.5f
        popY[idx] = gridY + 0.15f
        popAge[idx] = 0f
        popLife[idx] = 0.72f
        popColor[idx] = color
        popText[idx] = text
    }

    fun step(dtSeconds: Float) {
        val dt = dtSeconds.coerceIn(0f, 0.05f)
        if (dt <= 0f) return

        for (i in 0 until MAX_PARTICLES) {
            if (!pActive[i]) continue
            val age = pAge[i] + dt
            if (age >= pLife[i]) {
                pActive[i] = false
            } else {
                pAge[i] = age
                val drag = exp((-5.5f * dt).toDouble()).toFloat()
                pVx[i] *= drag
                pVy[i] *= drag
                pX[i] += pVx[i] * dt
                pY[i] += pVy[i] * dt
            }
        }

        for (i in 0 until MAX_POPUPS) {
            if (!popActive[i]) continue
            val age = popAge[i] + dt
            if (age >= popLife[i]) {
                popActive[i] = false
            } else {
                popAge[i] = age
                popY[i] -= 1.55f * dt
            }
        }

        if (shakeTimeLeft > 0f) {
            shakeTimeLeft = (shakeTimeLeft - dt).coerceAtLeast(0f)
            shakePhase += dt * 58f
            if (shakeTimeLeft <= 0f) shakeStrength = 0f
        }

        if (edgeFlashAlpha > 0f) {
            edgeFlashAlpha = (edgeFlashAlpha - dt * 2.4f).coerceAtLeast(0f)
        }
    }

    fun currentShakeOffset(cellMin: Float): Offset {
        if (shakeTimeLeft <= 0f || shakeStrength <= 0f) return Offset.Zero
        val decay = (shakeTimeLeft / SHAKE_DURATION_SEC).coerceIn(0f, 1f)
        val amp = (cellMin * 0.22f).coerceIn(2f, 14f) * shakeStrength * decay
        return Offset(
            x = sin(shakePhase) * amp,
            y = cos(shakePhase * 1.37f) * amp * 0.72f
        )
    }

    fun foodSpawnScale(foodId: Long, nowNanos: Long, reducedMotion: Boolean): Float {
        if (reducedMotion) return 1f
        if (!hasSeededFoods) return 1f
        for (i in 0 until MAX_SEEN_FOODS) {
            if (seenFoodIds[i] == foodId) {
                val start = seenFoodStartNanos[i]
                if (start == Long.MIN_VALUE) return 1f
                val elapsedSec = ((nowNanos - start).coerceAtLeast(0L)) / 1_000_000_000f
                return when {
                    elapsedSec >= 0.22f -> 1f
                    elapsedSec < 0.13f -> {
                        val t = elapsedSec / 0.13f
                        0.25f + t * 0.87f // 0.25 -> 1.12 overshoot
                    }
                    else -> {
                        val t = (elapsedSec - 0.13f) / 0.09f
                        1.12f - t * 0.12f // 1.12 -> 1.00 settle
                    }
                }
            }
        }
        // Record brand-new food spawn
        seenFoodIds[seenFoodCursor] = foodId
        seenFoodStartNanos[seenFoodCursor] = nowNanos
        seenFoodCursor = (seenFoodCursor + 1) % MAX_SEEN_FOODS
        return 0.25f
    }

    fun needsFoodSeed(): Boolean = !hasSeededFoods

    fun markInitialFoods(foodIds: List<Long>) {
        if (hasSeededFoods) return
        hasSeededFoods = true
        for (id in foodIds) {
            seenFoodIds[seenFoodCursor] = id
            seenFoodStartNanos[seenFoodCursor] = Long.MIN_VALUE
            seenFoodCursor = (seenFoodCursor + 1) % MAX_SEEN_FOODS
        }
    }

    fun drawParticles(scope: DrawScope, cellW: Float, cellH: Float, cellMin: Float) {
        for (i in 0 until MAX_PARTICLES) {
            if (!pActive[i]) continue
            val t = (pAge[i] / pLife[i]).coerceIn(0f, 1f)
            val alpha = (1f - t) * (1f - t)
            val radius = (pSize[i] * cellMin * (1f - t * 0.45f)).coerceAtLeast(1.5f)
            val cx = pX[i] * cellW
            val cy = pY[i] * cellH
            scope.drawCircle(
                color = pColor[i].copy(alpha = alpha * 0.92f),
                radius = radius,
                center = Offset(cx, cy)
            )
            // Short glowing spark tail
            scope.drawLine(
                color = pColor[i].copy(alpha = alpha * 0.45f),
                start = Offset(cx - pVx[i] * cellW * 0.025f, cy - pVy[i] * cellH * 0.025f),
                end = Offset(cx, cy),
                strokeWidth = radius * 0.9f,
                cap = StrokeCap.Round
            )
        }
    }

    fun drawPopups(
        scope: DrawScope,
        cellW: Float,
        cellH: Float,
        boardW: Float,
        boardH: Float,
        isLightBoard: Boolean,
        isRetroLcd: Boolean,
        textMeasurer: TextMeasurer,
        fontStyle: TextStyle
    ) {
        if (lastFontStyle != fontStyle) {
            textLayoutCache.clear()
            lastFontStyle = fontStyle
        }
        for (i in 0 until MAX_POPUPS) {
            if (!popActive[i]) continue
            val label = popText[i]
            val t = (popAge[i] / popLife[i]).coerceIn(0f, 1f)
            val alpha = when {
                t < 0.15f -> t / 0.15f
                t > 0.65f -> (1f - t) / 0.35f
                else -> 1f
            }.coerceIn(0f, 1f)
            val layout = textLayoutCache.getOrPut(label) {
                if (textLayoutCache.size >= 40) {
                    val firstKey = textLayoutCache.entries.iterator().next().key
                    textLayoutCache.remove(firstKey)
                }
                textMeasurer.measure(
                    text = label,
                    style = fontStyle.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            val drawColor = when {
                isRetroLcd -> Color(0xFF0F380F)
                isLightBoard -> Color(0xFF1A1D24)
                else -> popColor[i]
            }
            val x = (popX[i] * cellW - layout.size.width / 2f).coerceIn(4f, (boardW - layout.size.width - 4f).coerceAtLeast(4f))
            val y = (popY[i] * cellH - layout.size.height / 2f).coerceIn(4f, (boardH - layout.size.height - 4f).coerceAtLeast(4f))
            // Subtle crisp backing shadow for legibility on every background
            if (!isRetroLcd) {
                scope.drawText(
                    textLayoutResult = layout,
                    color = (if (isLightBoard) Color.White else Color.Black).copy(alpha = alpha * 0.72f),
                    topLeft = Offset(x + 1.5f, y + 1.5f)
                )
            }
            scope.drawText(
                textLayoutResult = layout,
                color = drawColor.copy(alpha = alpha),
                topLeft = Offset(x, y)
            )
        }
    }

    fun drawEdgeFlash(scope: DrawScope, boardSize: Size, stroke: Stroke) {
        if (edgeFlashAlpha <= 0.01f) return
        scope.drawRect(
            color = edgeFlashColor.copy(alpha = edgeFlashAlpha),
            topLeft = Offset.Zero,
            size = boardSize,
            style = stroke
        )
    }

    companion object {
        private const val MAX_PARTICLES = 64
        private const val MAX_POPUPS = 10
        private const val MAX_SEEN_FOODS = 24
        private const val SHAKE_DURATION_SEC = 0.16f
    }
}
