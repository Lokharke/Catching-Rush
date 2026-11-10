package com.catchingrush

import android.graphics.PointF
import kotlin.math.abs
import kotlin.math.sin

object RackLayout {

    fun pegPositions(
        formation: Formation,
        count: Int,
        screenW: Float,
        barY: Float
    ): List<PointF> {
        val marginX = screenW * 0.12f
        val usableWidth = screenW - 2 * marginX
        if (count <= 0) return emptyList()
        fun xAt(t: Float) = marginX + usableWidth * t

        return when (formation) {
            Formation.STRAIGHT ->
                (0 until count).map { i ->
                    val t = if (count == 1) 0.5f else i / (count - 1).toFloat()
                    PointF(xAt(t), barY)
                }

            Formation.V_DOWN -> {
                // \/ — center dips lowest, edges high.
                val depth = screenW * 0.16f
                (0 until count).map { i ->
                    val t = if (count == 1) 0.5f else i / (count - 1).toFloat()
                    val dip = 1f - abs(t - 0.5f) * 2f // 0 at edges, 1 at center
                    PointF(xAt(t), barY + depth * dip)
                }
            }

            Formation.V_UP -> {
                // /\ — center highest.
                val rise = screenW * 0.14f
                (0 until count).map { i ->
                    val t = if (count == 1) 0.5f else i / (count - 1).toFloat()
                    val peak = 1f - abs(t - 0.5f) * 2f
                    PointF(xAt(t), barY - rise * peak)
                }
            }

            Formation.CLUSTER -> {
                // Tight grouping in the middle third, small vertical stagger.
                val clusterWidth = usableWidth * 0.42f
                val left = screenW / 2f - clusterWidth / 2f
                (0 until count).map { i ->
                    val t = if (count == 1) 0.5f else i / (count - 1).toFloat()
                    val x = left + clusterWidth * t
                    val stagger = if (i % 2 == 0) -screenW * 0.02f else screenW * 0.02f
                    PointF(x, barY + stagger)
                }
            }

            Formation.EDGES -> {
                // Pushed to the outer margins; big gap in the middle.
                val edgeFrac = 0.28f
                (0 until count).map { i ->
                    val t = if (count == 1) 0.5f else i / (count - 1).toFloat()
                    val x = if (t < 0.5f) {
                        marginX + (usableWidth * edgeFrac) * (t / 0.5f)
                    } else {
                        marginX + usableWidth * (1f - edgeFrac) + (usableWidth * edgeFrac) * ((t - 0.5f) / 0.5f)
                    }
                    PointF(x, barY)
                }
            }

            Formation.ALTERNATING -> {
                val amp = screenW * 0.075f
                (0 until count).map { i ->
                    val t = if (count == 1) 0.5f else i / (count - 1).toFloat()
                    val y = barY + if (i % 2 == 0) -amp else amp
                    PointF(xAt(t), y)
                }
            }

            Formation.WAVE -> {
                val amp = screenW * 0.06f
                val cycles = 1.5f
                (0 until count).map { i ->
                    val t = if (count == 1) 0.5f else i / (count - 1).toFloat()
                    val y = barY + amp * sin(t * cycles * 2f * Math.PI.toFloat())
                    PointF(xAt(t), y)
                }
            }
        }
    }
}
