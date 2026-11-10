package com.catchingrush.characters

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import com.catchingrush.characters.PersonCatchView

class MonkeyCatchView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : PersonCatchView(context, attrs) {

    // ---- palette ----
    private val furBrown     = Color.parseColor("#8B5A2B")
    private val furDark      = Color.parseColor("#5C3A1A")
    private val faceCream    = Color.parseColor("#F5D6B0")
    private val muzzleCream  = Color.parseColor("#FFF0D6")
    private val earInner     = Color.parseColor("#C98B5E")
    private val bellyShade   = Color.parseColor("#6B4220")
    private val outline      = Color.parseColor("#1F0E05")

    override fun drawPerson(canvas: Canvas) {
        val s = scale
        val headR = s * 0.14f          // monkey has a slightly bigger head
        val headCy = groundY - s * 0.72f
        val bodyTopY = headCy + headR * 0.9f
        val bodyBotY = groundY - s * 0.30f
        val bodyHalf = s * 0.11f

        val rodX = hangRods.getOrNull(currentRodIndex)?.let { slotX(it.slot) } ?: centerX
        val pointingRight = rodX > centerX

        val armW = s * 0.050f
        val armLen = s * 0.30f
        val shoulderY = bodyTopY + s * 0.035f
        val shoulderLeftX = centerX - bodyHalf + armW * 0.5f
        val shoulderRightX = centerX + bodyHalf - armW * 0.5f

        val activeAngle = activeArmAngle()
        val passiveAngle = if (pointingRight) 15f else -15f
        val leftFinal = if (pointingRight) passiveAngle else activeAngle
        val rightFinal = if (pointingRight) activeAngle else passiveAngle

        // ---- Tail (behind body) ----
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = s * 0.028f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = furBrown
        val tailPath = Path().apply {
            val tailBaseX = centerX + bodyHalf * 0.6f
            val tailBaseY = groundY - s * 0.40f
            moveTo(tailBaseX, tailBaseY)
            quadTo(
                centerX + s * 0.45f, groundY - s * 0.55f,
                centerX + s * 0.38f, groundY - s * 0.10f
            )
            quadTo(
                centerX + s * 0.30f, groundY + s * 0.05f,
                centerX + s * 0.18f, groundY - s * 0.05f
            )
        }
        canvas.drawPath(tailPath, paint)
        paint.style = Paint.Style.FILL

        // ---- Legs ----
        val legLen = groundY - s * 0.03f - bodyBotY
        val legHalf = s * 0.036f
        drawLeg(canvas, centerX - s * 0.055f, bodyBotY, legLen, legHalf, s)
        drawLeg(canvas, centerX + s * 0.055f, bodyBotY, legLen, legHalf, s)

        // ---- Body (fur torso) ----
        paint.color = furBrown
        canvas.drawRoundRect(
            RectF(centerX - bodyHalf, bodyTopY, centerX + bodyHalf, bodyBotY),
            s * 0.055f, s * 0.055f, paint
        )
        // Belly highlight — lighter oval in the middle
        paint.color = bellyShade
        paint.alpha = 80
        canvas.drawRoundRect(
            RectF(
                centerX - bodyHalf * 0.5f,
                bodyTopY + s * 0.03f,
                centerX + bodyHalf * 0.5f,
                bodyBotY - s * 0.02f
            ),
            s * 0.03f, s * 0.03f, paint
        )
        paint.alpha = 255

        // ---- Arms ----
        drawArm(canvas, shoulderLeftX, shoulderY, armLen, armW, leftFinal, s)
        drawArm(canvas, shoulderRightX, shoulderY, armLen, armW, rightFinal, s)

        // ---- Head ----
        val headTiltDeg = if (pointingRight) 5f else -5f
        canvas.save()
        canvas.rotate(headTiltDeg, centerX, headCy + headR * 0.8f)

        // Side ears
        paint.color = furBrown
        canvas.drawCircle(centerX - headR * 1.05f, headCy, headR * 0.35f, paint)
        canvas.drawCircle(centerX + headR * 1.05f, headCy, headR * 0.35f, paint)
        paint.color = earInner
        canvas.drawCircle(centerX - headR * 1.05f, headCy, headR * 0.20f, paint)
        canvas.drawCircle(centerX + headR * 1.05f, headCy, headR * 0.20f, paint)

        // Head shape — rounder at the top
        paint.color = furBrown
        canvas.drawCircle(centerX, headCy, headR, paint)

        // Face — cream oval on the lower half of the head
        paint.color = faceCream
        val faceRect = RectF(
            centerX - headR * 0.75f,
            headCy - headR * 0.35f,
            centerX + headR * 0.75f,
            headCy + headR * 0.85f
        )
        canvas.drawOval(faceRect, paint)

        // Muzzle — lighter cream oval at the bottom
        paint.color = muzzleCream
        canvas.drawOval(
            RectF(
                centerX - headR * 0.45f,
                headCy + headR * 0.25f,
                centerX + headR * 0.45f,
                headCy + headR * 0.70f
            ),
            paint
        )

        // ---- Eyes ----
        val eyeY = headCy - headR * 0.02f
        val eyeDx = headR * 0.28f
        val eyeShiftX = if (pointingRight) headR * 0.05f else -headR * 0.05f

        paint.color = Color.WHITE
        canvas.drawCircle(centerX - eyeDx + eyeShiftX, eyeY, headR * 0.14f, paint)
        canvas.drawCircle(centerX + eyeDx + eyeShiftX, eyeY, headR * 0.14f, paint)

        paint.color = outline
        canvas.drawCircle(centerX - eyeDx + eyeShiftX, eyeY, headR * 0.07f, paint)
        canvas.drawCircle(centerX + eyeDx + eyeShiftX, eyeY, headR * 0.07f, paint)

        // ---- Nose (two small dots) ----
        paint.color = outline
        canvas.drawCircle(centerX - headR * 0.09f, headCy + headR * 0.38f, headR * 0.045f, paint)
        canvas.drawCircle(centerX + headR * 0.09f, headCy + headR * 0.38f, headR * 0.045f, paint)

        // ---- Smile (small upward arc under the nose) ----
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = headR * 0.07f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = outline
        canvas.drawArc(
            RectF(
                centerX - headR * 0.30f, headCy + headR * 0.42f,
                centerX + headR * 0.30f, headCy + headR * 0.68f
            ),
            0f, 180f, false, paint
        )
        paint.style = Paint.Style.FILL
        paint.strokeWidth = 0f

        canvas.restore()
    }

    private fun drawLeg(canvas: Canvas, hipX: Float, hipY: Float, legLen: Float, legHalf: Float, s: Float) {
        paint.shader = null
        paint.color = furBrown
        canvas.drawRoundRect(
            RectF(hipX - legHalf, hipY, hipX + legHalf, hipY + legLen * 0.95f),
            legHalf, legHalf, paint
        )
        // Foot — darker oval
        paint.color = furDark
        canvas.drawOval(
            RectF(
                hipX - legHalf * 1.4f, hipY + legLen * 0.88f,
                hipX + legHalf * 1.4f, hipY + legLen * 1.05f
            ),
            paint
        )
    }

    private fun drawArm(canvas: Canvas, shoulderX: Float, shoulderY: Float, armLen: Float, armW: Float, rotationDeg: Float, s: Float) {
        canvas.save()
        canvas.rotate(rotationDeg, shoulderX, shoulderY)

        // Upper arm — fur
        paint.shader = null
        paint.color = furBrown
        canvas.drawRoundRect(
            RectF(shoulderX - armW, shoulderY, shoulderX + armW, shoulderY + armLen * 0.65f),
            armW, armW, paint
        )
        // Forearm and hand — slightly lighter fur
        paint.color = faceCream
        canvas.drawRoundRect(
            RectF(
                shoulderX - armW * 0.85f, shoulderY + armLen * 0.60f,
                shoulderX + armW * 0.85f, shoulderY + armLen
            ),
            armW * 0.85f, armW * 0.85f, paint
        )
        canvas.drawCircle(shoulderX, shoulderY + armLen, armW * 1.10f, paint)

        canvas.restore()
    }
}