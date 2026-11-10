package com.catchingrush.characters

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import com.catchingrush.characters.PersonCatchView

class ChefCatchView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : PersonCatchView(context, attrs) {

    private val skinTone  = Color.parseColor("#F5C99B")
    private val hatWhite  = Color.parseColor("#FAFAF5")
    private val hatShade  = Color.parseColor("#D6D2C8")
    private val apronBlue = Color.parseColor("#4A6FA5")
    private val apronShade= Color.parseColor("#37507A")
    private val pantsGray = Color.parseColor("#3A3A3A")
    private val shoeBlack = Color.parseColor("#1A1A1A")
    private val moustache = Color.parseColor("#4A2F1A")
    private val outline   = Color.parseColor("#1F0E05")
    private val whiskGray = Color.parseColor("#9A9A9A")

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

        // Legs — dark pants
        val legLen = groundY - s * 0.02f - bodyBotY
        val legHalf = s * 0.034f
        drawLeg(canvas, centerX - s * 0.060f, bodyBotY, legLen, legHalf, s)
        drawLeg(canvas, centerX + s * 0.060f, bodyBotY, legLen, legHalf, s)

        // Body — shirt with apron overlay
        paint.shader = null
        paint.color = Color.parseColor("#EFEFEF")
        canvas.drawRoundRect(
            RectF(centerX - bodyHalf, bodyTopY, centerX + bodyHalf, bodyBotY),
            s * 0.050f, s * 0.050f, paint
        )
        // Apron — blue, slightly narrower than the body
        paint.color = apronBlue
        canvas.drawRoundRect(
            RectF(
                centerX - bodyHalf * 0.75f,
                bodyTopY + s * 0.05f,
                centerX + bodyHalf * 0.75f,
                bodyBotY
            ),
            s * 0.030f, s * 0.030f, paint
        )
        paint.color = apronShade
        paint.alpha = 90
        canvas.drawRect(
            centerX + bodyHalf * 0.20f,
            bodyTopY + s * 0.05f,
            centerX + bodyHalf * 0.75f,
            bodyBotY,
            paint
        )
        paint.alpha = 255

        // Arms — light shirt sleeves, skin forearms
        drawArm(canvas, shoulderLeftX, shoulderY, armLen, armW, leftFinal, s)
        drawArm(canvas, shoulderRightX, shoulderY, armLen, armW, rightFinal, s)

        // Head with hat + moustache
        val headTiltDeg = if (pointingRight) 5f else -5f
        canvas.save()
        canvas.rotate(headTiltDeg, centerX, headCy + headR * 0.8f)

        // Face
        paint.color = skinTone
        canvas.drawCircle(centerX, headCy, headR, paint)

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

        // Moustache — a wide dark curved band under the nose
        paint.color = moustache
        val moustacheRect = RectF(
            centerX - headR * 0.55f, headCy + headR * 0.20f,
            centerX + headR * 0.55f, headCy + headR * 0.55f
        )
        canvas.drawArc(moustacheRect, 180f, 180f, true, paint)

        // Mouth — small smile peeking out below the moustache
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = headR * 0.07f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = outline
        canvas.drawArc(
            RectF(
                centerX - headR * 0.25f, headCy + headR * 0.55f,
                centerX + headR * 0.25f, headCy + headR * 0.78f
            ),
            0f, 180f, false, paint
        )
        paint.style = Paint.Style.FILL
        paint.strokeWidth = 0f

        // Chef hat — a puffy cloud on top of the head
        paint.color = hatWhite
        // Base band
        canvas.drawRoundRect(
            RectF(
                centerX - headR * 0.95f,
                headCy - headR * 1.10f,
                centerX + headR * 0.95f,
                headCy - headR * 0.75f
            ),
            headR * 0.15f, headR * 0.15f, paint
        )
        // Puff — three overlapping circles
        canvas.drawCircle(centerX - headR * 0.65f, headCy - headR * 1.35f, headR * 0.55f, paint)
        canvas.drawCircle(centerX, headCy - headR * 1.55f, headR * 0.65f, paint)
        canvas.drawCircle(centerX + headR * 0.65f, headCy - headR * 1.35f, headR * 0.55f, paint)
        // Subtle shade at the base of the hat
        paint.color = hatShade
        paint.alpha = 70
        canvas.drawRect(
            centerX - headR * 0.95f,
            headCy - headR * 0.85f,
            centerX + headR * 0.95f,
            headCy - headR * 0.75f,
            paint
        )
        paint.alpha = 255

        canvas.restore()
    }

    private fun drawLeg(canvas: Canvas, hipX: Float, hipY: Float, legLen: Float, legHalf: Float, s: Float) {
        paint.shader = null
        paint.color = pantsGray
        canvas.drawRoundRect(
            RectF(hipX - legHalf, hipY, hipX + legHalf, hipY + legLen * 0.95f),
            legHalf, legHalf, paint
        )
        paint.color = shoeBlack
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

        paint.color = Color.parseColor("#EFEFEF")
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
        // Small whisk in the hand
        canvas.drawCircle(shoulderX, shoulderY + armLen, armW * 1.10f, paint)
        paint.color = whiskGray
        canvas.drawRect(
            shoulderX - armW * 0.15f,
            shoulderY + armLen - armW * 2.2f,
            shoulderX + armW * 0.15f,
            shoulderY + armLen - armW * 0.2f,
            paint
        )

        canvas.restore()
    }
}