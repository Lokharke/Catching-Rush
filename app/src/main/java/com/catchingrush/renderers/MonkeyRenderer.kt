package com.catchingrush

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

class MonkeyRenderer(private val context: Context) {

    enum class Expression { NEUTRAL, HAPPY, EXCITED, SAD }

    private val furBrown    = Color.parseColor("#8B5A2B")
    private val furDark     = Color.parseColor("#5C3A1A")
    private val faceCream   = Color.parseColor("#F5D6B0")
    private val muzzleCream = Color.parseColor("#FFF0D6")
    private val earInner    = Color.parseColor("#C98B5E")
    private val bellyShade  = Color.parseColor("#6B4220")
    private val outline     = Color.parseColor("#1F0E05")

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun draw(
        canvas: Canvas,
        centerX: Float,
        groundY: Float,
        heightPx: Float,
        leftArmAngleDeg: Float,
        rightArmAngleDeg: Float,
        expression: Expression,
        headTiltDeg: Float = 0f,
        lookUp: Boolean = false,
        fallRotationDeg: Float = 0f,
        fallDropPx: Float = 0f,
        headgearColor: Int? = null,
        headgearPulse: Float
    ) {
        canvas.save()
        canvas.rotate(fallRotationDeg, centerX, groundY)
        canvas.translate(0f, fallDropPx)

        val s = heightPx
        val headR    = s * 0.15f
        val headCy   = groundY - s * 0.82f
        val bodyTopY = headCy + headR * 0.85f
        val bodyBotY = groundY - s * 0.28f
        val bodyHalf = s * 0.11f

        val legTopY   = bodyBotY
        val legBotY   = groundY - s * 0.02f
        val legHalf   = s * 0.036f
        val leftLegX  = centerX - s * 0.060f
        val rightLegX = centerX + s * 0.060f

        val shoulderY      = bodyTopY + s * 0.04f
        val armLen         = s * 0.32f
        val armW           = s * 0.050f
        val shoulderLeftX  = centerX - bodyHalf + armW * 0.5f
        val shoulderRightX = centerX + bodyHalf - armW * 0.5f

        drawTail(canvas, centerX, bodyBotY, s)
        drawLeg(canvas, leftLegX, legTopY, legBotY, legHalf, s)
        drawLeg(canvas, rightLegX, legTopY, legBotY, legHalf, s)

        paint.shader = null
        paint.color = furBrown
        canvas.drawRoundRect(RectF(centerX - bodyHalf, bodyTopY, centerX + bodyHalf, bodyBotY), s * 0.055f, s * 0.055f, paint)
        paint.color = bellyShade
        paint.alpha = 70
        canvas.drawRoundRect(RectF(centerX - bodyHalf * 0.5f, bodyTopY + s * 0.03f, centerX + bodyHalf * 0.5f, bodyBotY - s * 0.02f), s * 0.03f, s * 0.03f, paint)
        paint.alpha = 255

        drawArm(canvas, shoulderLeftX, shoulderY, armLen, armW, leftArmAngleDeg, s)
        drawArm(canvas, shoulderRightX, shoulderY, armLen, armW, rightArmAngleDeg, s)

        val combinedTilt = headTiltDeg + if (lookUp) -5f else 0f
        canvas.save()
        canvas.rotate(combinedTilt, centerX, headCy + headR * 0.8f)
        drawHead(canvas, centerX, headCy, headR, expression, s, lookUp)

        // --- HEADGEAR ---
        if (headgearColor != null) {
            canvas.save()
            // Scale the antennae around the top of the head
            canvas.scale(headgearPulse, headgearPulse, centerX, headCy - headR * 0.8f)

            val hgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = headgearColor }
            val hgDark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2A1A10")
                style = Paint.Style.STROKE
                strokeWidth = s * 0.014f
                strokeCap = Paint.Cap.ROUND
            }

            val baseY = headCy - headR * 0.8f
            val topY = headCy - headR * 1.7f
            val leftX = centerX - headR * 0.5f
            val rightX = centerX + headR * 0.5f

            canvas.drawLine(leftX, baseY, leftX, topY, hgDark)
            canvas.drawLine(rightX, baseY, rightX, topY, hgDark)

            canvas.drawCircle(leftX, topY, headR * 0.35f, hgPaint)
            canvas.drawCircle(rightX, topY, headR * 0.35f, hgPaint)

            val hlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; alpha = 120 }
            canvas.drawCircle(leftX - headR * 0.1f, topY - headR * 0.1f, headR * 0.1f, hlPaint)
            canvas.drawCircle(rightX - headR * 0.1f, topY - headR * 0.1f, headR * 0.1f, hlPaint)

            canvas.restore()
        }

        canvas.restore()
        canvas.restore()
    }

    fun handPosition(centerX: Float, groundY: Float, heightPx: Float, side: Int, armAngleDeg: Float): Pair<Float, Float> {
        val s = heightPx
        val headR    = s * 0.15f
        val headCy   = groundY - s * 0.82f
        val bodyTopY = headCy + headR * 0.85f
        val bodyHalf = s * 0.11f
        val armLen   = s * 0.32f
        val armW     = s * 0.050f
        val shoulderY = bodyTopY + s * 0.04f
        val shoulderX = if (side < 0) centerX - bodyHalf + armW * 0.5f else centerX + bodyHalf - armW * 0.5f

        val rad = Math.toRadians(armAngleDeg.toDouble())
        val hx = shoulderX - (armLen * kotlin.math.sin(rad)).toFloat()
        val hy = shoulderY + (armLen * kotlin.math.cos(rad)).toFloat()
        return hx to hy
    }

    private fun drawTail(canvas: Canvas, centerX: Float, bodyBotY: Float, s: Float) {
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = s * 0.028f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = furBrown
        val p = Path().apply {
            val x0 = centerX + s * 0.10f
            val y0 = bodyBotY - s * 0.05f
            moveTo(x0, y0)
            quadTo(x0 + s * 0.30f, y0 + s * 0.10f, x0 + s * 0.28f, y0 + s * 0.35f)
            quadTo(x0 + s * 0.20f, y0 + s * 0.55f, x0 + s * 0.05f, y0 + s * 0.42f)
        }
        canvas.drawPath(p, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawLeg(canvas: Canvas, hipX: Float, hipTopY: Float, hipBotY: Float, legHalf: Float, s: Float) {
        val legLen = hipBotY - hipTopY
        paint.color = furBrown
        canvas.drawRoundRect(RectF(hipX - legHalf, hipTopY, hipX + legHalf, hipTopY + legLen * 0.9f), legHalf, legHalf, paint)
        paint.color = furDark
        canvas.drawOval(RectF(hipX - legHalf * 1.4f, hipTopY + legLen * 0.85f, hipX + legHalf * 1.4f, hipTopY + legLen), paint)
    }

    private fun drawArm(canvas: Canvas, shoulderX: Float, shoulderY: Float, armLen: Float, armW: Float, rotationDeg: Float, s: Float) {
        canvas.save()
        canvas.rotate(rotationDeg, shoulderX, shoulderY)
        paint.color = furBrown
        canvas.drawRoundRect(RectF(shoulderX - armW, shoulderY, shoulderX + armW, shoulderY + armLen * 0.62f), armW, armW, paint)
        paint.color = faceCream
        canvas.drawRoundRect(RectF(shoulderX - armW * 0.85f, shoulderY + armLen * 0.58f, shoulderX + armW * 0.85f, shoulderY + armLen), armW * 0.85f, armW * 0.85f, paint)
        canvas.drawCircle(shoulderX, shoulderY + armLen, armW * 1.10f, paint)
        canvas.restore()
    }

    private fun drawHead(canvas: Canvas, headCx: Float, headCy: Float, headR: Float, expression: Expression, s: Float, lookUp: Boolean) {
        paint.color = furBrown
        canvas.drawCircle(headCx - headR * 1.05f, headCy, headR * 0.38f, paint)
        canvas.drawCircle(headCx + headR * 1.05f, headCy, headR * 0.38f, paint)
        paint.color = earInner
        canvas.drawCircle(headCx - headR * 1.05f, headCy, headR * 0.22f, paint)
        canvas.drawCircle(headCx + headR * 1.05f, headCy, headR * 0.22f, paint)

        paint.color = furBrown
        canvas.drawCircle(headCx, headCy, headR, paint)

        paint.color = faceCream
        canvas.drawOval(RectF(headCx - headR * 0.78f, headCy - headR * 0.35f, headCx + headR * 0.78f, headCy + headR * 0.90f), paint)

        paint.color = muzzleCream
        canvas.drawOval(RectF(headCx - headR * 0.45f, headCy + headR * 0.28f, headCx + headR * 0.45f, headCy + headR * 0.72f), paint)

        val eyeY = headCy - headR * 0.05f
        val eyeDx = headR * 0.28f
        val pupilShiftY = if (lookUp) -headR * 0.08f else 0f

        paint.color = Color.WHITE
        canvas.drawCircle(headCx - eyeDx, eyeY, headR * 0.14f, paint)
        canvas.drawCircle(headCx + eyeDx, eyeY, headR * 0.14f, paint)

        paint.color = outline
        canvas.drawCircle(headCx - eyeDx, eyeY + pupilShiftY, headR * 0.07f, paint)
        canvas.drawCircle(headCx + eyeDx, eyeY + pupilShiftY, headR * 0.07f, paint)

        paint.color = outline
        canvas.drawCircle(headCx - headR * 0.09f, headCy + headR * 0.40f, headR * 0.05f, paint)
        canvas.drawCircle(headCx + headR * 0.09f, headCy + headR * 0.40f, headR * 0.05f, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = headR * 0.08f
        paint.strokeCap = Paint.Cap.ROUND

        when (expression) {
            Expression.NEUTRAL, Expression.HAPPY -> {
                paint.color = outline
                canvas.drawArc(RectF(headCx - headR * 0.32f, headCy + headR * 0.44f, headCx + headR * 0.32f, headCy + headR * 0.70f), 0f, 180f, false, paint)
            }
            Expression.EXCITED -> {
                paint.style = Paint.Style.FILL
                paint.color = outline
                canvas.drawArc(RectF(headCx - headR * 0.38f, headCy + headR * 0.42f, headCx + headR * 0.38f, headCy + headR * 0.85f), 0f, 180f, true, paint)
                paint.style = Paint.Style.STROKE
            }
            Expression.SAD -> {
                paint.color = outline
                canvas.drawArc(RectF(headCx - headR * 0.32f, headCy + headR * 0.60f, headCx + headR * 0.32f, headCy + headR * 0.86f), 0f, -180f, false, paint)
            }
        }
        paint.style = Paint.Style.FILL
        paint.strokeWidth = 0f
    }
}