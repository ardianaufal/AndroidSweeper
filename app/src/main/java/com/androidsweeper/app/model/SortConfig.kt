package com.androidsweeper.app.model

enum class SortMode {
    SWEEP_SCORE,
    SIZE,
    LAST_OPENED
}

enum class SortDirection {
    DESCENDING,
    ASCENDING
}

data class SortConfig(
    val mode: SortMode = SortMode.SWEEP_SCORE,
    val direction: SortDirection = SortDirection.DESCENDING,
    val sizeWeight: Float = 0.5f
)
