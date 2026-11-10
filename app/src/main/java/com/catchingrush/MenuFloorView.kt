package com.catchingrush

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View

/**
 * Static floor for the main menu. Draws the same three-part floor as the game:
 * a bright highlight lip at the top, a dark seam line, and a receding face with
 * converging plank lines. Purely decorative.
 */
class MenuFloorView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val lipPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val facePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val seamPaint = Paint().apply {
        color = Color.parseColor("#3A2716")
        alpha = 180
    }
    private val plankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1B1108")
        alpha = 130
        strokeWidth = 1.5f
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        buildShaders(w.toFloat(), h.toFloat())
    }

    private fun buildShaders(w: Float, h: Float) {
        val lipH = h * 0.08f    // lip takes top 8% of the floor strip

        lipPaint.shader = LinearGradient(
            0f, 0f, 0f, lipH,
            Color.parseColor("#FFF3D6"),
            Color.parseColor("#C9A876"),
            Shader.TileMode.CLAMP
        )

        facePaint.shader = LinearGradient(
            0f, lipH, 0f, h,
            Color.parseColor("#7A5636"),
            Color.parseColor("#241708"),
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val lipH = h * 0.08f

        // 1. Lip
        canvas.drawRect(0f, 0f, w, lipH, lipPaint)

        // 2. Seam
        canvas.drawRect(0f, lipH, w, lipH + 2f, seamPaint)

        // 3. Face
        val faceTop = lipH + 2f
        canvas.drawRect(0f, faceTop, w, h, facePaint)

        // 4. Horizontal plank seams (converging slightly toward center)
        val faceH = h - faceTop
        for (i in 1..3) {
            val y = faceTop + faceH * i / 4f
            val centerPull = (i / 4f) * h * 0.06f
            canvas.drawLine(0f, y + centerPull, w, y - centerPull, plankPaint)
        }

        // 5. Vertical plank seams (converging toward a central vanishing point)
        for (i in 0..5) {
            val topX = w * i / 5f
            val pull = (topX - w / 2f) * 0.25f
            canvas.drawLine(topX, faceTop, topX + pull, h, plankPaint)
        }
    }
}