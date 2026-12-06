package com.androidsweeper.app.domain

import com.androidsweeper.app.model.InstalledApp
import java.util.Locale

object ByteFormatter {

    private const val KB = 1024.0
    private const val MB = KB * 1024.0
    private const val GB = MB * 1024.0
    private const val TB = GB * 1024.0

    fun formatBytes(bytes: Long, decimals: Int = 2): String {
        val safeBytes = bytes.coerceAtLeast(0L)
        if (safeBytes < 1024L) {
            return "$safeBytes B"
        }
        val d = decimals.coerceIn(0, 3)
        val value: Double
        val unit: String
        when {
            safeBytes >= TB -> {
                value = safeBytes / TB
                unit = "TB"
            }
            safeBytes >= GB -> {
                value = safeBytes / GB
                unit = "GB"
            }
            safeBytes >= MB -> {
                value = safeBytes / MB
                unit = "MB"
            }
            else -> {
                value = safeBytes / KB
                unit = "KB"
            }
        }
        return if (unit == "KB" && d > 1) {
            String.format(Locale.US, "%.1f %s", value, unit)
        } else {
            String.format(Locale.US, "%.${d}f %s", value, unit)
        }
    }

    fun formatCompactBytes(bytes: Long): String {
        val safeBytes = bytes.coerceAtLeast(0L)
        return when {
            safeBytes >= GB -> String.format(Locale.US, "%.1f GB", safeBytes / GB)
            safeBytes >= MB -> String.format(Locale.US, "%.0f MB", safeBytes / MB)
            safeBytes >= KB -> String.format(Locale.US, "%.0f KB", safeBytes / KB)
            else -> "$safeBytes B"
        }
    }

    fun formatShortBytes(bytes: Long): String {
        val safeBytes = bytes.coerceAtLeast(0L)
        return when {
            safeBytes >= TB -> String.format(Locale.US, "%.1fT", safeBytes / TB)
            safeBytes >= GB -> String.format(Locale.US, "%.1fG", safeBytes / GB)
            safeBytes >= MB -> String.format(Locale.US, "%.0fM", safeBytes / MB)
            safeBytes >= KB -> String.format(Locale.US, "%.0fK", safeBytes / KB)
            else -> "${safeBytes}B"
        }
    }

    fun formatStorageBreakdown(app: InstalledApp): String {
        if (app.isSizeEstimated &&
            app.dataBytes == 0L &&
            app.cacheBytes == 0L &&
            app.otherBytes == 0L
        ) {
            return "APK only · Grant Usage Access or Shizuku"
        }
        val parts = buildList {
            add("App ${formatShortBytes(app.apkBytes)}")
            add("Data ${formatShortBytes(app.dataBytes)}")
            add("Cache ${formatShortBytes(app.cacheBytes)}")
            if (app.otherBytes > 0L) {
                add("Other ${formatShortBytes(app.otherBytes)}")
            }
        }
        return parts.joinToString(" · ")
    }

    fun formatLastOpened(
        lastUsedMs: Long,
        firstInstallMs: Long,
        nowMs: Long,
        hasUsagePermission: Boolean
    ): String {
        if (!hasUsagePermission) {
            return "Grant usage access"
        }
        if (lastUsedMs <= 0L) {
            return "Never opened"
        }
        val diffMs = (nowMs - lastUsedMs).coerceAtLeast(0L)
        val minutes = diffMs / 60_000L
        val hours = diffMs / 3_600_000L
        val days = diffMs / 86_400_000L

        return when {
            minutes < 5L -> "Just now"
            hours < 1L -> "${minutes}m ago"
            hours < 24L -> "${hours}h ago"
            days == 1L -> "Yesterday"
            days < 30L -> "${days}d ago"
            days < 365L -> "${days / 30L}mo ago"
            else -> "1y+ ago"
        }
    }
}
