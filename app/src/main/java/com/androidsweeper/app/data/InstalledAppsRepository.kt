package com.androidsweeper.app.data

import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.storage.StorageManager
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.androidsweeper.app.domain.ResidualPathMatcher
import com.androidsweeper.app.model.InstalledApp
import com.androidsweeper.app.shizuku.ShizukuBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files

class InstalledAppsRepository(
    private val context: Context,
    private val shizukuBridge: ShizukuBridge
) {

    private val packageManager: PackageManager = context.packageManager
    private val usageStatsManager: UsageStatsManager? =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
    private val storageStatsManager: StorageStatsManager? =
        context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager

    private val iconCache = LruCache<String, ImageBitmap>(140)

    private data class SharedDirIndex(
        val parentRel: String,
        val parentDirPath: String,
        val childNames: List<String>
    )

    suspend fun loadInstalledApps(
        includeSystemApps: Boolean,
        hasUsageAccess: Boolean,
        hasAllFilesAccess: Boolean = false,
        isShizukuReady: Boolean = false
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

        val roots = getStorageRoots()
        val canReadProtectedDirect = Build.VERSION.SDK_INT < Build.VERSION_CODES.R && hasAllFilesAccess

        // Pre-index Android/media once (not included in StorageStatsManager.dataBytes)
        val mediaSizes = HashMap<String, Long>()
        if (hasAllFilesAccess || isShizukuReady) {
            for (rootPath in roots) {
                val mediaDir = "$rootPath/Android/media"
                val measured = if (hasAllFilesAccess) {
                    measureImmediateChildrenBytes(File(mediaDir))
                } else {
                    shizukuBridge.measureSubdirectoriesBytes(mediaDir)
                }
                for ((pkg, bytes) in measured) {
                    mediaSizes[pkg] = (mediaSizes[pkg] ?: 0L) + bytes
                }
            }
        }

        // Pre-index Android/data and Android/obb once ONLY when Usage Access is unavailable
        val extDataSizes = HashMap<String, Long>()
        val extObbSizes = HashMap<String, Long>()
        if (!hasUsageAccess && (canReadProtectedDirect || isShizukuReady)) {
            for (rootPath in roots) {
                val dataDir = "$rootPath/Android/data"
                val measuredData = if (canReadProtectedDirect) {
                    measureImmediateChildrenBytes(File(dataDir))
                } else {
                    shizukuBridge.measureSubdirectoriesBytes(dataDir)
                }
                for ((pkg, bytes) in measuredData) {
                    extDataSizes[pkg] = (extDataSizes[pkg] ?: 0L) + bytes
                }

                val obbDir = "$rootPath/Android/obb"
                val measuredObb = if (canReadProtectedDirect) {
                    measureImmediateChildrenBytes(File(obbDir))
                } else {
                    shizukuBridge.measureSubdirectoriesBytes(obbDir)
                }
                for ((pkg, bytes) in measuredObb) {
                    extObbSizes[pkg] = (extObbSizes[pkg] ?: 0L) + bytes
                }
            }
        }

        // Pre-index shared folder child names once when All Files or Shizuku is ready
        val sharedIndices = ArrayList<SharedDirIndex>()
        if (hasAllFilesAccess || isShizukuReady) {
            val sharedParents = listOf(
                "",
                "Documents",
                "Download",
                "Downloads",
                "Pictures",
                "Movies",
                "Music",
                "DCIM",
                "Recordings"
            )
            for (rootPath in roots) {
                for (parentRel in sharedParents) {
                    val parentDirPath = if (parentRel.isEmpty()) rootPath else "$rootPath/$parentRel"
                    val names = if (hasAllFilesAccess) {
                        runCatching { File(parentDirPath).list()?.toList().orEmpty() }
                            .getOrDefault(emptyList())
                    } else {
                        shizukuBridge.listChildNames(parentDirPath)
                    }
                    if (names.isNotEmpty()) {
                        sharedIndices.add(SharedDirIndex(parentRel, parentDirPath, names))
                    }
                }
            }
        }
        val sharedPathSizeCache = HashMap<String, Long>()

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
            var isEstimated = true

            if (hasUsageAccess && storageStatsManager != null) {
                val statsResult = runCatching {
                    storageStatsManager.queryStatsForPackage(
                        appInfo.storageUuid,
                        appInfo.packageName,
                        userHandle
                    )
                }.getOrNull() ?: if (appInfo.storageUuid != StorageManager.UUID_DEFAULT) {
                    runCatching {
                        storageStatsManager.queryStatsForPackage(
                            StorageManager.UUID_DEFAULT,
                            appInfo.packageName,
                            userHandle
                        )
                    }.getOrNull()
                } else {
                    null
                }

                if (statsResult != null) {
                    apkBytes = statsResult.appBytes.coerceAtLeast(0L)
                    cacheBytes = statsResult.cacheBytes.coerceAtLeast(0L)
                    // StorageStats.dataBytes already includes cacheBytes, /Android/data, and /Android/obb
                    dataOnlyBytes = (statsResult.dataBytes - statsResult.cacheBytes).coerceAtLeast(0L)
                    isEstimated = false
                }
            }

            if (isEstimated) {
                apkBytes = estimateCodeDirBytes(appInfo)
                val extData = extDataSizes[appInfo.packageName] ?: 0L
                val extObb = extObbSizes[appInfo.packageName] ?: 0L
                dataOnlyBytes = (extData + extObb).coerceAtLeast(0L)
                cacheBytes = 0L
            }

            var matchedSharedBytes = 0L
            if (sharedIndices.isNotEmpty()) {
                for (entry in sharedIndices) {
                    for (childName in entry.childNames) {
                        ResidualPathMatcher.classifyCandidate(
                            folderName = childName,
                            parentRelativePath = entry.parentRel,
                            packageName = appInfo.packageName,
                            appName = label
                        ) ?: continue

                        val fullPath = "${entry.parentDirPath}/$childName"
                        val size = sharedPathSizeCache.getOrPut(fullPath) {
                            if (hasAllFilesAccess) {
                                measureLocalBytes(File(fullPath))
                            } else if (isShizukuReady) {
                                shizukuBridge.getPathSizeBytes(fullPath)
                            } else {
                                0L
                            }
                        }
                        matchedSharedBytes += size
                    }
                }
            }

            val mediaBytes = mediaSizes[appInfo.packageName] ?: 0L
            val otherBytes = (mediaBytes + matchedSharedBytes).coerceAtLeast(0L)
            val totalBytes = (apkBytes + dataOnlyBytes + cacheBytes + otherBytes).coerceAtLeast(0L)

            results.add(
                InstalledApp(
                    packageName = appInfo.packageName,
                    appName = label,
                    versionName = versionName,
                    apkBytes = apkBytes,
                    dataBytes = dataOnlyBytes,
                    cacheBytes = cacheBytes,
                    otherBytes = otherBytes,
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

    private fun getStorageRoots(): List<String> {
        val roots = linkedSetOf<String>()
        runCatching {
            val primary = Environment.getExternalStorageDirectory()
            if (primary != null && primary.exists()) {
                roots.add(primary.absolutePath)
            }
        }
        if (roots.isEmpty()) {
            val fallback = File("/storage/emulated/0")
            if (fallback.exists()) {
                roots.add(fallback.absolutePath)
            }
        }
        return roots.toList()
    }

    private fun measureImmediateChildrenBytes(dir: File): Map<String, Long> {
        if (!dir.exists() || !dir.isDirectory) return emptyMap()
        val children = dir.listFiles() ?: return emptyMap()
        val map = HashMap<String, Long>(children.size)
        for (child in children) {
            map[child.name] = measureLocalBytes(child)
        }
        return map
    }

    private fun measureLocalBytes(file: File, depth: Int = 0): Long {
        if (depth > 32 || !file.exists()) return 0L
        if (runCatching { Files.isSymbolicLink(file.toPath()) }.getOrDefault(false)) return 0L
        if (file.isFile) return file.length()
        val children = file.listFiles() ?: return 0L
        var total = 0L
        for (child in children) {
            total += measureLocalBytes(child, depth + 1)
        }
        return total
    }

    private fun estimateCodeDirBytes(appInfo: ApplicationInfo): Long {
        var bytes = 0L
        val countedDirs = HashSet<String>()
        val apkPaths = LinkedHashSet<String>()
        appInfo.publicSourceDir?.let { apkPaths.add(it) }
        appInfo.sourceDir?.let { apkPaths.add(it) }
        appInfo.splitPublicSourceDirs?.let { apkPaths.addAll(it) }
        appInfo.splitSourceDirs?.let { apkPaths.addAll(it) }

        for (path in apkPaths) {
            bytes += runCatching { File(path).length() }.getOrDefault(0L)
        }

        val basePath = appInfo.publicSourceDir ?: appInfo.sourceDir
        val codeDir = basePath?.let { File(it).parentFile }
        if (codeDir != null) {
            val oatDir = File(codeDir, "oat")
            if (oatDir.exists() && oatDir.isDirectory) {
                countedDirs.add(oatDir.absolutePath)
                bytes += measureLocalBytes(oatDir)
            }
            val libDir = File(codeDir, "lib")
            if (libDir.exists() && libDir.isDirectory) {
                countedDirs.add(libDir.absolutePath)
                bytes += measureLocalBytes(libDir)
            }
        }

        appInfo.nativeLibraryDir?.let { nativePath ->
            val nativeFile = File(nativePath)
            val abs = nativeFile.absolutePath
            val alreadyCounted = countedDirs.any { abs == it || abs.startsWith("$it/") }
            if (!alreadyCounted && nativeFile.exists() && nativeFile.isDirectory) {
                bytes += measureLocalBytes(nativeFile)
            }
        }

        return bytes.coerceAtLeast(0L)
    }
}
