package com.catchingrush.renderers

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import com.catchingrush.R
import com.catchingrush.RodColor
import com.catchingrush.RodShape
import com.catchingrush.WorldObjects
import kotlin.math.min

class RodRenderer(private val context: Context) {

    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val decalPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val vectorCache = mutableMapOf<RodShape, Drawable>()

    // ---------------------------------------------------------------- color API

    fun colorFor(c: RodColor): Int = ContextCompat.getColor(context, baseRes(c))

    private fun baseRes(c: RodColor) = when (c) {
        RodColor.YELLOW -> R.color.primary
        RodColor.BLUE   -> R.color.secondary
        RodColor.GREEN  -> R.color.tertiary
        RodColor.RED    -> R.color.quaternary
    }

    // ---------------------------------------------------------------- entry point

    fun drawRod(
        canvas: Canvas,
        color: RodColor,
        type: RodShape,
        cx: Float,
        topY: Float,
        length: Float,
        half: Float,
        falling: Boolean = false,
        timeSec: Float = 0f
    ) {
        if (type == RodShape.ROD) {
            val bottomY = topY + length
            // if (falling) drawGlow(canvas, color, cx, topY, bottomY, half)
            drawPlainRod(canvas, color, cx, topY, bottomY, half)
            return
        }

        val drawable = getSvgDrawable(type) ?: return
        drawSvgObject(canvas, drawable, cx, topY, length, half)
    }

    /** Draws an object's picture centred in a square box (used by the HUD). */
    fun drawIcon(canvas: Canvas, type: RodShape, cx: Float, cy: Float, size: Float, alpha: Int = 255) {
        val drawable = getSvgDrawable(type) ?: return
        val dW = drawable.intrinsicWidth.toFloat().coerceAtLeast(1f)
        val dH = drawable.intrinsicHeight.toFloat().coerceAtLeast(1f)
        val scale = min(size / dW, size / dH)
        val w = dW * scale
        val h = dH * scale
        drawable.setBounds((cx - w / 2f).toInt(), (cy - h / 2f).toInt(), (cx + w / 2f).toInt(), (cy + h / 2f).toInt())
        drawable.alpha = alpha
        drawable.draw(canvas)
        drawable.alpha = 255
    }

    // ---------------------------------------------------------------- ROD (Canvas)

    private fun drawPlainRod(
        canvas: Canvas, color: RodColor,
        cx: Float, topY: Float, bottomY: Float, half: Float
    ) {
        val bodyColor = colorFor(color)
        bodyPaint.shader = cylinderShader(bodyColor, cx - half, cx + half)
        canvas.drawRoundRect(
            RectF(cx - half, topY, cx + half, bottomY),
            half, half, bodyPaint
        )
        bodyPaint.shader = null
        drawGlossStrip(canvas, cx, topY, bottomY, half)
    }

    private fun cylinderShader(bodyColor: Int, left: Float, right: Float): Shader {
        val highlight = blend(bodyColor, Color.WHITE, 0.70f)
        val midLight = blend(bodyColor, Color.WHITE, 0.22f)
        val shadow = blend(bodyColor, Color.BLACK, 0.50f)
        return LinearGradient(
            left, 0f, right, 0f,
            intArrayOf(shadow, bodyColor, midLight, highlight, midLight, bodyColor, shadow),
            floatArrayOf(0f, 0.14f, 0.30f, 0.42f, 0.58f, 0.80f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    private fun drawGlossStrip(canvas: Canvas, cx: Float, topY: Float, bottomY: Float, half: Float) {
        val length = bottomY - topY
        decalPaint.shader = null
        decalPaint.color = Color.WHITE
        decalPaint.alpha = 90
        val hlX = cx - half * 0.35f
        val hlHalfW = half * 0.11f
        val hlTop = topY + length * 0.12f
        val hlBottom = bottomY - length * 0.12f
        canvas.drawRoundRect(
            RectF(hlX - hlHalfW, hlTop, hlX + hlHalfW, hlBottom),
            hlHalfW, hlHalfW, decalPaint
        )
        decalPaint.alpha = 255
    }

    private fun drawGlow(canvas: Canvas, color: RodColor, cx: Float, topY: Float, bottomY: Float, half: Float) {
        glowPaint.shader = null
        glowPaint.color = colorFor(color)
        glowPaint.alpha = 55
        val glowHalf = half * 1.7f
        canvas.drawRoundRect(
            RectF(cx - glowHalf, topY - half * 0.4f, cx + glowHalf, bottomY + half * 0.4f),
            glowHalf, glowHalf, glowPaint
        )
        glowPaint.alpha = 255
    }

    // ---------------------------------------------------------------- SVG objects

    private fun getSvgDrawable(shape: RodShape): Drawable? {
        vectorCache[shape]?.let { return it }
        val resId = WorldObjects.svgResId(shape) ?: return null
        val d = ContextCompat.getDrawable(context, resId)?.mutate() ?: return null
        vectorCache[shape] = d
        return d
    }

    private fun drawSvgObject(
        canvas: Canvas,
        drawable: Drawable,
        cx: Float,
        topY: Float,
        length: Float,
        half: Float
    ) {
        val boxLeft = cx - half
        val boxTop = topY
        val boxW = half * 2f
        val boxH = length

        val dW = drawable.intrinsicWidth.toFloat().coerceAtLeast(1f)
        val dH = drawable.intrinsicHeight.toFloat().coerceAtLeast(1f)

        val scale = min(boxW / dW, boxH / dH)
        val drawW = (dW * scale).toInt()
        val drawH = (dH * scale).toInt()

        val drawLeft = (boxLeft + (boxW - drawW) / 2f).toInt()
        val drawTop = boxTop.toInt()

        drawable.setBounds(drawLeft, drawTop, drawLeft + drawW, drawTop + drawH)
        drawable.draw(canvas)
    }

    // ---------------------------------------------------------------- helpers

    private fun blend(base: Int, target: Int, t: Float): Int {
        val r = (Color.red(base) + (Color.red(target) - Color.red(base)) * t).toInt().coerceIn(0, 255)
        val g = (Color.green(base) + (Color.green(target) - Color.green(base)) * t).toInt().coerceIn(0, 255)
        val b = (Color.blue(base) + (Color.blue(target) - Color.blue(base)) * t).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}