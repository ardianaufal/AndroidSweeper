package com.androidsweeper.app.domain

import com.androidsweeper.app.model.InstalledApp
import org.junit.Assert.assertEquals
import org.junit.Test

class ByteFormatterTest {

    private val nowMs = 1_750_000_000_000L

    @Test
    fun formatsBytesAcrossUnits() {
        assertEquals("0 B", ByteFormatter.formatBytes(0L))
        assertEquals("512 B", ByteFormatter.formatBytes(512L))
        assertEquals("2.0 KB", ByteFormatter.formatBytes(2048L, decimals = 2))
        assertEquals("1.50 MB", ByteFormatter.formatBytes(1_572_864L, decimals = 2))
        assertEquals("42.50 GB", ByteFormatter.formatBytes((42.5 * 1024 * 1024 * 1024).toLong(), decimals = 2))
    }

    @Test
    fun formatsShortBytesCompactly() {
        assertEquals("0B", ByteFormatter.formatShortBytes(0L))
        assertEquals("512B", ByteFormatter.formatShortBytes(512L))
        assertEquals("48K", ByteFormatter.formatShortBytes(48L * 1024L))
        assertEquals("320M", ByteFormatter.formatShortBytes(320L * 1024L * 1024L))
        assertEquals("14.2G", ByteFormatter.formatShortBytes((14.2 * 1024 * 1024 * 1024).toLong()))
    }

    @Test
    fun formatsStorageBreakdownWithAndWithoutOtherOrUsageAccess() {
        val fullApp = InstalledApp(
            packageName = "com.example.full",
            appName = "Full App",
            versionName = "1.0",
            apkBytes = 140L * 1024L * 1024L,
            dataBytes = (1.2 * 1024 * 1024 * 1024).toLong(),
            cacheBytes = 320L * 1024L * 1024L,
            otherBytes = 840L * 1024L * 1024L,
            totalBytes = 2_500_000_000L,
            isSizeEstimated = false,
            lastUsedTimestampMs = nowMs,
            firstInstallTimeMs = nowMs,
            lastUpdateTimeMs = nowMs,
            isSystemApp = false
        )
        assertEquals(
            "App 140M · Data 1.2G · Cache 320M · Other 840M",
            ByteFormatter.formatStorageBreakdown(fullApp)
        )

        val noOtherApp = fullApp.copy(otherBytes = 0L)
        assertEquals(
            "App 140M · Data 1.2G · Cache 320M",
            ByteFormatter.formatStorageBreakdown(noOtherApp)
        )

        val estimatedOnlyApk = fullApp.copy(
            dataBytes = 0L,
            cacheBytes = 0L,
            otherBytes = 0L,
            isSizeEstimated = true
        )
        assertEquals(
            "APK only · Grant Usage Access or Shizuku",
            ByteFormatter.formatStorageBreakdown(estimatedOnlyApk)
        )
    }

    @Test
    fun formatsRelativeLastOpenedLabels() {
        assertEquals(
            "Grant usage access",
            ByteFormatter.formatLastOpened(nowMs, nowMs, nowMs, hasUsagePermission = false)
        )
        assertEquals(
            "Never opened",
            ByteFormatter.formatLastOpened(0L, nowMs - 10_000_000L, nowMs, hasUsagePermission = true)
        )
        assertEquals(
            "Just now",
            ByteFormatter.formatLastOpened(nowMs - 60_000L, nowMs - 10_000_000L, nowMs, hasUsagePermission = true)
        )
        assertEquals(
            "3h ago",
            ByteFormatter.formatLastOpened(nowMs - 3 * 3_600_000L, nowMs - 10_000_000L, nowMs, hasUsagePermission = true)
        )
        assertEquals(
            "Yesterday",
            ByteFormatter.formatLastOpened(nowMs - 86_400_000L, nowMs - 10_000_000L, nowMs, hasUsagePermission = true)
        )
        assertEquals(
            "12d ago",
            ByteFormatter.formatLastOpened(nowMs - 12 * 86_400_000L, nowMs - 10_000_000L, nowMs, hasUsagePermission = true)
        )
        assertEquals(
            "3mo ago",
            ByteFormatter.formatLastOpened(nowMs - 95 * 86_400_000L, nowMs - 10_000_000L, nowMs, hasUsagePermission = true)
        )
        assertEquals(
            "1y+ ago",
            ByteFormatter.formatLastOpened(nowMs - 400 * 86_400_000L, nowMs - 10_000_000L, nowMs, hasUsagePermission = true)
        )
    }
}
