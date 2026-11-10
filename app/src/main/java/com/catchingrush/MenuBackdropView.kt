package com.catchingrush



import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import com.catchingrush.renderers.RodRenderer
import kotlin.math.max
import kotlin.math.sin

/**
 * Backdrop for the main menu. Reuses the game's own visual language: the wooden
 * floor gradient, the rack bar, and three hanging rods that sway gently. Kept
 * intentionally lightweight — no game loop, just a Choreographer-driven invalidate.
 *
 * The rods are drawn with the SAME RodRenderer the gameplay uses, so the menu and
 * the game share identity by construction.
 */
class MenuBackdropView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val rodRenderer: RodRenderer by lazy { RodRenderer(context) }

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pegPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val floorLipPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val floorFacePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val floorSeamPaint = Paint().apply {
        color = Color.parseColor("#3A2716")
        alpha = 180
    }
    private val floorPlankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1B1108")
        alpha = 130
        strokeWidth = 1.5f
    }
    private val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var elapsedSec = 0f
    private var lastFrameNs = 0L

    // Three decorative rods. Slot index drives sway phase.
    private data class DecorRod(
        val slot: Int,
        val color: RodColor,
        val xFraction: Float,   // 0..1 across usable width
        val lengthFraction: Float
    )

    private val decorRods = listOf(
        DecorRod(0, RodColor.YELLOW, 0.12f, 0.28f),
        DecorRod(2, RodColor.GREEN,  0.50f, 0.22f)  // shorter, behind sign
    )

    private var barY = 0f
    private var floorTopY = 0f
    private var screenW = 0f
    private var screenH = 0f
    private var rodHalf = 0f
    private var pegRadius = 0f
    private var hangStem = 0f

    init {
        setWillNotDraw(false)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        screenW = w.toFloat()
        screenH = h.toFloat()
        barY = screenH * 0.08f
        floorTopY = screenH * 0.78f
        rodHalf = screenW * 0.030f    // was 0.035f — even thinner
        pegRadius = screenW * 0.014f
        hangStem = screenW * 0.03f
        buildShaders()
        startAnimating()
    }

    private fun buildShaders() {
        if (screenW <= 0f || screenH <= 0f) return

        floorLipPaint.shader = LinearGradient(
            0f, floorTopY, 0f, floorTopY + screenH * 0.02f,
            Color.parseColor("#E8D6AE"),   // was FFF3D6 — less blinding
            Color.parseColor("#A88E60"),   // was C9A876
            Shader.TileMode.CLAMP
        )
        floorFacePaint.shader = LinearGradient(
            0f, floorTopY, 0f, screenH,
            Color.parseColor("#7A5636"), Color.parseColor("#241708"),
            Shader.TileMode.CLAMP
        )
    }

    private fun startAnimating() {
        if (isAttachedToWindow) postInvalidateOnAnimation()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        lastFrameNs = 0L
        postInvalidateOnAnimation()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (screenW <= 0f || screenH <= 0f) return

        // Advance time using System.nanoTime — no Choreographer import needed,
        // and precision is fine for a menu backdrop.
        val now = System.nanoTime()
        if (lastFrameNs != 0L) {
            val dt = (now - lastFrameNs) / 1_000_000_000f
            elapsedSec += dt.coerceAtMost(0.05f)
        }
        lastFrameNs = now

        drawFloor(canvas)
        drawRackBar(canvas)
        drawDecorRods(canvas)
        drawPegs(canvas)
        drawVignette(canvas)

        postInvalidateOnAnimation()
    }

    private fun drawFloor(canvas: Canvas) {
        val lipBottom = floorTopY + screenH * 0.02f
        canvas.drawRect(0f, floorTopY, screenW, lipBottom, floorLipPaint)
        canvas.drawRect(0f, lipBottom, screenW, lipBottom + 2f, floorSeamPaint)
        canvas.drawRect(0f, lipBottom + 2f, screenW, screenH, floorFacePaint)

        val faceTop = lipBottom + 2f
        val faceHeight = screenH - faceTop
        for (i in 1..3) {
            val y = faceTop + faceHeight * i / 4f
            val centerPull = (i / 4f) * screenH * 0.02f
            canvas.drawLine(0f, y + centerPull, screenW, y - centerPull, floorPlankPaint)
        }
        for (i in 0..5) {
            val topX = screenW * i / 5f
            val pull = (topX - screenW / 2f) * 0.25f
            canvas.drawLine(topX, faceTop, topX + pull, screenH, floorPlankPaint)
        }
    }

    /** Rack bar with pegs at each decor rod's animated x position. */
    private fun drawRackBar(canvas: Canvas) {
        val points = decorRods.map { rod ->
            val x = decorRodX(rod)
            val y = barY
            x to y
        }
        if (points.isEmpty()) return

        barPaint.shader = LinearGradient(
            0f, barY - 20f, 0f, barY + 20f,
            intArrayOf(
                Color.parseColor("#9A7548"),
                Color.parseColor("#4E3620"),
                Color.parseColor("#241708")
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        barPaint.style = Paint.Style.STROKE
        barPaint.strokeWidth = 16f
        barPaint.strokeCap = Paint.Cap.ROUND
        barPaint.strokeJoin = Paint.Join.ROUND

        val path = Path()
        points.forEachIndexed { i, (x, y) ->
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        canvas.drawPath(path, barPaint)
        barPaint.style = Paint.Style.FILL
    }

    private fun drawDecorRods(canvas: Canvas) {
        val rodLength = screenH * 0.20f    // was screenH * rod.lengthFraction
        for (rod in decorRods) {
            val pegX = decorRodX(rod)
            val pegY = barY
            val topY = pegY + hangStem
            // lengthFraction still used as a small variance so rods aren't identical
            val length = rodLength * (rod.lengthFraction / 0.30f)

            // Connector stem, matching gameplay
            pegPaint.shader = null
            pegPaint.color = Color.parseColor("#5A4634")
            pegPaint.alpha = 190
            pegPaint.strokeWidth = 3f
            canvas.drawLine(pegX, pegY, pegX, topY, pegPaint)
            pegPaint.alpha = 255

            rodRenderer.drawRod(
                canvas = canvas,
                color = rod.color,
                type = RodShape.ROD,
                cx = pegX,
                topY = topY,
                length = length,
                half = rodHalf,
                falling = false,
                timeSec = elapsedSec
            )
        }
    }

    private fun drawPegs(canvas: Canvas) {
        val light = Color.parseColor("#F5E9D5")
        val dark = Color.parseColor("#5A4634")
        for (rod in decorRods) {
            val x = decorRodX(rod)
            pegPaint.shader = RadialGradient(
                x - pegRadius * 0.3f, barY - pegRadius * 0.3f, pegRadius * 1.4f,
                intArrayOf(light, dark), floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(x, barY, pegRadius, pegPaint)
        }
        pegPaint.shader = null
    }

    private fun drawVignette(canvas: Canvas) {
        // Subtle radial darkening at the edges so the center title pops.
        vignettePaint.shader = RadialGradient(
            screenW / 2f, screenH * 0.42f, max(screenW, screenH) * 0.85f,
            intArrayOf(0x00000000, 0x00000000, 0x88000000.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, screenW, screenH, vignettePaint)
    }

    /** Gentle sway: each rod's x shifts by a small sine wave. */
    private fun decorRodX(rod: DecorRod): Float {
        val baseX = screenW * rod.xFraction
        val phase = rod.slot * 1.4f
        val amplitude = screenW * 0.012f
        val sway = amplitude * sin(elapsedSec * 1.6f + phase)
        return baseX + sway
    }
}