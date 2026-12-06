package com.androidsweeper.app.data

import android.content.Context
import android.os.Build
import android.os.Environment
import com.androidsweeper.app.domain.ResidualPathMatcher
import com.androidsweeper.app.model.MatchConfidence
import com.androidsweeper.app.model.ResidualFileItem
import com.androidsweeper.app.model.UninstallTarget
import com.androidsweeper.app.shizuku.ShizukuBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files

class ResidualFilesScanner(
    private val context: Context,
    private val shizukuBridge: ShizukuBridge
) {

    private fun getStorageRoots(): List<File> {
        val roots = linkedMapOf<String, File>()
        runCatching {
            val primary = Environment.getExternalStorageDirectory()
            if (primary != null && primary.exists()) {
                roots[primary.absolutePath] = primary
            }
        }
        if (roots.isEmpty()) {
            val fallback = File("/storage/emulated/0")
            if (fallback.exists()) roots[fallback.absolutePath] = fallback
        }
        return roots.values.toList()
    }

    suspend fun scanForTargets(targets: List<UninstallTarget>): List<ResidualFileItem> =
        withContext(Dispatchers.IO) {
            if (targets.isEmpty()) return@withContext emptyList()

            val roots = getStorageRoots()
            val hasAllFiles = PermissionStatusHelper.hasAllFilesPermission(context)
            val shizukuReady = shizukuBridge.isReady()
            val canReadProtectedAndroidDirsDirect = Build.VERSION.SDK_INT < Build.VERSION_CODES.R && hasAllFiles

            val found = linkedMapOf<String, ResidualFileItem>()

            for (root in roots) {
                val rootPath = root.absolutePath

                // 1. High-confidence exact package dirs in Android/data, Android/obb, Android/media
                val androidSubDirs = listOf("Android/data", "Android/obb", "Android/media")
                for (sub in androidSubDirs) {
                    val isMedia = sub == "Android/media"
                    for (target in targets) {
                        val candidatePath = "$rootPath/$sub/${target.packageName}"
                        if (found.containsKey(candidatePath)) continue

                        val useDirect = if (isMedia) hasAllFiles else canReadProtectedAndroidDirsDirect
                        if (useDirect) {
                            val file = File(candidatePath)
                            if (file.exists()) {
                                val (bytes, count) = measureLocalPath(file)
                                found[candidatePath] = ResidualFileItem(
                                    path = candidatePath,
                                    displayPath = "$sub/${target.packageName}",
                                    ownerPackage = target.packageName,
                                    ownerAppName = target.appName,
                                    sizeBytes = bytes,
                                    fileCount = count,
                                    isDirectory = file.isDirectory,
                                    confidence = MatchConfidence.HIGH,
                                    requiresShizuku = false,
                                    isSelected = true
                                )
                            }
                        } else if (shizukuReady) {
                            if (shizukuBridge.pathExists(candidatePath)) {
                                val bytes = shizukuBridge.getPathSizeBytes(candidatePath)
                                val count = shizukuBridge.getPathFileCount(candidatePath)
                                found[candidatePath] = ResidualFileItem(
                                    path = candidatePath,
                                    displayPath = "$sub/${target.packageName}",
                                    ownerPackage = target.packageName,
                                    ownerAppName = target.appName,
                                    sizeBytes = bytes,
                                    fileCount = count,
                                    isDirectory = true,
                                    confidence = MatchConfidence.HIGH,
                                    requiresShizuku = true,
                                    isSelected = true
                                )
                            }
                        }
                    }
                }

                // 2. Shared storage root & standard subfolders (when All Files Access or Shizuku is available)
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

                for (parentRel in sharedParents) {
                    val parentDirPath = if (parentRel.isEmpty()) rootPath else "$rootPath/$parentRel"
                    val childNames: List<String> = when {
                        hasAllFiles -> File(parentDirPath).list()?.toList().orEmpty()
                        shizukuReady -> shizukuBridge.listChildNames(parentDirPath)
                        else -> emptyList()
                    }
                    if (childNames.isEmpty()) continue

                    for (childName in childNames) {
                        val fullPath = "$parentDirPath/$childName"
                        if (found.containsKey(fullPath)) continue

                        for (target in targets) {
                            val confidence = ResidualPathMatcher.classifyCandidate(
                                folderName = childName,
                                parentRelativePath = parentRel,
                                packageName = target.packageName,
                                appName = target.appName
                            ) ?: continue

                            val displayRel = if (parentRel.isEmpty()) childName else "$parentRel/$childName"
                            val (bytes, count, isDir, viaShizuku) = if (hasAllFiles) {
                                val file = File(fullPath)
                                val (b, c) = measureLocalPath(file)
                                Quad(b, c, file.isDirectory, false)
                            } else {
                                val b = shizukuBridge.getPathSizeBytes(fullPath)
                                val c = shizukuBridge.getPathFileCount(fullPath)
                                Quad(b, c, true, true)
                            }

                            found[fullPath] = ResidualFileItem(
                                path = fullPath,
                                displayPath = displayRel,
                                ownerPackage = target.packageName,
                                ownerAppName = target.appName,
                                sizeBytes = bytes,
                                fileCount = count,
                                isDirectory = isDir,
                                confidence = confidence,
                                requiresShizuku = viaShizuku,
                                isSelected = confidence == MatchConfidence.HIGH
                            )
                            break
                        }
                    }
                }
            }

            found.values.sortedWith(
                compareBy<ResidualFileItem> { it.confidence != MatchConfidence.HIGH }
                    .thenByDescending { it.sizeBytes }
                    .thenBy { it.displayPath }
            )
        }

    suspend fun scanOrphanedPackageFolders(installedPackages: Set<String>): List<ResidualFileItem> =
        withContext(Dispatchers.IO) {
            val roots = getStorageRoots()
            val hasAllFiles = PermissionStatusHelper.hasAllFilesPermission(context)
            val shizukuReady = shizukuBridge.isReady()
            val canReadProtectedDirect = Build.VERSION.SDK_INT < Build.VERSION_CODES.R && hasAllFiles

            val found = linkedMapOf<String, ResidualFileItem>()
            val androidSubDirs = listOf("Android/data", "Android/obb", "Android/media")

            for (root in roots) {
                val rootPath = root.absolutePath
                for (sub in androidSubDirs) {
                    val dirPath = "$rootPath/$sub"
                    val isMedia = sub == "Android/media"
                    val useDirect = if (isMedia) hasAllFiles else canReadProtectedDirect

                    val children: List<String> = when {
                        useDirect -> File(dirPath).list()?.toList().orEmpty()
                        shizukuReady -> shizukuBridge.listChildNames(dirPath)
                        else -> emptyList()
                    }

                    for (child in children) {
                        if (!ResidualPathMatcher.isOrphanPackageDirectoryName(child)) continue
                        if (child in installedPackages || child == context.packageName) continue
                        // Skip system/google shared stubs that may legitimately lack a direct package
                        if (child.startsWith("com.google.android.gms") || child == "com.android.providers.media") {
                            continue
                        }

                        val fullPath = "$dirPath/$child"
                        if (found.containsKey(fullPath)) continue

                        val (bytes, count, isDir, viaShizuku) = if (useDirect) {
                            val file = File(fullPath)
                            val (b, c) = measureLocalPath(file)
                            Quad(b, c, file.isDirectory, false)
                        } else {
                            val b = shizukuBridge.getPathSizeBytes(fullPath)
                            val c = shizukuBridge.getPathFileCount(fullPath)
                            Quad(b, c, true, true)
                        }

                        found[fullPath] = ResidualFileItem(
                            path = fullPath,
                            displayPath = "$sub/$child",
                            ownerPackage = child,
                            ownerAppName = child,
                            sizeBytes = bytes,
                            fileCount = count,
                            isDirectory = isDir,
                            confidence = MatchConfidence.HIGH,
                            requiresShizuku = viaShizuku,
                            isSelected = true
                        )
                    }
                }
            }

            found.values.sortedByDescending { it.sizeBytes }
        }

    suspend fun deleteResidualItem(item: ResidualFileItem): Boolean = withContext(Dispatchers.IO) {
        val rootPaths = getStorageRoots().map { it.absolutePath } + listOf("/storage/emulated/0", "/sdcard")
        if (!ResidualPathMatcher.isSafeToDelete(item.path, rootPaths)) {
            return@withContext false
        }

        if (!item.requiresShizuku) {
            val localDeleted = runCatching {
                val f = File(item.path)
                if (!f.exists()) true else f.deleteRecursively()
            }.getOrDefault(false)
            if (localDeleted) return@withContext true
        }

        if (shizukuBridge.isReady()) {
            return@withContext shizukuBridge.deletePath(item.path)
        }
        false
    }

    private fun measureLocalPath(file: File, depth: Int = 0): Pair<Long, Int> {
        if (depth > 32 || !file.exists()) return 0L to 0
        if (runCatching { Files.isSymbolicLink(file.toPath()) }.getOrDefault(false)) return 0L to 0
        if (file.isFile) return file.length() to 1
        val children = file.listFiles() ?: return 0L to 0
        var totalBytes = 0L
        var totalFiles = 0
        for (child in children) {
            val (b, c) = measureLocalPath(child, depth + 1)
            totalBytes += b
            totalFiles += c
        }
        return totalBytes to totalFiles
    }

    private data class Quad(
        val bytes: Long,
        val count: Int,
        val isDir: Boolean,
        val viaShizuku: Boolean
    )
}
