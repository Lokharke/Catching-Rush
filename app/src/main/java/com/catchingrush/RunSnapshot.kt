package com.catchingrush

data class RunSnapshot(
    val level: Int,
    val score: Int,
    val lives: Int,
    val collectsThisLevel: Int,
    val totalCatchesThisRun: Int
)