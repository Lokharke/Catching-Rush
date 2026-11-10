package com.catchingrush

import android.content.Context

class PrefsManager(context: Context) {

    private val prefs = context.getSharedPreferences("catching_rush_prefs", Context.MODE_PRIVATE)

    var selectedWorld: World
        get() = runCatching {
            World.valueOf(prefs.getString(KEY_WORLD, null) ?: World.ROD.name)
        }.getOrDefault(World.ROD)
        set(value) {
            prefs.edit().putString(KEY_WORLD, value.name).apply()
        }

    /** The rule chosen for the currently selected world. */
    var selectedRule: RuleMode
        get() = ruleFor(selectedWorld)
        set(value) = setRuleFor(selectedWorld, value)

    /** Each world remembers its own rule. Falls back to SIMPLE if the stored
     *  rule isn't allowed in that world. */
    fun ruleFor(world: World): RuleMode {
        val stored = prefs.getString(ruleKey(world), null)
        // Legacy: before per-world rules, the Rod world used KEY_RULE.
            ?: if (world == World.ROD) prefs.getString(KEY_RULE, null) else null
        val rule = runCatching { RuleMode.valueOf(stored ?: RuleMode.SIMPLE.name) }
            .getOrDefault(RuleMode.SIMPLE)
        return RuleMode.effective(world, rule)
    }

    fun setRuleFor(world: World, rule: RuleMode) {
        prefs.edit().putString(ruleKey(world), RuleMode.effective(world, rule).name).apply()
    }

    private fun ruleKey(world: World) = "${KEY_RULE}_${world.name}"

    // ---- per-world, per-rule bests ----

    private fun bestKey(world: World, rule: RuleMode) = "best_${world.name}_${rule.name}"
    private fun catchesKey(world: World, rule: RuleMode) = "catches_${world.name}_${rule.name}"

    fun bestLevel(world: World, rule: RuleMode): Int =
        prefs.getInt(bestKey(world, rule), 1)

    fun bestScore(world: World, rule: RuleMode): Int =
        prefs.getInt("${bestKey(world, rule)}_score", 0)

    fun totalCatches(world: World, rule: RuleMode): Int =
        prefs.getInt(catchesKey(world, rule), 0)

    fun reportLevelReached(world: World, rule: RuleMode, level: Int) {
        if (level > bestLevel(world, rule)) {
            prefs.edit().putInt(bestKey(world, rule), level).apply()
        }
    }

    fun reportScore(world: World, rule: RuleMode, score: Int) {
        if (score > bestScore(world, rule)) {
            prefs.edit().putInt("${bestKey(world, rule)}_score", score).apply()
        }
    }

    fun addCatches(world: World, rule: RuleMode, n: Int) {
        prefs.edit().putInt(catchesKey(world, rule), totalCatches(world, rule) + n).apply()
    }

    // ---- run save ----

    val hasSavedRun: Boolean get() = prefs.getBoolean(KEY_RUN_ACTIVE, false)

    val savedWorld: World
        get() = runCatching {
            World.valueOf(prefs.getString(KEY_RUN_WORLD, null) ?: World.ROD.name)
        }.getOrDefault(World.ROD)

    val savedRule: RuleMode
        get() = runCatching {
            RuleMode.valueOf(prefs.getString(KEY_RUN_RULE, null) ?: RuleMode.SIMPLE.name)
        }.getOrDefault(RuleMode.SIMPLE)

    var savedLevel: Int
        get() = prefs.getInt(KEY_RUN_LEVEL, 1)
        private set(value) = prefs.edit().putInt(KEY_RUN_LEVEL, value).apply()

    var savedScore: Int
        get() = prefs.getInt(KEY_RUN_SCORE, 0)
        private set(value) = prefs.edit().putInt(KEY_RUN_SCORE, value).apply()

    var savedLives: Int
        get() = prefs.getInt(KEY_RUN_LIVES, 1)
        private set(value) = prefs.edit().putInt(KEY_RUN_LIVES, value).apply()

    var savedCollects: Int
        get() = prefs.getInt(KEY_RUN_COLLECTS, 0)
        private set(value) = prefs.edit().putInt(KEY_RUN_COLLECTS, value).apply()

    var savedTotalCatches: Int
        get() = prefs.getInt(KEY_RUN_TOTAL_CATCHES, 0)
        private set(value) = prefs.edit().putInt(KEY_RUN_TOTAL_CATCHES, value).apply()

    fun saveRun(
        world: World, rule: RuleMode,
        level: Int, score: Int, lives: Int,
        collects: Int, totalCatches: Int
    ) {
        prefs.edit()
            .putBoolean(KEY_RUN_ACTIVE, true)
            .putString(KEY_RUN_WORLD, world.name)
            .putString(KEY_RUN_RULE, rule.name)
            .putInt(KEY_RUN_LEVEL, level)
            .putInt(KEY_RUN_SCORE, score)
            .putInt(KEY_RUN_LIVES, lives)
            .putInt(KEY_RUN_COLLECTS, collects)
            .putInt(KEY_RUN_TOTAL_CATCHES, totalCatches)
            .apply()
    }

    fun clearRun() {
        prefs.edit()
            .putBoolean(KEY_RUN_ACTIVE, false)
            .remove(KEY_RUN_WORLD)
            .remove(KEY_RUN_RULE)
            .remove(KEY_RUN_LEVEL)
            .remove(KEY_RUN_SCORE)
            .remove(KEY_RUN_LIVES)
            .remove(KEY_RUN_COLLECTS)
            .remove(KEY_RUN_TOTAL_CATCHES)
            .apply()
    }

    companion object {
        private const val KEY_WORLD = "world"
        private const val KEY_RULE = "rule"
        private const val KEY_RUN_ACTIVE = "run_active"
        private const val KEY_RUN_WORLD = "run_world"
        private const val KEY_RUN_RULE = "run_rule"
        private const val KEY_RUN_LEVEL = "run_level"
        private const val KEY_RUN_SCORE = "run_score"
        private const val KEY_RUN_LIVES = "run_lives"
        private const val KEY_RUN_COLLECTS = "run_collects"
        private const val KEY_RUN_TOTAL_CATCHES = "run_total_catches"
    }
}