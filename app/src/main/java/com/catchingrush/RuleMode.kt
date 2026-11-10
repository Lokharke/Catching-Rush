package com.catchingrush

/** The rules of play — independent of the world. */
enum class RuleMode { SIMPLE, COLOR, REVERSE, SEQUENCE;

    companion object {
        /**
         * Which rules a world supports.
         *  - Simple (rod) world: every rule — objects are colored rods.
         *  - Monkey / Chef / Mixed: objects are pictures, not colors, so the
         *    color-based rules (COLOR, REVERSE) don't apply. SEQUENCE works on
         *    the object itself (e.g. banana → apple → mango).
         */
        fun allowedFor(world: World): List<RuleMode> = when (world) {
            World.ROD -> listOf(SIMPLE, COLOR, REVERSE, SEQUENCE)
            World.MONKEY, World.CHEF, World.MIXED -> listOf(SIMPLE, SEQUENCE)
        }

        fun effective(world: World, rule: RuleMode): RuleMode =
            if (rule in allowedFor(world)) rule else SIMPLE

        /** Short name shown on the main menu. */
        fun shortLabel(rule: RuleMode): String = when (rule) {
            SIMPLE -> "SIMPLE"
            COLOR -> "MATCH COLOR"
            REVERSE -> "AVOID COLOR"
            SEQUENCE -> "IN ORDER"
        }

        /** Explanation shown in the world info screen. */
        fun description(world: World, rule: RuleMode): String {
            val things = when (world) {
                World.ROD -> "rod"
                World.MONKEY -> "fruit"
                World.CHEF -> "food"
                World.MIXED -> "object"
            }
            return when (rule) {
                SIMPLE -> "Tap any $things that falls. Don't let one hit the floor!"
                COLOR -> "Tap only rods matching the color of the character's headgear. Let the others fall."
                REVERSE -> "Avoid the color of the character's headgear — tap every other color."
                SEQUENCE -> if (world == World.ROD)
                    "Tap the colors in the exact order shown at the top. Let other colors fall."
                else
                    "Catch the ${things}s in the exact order shown at the top. Let the others fall."
            }
        }
    }
}