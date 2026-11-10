package com.catchingrush

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import kotlin.random.Random

class FallingRodsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private data class Rod(
        var x: Float,
        var y: Float,
        var lengthPx: Float,
        var speedPxPerSec: Float,
        var color: Int,
        var alpha: Int
    )

    // --- ambient tuning: subtle, sparse, slow ---
    private val rodCount = 6
    private val rodWidthDp = 10f
    private val rodLengthMinFraction = 0.05f
    private val rodLengthMaxFraction = 0.11f
    private val speedMin = 0.10f       // screen-heights per second
    private val speedMax = 0.20f

    private val rodPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val rodColors: List<Int> by lazy {
        listOf(
            ContextCompat.getColor(context, R.color.primary),
            ContextCompat.getColor(context, R.color.secondary),
            ContextCompat.getColor(context, R.color.tertiary),
            ContextCompat.getColor(context, R.color.quaternary)
        )
    }

    private val rods = mutableListOf<Rod>()
    private var rodWidthPx = 0f
    private var lastFrameNs = 0L
    private var running = false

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

    init {
        setWillNotDraw(false)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) {
            rodWidthPx = rodWidthDp * resources.displayMetrics.density
            if (rods.isEmpty()) {
                spawnAll(w.toFloat(), h.toFloat())
            }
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

    private fun spawnAll(w: Float, h: Float) {
        rods.clear()
        for (i in 0 until rodCount) {
            rods.add(newRod(w, h, spreadInitial = true))
        }
    }

    private fun newRod(w: Float, h: Float, spreadInitial: Boolean): Rod {
        val lengthFraction = rodLengthMinFraction +
                Random.nextFloat() * (rodLengthMaxFraction - rodLengthMinFraction)
        val length = h * lengthFraction
        val x = Random.nextFloat() * (w - rodWidthPx)
        val y = if (spreadInitial) {
            // Distribute across the whole screen on first spawn, so we don't
            // start with a cluster above the top edge.
            -length + Random.nextFloat() * h
        } else {
            -length
        }
        val speed = h * (speedMin + Random.nextFloat() * (speedMax - speedMin))
        val alpha = 40 + Random.nextInt(30)             // 0.16–0.27
        return Rod(
            x = x,
            y = y,
            lengthPx = length,
            speedPxPerSec = speed,
            color = desaturate(rodColors.random()),
            alpha = alpha
        )
    }

    private fun advance(dtSec: Float) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        for (i in rods.indices) {
            val r = rods[i]
            r.y += r.speedPxPerSec * dtSec
            if (r.y > h) {
                rods[i] = newRod(w, h, spreadInitial = false)
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val half = rodWidthPx / 2f
        for (r in rods) {
            val rect = RectF(r.x, r.y, r.x + rodWidthPx, r.y + r.lengthPx)
            rodPaint.shader = null
            rodPaint.color = r.color
            rodPaint.alpha = r.alpha
            canvas.drawRoundRect(rect, half, half, rodPaint)
        }
        rodPaint.alpha = 255
    }

    /** Blend the rod color toward the background so it reads as ambient texture. */
    private fun desaturate(color: Int): Int {
        val bg = 0xFF1A1024.toInt()
        return blend(color, bg, 0.5f)
    }

    private fun blend(base: Int, target: Int, t: Float): Int {
        val r = (Color.red(base) + (Color.red(target) - Color.red(base)) * t).toInt().coerceIn(0, 255)
        val g = (Color.green(base) + (Color.green(target) - Color.green(base)) * t).toInt().coerceIn(0, 255)
        val b = (Color.blue(base) + (Color.blue(target) - Color.blue(base)) * t).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}