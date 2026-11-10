package com.catchingrush

enum class TargetMode { ANY, SWAPPING, SEQUENCE }

enum class TapResult { COLLECT, PENALTY }

class RuleEngine {

    var mode: TargetMode = TargetMode.ANY
        private set

    var inverted: Boolean = false
        private set

    var targetColors: Set<RodColor> = emptySet()
        private set

    var sequence: List<RodColor> = emptyList()
        private set
    var sequenceProgress: Int = 0
        private set

    /** Picture worlds (Monkey / Chef / Mixed) run SEQUENCE on the object's shape,
     *  since their objects carry no visible color. */
    var matchByShape: Boolean = false
        private set
    var shapeSequence: List<RodShape> = emptyList()
        private set
    private var shapePool: List<RodShape> = emptyList()

    /** Number of steps in whichever sequence is active. */
    val sequenceSize: Int get() = if (matchByShape) shapeSequence.size else sequence.size

    private var swapTimerSec = 0f
    private var swapIntervalSec = 6f
    private var firstSwap = true
    private var pool: List<RodColor> = emptyList()
    private var sequenceLength: Int = 4
    private var targetColorCount: Int = 1

    var onSequenceRolled: ((List<RodColor>) -> Unit)? = null


    fun configure(
        profile: LevelProfile,
        activeColors: List<RodColor>,
        activeShapes: List<RodShape> = emptyList()
    ) {
        mode = profile.targetMode
        matchByShape = profile.world != World.ROD
        shapePool = activeShapes
        inverted = profile.inverted
        pool = activeColors
        swapIntervalSec = profile.swapIntervalSec
        swapTimerSec = 0f
        firstSwap = true
        sequenceLength = profile.sequenceLength
        targetColorCount = profile.targetColorCount

        if (mode == TargetMode.SEQUENCE) {
            rollSequence()
        } else {
            rollTarget()
        }
    }

    fun update(deltaSec: Float) {
        if (mode != TargetMode.SWAPPING) return
        swapTimerSec += deltaSec

        // First swap gets a huge grace period (10 seconds). Subsequent swaps use the profile's timing.
        val thisInterval = if (firstSwap) 14f else swapIntervalSec

        if (swapTimerSec >= thisInterval) {
            swapTimerSec = 0f
            firstSwap = false
            rollTarget()
        }
    }

    fun swapProgress(): Float {
        if (mode != TargetMode.SWAPPING) return 0f
        val thisInterval = if (firstSwap) 14f else swapIntervalSec
        return (swapTimerSec / thisInterval).coerceIn(0f, 1f)
    }

    fun requiredColor(): RodColor? {
        if (mode != TargetMode.SEQUENCE || matchByShape) return null
        if (sequenceProgress !in sequence.indices) return null
        return sequence[sequenceProgress]
    }

    fun requiredShape(): RodShape? {
        if (mode != TargetMode.SEQUENCE || !matchByShape) return null
        if (sequenceProgress !in shapeSequence.indices) return null
        return shapeSequence[sequenceProgress]
    }

    private fun rollTarget() {
        when (mode) {
            TargetMode.ANY -> targetColors = emptySet()

            TargetMode.SWAPPING -> {
                if (pool.isEmpty()) { targetColors = emptySet(); return }
                val count = targetColorCount.coerceIn(1, pool.size)
                val previous = targetColors
                var picked: Set<RodColor>
                do {
                    picked = pool.shuffled().take(count).toSet()
                } while (picked == previous && pool.size > count)
                targetColors = picked
            }

            TargetMode.SEQUENCE -> rollSequence()
        }
    }

    private fun rollSequence() {
        if (matchByShape) { rollShapeSequence(); return }
        if (pool.isEmpty()) {
            sequence = emptyList()
            sequenceProgress = 0
            targetColors = emptySet()
            return
        }
        // Removed the .coerceIn(1, pool.size) so sequences can be longer than the color pool
        val len = sequenceLength
        val list = mutableListOf<RodColor>()
        for (i in 0 until len) {
            list.add(pool.random())
        }
        sequence = list
        sequenceProgress = 0
        targetColors = setOf(sequence[0])
        onSequenceRolled?.invoke(sequence)
    }

    private fun rollShapeSequence() {
        sequence = emptyList()
        targetColors = emptySet()
        sequenceProgress = 0
        if (shapePool.isEmpty()) { shapeSequence = emptyList(); return }
        // Avoid the same object twice in a row so each step reads clearly.
        val list = mutableListOf<RodShape>()
        repeat(sequenceLength) {
            val options = if (shapePool.size > 1) shapePool.filter { it != list.lastOrNull() } else shapePool
            list.add(options.random())
        }
        shapeSequence = list
        onSequenceRolled?.invoke(sequence)
    }

    /** New objects unlocked by a level-up take effect from the next sequence. */
    fun updateShapePool(shapes: List<RodShape>) {
        shapePool = shapes
    }

    fun advanceSequence() {
        if (mode != TargetMode.SEQUENCE) return
        sequenceProgress++
        if (sequenceProgress >= sequenceSize) {
            rollSequence()
        } else if (!matchByShape) {
            targetColors = setOf(sequence[sequenceProgress])
        }
    }

    fun judge(rod: Rod): TapResult {
        if (mode == TargetMode.SEQUENCE && matchByShape) {
            val required = requiredShape() ?: return TapResult.PENALTY
            return if (rod.type == required) TapResult.COLLECT else TapResult.PENALTY
        }
        return judge(rod.color)
    }

    fun judge(color: RodColor): TapResult {
        return when (mode) {
            TargetMode.ANY -> TapResult.COLLECT

            TargetMode.SWAPPING -> {
                val isTarget = color in targetColors
                val collectible = if (inverted) !isTarget else isTarget
                if (collectible) TapResult.COLLECT else TapResult.PENALTY
            }

            TargetMode.SEQUENCE -> {
                val required = requiredColor() ?: return TapResult.PENALTY
                if (color == required) TapResult.COLLECT else TapResult.PENALTY
            }
        }
    }

    fun label(): String = when (mode) {
        TargetMode.ANY -> "TAP ANY"
        TargetMode.SWAPPING -> if (inverted) "AVOID" else "TAP"
        TargetMode.SEQUENCE -> "IN ORDER"
    }



    fun currentSwapInterval(): Float = if (firstSwap) swapIntervalSec + 2f else swapIntervalSec
    fun getSwapTimer(): Float = swapTimerSec
}