package com.catchingrush

import android.graphics.PointF
import kotlin.math.cos
import kotlin.math.sin

enum class RackMotion { NONE, SHAKE, SWAY, BOB, ORBIT }

object RackMotionMath {

    fun offset(motion: RackMotion, slotIndex: Int, tSec: Float, screenW: Float): PointF {
        val perPegPhase = slotIndex * 0.9f
        return when (motion) {
            RackMotion.NONE -> PointF(0f, 0f)

            RackMotion.SHAKE -> {
                val ampX = screenW * 0.012f
                val ampY = screenW * 0.008f
                val dx = ampX * sin(tSec * 14f + perPegPhase) + ampX * 0.5f * sin(tSec * 23f + perPegPhase * 2f)
                val dy = ampY * sin(tSec * 19f + perPegPhase * 1.3f)
                PointF(dx, dy)
            }

            RackMotion.SWAY -> {
                val amp = screenW * 0.05f
                PointF(amp * sin(tSec * 1.6f), 0f)
            }

            RackMotion.BOB -> {
                val amp = screenW * 0.035f
                PointF(0f, amp * sin(tSec * 2.4f + perPegPhase))
            }

            RackMotion.ORBIT -> {
                val amp = screenW * 0.028f
                val speed = 1.8f
                PointF(
                    amp * cos(tSec * speed + perPegPhase),
                    amp * 0.6f * sin(tSec * speed + perPegPhase)
                )
            }
        }
    }
}
