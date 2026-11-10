package com.catchingrush.characters

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import com.catchingrush.characters.PersonCatchView

class BoyCatchView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : PersonCatchView(context, attrs) {

    private val skinTone    = Color.parseColor("#F5C99B")
    private val hairBrown   = Color.parseColor("#5A3A22")
    private val shirtBlue   = Color.parseColor("#4A6FA5")
    private val shirtShade  = Color.parseColor("#37507A")
    private val shortsGreen = Color.parseColor("#5C7A4A")
    private val shoeBrown   = Color.parseColor("#4A2F1A")
    private val outline     = Color.parseColor("#1F0E05")

    override fun drawPerson(canvas: Canvas) {
        val s = scale
        val headR = s * 0.13f
        val headCy = groundY - s * 0.72f
        val bodyTopY = headCy + headR * 0.9f
        val bodyBotY = groundY - s * 0.28f
        val bodyHalf = s * 0.11f

        val rodX = hangRods.getOrNull(currentRodIndex)?.let { slotX(it.slot) } ?: centerX
        val pointingRight = rodX > centerX

        val armW = s * 0.048f
        val armLen = s * 0.32f
        val shoulderY = bodyTopY + s * 0.035f
        val shoulderLeftX = centerX - bodyHalf + armW * 0.5f
        val shoulderRightX = centerX + bodyHalf - armW * 0.5f

        val activeAngle = activeArmAngle()
        val passiveAngle = if (pointingRight) 15f else -15f
        val leftFinal = if (pointingRight) passiveAngle else activeAngle
        val rightFinal = if (pointingRight) activeAngle else passiveAngle

        // Legs
        val legLen = groundY - s * 0.02f - bodyBotY
        val legHalf = s * 0.034f
        drawLeg(canvas, centerX - s * 0.060f, bodyBotY, legLen, legHalf, s)
        drawLeg(canvas, centerX + s * 0.060f, bodyBotY, legLen, legHalf, s)

        // Body
        paint.shader = null
        paint.color = shirtBlue
        canvas.drawRoundRect(
            RectF(centerX - bodyHalf, bodyTopY, centerX + bodyHalf, bodyBotY),
            s * 0.050f, s * 0.050f, paint
        )
        paint.color = shirtShade
        paint.alpha = 90
        canvas.drawRect(centerX + bodyHalf * 0.35f, bodyTopY, centerX + bodyHalf, bodyBotY, paint)
        paint.alpha = 255

        // Arms
        drawArm(canvas, shoulderLeftX, shoulderY, armLen, armW, leftFinal, s)
        drawArm(canvas, shoulderRightX, shoulderY, armLen, armW, rightFinal, s)

        // Head
        val headTiltDeg = if (pointingRight) 5f else -5f
        canvas.save()
        canvas.rotate(headTiltDeg, centerX, headCy + headR * 0.8f)

        paint.color = skinTone
        canvas.drawCircle(centerX, headCy, headR, paint)

        paint.color = hairBrown
        canvas.drawArc(
            RectF(
                centerX - headR * 1.05f, headCy - headR * 1.15f,
                centerX + headR * 1.05f, headCy + headR * 0.4f
            ),
            180f, 180f, true, paint
        )

        // Eyes
        val eyeY = headCy - headR * 0.05f
        val eyeDx = headR * 0.32f
        val eyeShiftX = if (pointingRight) headR * 0.06f else -headR * 0.06f

        paint.color = Color.WHITE
        canvas.drawCircle(centerX - eyeDx + eyeShiftX, eyeY, headR * 0.16f, paint)
        canvas.drawCircle(centerX + eyeDx + eyeShiftX, eyeY, headR * 0.16f, paint)

        paint.color = outline
        canvas.drawCircle(centerX - eyeDx + eyeShiftX, eyeY, headR * 0.08f, paint)
        canvas.drawCircle(centerX + eyeDx + eyeShiftX, eyeY, headR * 0.08f, paint)

        // Smile
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = headR * 0.09f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = outline
        canvas.drawArc(
            RectF(
                centerX - headR * 0.38f, headCy + headR * 0.15f,
                centerX + headR * 0.38f, headCy + headR * 0.50f
            ),
            0f, 180f, false, paint
        )
        paint.style = Paint.Style.FILL
        paint.strokeWidth = 0f

        canvas.restore()
    }

    private fun drawLeg(canvas: Canvas, hipX: Float, hipY: Float, legLen: Float, legHalf: Float, s: Float) {
        paint.shader = null
        paint.color = shortsGreen
        canvas.drawRoundRect(
            RectF(hipX - legHalf, hipY, hipX + legHalf, hipY + legLen * 0.55f),
            legHalf, legHalf, paint
        )
        paint.color = skinTone
        canvas.drawRoundRect(
            RectF(
                hipX - legHalf * 0.85f, hipY + legLen * 0.55f,
                hipX + legHalf * 0.85f, hipY + legLen * 0.95f
            ),
            legHalf * 0.85f, legHalf * 0.85f, paint
        )
        paint.color = shoeBrown
        canvas.drawRoundRect(
            RectF(
                hipX - legHalf * 1.30f, hipY + legLen * 0.90f,
                hipX + legHalf * 1.30f, hipY + legLen
            ),
            s * 0.024f, s * 0.024f, paint
        )
    }

    private fun drawArm(canvas: Canvas, shoulderX: Float, shoulderY: Float, armLen: Float, armW: Float, rotationDeg: Float, s: Float) {
        canvas.save()
        canvas.rotate(rotationDeg, shoulderX, shoulderY)

        paint.shader = null
        paint.color = shirtBlue
        canvas.drawRoundRect(
            RectF(shoulderX - armW, shoulderY, shoulderX + armW, shoulderY + armLen * 0.62f),
            armW, armW, paint
        )
        paint.color = skinTone
        canvas.drawRoundRect(
            RectF(
                shoulderX - armW * 0.85f, shoulderY + armLen * 0.58f,
                shoulderX + armW * 0.85f, shoulderY + armLen
            ),
            armW * 0.85f, armW * 0.85f, paint
        )
        canvas.drawCircle(shoulderX, shoulderY + armLen, armW * 1.15f, paint)

        canvas.restore()
    }
}