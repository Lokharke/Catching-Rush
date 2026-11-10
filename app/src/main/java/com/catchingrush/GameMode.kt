package com.catchingrush

/**
 * The three playable modes. Each has its own difficulty ladder and its own
 * saved best score. They share rods, physics, formations, and the boy.
 *
 *   SIMPLE  — every rod is a valid target. Classic tap-anything reflex game.
 *   COLOR   — a target color is shown; tap only that. Wrong-color rods must
 *             be let past (they shatter into confetti at the boy's feet).
 *   REVERSE — a forbidden color is shown; tap everything EXCEPT that.
 */
enum class GameMode {
    SIMPLE,
    COLOR,
    REVERSE,
    SEQUENCE,
    MONKEY
}