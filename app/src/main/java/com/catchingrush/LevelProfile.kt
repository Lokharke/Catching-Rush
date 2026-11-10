package com.catchingrush


data class LevelProfile(
    val level: Int,
    val world: World,
    val rule: RuleMode,
    val targetMode: TargetMode,
    val inverted: Boolean,
    val formation: Formation,
    val motion: RackMotion,
    val fallSpeedScale: Float,
    val spawnIntervalScale: Float,
    val maxConcurrent: Int,
    val rackSize: Int,
    val tapPaddingScale: Float,
    val swapIntervalSec: Float,
    val targetColorCount: Int,
    val sequenceLength: Int,
    val fixedRodLength: Boolean
)