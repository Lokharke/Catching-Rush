package com.catchingrush

enum class RodColor { YELLOW, BLUE, GREEN, RED }

enum class RodState { HANGING, FALLING, COLLECTED, MISSED }

data class Rod(
    val id: Long,
    val slotIndex: Int,
    val color: RodColor,
    val type: RodShape,
    val pegX: Float,
    val pegY: Float,
    val length: Float,
    var state: RodState = RodState.HANGING,
    var y: Float = 0f,
    var dropX: Float = pegX,
    var fallSpeedPxPerSec: Float = 0f,
    var respawnTimerSec: Float = 0f,
    /** Was this rod a valid target when it started falling? Frozen so a
     *  mid-fall target swap doesn't retroactively change its status. */
    var wasTargetOnDrop: Boolean = true
) {
    fun topY(): Float = y
    fun bottomY(): Float = y + length
}