package com.catchingrush

import kotlin.random.Random

object LevelManager {

    const val COLLECTS_TO_ADVANCE = 15

    fun profileFor(
        totalCatches: Int,
        level: Int,
        world: World,
        rule: RuleMode
    ): LevelProfile {
        val effectiveRule = RuleMode.effective(world, rule)

        val d = smoothDifficulty(totalCatches)
        val targetMode = when (effectiveRule) {
            RuleMode.SIMPLE -> TargetMode.ANY
            RuleMode.COLOR -> TargetMode.SWAPPING
            RuleMode.REVERSE -> TargetMode.SWAPPING
            RuleMode.SEQUENCE -> TargetMode.SEQUENCE
        }
        val inverted = (effectiveRule == RuleMode.REVERSE)

        val fallScale = lerp(0.80f, 1.80f, d)
        val spawnScale = lerp(1.30f, 0.45f, d)
        val concurrent = when {
            d < 0.25f -> 1
            d < 0.50f -> 2
            d < 0.75f -> 3
            else -> 4
        }
        val rackSize = (5 + (d * 4).toInt()).coerceIn(5, 9)
        val tapPad = lerp(1.30f, 0.65f, d)
        val swapInterval = lerp(9.0f, 2.5f, d)
        val targetColorCount = if (d < 0.40f) 1 else 2

        val formation = formationFor(level)
        val motion = motionFor(level)

        // Updated sequence length to 4, 5, or 6
        val sequenceLength = when {
            totalCatches < 100 -> 4
            totalCatches < 250 -> 5
            else -> 6
        }

        val fixedLength = (world == World.MONKEY || world == World.CHEF)

        return LevelProfile(
            level = level,
            world = world,
            rule = rule,
            targetMode = targetMode,
            inverted = inverted,
            formation = formation,
            motion = motion,
            fallSpeedScale = fallScale,
            spawnIntervalScale = spawnScale,
            maxConcurrent = concurrent,
            rackSize = rackSize,
            tapPaddingScale = tapPad,
            swapIntervalSec = swapInterval,
            targetColorCount = targetColorCount,
            sequenceLength = sequenceLength,
            fixedRodLength = fixedLength
        )
    }

    private fun smoothDifficulty(totalCatches: Int): Float {
        val baseDifficulty = 0.35f
        val linear = (totalCatches / 400f).coerceIn(0f, 1f)
        val scaledLinear = linear * linear
        // Combine base difficulty with progression
        return (baseDifficulty + scaledLinear).coerceIn(0f, 1f)
    }

    private fun formationFor(level: Int): Formation {
        val all = Formation.values()
        val idx = ((level - 1) / 5) % all.size
        return all[idx]
    }

    private fun motionFor(level: Int): RackMotion {
        if (level < 10) return RackMotion.NONE
        val motions = RackMotion.values().filter { it != RackMotion.NONE }
        return motions[((level - 10) / 5) % motions.size]
    }

    fun colorsForLevel(level: Int): List<RodColor> {
        val all = RodColor.values().toList()
        val count = (2 + (level - 1) / 6).coerceIn(2, all.size)
        return all.take(count)
    }

    /**
     * Objects used in SEQUENCE mode for picture worlds. Starts with 3 kinds so
     * the order is easy to read, and adds one more every 5 levels.
     */
    fun shapesForLevel(world: World, level: Int): List<RodShape> {
        val all = WorldObjects.shapesFor(world)
        val count = (3 + (level - 1) / 5).coerceIn(1, all.size)
        return all.take(count)
    }

    fun fallSpeedPx(profile: LevelProfile, screenHeight: Float): Float =
        screenHeight * 0.32f * profile.fallSpeedScale

    fun randomSpawnDelayMs(profile: LevelProfile): Long {
        val base = 950f * profile.spawnIntervalScale
        val jitter = 0.55f + Random.nextFloat() * 0.95f
        var delay = base * jitter
        if (Random.nextFloat() < 0.15f) delay *= 1.8f + Random.nextFloat() * 1.2f
        return delay.toLong().coerceAtLeast(180L)
    }

    fun respawnDelaySec(): Float = 0.35f

    fun randomLengthScale(): Float {
        val options = floatArrayOf(0.68f, 0.85f, 0.98f, 1.10f, 1.22f)
        return options[Random.nextInt(options.size)]
    }

    private fun lerp(a: Float, b: Float, t: Float): Float =
        a + (b - a) * t.coerceIn(0f, 1f)
}