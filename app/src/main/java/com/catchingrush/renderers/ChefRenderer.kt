package com.catchingrush

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF

class ChefRenderer(private val context: Context) {

    enum class Expression { NEUTRAL, HAPPY, EXCITED, SAD }

    private val skinTone   = Color.parseColor("#F5C99B")
    private val hatWhite   = Color.parseColor("#FAFAF5")
    private val hatShade   = Color.parseColor("#D6D2C8")
    private val apronBlue  = Color.parseColor("#4A6FA5")
    private val apronShade = Color.parseColor("#37507A")
    private val pantsGray  = Color.parseColor("#3A3A3A")
    private val shoeBlack  = Color.parseColor("#1A1A1A")
    private val moustache  = Color.parseColor("#4A2F1A")
    private val outline    = Color.parseColor("#1F0E05")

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
        val headCy   = groundY - s * 0.82f
        val bodyTopY = headCy + headR * 0.9f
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

        drawLeg(canvas, leftLegX, legTopY, legBotY, legHalf, s)
        drawLeg(canvas, rightLegX, legTopY, legBotY, legHalf, s)

        paint.shader = null
        paint.color = Color.parseColor("#EFEFEF")
        canvas.drawRoundRect(RectF(centerX - bodyHalf, bodyTopY, centerX + bodyHalf, bodyBotY), s * 0.050f, s * 0.050f, paint)
        paint.color = apronBlue
        canvas.drawRoundRect(RectF(centerX - bodyHalf * 0.75f, bodyTopY + s * 0.05f, centerX + bodyHalf * 0.75f, bodyBotY), s * 0.030f, s * 0.030f, paint)
        paint.color = apronShade
        paint.alpha = 90
        canvas.drawRect(centerX + bodyHalf * 0.20f, bodyTopY + s * 0.05f, centerX + bodyHalf * 0.75f, bodyBotY, paint)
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
        val headR    = s * 0.13f
        val headCy   = groundY - s * 0.82f
        val bodyTopY = headCy + headR * 0.9f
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

    private fun drawLeg(canvas: Canvas, hipX: Float, hipTopY: Float, hipBotY: Float, legHalf: Float, s: Float) {
        val legLen = hipBotY - hipTopY
        paint.color = pantsGray
        canvas.drawRoundRect(RectF(hipX - legHalf, hipTopY, hipX + legHalf, hipTopY + legLen * 0.95f), legHalf, legHalf, paint)
        paint.color = shoeBlack
        canvas.drawRoundRect(RectF(hipX - legHalf * 1.30f, hipTopY + legLen * 0.90f, hipX + legHalf * 1.30f, hipTopY + legLen), s * 0.024f, s * 0.024f, paint)
    }

    private fun drawArm(canvas: Canvas, shoulderX: Float, shoulderY: Float, armLen: Float, armW: Float, rotationDeg: Float, s: Float) {
        canvas.save()
        canvas.rotate(rotationDeg, shoulderX, shoulderY)
        paint.color = Color.parseColor("#EFEFEF")
        canvas.drawRoundRect(RectF(shoulderX - armW, shoulderY, shoulderX + armW, shoulderY + armLen * 0.62f), armW, armW, paint)
        paint.color = skinTone
        canvas.drawRoundRect(RectF(shoulderX - armW * 0.85f, shoulderY + armLen * 0.58f, shoulderX + armW * 0.85f, shoulderY + armLen), armW * 0.85f, armW * 0.85f, paint)
        canvas.drawCircle(shoulderX, shoulderY + armLen, armW * 1.10f, paint)
        canvas.restore()
    }

    private fun drawHead(canvas: Canvas, headCx: Float, headCy: Float, headR: Float, expression: Expression, s: Float, lookUp: Boolean) {
        paint.color = skinTone
        canvas.drawCircle(headCx, headCy, headR, paint)

        val eyeY = headCy - headR * 0.05f
        val eyeDx = headR * 0.32f
        val pupilShiftY = if (lookUp) -headR * 0.08f else 0f

        paint.color = Color.WHITE
        canvas.drawCircle(headCx - eyeDx, eyeY, headR * 0.16f, paint)
        canvas.drawCircle(headCx + eyeDx, eyeY, headR * 0.16f, paint)

        paint.color = outline
        canvas.drawCircle(headCx - eyeDx, eyeY + pupilShiftY, headR * 0.08f, paint)
        canvas.drawCircle(headCx + eyeDx, eyeY + pupilShiftY, headR * 0.08f, paint)

        paint.color = moustache
        canvas.drawArc(RectF(headCx - headR * 0.55f, headCy + headR * 0.20f, headCx + headR * 0.55f, headCy + headR * 0.55f), 180f, 180f, true, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = headR * 0.07f
        paint.strokeCap = Paint.Cap.ROUND

        when (expression) {
            Expression.NEUTRAL, Expression.HAPPY -> {
                paint.color = outline
                canvas.drawArc(RectF(headCx - headR * 0.25f, headCy + headR * 0.55f, headCx + headR * 0.25f, headCy + headR * 0.78f), 0f, 180f, false, paint)
            }
            Expression.EXCITED -> {
                paint.style = Paint.Style.FILL
                paint.color = outline
                canvas.drawArc(RectF(headCx - headR * 0.30f, headCy + headR * 0.55f, headCx + headR * 0.30f, headCy + headR * 0.95f), 0f, 180f, true, paint)
                paint.style = Paint.Style.STROKE
            }
            Expression.SAD -> {
                paint.color = outline
                canvas.drawArc(RectF(headCx - headR * 0.30f, headCy + headR * 0.72f, headCx + headR * 0.30f, headCy + headR * 0.95f), 0f, -180f, false, paint)
            }
        }
        paint.style = Paint.Style.FILL
        paint.strokeWidth = 0f

        paint.color = hatWhite
        canvas.drawRoundRect(RectF(headCx - headR * 0.95f, headCy - headR * 1.10f, headCx + headR * 0.95f, headCy - headR * 0.75f), headR * 0.15f, headR * 0.15f, paint)
        canvas.drawCircle(headCx - headR * 0.65f, headCy - headR * 1.35f, headR * 0.55f, paint)
        canvas.drawCircle(headCx, headCy - headR * 1.55f, headR * 0.65f, paint)
        canvas.drawCircle(headCx + headR * 0.65f, headCy - headR * 1.35f, headR * 0.55f, paint)

        paint.color = hatShade
        paint.alpha = 70
        canvas.drawRect(headCx - headR * 0.95f, headCy - headR * 0.85f, headCx + headR * 0.95f, headCy - headR * 0.75f, paint)
        paint.alpha = 255
    }
}