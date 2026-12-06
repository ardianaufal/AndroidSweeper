package com.androidsweeper.app.domain

import com.androidsweeper.app.model.InstalledApp
import com.androidsweeper.app.model.SortConfig
import com.androidsweeper.app.model.SortDirection
import com.androidsweeper.app.model.SortMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SweepScoreCalculatorTest {

    private val dayMs = 86_400_000L
    private val nowMs = 1_750_000_000_000L

    private fun app(
        pkg: String,
        name: String,
        sizeMb: Long,
        daysAgoOpened: Long?,
        daysAgoInstalled: Long = 200L
    ): InstalledApp {
        val lastUsed = if (daysAgoOpened == null) 0L else nowMs - daysAgoOpened * dayMs
        val installed = nowMs - daysAgoInstalled * dayMs
        val total = sizeMb * 1_048_576L
        return InstalledApp(
            packageName = pkg,
            appName = name,
            versionName = "1.0",
            apkBytes = total,
            dataBytes = 0L,
            cacheBytes = 0L,
            totalBytes = total,
            isSizeEstimated = false,
            lastUsedTimestampMs = lastUsed,
            firstInstallTimeMs = installed,
            lastUpdateTimeMs = installed,
            isSystemApp = false
        )
    }

    @Test
    fun sizeSortOrdersCorrectlyAscAndDesc() {
        val apps = listOf(
            app("com.small", "Small", 20, 5),
            app("com.huge", "Huge", 2500, 1),
            app("com.medium", "Medium", 350, 30)
        )

        val desc = SweepScoreCalculator.sortApps(
            apps,
            SortConfig(mode = SortMode.SIZE, direction = SortDirection.DESCENDING),
            nowMs
        )
        assertEquals(listOf("com.huge", "com.medium", "com.small"), desc.map { it.packageName })

        val asc = SweepScoreCalculator.sortApps(
            apps,
            SortConfig(mode = SortMode.SIZE, direction = SortDirection.ASCENDING),
            nowMs
        )
        assertEquals(listOf("com.small", "com.medium", "com.huge"), asc.map { it.packageName })
    }

    @Test
    fun lastOpenedSortPlacesOldestUnusedFirstAndHandlesNeverOpened() {
        val apps = listOf(
            app("com.recent", "Recent", 100, daysAgoOpened = 1),
            app("com.old", "Old", 100, daysAgoOpened = 120),
            app("com.never", "Never", 100, daysAgoOpened = null, daysAgoInstalled = 300)
        )

        val oldestFirst = SweepScoreCalculator.sortApps(
            apps,
            SortConfig(mode = SortMode.LAST_OPENED, direction = SortDirection.DESCENDING),
            nowMs
        )
        assertEquals(listOf("com.never", "com.old", "com.recent"), oldestFirst.map { it.packageName })

        val mostRecentFirst = SweepScoreCalculator.sortApps(
            apps,
            SortConfig(mode = SortMode.LAST_OPENED, direction = SortDirection.ASCENDING),
            nowMs
        )
        assertEquals(listOf("com.recent", "com.old", "com.never"), mostRecentFirst.map { it.packageName })
    }

    @Test
    fun sweepScoreBalancesSizeAndStalenessAndRespondsToWeightSlider() {
        val largeRecent = app("com.large.recent", "Large Recent", sizeMb = 4000, daysAgoOpened = 1)
        val smallAncient = app("com.small.ancient", "Small Ancient", sizeMb = 15, daysAgoOpened = 320)
        val largeAncient = app("com.large.ancient", "Large Ancient", sizeMb = 3800, daysAgoOpened = 300)
        val smallRecent = app("com.small.recent", "Small Recent", sizeMb = 12, daysAgoOpened = 0)

        val balanced = SweepScoreCalculator.sortApps(
            listOf(smallRecent, smallAncient, largeRecent, largeAncient),
            SortConfig(mode = SortMode.SWEEP_SCORE, direction = SortDirection.DESCENDING, sizeWeight = 0.5f),
            nowMs
        )
        assertEquals("com.large.ancient", balanced.first().packageName)
        assertEquals("com.small.recent", balanced.last().packageName)

        // Shifting slider toward Size (1.0f) elevates largeRecent above smallAncient
        val sizeFocused = SweepScoreCalculator.sortApps(
            listOf(smallAncient, largeRecent),
            SortConfig(mode = SortMode.SWEEP_SCORE, direction = SortDirection.DESCENDING, sizeWeight = 1.0f),
            nowMs
        )
        assertEquals("com.large.recent", sizeFocused.first().packageName)

        // Shifting slider toward Unused (0.0f) elevates smallAncient above largeRecent
        val staleFocused = SweepScoreCalculator.sortApps(
            listOf(smallAncient, largeRecent),
            SortConfig(mode = SortMode.SWEEP_SCORE, direction = SortDirection.DESCENDING, sizeWeight = 0.0f),
            nowMs
        )
        assertEquals("com.small.ancient", staleFocused.first().packageName)
    }

    @Test
    fun equalSizesDoNotDivideByZeroAndBreakTiesDeterministically() {
        val apps = listOf(
            app("com.beta", "Beta", 100, 10),
            app("com.alpha", "Alpha", 100, 10)
        )
        val sorted = SweepScoreCalculator.sortApps(
            apps,
            SortConfig(mode = SortMode.SWEEP_SCORE, direction = SortDirection.DESCENDING),
            nowMs
        )
        assertEquals(2, sorted.size)
        assertTrue(sorted.all { it.sweepScore in 0..100 })
        assertEquals(listOf("com.alpha", "com.beta"), sorted.map { it.packageName })
    }

    @Test
    fun sortScoredAppsPreservesPrecomputedScoresWithoutRecomputing() {
        val lowerRawButHigherPrecomputed = app("com.first", "First", 10, 1).copy(sweepScore = 92)
        val higherRawButLowerPrecomputed = app("com.second", "Second", 2000, 300).copy(sweepScore = 41)

        val sorted = SweepScoreCalculator.sortScoredApps(
            listOf(higherRawButLowerPrecomputed, lowerRawButHigherPrecomputed),
            SortConfig(mode = SortMode.SWEEP_SCORE, direction = SortDirection.DESCENDING),
            nowMs
        )
        assertEquals(listOf("com.first", "com.second"), sorted.map { it.packageName })
        assertEquals(listOf(92, 41), sorted.map { it.sweepScore })
    }
}
