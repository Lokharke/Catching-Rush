package com.catchingrush.characters

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.catchingrush.R
import com.catchingrush.RodColor
import com.catchingrush.renderers.RodRenderer
import com.catchingrush.RodShape
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Base class for the menu mascot animation. Handles the phase machine, the
 * rope animation, the caught-rod tracking. Subclasses implement
 * [drawPerson] to render the actual character.
 */
abstract class PersonCatchView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var rodType: RodShape = RodShape.ROD
        set(value) {
            if (field == value) return
            field = value
            if (viewW > 0f) {
                setupNewCycle()
            }
            invalidate()
        }

    protected val rodColors by lazy {
        listOf(
            ContextCompat.getColor(context, R.color.primary),
            ContextCompat.getColor(context, R.color.secondary),
            ContextCompat.getColor(context, R.color.tertiary),
            ContextCompat.getColor(context, R.color.quaternary)
        )
    }

    protected val rodRenderer: RodRenderer by lazy { RodRenderer(context) }

    protected val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    // ---- phases ----
    protected enum class Phase { HANGING, FALLING, CAUGHT }
    protected var phase = Phase.HANGING
    protected var phaseSec = 0f

    protected val hangingSec = 0.8f
    protected val fallingSec = 0.7f
    protected val caughtSec  = 0.55f

    protected data class HangRod(
        val slot: Int,
        val color: Int,
        val lengthFrac: Float
    )

    protected var hangRods: List<HangRod> = emptyList()
    protected var currentRodIndex = 0

    // ---- animation state ----
    protected var elapsedSec = 0f
    private var lastFrameNs = 0L
    private var running = false

    // ---- geometry ----
    protected var groundY = 0f
    protected var scale = 1f
    protected var viewW = 0f
    protected var viewH = 0f
    protected var centerX = 0f

    protected val centerXFraction = 0.5f
    protected var lineWidthFraction: Float = 0.55f
    protected val lineYFrac = 0.06f
    protected val slotCount = 3

    // ---- fishing line ----
    protected val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F2C230")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val ticker = object : Runnable {
        override fun run() {
            if (!running) return
            val now = System.nanoTime()
            if (lastFrameNs == 0L) lastFrameNs = now
            val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceAtMost(0.05f)
            lastFrameNs = now
            advance(dt)
            invalidate()
            postOnAnimation(this)
        }
    }

    init { setWillNotDraw(false) }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) {
            viewW = w.toFloat()
            viewH = h.toFloat()
            groundY = h.toFloat() + 20f
            centerX = viewW * centerXFraction

            // INCREASE THE SCALE HERE
            // Changed from (h * 0.65f).coerceAtMost(260f)
            // to (h * 0.85f).coerceAtMost(350f)
            scale = (h * 0.85f).coerceAtMost(350f)

            linePaint.strokeWidth = scale * 0.008f
            linePaint.pathEffect = DashPathEffect(
                floatArrayOf(scale * 0.04f, scale * 0.03f), 0f
            )

            if (hangRods.isEmpty()) setupNewCycle()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        running = true
        lastFrameNs = 0L
        postOnAnimation(ticker)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        running = false
        removeCallbacks(ticker)
    }

    // ---------------------------------------------------------------- cycle

    protected fun setupNewCycle() {
        val shuffled = rodColors.shuffled()
        hangRods = (0 until slotCount).map { slot ->
            HangRod(
                slot = slot,
                color = shuffled[slot % shuffled.size],
                lengthFrac = 0.55f + Random.Default.nextFloat() * 0.15f
            )
        }
        currentRodIndex = Random.Default.nextInt(slotCount)
        phase = Phase.HANGING
        phaseSec = 0f
    }

    private fun advance(dtSec: Float) {
        elapsedSec += dtSec
        phaseSec += dtSec

        when (phase) {
            Phase.HANGING -> {
                if (phaseSec >= hangingSec) {
                    phase = Phase.FALLING
                    phaseSec = 0f
                }
            }
            Phase.FALLING -> {
                if (phaseSec >= fallingSec * 0.7f) {
                    phase = Phase.CAUGHT
                    phaseSec = 0f
                }
            }
            Phase.CAUGHT -> {
                if (phaseSec >= caughtSec) {
                    setupNewCycle()
                }
            }
        }
    }

    // ---------------------------------------------------------------- geometry

    protected fun lineY(): Float = viewH * lineYFrac
    protected fun handY(): Float = groundY - scale * 0.70f
    protected fun rodLengthFor(rod: HangRod): Float = scale * 0.55f * rod.lengthFrac
    protected fun rodHalf(): Float = scale * 0.085f

    protected fun slotX(slot: Int): Float {
        val lineW = viewW * lineWidthFraction
        val left = (viewW - lineW) / 2f
        val pad = lineW * 0.15f
        val usable = lineW - pad * 2f
        val t = if (slotCount == 1) 0.5f else slot / (slotCount - 1).toFloat()
        return left + pad + usable * t
    }

    protected fun currentRodBottomY(): Float {
        val rod = hangRods.getOrNull(currentRodIndex) ?: return lineY()
        val lineY = lineY()
        val rodLen = rodLengthFor(rod)

        return when (phase) {
            Phase.HANGING -> lineY + scale * 0.02f + rodLen
            Phase.FALLING -> {
                val p = (phaseSec / (fallingSec * 0.7f)).coerceIn(0f, 1f)
                val eased = p * p
                val startBottomY = lineY + scale * 0.02f + rodLen
                val endBottomY = handY()
                startBottomY + (endBottomY - startBottomY) * eased
            }
            Phase.CAUGHT -> handY()
        }
    }

    // ---------------------------------------------------------------- draw

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (scale <= 0f || viewW <= 0f) return

        drawHangLine(canvas)
        drawHangingRods(canvas)
        drawAnimatingRod(canvas)
        drawPerson(canvas)
    }

    private fun drawHangLine(canvas: Canvas) {
        val y = lineY()
        val lineW = viewW * lineWidthFraction
        val left = (viewW - lineW) / 2f
        val right = left + lineW
        val halfH = (scale * 0.012f).coerceAtLeast(2f)

        paint.shader = null
        paint.color = Color.parseColor("#F2C230")
        paint.alpha = 220
        canvas.drawRect(left, y - halfH, right, y + halfH, paint)

        paint.alpha = 30
        canvas.drawRect(left, y + halfH, right, y + halfH + scale * 0.08f, paint)

        paint.color = Color.parseColor("#C9A876")
        paint.alpha = 255
        val pegR = scale * 0.020f
        for (i in 0 until slotCount) {
            val x = slotX(i)
            canvas.drawCircle(x, y, pegR, paint)
        }
        paint.alpha = 255
    }

    private fun drawHangingRods(canvas: Canvas) {
        for ((index, rod) in hangRods.withIndex()) {
            val animating = index == currentRodIndex &&
                    (phase == Phase.FALLING || phase == Phase.CAUGHT)
            if (animating) continue

            val x = slotX(rod.slot)
            val lineY = lineY()
            val rodLen = rodLengthFor(rod)
            val rodHalf = rodHalf()
            val rodTopY = lineY + scale * 0.02f

            paint.shader = null
            paint.color = Color.parseColor("#5A4634")
            paint.alpha = 190
            paint.strokeWidth = 2f
            canvas.drawLine(x, lineY, x, rodTopY, paint)
            paint.alpha = 255

            rodRenderer.drawRod(
                canvas = canvas,
                color = rodColorToRodColor(rod.color),
                type = rodType,
                cx = x,
                topY = rodTopY,
                length = rodLen,
                half = rodHalf,
                falling = false,
                timeSec = elapsedSec
            )
        }
    }

    private fun drawAnimatingRod(canvas: Canvas) {
        if (phase != Phase.FALLING && phase != Phase.CAUGHT) return
        val rod = hangRods.getOrNull(currentRodIndex) ?: return

        val x = slotX(rod.slot)
        val rodLen = rodLengthFor(rod)
        val rodHalf = rodHalf()
        val bottomY = currentRodBottomY()

        val handPos = handPosition()
        val handX = handPos.first
        val handYPos = handPos.second

        val pullProgress = if (phase == Phase.CAUGHT) {
            (phaseSec / caughtSec).coerceIn(0f, 1f)
        } else 0f
        val eased = easeInOutQuad(pullProgress)

        val curX: Float
        val curY: Float
        val shrink: Float

        if (phase == Phase.FALLING) {
            curX = x
            curY = bottomY - rodLen / 2f
            shrink = 1f
        } else {
            val startX = x
            val startY = handY() - rodLen / 2f
            val endX = handX
            val endY = handYPos
            val bowY = -scale * 0.06f * (1f - eased) * eased * 4f

            curX = startX + (endX - startX) * eased
            curY = startY + (endY - startY) * eased + bowY
            shrink = 1f - eased * 0.72f
        }

        // Fishing line from hand to rod during CAUGHT.
        if (phase == Phase.CAUGHT) {
            val lineAlpha = ((1f - eased * 0.4f) * 220).toInt().coerceIn(0, 255)
            linePaint.alpha = lineAlpha
            canvas.drawLine(handX, handYPos, curX, curY, linePaint)
            linePaint.alpha = 255
        }

        val finalLength = rodLen * shrink
        val finalHalf = rodHalf * shrink
        val rodTopY = curY - finalLength / 2f

        canvas.save()
        canvas.rotate(eased * 35f, curX, curY)
        rodRenderer.drawRod(
            canvas = canvas,
            color = rodColorToRodColor(rod.color),
            type = rodType,
            cx = curX,
            topY = rodTopY,
            length = finalLength,
            half = finalHalf,
            falling = false,
            timeSec = elapsedSec
        )
        canvas.restore()

        // Sparkle at arrival.
        if (phase == Phase.CAUGHT && pullProgress > 0.85f) {
            val sparkProgress = (pullProgress - 0.85f) / 0.15f
            val sparkleAlpha = ((1f - sparkProgress) * 255).toInt()
            if (sparkleAlpha > 0) {
                val sparkleR = scale * 0.10f * (1f + sparkProgress)
                paint.color = Color.WHITE
                paint.alpha = sparkleAlpha
                canvas.drawCircle(handX, handYPos, sparkleR, paint)
                for (i in 0 until 4) {
                    val angle = i * 90f + sparkProgress * 180f
                    val rad = Math.toRadians(angle.toDouble())
                    val dx = (cos(rad) * sparkleR * 2.2f).toFloat()
                    val dy = (sin(rad) * sparkleR * 2.2f).toFloat()
                    canvas.drawCircle(handX + dx, handYPos + dy, sparkleR * 0.35f, paint)
                }
                paint.alpha = 255
            }
        }
    }

    // ---------------------------------------------------------------- helpers

    protected fun activeSide(): Int {
        val rod = hangRods.getOrNull(currentRodIndex) ?: return 1
        return if (slotX(rod.slot) > centerX) 1 else -1
    }

    protected fun activeShoulderX(): Float {
        val s = scale
        val bodyHalf = s * 0.11f
        val armW = s * 0.048f
        return if (activeSide() > 0) centerX + bodyHalf - armW * 0.5f
        else centerX - bodyHalf + armW * 0.5f
    }

    protected fun shoulderY(): Float {
        val s = scale
        val headR = s * 0.13f
        val headCy = groundY - s * 0.72f
        val bodyTopY = headCy + headR * 0.9f
        return bodyTopY + s * 0.035f
    }

    protected fun activeArmAngle(): Float {
        if (phase != Phase.CAUGHT) {
            return if (activeSide() > 0) -15f else 15f
        }
        val rod = hangRods.getOrNull(currentRodIndex) ?: return 0f
        val rodX = slotX(rod.slot)
        val side = activeSide()
        val shoulderX = if (side > 0) centerX + scale * 0.11f - scale * 0.024f
        else centerX - scale * 0.11f + scale * 0.024f
        val shoulderY = shoulderY()

        val targetY = handY() - rodLengthFor(rod) * 0.5f

        val dx = rodX - shoulderX
        val dy = targetY - shoulderY
        val angleRad = Math.atan2(-dx.toDouble(), dy.toDouble())
        return Math.toDegrees(angleRad).toFloat().coerceIn(-175f, 175f)
    }

    protected fun handPosition(): Pair<Float, Float> {
        val side = activeSide()
        val shoulderX = if (side > 0) centerX + scale * 0.11f - scale * 0.024f
        else centerX - scale * 0.11f + scale * 0.024f
        val shoulderY = shoulderY()
        val armLen = scale * 0.32f
        val angle = activeArmAngle()
        val rad = Math.toRadians(angle.toDouble())
        val hx = shoulderX - (armLen * sin(rad)).toFloat()
        val hy = shoulderY + (armLen * cos(rad)).toFloat()
        return hx to hy
    }

    protected fun rodColorToRodColor(colorInt: Int): RodColor {
        val palette = rodColors
        var bestIdx = 0
        var bestDist = Int.MAX_VALUE
        val r = Color.red(colorInt)
        val g = Color.green(colorInt)
        val b = Color.blue(colorInt)
        for (i in palette.indices) {
            val c = palette[i]
            val dr = r - Color.red(c)
            val dg = g - Color.green(c)
            val db = b - Color.blue(c)
            val d = dr * dr + dg * dg + db * db
            if (d < bestDist) {
                bestDist = d
                bestIdx = i
            }
        }
        return when (bestIdx) {
            0 -> RodColor.YELLOW
            1 -> RodColor.BLUE
            2 -> RodColor.GREEN
            else -> RodColor.RED
        }
    }

    protected fun easeInOutQuad(t: Float): Float =
        if (t < 0.5f) 2f * t * t
        else 1f - (-2f * t + 2f) * (-2f * t + 2f) / 2f

    /** Subclasses draw their character here. */
    protected abstract fun drawPerson(canvas: Canvas)
}