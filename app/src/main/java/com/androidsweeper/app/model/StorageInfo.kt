package com.androidsweeper.app.model

data class StorageInfo(
    val freeBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val usedFraction: Float = 0f,
    val freeFraction: Float = 0f,
    val timestampMs: Long = 0L
)
