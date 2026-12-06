package com.androidsweeper.app.data

import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.androidsweeper.app.model.InstalledApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class InstalledAppsRepository(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager
    private val usageStatsManager: UsageStatsManager? =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
    private val storageStatsManager: StorageStatsManager? =
        context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager

    private val iconCache = LruCache<String, ImageBitmap>(140)

    suspend fun loadInstalledApps(
        includeSystemApps: Boolean,
        hasUsageAccess: Boolean
    ): List<InstalledApp> = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        val usageMap = if (hasUsageAccess && usageStatsManager != null) {
            runCatching {
                val startMs = nowMs - 365L * 86_400_000L
                usageStatsManager.queryAndAggregateUsageStats(startMs, nowMs)
            }.getOrDefault(emptyMap())
        } else {
            emptyMap()
        }

        val appsInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getInstalledApplications(
                    PackageManager.ApplicationInfoFlags.of(PackageManager.GET_META_DATA.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
            }
        }.getOrDefault(emptyList())

        val userHandle = Process.myUserHandle()
        val selfPkg = context.packageName
        val results = ArrayList<InstalledApp>(appsInfo.size)

        for (appInfo in appsInfo) {
            if (appInfo.packageName == selfPkg || appInfo.packageName == "android") continue
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (!includeSystemApps && isSystem) continue

            val pkgInfo = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    packageManager.getPackageInfo(
                        appInfo.packageName,
                        PackageManager.PackageInfoFlags.of(0L)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    packageManager.getPackageInfo(appInfo.packageName, 0)
                }
            }.getOrNull()

            val label = runCatching {
                appInfo.loadLabel(packageManager)?.toString()?.trim()
            }.getOrNull().orEmpty().ifBlank { appInfo.packageName }

            val versionName = pkgInfo?.versionName?.takeIf { it.isNotBlank() } ?: "1.0"
            val firstInstallMs = pkgInfo?.firstInstallTime ?: 0L
            val lastUpdateMs = pkgInfo?.lastUpdateTime ?: 0L

            val usageStats = usageMap[appInfo.packageName]
            val lastUsedMs = usageStats?.lastTimeUsed?.takeIf { it > 0L } ?: 0L

            var apkBytes = 0L
            var dataOnlyBytes = 0L
            var cacheBytes = 0L
            var totalBytes = 0L
            var isEstimated = true

            if (hasUsageAccess && storageStatsManager != null) {
                val statsResult = runCatching {
                    storageStatsManager.queryStatsForPackage(
                        appInfo.storageUuid,
                        appInfo.packageName,
                        userHandle
                    )
                }.getOrNull()

                if (statsResult != null) {
                    apkBytes = statsResult.appBytes.coerceAtLeast(0L)
                    cacheBytes = statsResult.cacheBytes.coerceAtLeast(0L)
                    // StorageStats.dataBytes already includes cacheBytes
                    dataOnlyBytes = (statsResult.dataBytes - statsResult.cacheBytes).coerceAtLeast(0L)
                    totalBytes = (statsResult.appBytes + statsResult.dataBytes).coerceAtLeast(0L)
                    isEstimated = false
                }
            }

            if (isEstimated) {
                apkBytes = estimateApkBytes(appInfo)
                totalBytes = apkBytes
            }

            results.add(
                InstalledApp(
                    packageName = appInfo.packageName,
                    appName = label,
                    versionName = versionName,
                    apkBytes = apkBytes,
                    dataBytes = dataOnlyBytes,
                    cacheBytes = cacheBytes,
                    totalBytes = totalBytes,
                    isSizeEstimated = isEstimated,
                    lastUsedTimestampMs = lastUsedMs,
                    firstInstallTimeMs = firstInstallMs,
                    lastUpdateTimeMs = lastUpdateMs,
                    isSystemApp = isSystem
                )
            )
        }

        results
    }

    fun isPackageInstalled(packageName: String): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)
    }

    fun getInstalledPackageNames(): Set<String> {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getInstalledApplications(0)
            }.mapTo(HashSet()) { it.packageName }
        }.getOrDefault(emptySet())
    }

    suspend fun loadAppIcon(packageName: String): ImageBitmap? {
        iconCache.get(packageName)?.let { return it }
        return withContext(Dispatchers.Default) {
            runCatching {
                val drawable = packageManager.getApplicationIcon(packageName)
                val bitmap = drawable.toBitmap(width = 96, height = 96).asImageBitmap()
                iconCache.put(packageName, bitmap)
                bitmap
            }.getOrNull()
        }
    }

    private fun estimateApkBytes(appInfo: ApplicationInfo): Long {
        var bytes = 0L
        appInfo.publicSourceDir?.let { path ->
            bytes += runCatching { File(path).length() }.getOrDefault(0L)
        }
        appInfo.splitPublicSourceDirs?.forEach { splitPath ->
            bytes += runCatching { File(splitPath).length() }.getOrDefault(0L)
        }
        return bytes.coerceAtLeast(0L)
    }
}
