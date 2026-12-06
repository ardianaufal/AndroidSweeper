package com.androidsweeper.app.domain

import com.androidsweeper.app.model.InstalledApp
import com.androidsweeper.app.model.SortConfig
import com.androidsweeper.app.model.SortDirection
import com.androidsweeper.app.model.SortMode
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object SweepScoreCalculator {

    private const val MILLIS_PER_DAY = 86_400_000.0
    private const val MIN_SIZE_BYTES = 1_048_576L // 1 MB floor for log normalization
    private const val NEVER_OPENED_MIN_STALENESS_DAYS = 180.0
    private const val MAX_STALENESS_CAP_DAYS = 365.0

    fun stalenessDays(app: InstalledApp, nowMs: Long): Double {
        return if (app.lastUsedTimestampMs > 0L) {
            (nowMs - app.lastUsedTimestampMs).coerceAtLeast(0L) / MILLIS_PER_DAY
        } else {
            val daysSinceInstall = if (app.firstInstallTimeMs > 0L) {
                (nowMs - app.firstInstallTimeMs).coerceAtLeast(0L) / MILLIS_PER_DAY
            } else {
                NEVER_OPENED_MIN_STALENESS_DAYS
            }
            max(daysSinceInstall, NEVER_OPENED_MIN_STALENESS_DAYS)
        }
    }

    fun computeWithScores(
        apps: List<InstalledApp>,
        sizeWeight: Float,
        nowMs: Long
    ): List<InstalledApp> {
        if (apps.isEmpty()) return emptyList()

        val clampedWeight = sizeWeight.coerceIn(0f, 1f).toDouble()
        val staleWeight = 1.0 - clampedWeight

        val logSizes = DoubleArray(apps.size)
        var minLog = Double.POSITIVE_INFINITY
        var maxLog = Double.NEGATIVE_INFINITY

        for (i in apps.indices) {
            val logVal = log10(max(apps[i].totalBytes, MIN_SIZE_BYTES).toDouble() / MIN_SIZE_BYTES.toDouble())
            logSizes[i] = logVal
            if (logVal < minLog) minLog = logVal
            if (logVal > maxLog) maxLog = logVal
        }

        val logRange = maxLog - minLog
        val maxStaleLog = ln(1.0 + MAX_STALENESS_CAP_DAYS)

        return apps.mapIndexed { index, app ->
            val sizeNorm = if (logRange < 1e-6) {
                0.5
            } else {
                ((logSizes[index] - minLog) / logRange).coerceIn(0.0, 1.0)
            }
            val staleDays = stalenessDays(app, nowMs)
            val staleNorm = min(1.0, ln(1.0 + staleDays) / maxStaleLog).coerceIn(0.0, 1.0)

            val rawScore = (clampedWeight * sizeNorm + staleWeight * staleNorm) * 100.0
            val score = rawScore.roundToInt().coerceIn(0, 100)
            app.copy(sweepScore = score)
        }
    }

    fun sortApps(
        apps: List<InstalledApp>,
        sortConfig: SortConfig,
        nowMs: Long
    ): List<InstalledApp> {
        val scored = computeWithScores(apps, sortConfig.sizeWeight, nowMs)
        return sortScoredApps(scored, sortConfig, nowMs)
    }

    fun sortScoredApps(
        scoredApps: List<InstalledApp>,
        sortConfig: SortConfig,
        nowMs: Long
    ): List<InstalledApp> {
        val desc = sortConfig.direction == SortDirection.DESCENDING

        val comparator = Comparator<InstalledApp> { a, b ->
            val primary = when (sortConfig.mode) {
                SortMode.SWEEP_SCORE -> {
                    if (desc) b.sweepScore.compareTo(a.sweepScore)
                    else a.sweepScore.compareTo(b.sweepScore)
                }
                SortMode.SIZE -> {
                    if (desc) b.totalBytes.compareTo(a.totalBytes)
                    else a.totalBytes.compareTo(b.totalBytes)
                }
                SortMode.LAST_OPENED -> {
                    val staleA = stalenessDays(a, nowMs)
                    val staleB = stalenessDays(b, nowMs)
                    if (desc) staleB.compareTo(staleA)
                    else staleA.compareTo(staleB)
                }
            }
            if (primary != 0) return@Comparator primary

            val sizeTie = b.totalBytes.compareTo(a.totalBytes)
            if (sizeTie != 0) return@Comparator sizeTie

            val staleTie = stalenessDays(b, nowMs).compareTo(stalenessDays(a, nowMs))
            if (staleTie != 0) return@Comparator staleTie

            val nameTie = a.appName.compareTo(b.appName, ignoreCase = true)
            if (nameTie != 0) return@Comparator nameTie

            a.packageName.compareTo(b.packageName)
        }

        return scoredApps.sortedWith(comparator)
    }
}
