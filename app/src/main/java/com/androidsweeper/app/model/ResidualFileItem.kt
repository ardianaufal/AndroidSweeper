package com.androidsweeper.app.model

enum class MatchConfidence {
    HIGH,
    MEDIUM
}

data class ResidualFileItem(
    val path: String,
    val displayPath: String,
    val ownerPackage: String,
    val ownerAppName: String,
    val sizeBytes: Long,
    val fileCount: Int,
    val isDirectory: Boolean,
    val confidence: MatchConfidence,
    val requiresShizuku: Boolean,
    val isSelected: Boolean = confidence == MatchConfidence.HIGH
)
