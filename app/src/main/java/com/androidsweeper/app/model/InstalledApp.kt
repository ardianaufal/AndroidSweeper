package com.androidsweeper.app.model

data class InstalledApp(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val apkBytes: Long,
    val dataBytes: Long,
    val cacheBytes: Long,
    val totalBytes: Long,
    val isSizeEstimated: Boolean,
    val lastUsedTimestampMs: Long,
    val firstInstallTimeMs: Long,
    val lastUpdateTimeMs: Long,
    val isSystemApp: Boolean,
    val sweepScore: Int = 0
)
