package com.catchingrush

/**
 * Spatial arrangement of pegs on the rack. Deliberately small (7 patterns) and
 * reused across levels — formation is a *parameter*, not an authored per-level case.
 *
 * Formation is orthogonal to RackMotion: formation decides where pegs SIT when still,
 * motion decides how they DRIFT while hanging. Keeping them separate is what makes
 * 7 formations × 5 motions = 35 combinations from ~12 lines of data.
 */
enum class Formation {
    STRAIGHT,      // flat bar
    V_DOWN,        // \/ — center low
    V_UP,          // /\ — center high
    CLUSTER,       // tight grouping in the middle
    EDGES,         // pegs pushed to the outer margins, gap in the center
    ALTERNATING,   // high/low zigzag
    WAVE           // smooth sine curve
}