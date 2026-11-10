package com.catchingrush

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.sin

class BoyRenderer(private val context: Context) {

    enum class Expression { NEUTRAL, HAPPY, EXCITED, SAD }

    private val skinTone     = Color.parseColor("#F5C99B")
    private val hairBrown    = Color.parseColor("#5A3A22")
    private val shirtBlue    = Color.parseColor("#4A6FA5")
    private val shirtShade   = Color.parseColor("#37507A")
    private val shortsGreen  = Color.parseColor("#5C7A4A")
    private val shoeBrown    = Color.parseColor("#4A2F1A")
    private val outline      = Color.parseColor("#1F0E05")
    private val sadMouth     = Color.parseColor("#7A4A2A")
    private val blush        = Color.parseColor("#F0A0A0")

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
        val headR    = s * 0.13f
        val headCy   = groundY - s * 0.85f
        val bodyTopY = headCy + headR * 0.9f
        val bodyBotY = groundY - s * 0.28f
        val bodyHalf = s * 0.11f

        val legTopY   = bodyBotY
        val legBotY   = groundY - s * 0.02f
        val legHalf   = s * 0.034f
        val leftLegX  = centerX - s * 0.06f
        val rightLegX = centerX + s * 0.06f

        val shoulderY      = bodyTopY + s * 0.04f
        val armLen         = s * 0.32f
        val armW           = s * 0.048f
        val shoulderLeftX  = centerX - bodyHalf + armW * 0.5f
        val shoulderRightX = centerX + bodyHalf - armW * 0.5f

        drawLeg(canvas, leftLegX, legTopY, legBotY, legHalf, s)
        drawLeg(canvas, rightLegX, legTopY, legBotY, legHalf, s)

        paint.shader = null
        paint.color = shirtBlue
        canvas.drawRoundRect(
            RectF(centerX - bodyHalf, bodyTopY, centerX + bodyHalf, bodyBotY),
            s * 0.05f, s * 0.05f, paint
        )
        paint.color = shirtShade
        paint.alpha = 90
        canvas.drawRect(centerX + bodyHalf * 0.35f, bodyTopY, centerX + bodyHalf, bodyBotY, paint)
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

    fun handPosition(
        centerX: Float,
        groundY: Float,
        heightPx: Float,
        side: Int,
        armAngleDeg: Float
    ): Pair<Float, Float> {
        val s = heightPx
        val headR    = s * 0.13f
        val headCy   = groundY - s * 0.85f
        val bodyTopY = headCy + headR * 0.9f
        val bodyHalf = s * 0.11f
        val armLen   = s * 0.32f
        val armW     = s * 0.048f
        val shoulderY = bodyTopY + s * 0.04f
        val shoulderX = if (side < 0) centerX - bodyHalf + armW * 0.5f
        else centerX + bodyHalf - armW * 0.5f

        val rad = Math.toRadians(armAngleDeg.toDouble())
        val hx = shoulderX - (armLen * sin(rad)).toFloat()
        val hy = shoulderY + (armLen * cos(rad)).toFloat()
        return hx to hy
    }

    private fun drawLeg(canvas: Canvas, hipX: Float, hipTopY: Float, hipBotY: Float, legHalf: Float, s: Float) {
        val legLen = hipBotY - hipTopY
        paint.shader = null
        paint.color = shortsGreen
        canvas.drawRoundRect(
            RectF(hipX - legHalf, hipTopY, hipX + legHalf, hipTopY + legLen * 0.55f),
            legHalf, legHalf, paint
        )
        paint.color = skinTone
        canvas.drawRoundRect(
            RectF(hipX - legHalf * 0.85f, hipTopY + legLen * 0.55f, hipX + legHalf * 0.85f, hipTopY + legLen * 0.95f),
            legHalf * 0.85f, legHalf * 0.85f, paint
        )
        paint.color = shoeBrown
        canvas.drawRoundRect(
            RectF(hipX - legHalf * 1.30f, hipTopY + legLen * 0.90f, hipX + legHalf * 1.30f, hipTopY + legLen),
            s * 0.022f, s * 0.022f, paint
        )
    }

    private fun drawArm(canvas: Canvas, shoulderX: Float, shoulderY: Float, armLen: Float, armW: Float, rotationDeg: Float, s: Float) {
        canvas.save()
        canvas.rotate(rotationDeg, shoulderX, shoulderY)
        paint.shader = null
        paint.color = shirtBlue
        canvas.drawRoundRect(RectF(shoulderX - armW, shoulderY, shoulderX + armW, shoulderY + armLen * 0.62f), armW, armW, paint)
        paint.color = skinTone
        canvas.drawRoundRect(RectF(shoulderX - armW * 0.85f, shoulderY + armLen * 0.58f, shoulderX + armW * 0.85f, shoulderY + armLen), armW * 0.85f, armW * 0.85f, paint)
        canvas.drawCircle(shoulderX, shoulderY + armLen, armW * 1.15f, paint)
        canvas.restore()
    }

    private fun drawHead(canvas: Canvas, headCx: Float, headCy: Float, headR: Float, expression: Expression, s: Float, lookUp: Boolean) {
        paint.shader = null
        paint.color = skinTone
        canvas.drawCircle(headCx, headCy, headR, paint)

        paint.color = hairBrown
        canvas.drawArc(RectF(headCx - headR * 1.05f, headCy - headR * 1.15f, headCx + headR * 1.05f, headCy + headR * 0.4f), 180f, 180f, true, paint)

        val eyeY = headCy - headR * 0.05f
        val eyeDx = headR * 0.32f
        val pupilShiftY = when {
            lookUp -> -headR * 0.10f
            expression == Expression.EXCITED -> -headR * 0.09f
            else -> 0f
        }

        paint.color = Color.WHITE
        canvas.drawCircle(headCx - eyeDx, eyeY, headR * 0.17f, paint)
        canvas.drawCircle(headCx + eyeDx, eyeY, headR * 0.17f, paint)

        paint.color = outline
        canvas.drawCircle(headCx - eyeDx, eyeY + pupilShiftY, headR * 0.09f, paint)
        canvas.drawCircle(headCx + eyeDx, eyeY + pupilShiftY, headR * 0.09f, paint)

        if (expression == Expression.EXCITED) {
            paint.color = Color.WHITE
            canvas.drawCircle(headCx - eyeDx + headR * 0.03f, eyeY + pupilShiftY - headR * 0.04f, headR * 0.035f, paint)
            canvas.drawCircle(headCx + eyeDx + headR * 0.03f, eyeY + pupilShiftY - headR * 0.04f, headR * 0.035f, paint)
        }

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = headR * 0.09f
        paint.strokeCap = Paint.Cap.ROUND

        when (expression) {
            Expression.NEUTRAL -> {
                paint.color = outline
                canvas.drawArc(RectF(headCx - headR * 0.30f, headCy + headR * 0.18f, headCx + headR * 0.30f, headCy + headR * 0.44f), 0f, 180f, false, paint)
            }
            Expression.HAPPY -> {
                paint.color = outline
                canvas.drawArc(RectF(headCx - headR * 0.42f, headCy + headR * 0.10f, headCx + headR * 0.42f, headCy + headR * 0.55f), 0f, 180f, false, paint)
            }
            Expression.EXCITED -> {
                paint.style = Paint.Style.FILL
                paint.color = outline
                canvas.drawArc(RectF(headCx - headR * 0.45f, headCy + headR * 0.15f, headCx + headR * 0.45f, headCy + headR * 0.65f), 0f, 180f, true, paint)
                paint.style = Paint.Style.STROKE
            }
            Expression.SAD -> {
                paint.color = sadMouth
                canvas.drawArc(RectF(headCx - headR * 0.40f, headCy + headR * 0.25f, headCx + headR * 0.40f, headCy + headR * 0.65f), 0f, -180f, false, paint)
            }
        }

        paint.style = Paint.Style.FILL
        paint.strokeWidth = 0f

        if (expression == Expression.HAPPY || expression == Expression.EXCITED) {
            paint.color = blush
            paint.alpha = 140
            canvas.drawCircle(headCx - headR * 0.60f, headCy + headR * 0.20f, headR * 0.16f, paint)
            canvas.drawCircle(headCx + headR * 0.60f, headCy + headR * 0.20f, headR * 0.16f, paint)
            paint.alpha = 255
        }
    }
}