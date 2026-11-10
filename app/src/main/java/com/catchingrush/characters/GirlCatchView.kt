package com.catchingrush.characters

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import com.catchingrush.characters.PersonCatchView

class GirlCatchView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : PersonCatchView(context, attrs) {

    private val skinTone    = Color.parseColor("#F5C99B")
    private val hairBrown   = Color.parseColor("#3E251A")
    private val hairBow     = Color.parseColor("#FF7EB5")   // pink bow
    private val dressPink   = Color.parseColor("#E86A9A")
    private val dressShade  = Color.parseColor("#C94B77")
    private val shoePink    = Color.parseColor("#8B3A62")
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

        // Legs (skin-colored, thin)
        val legLen = groundY - s * 0.02f - bodyBotY
        val legHalf = s * 0.028f
        drawLeg(canvas, centerX - s * 0.055f, bodyBotY, legLen, legHalf, s)
        drawLeg(canvas, centerX + s * 0.055f, bodyBotY, legLen, legHalf, s)

        // Dress — trapezoid widening downward
        val dressTopY = bodyTopY
        val dressBotY = groundY - s * 0.34f
        val dressTopHalf = bodyHalf
        val dressBotHalf = bodyHalf * 1.55f

        val dress = Path().apply {
            moveTo(centerX - dressTopHalf, dressTopY)
            lineTo(centerX + dressTopHalf, dressTopY)
            lineTo(centerX + dressBotHalf, dressBotY)
            lineTo(centerX - dressBotHalf, dressBotY)
            close()
        }
        paint.shader = null
        paint.color = dressPink
        canvas.drawPath(dress, paint)

        // Dress shade on the right side
        paint.color = dressShade
        paint.alpha = 90
        val shade = Path().apply {
            moveTo(centerX + dressTopHalf * 0.3f, dressTopY)
            lineTo(centerX + dressTopHalf, dressTopY)
            lineTo(centerX + dressBotHalf, dressBotY)
            lineTo(centerX + dressBotHalf * 0.3f, dressBotY)
            close()
        }
        canvas.drawPath(shade, paint)
        paint.alpha = 255

        // Arms
        drawArm(canvas, shoulderLeftX, shoulderY, armLen, armW, leftFinal, s)
        drawArm(canvas, shoulderRightX, shoulderY, armLen, armW, rightFinal, s)

        // Head + hair
        val headTiltDeg = if (pointingRight) 5f else -5f
        canvas.save()
        canvas.rotate(headTiltDeg, centerX, headCy + headR * 0.8f)

        paint.color = skinTone
        canvas.drawCircle(centerX, headCy, headR, paint)

        // Hair: cap + two side locks + a small ponytail puff above.
        paint.color = hairBrown
        canvas.drawArc(
            RectF(
                centerX - headR * 1.10f, headCy - headR * 1.20f,
                centerX + headR * 1.10f, headCy + headR * 0.45f
            ),
            180f, 180f, true, paint
        )
        // Side locks
        canvas.drawOval(
            RectF(
                centerX - headR * 1.15f, headCy - headR * 0.3f,
                centerX - headR * 0.55f, headCy + headR * 1.10f
            ),
            paint
        )
        canvas.drawOval(
            RectF(
                centerX + headR * 0.55f, headCy - headR * 0.3f,
                centerX + headR * 1.15f, headCy + headR * 1.10f
            ),
            paint
        )
        // Small puff above
        canvas.drawCircle(centerX, headCy - headR * 0.95f, headR * 0.55f, paint)

        // Pink bow at the top of the puff
        paint.color = hairBow
        val bowY = headCy - headR * 1.25f
        canvas.drawCircle(centerX - headR * 0.30f, bowY, headR * 0.18f, paint)
        canvas.drawCircle(centerX + headR * 0.30f, bowY, headR * 0.18f, paint)
        canvas.drawCircle(centerX, bowY, headR * 0.13f, paint)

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

        // Blush cheeks
        paint.color = Color.parseColor("#F08C8C")
        paint.alpha = 120
        canvas.drawCircle(centerX - headR * 0.55f, headCy + headR * 0.20f, headR * 0.13f, paint)
        canvas.drawCircle(centerX + headR * 0.55f, headCy + headR * 0.20f, headR * 0.13f, paint)
        paint.alpha = 255

        canvas.restore()
    }

    private fun drawLeg(canvas: Canvas, hipX: Float, hipY: Float, legLen: Float, legHalf: Float, s: Float) {
        paint.shader = null
        paint.color = skinTone
        canvas.drawRoundRect(
            RectF(hipX - legHalf, hipY, hipX + legHalf, hipY + legLen * 0.90f),
            legHalf, legHalf, paint
        )
        paint.color = shoePink
        canvas.drawRoundRect(
            RectF(
                hipX - legHalf * 1.30f, hipY + legLen * 0.88f,
                hipX + legHalf * 1.30f, hipY + legLen
            ),
            s * 0.022f, s * 0.022f, paint
        )
    }

    private fun drawArm(canvas: Canvas, shoulderX: Float, shoulderY: Float, armLen: Float, armW: Float, rotationDeg: Float, s: Float) {
        canvas.save()
        canvas.rotate(rotationDeg, shoulderX, shoulderY)

        paint.shader = null
        paint.color = dressPink
        canvas.drawRoundRect(
            RectF(shoulderX - armW, shoulderY, shoulderX + armW, shoulderY + armLen * 0.30f),
            armW, armW, paint
        )
        paint.color = skinTone
        canvas.drawRoundRect(
            RectF(
                shoulderX - armW * 0.85f, shoulderY + armLen * 0.28f,
                shoulderX + armW * 0.85f, shoulderY + armLen
            ),
            armW * 0.85f, armW * 0.85f, paint
        )
        canvas.drawCircle(shoulderX, shoulderY + armLen, armW * 1.15f, paint)

        canvas.restore()
    }
}