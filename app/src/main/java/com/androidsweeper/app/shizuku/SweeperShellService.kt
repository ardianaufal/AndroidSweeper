package com.androidsweeper.app.shizuku

import android.content.Context
import android.os.Environment
import androidx.annotation.Keep
import com.androidsweeper.app.domain.ResidualPathMatcher
import java.io.File
import java.nio.file.Files
import kotlin.system.exitProcess

@Keep
class SweeperShellService() : ISweeperShellService.Stub() {

    @Keep
    constructor(@Suppress("UNUSED_PARAMETER") context: Context) : this()

    private val packageRegex = Regex("^[a-zA-Z0-9._]+$")

    private fun storageRoots(): List<String> {
        val roots = linkedSetOf("/storage/emulated/0", "/sdcard")
        runCatching {
            val ext = Environment.getExternalStorageDirectory()?.absolutePath
            if (!ext.isNullOrBlank()) roots.add(ext)
        }
        return roots.toList()
    }

    override fun destroy() {
        exitProcess(0)
    }

    override fun uninstallPackage(packageName: String?, forCurrentUserOnly: Boolean): Int {
        if (packageName.isNullOrBlank() || !packageRegex.matches(packageName)) {
            return -1
        }
        return runCatching {
            val command = if (forCurrentUserOnly) {
                arrayOf("pm", "uninstall", "--user", "0", packageName)
            } else {
                arrayOf("pm", "uninstall", packageName)
            }
            val process = ProcessBuilder(*command)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            val exitCode = process.waitFor()
            if (exitCode == 0 && output.contains("Success", ignoreCase = true)) {
                0
            } else {
                if (exitCode != 0) exitCode else -2
            }
        }.getOrDefault(-3)
    }

    override fun pathExists(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        return runCatching { File(path).exists() }.getOrDefault(false)
    }

    override fun getPathSizeBytes(path: String?): Long {
        if (path.isNullOrBlank()) return 0L
        return runCatching { computeSize(File(path), 0) }.getOrDefault(0L)
    }

    override fun getPathFileCount(path: String?): Int {
        if (path.isNullOrBlank()) return 0
        return runCatching { computeFileCount(File(path), 0) }.getOrDefault(0)
    }

    override fun listChildNames(directoryPath: String?): Array<String> {
        if (directoryPath.isNullOrBlank()) return emptyArray()
        return runCatching {
            val dir = File(directoryPath)
            if (!dir.exists() || !dir.isDirectory) return emptyArray()
            dir.list()?.sorted()?.toTypedArray() ?: emptyArray()
        }.getOrDefault(emptyArray())
    }

    override fun deletePath(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        return runCatching {
            val file = File(path)
            val canonical = file.canonicalPath
            if (!ResidualPathMatcher.isSafeToDelete(canonical, storageRoots())) {
                return false
            }
            if (!file.exists()) return true
            file.deleteRecursively()
        }.getOrDefault(false)
    }

    override fun grantAppOpsPermissions(packageName: String?): Boolean {
        if (packageName.isNullOrBlank() || !packageRegex.matches(packageName)) {
            return false
        }
        return runCatching {
            val usageExit = ProcessBuilder(
                "appops",
                "set",
                packageName,
                "GET_USAGE_STATS",
                "allow"
            ).redirectErrorStream(true).start().waitFor()

            val storageExit = ProcessBuilder(
                "appops",
                "set",
                packageName,
                "MANAGE_EXTERNAL_STORAGE",
                "allow"
            ).redirectErrorStream(true).start().waitFor()

            usageExit == 0 || storageExit == 0
        }.getOrDefault(false)
    }

    override fun measureSubdirectoriesBytes(directoryPath: String?): Array<String> {
        if (directoryPath.isNullOrBlank()) return emptyArray()
        return runCatching {
            val dir = File(directoryPath)
            if (!dir.exists() || !dir.isDirectory) return emptyArray()
            val children = dir.listFiles() ?: return emptyArray()
            val results = ArrayList<String>(children.size)
            for (child in children) {
                val bytes = computeSize(child, 0)
                results.add("${child.name}\t$bytes")
            }
            results.toTypedArray()
        }.getOrDefault(emptyArray())
    }

    override fun getShellUid(): Int = android.os.Process.myUid()

    private fun computeSize(file: File, depth: Int): Long {
        if (depth > 32 || !file.exists()) return 0L
        if (runCatching { Files.isSymbolicLink(file.toPath()) }.getOrDefault(false)) return 0L
        if (file.isFile) return file.length()
        val children = file.listFiles() ?: return 0L
        var total = 0L
        for (child in children) {
            total += computeSize(child, depth + 1)
        }
        return total
    }

    private fun computeFileCount(file: File, depth: Int): Int {
        if (depth > 32 || !file.exists()) return 0
        if (runCatching { Files.isSymbolicLink(file.toPath()) }.getOrDefault(false)) return 0
        if (file.isFile) return 1
        val children = file.listFiles() ?: return 0
        var count = 0
        for (child in children) {
            count += computeFileCount(child, depth + 1)
        }
        return count
    }
}
