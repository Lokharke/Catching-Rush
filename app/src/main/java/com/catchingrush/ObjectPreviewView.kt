package com.catchingrush

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.View
import com.catchingrush.renderers.RodRenderer

class ObjectPreviewView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    var shape: RodShape = RodShape.ROD
        set(value) { field = value; invalidate() }

    var color: RodColor = RodColor.YELLOW
        set(value) { field = value; invalidate() }

    private val renderer = RodRenderer(context)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        if (width == 0 || height == 0) return

        val cx = width / 2f

        // 1. Force the object to use 90% of the View's HEIGHT
        val length = height.toFloat() * 0.9f

        // 2. Force the object to use 60% of the View's WIDTH for its thickness
        // This makes the bottle fatter and the candle wider
        val half = width.toFloat() * 0.30f

        // 3. Center it vertically
        val topY = (height - length) / 2f

        renderer.drawRod(canvas, color, shape, cx, topY, length, half, false, 0f)
    }
}