package com.androidsweeper.app.domain

import com.androidsweeper.app.model.MatchConfidence
import java.io.File
import java.util.Locale

object ResidualPathMatcher {

    private val PROTECTED_RELATIVE_DIRS = setOf(
        "",
        "android",
        "android/data",
        "android/obb",
        "android/media",
        "dcim",
        "dcim/camera",
        "download",
        "downloads",
        "documents",
        "pictures",
        "movies",
        "music",
        "recordings",
        "alarms",
        "notifications",
        "ringtones",
        "podcasts",
        "audiobooks",
        "lost.dir"
    )

    private val PROTECTED_GENERIC_TOKENS = setOf(
        "android", "google", "mobile", "app", "apps", "free", "pro", "lite",
        "music", "video", "videos", "photo", "photos", "camera", "files", "file",
        "download", "downloads", "documents", "document", "pictures", "picture",
        "movies", "movie", "dcim", "cache", "temp", "tmp", "data", "media",
        "backup", "backups", "client", "player", "studio", "viewer", "editor",
        "reader", "browser", "launcher", "system", "manager", "service", "services",
        "cloud", "store", "home", "main", "core", "base", "plus", "ultra",
        "super", "mini", "mega", "best", "smart", "fast", "clean", "cleaner",
        "tools", "tool", "utility", "utilities", "social", "chat", "messenger",
        "game", "games", "play", "audio", "sound", "voice", "screen", "recorder",
        "record", "recordings", "gallery", "folder", "folders", "share", "shared",
        "official", "original", "global", "world", "international", "online",
        "offline", "premium", "gold", "silver", "blue", "dark", "light", "theme",
        "themes", "widget", "widgets", "wallpapers", "wallpaper", "icon", "icons",
        "notes", "note", "mail", "email", "news", "weather", "clock", "maps",
        "search", "office", "docs", "books", "book", "radio", "live", "stream",
        "streaming", "team", "labs", "soft", "software", "tech", "inc", "corp",
        "ltd", "group", "works", "digital", "networks", "network", "security",
        "com", "org", "net", "edu", "gov", "dev", "app", "info", "mobi", "name"
    )

    private val PACKAGE_ANDROID_PARENTS = setOf(
        "android/data",
        "android/obb",
        "android/media"
    )

    private val SAFE_SHARED_SUBFOLDERS = setOf(
        "",
        "documents",
        "download",
        "downloads",
        "pictures",
        "movies",
        "music",
        "dcim",
        "recordings"
    )

    fun isSafeToDelete(canonicalPath: String, storageRoots: List<String>): Boolean {
        if (canonicalPath.isBlank()) return false
        val normalizedTarget = normalizePath(canonicalPath)
        if (normalizedTarget == "/" || normalizedTarget.contains("/../") || normalizedTarget.endsWith("/..")) {
            return false
        }

        val canonicalTarget = runCatching { File(normalizedTarget).canonicalPath }.getOrElse { normalizedTarget }
        val cleanTarget = normalizePath(canonicalTarget)

        for (root in storageRoots) {
            val cleanRoot = normalizePath(runCatching { File(root).canonicalPath }.getOrElse { root })
            if (cleanRoot.isBlank() || cleanRoot == "/") continue

            if (cleanTarget == cleanRoot) return false
            if (!cleanTarget.startsWith("$cleanRoot/")) continue

            val relative = cleanTarget.removePrefix("$cleanRoot/").trim('/')
            if (relative.isEmpty()) return false

            val relativeLower = relative.lowercase(Locale.ROOT)
            if (relativeLower in PROTECTED_RELATIVE_DIRS) return false

            // Reject dangerous short path depth if it matches a top-level system folder
            return true
        }
        return false
    }

    fun extractSearchTokens(packageName: String, appName: String): Set<String> {
        val tokens = linkedSetOf<String>()

        val normalizedAppName = normalizeToken(appName)
        if (normalizedAppName.length >= 4 && normalizedAppName !in PROTECTED_GENERIC_TOKENS) {
            tokens.add(normalizedAppName)
        }

        val rawAppTrimmed = appName.trim().lowercase(Locale.ROOT)
        if (rawAppTrimmed.length >= 4 && rawAppTrimmed !in PROTECTED_GENERIC_TOKENS) {
            tokens.add(rawAppTrimmed)
        }

        val segments = packageName.lowercase(Locale.ROOT).split('.')
        segments.forEachIndexed { index, rawSegment ->
            // Skip country/TLD prefix (index 0) and standard developer reverse-domain prefix if tiny
            if (index == 0 && rawSegment.length <= 3) return@forEachIndexed
            val cleaned = normalizeToken(rawSegment)
            if (cleaned.length >= 4 && cleaned !in PROTECTED_GENERIC_TOKENS) {
                tokens.add(cleaned)
            }
            if (rawSegment.length >= 4 && rawSegment !in PROTECTED_GENERIC_TOKENS) {
                tokens.add(rawSegment)
            }
        }

        return tokens
    }

    fun classifyCandidate(
        folderName: String,
        parentRelativePath: String,
        packageName: String,
        appName: String
    ): MatchConfidence? {
        if (folderName.isBlank()) return null

        val parentNorm = parentRelativePath.trim('/').lowercase(Locale.ROOT)
        val pkgLower = packageName.lowercase(Locale.ROOT)
        val folderTrimmed = folderName.trim()
        val folderLower = folderTrimmed.lowercase(Locale.ROOT)

        // Never classify protected root directories themselves
        val combinedRel = if (parentNorm.isEmpty()) folderLower else "$parentNorm/$folderLower"
        if (combinedRel in PROTECTED_RELATIVE_DIRS) return null

        // High confidence: exact package folder in Android/data, Android/obb, Android/media
        if (parentNorm in PACKAGE_ANDROID_PARENTS && folderLower == pkgLower) {
            return MatchConfidence.HIGH
        }

        // High confidence: top-level exact package folder or dot-prefixed package folder
        if (parentNorm.isEmpty() && (folderLower == pkgLower || folderLower == ".$pkgLower")) {
            return MatchConfidence.HIGH
        }

        // Medium confidence only inside root or standard shared folders
        if (parentNorm !in SAFE_SHARED_SUBFOLDERS) return null

        val searchTokens = extractSearchTokens(packageName, appName)
        if (searchTokens.isEmpty()) return null

        val normalizedFolder = normalizeToken(folderTrimmed.removePrefix("."))
        val rawFolder = folderTrimmed.removePrefix(".").lowercase(Locale.ROOT)

        if (rawFolder in PROTECTED_GENERIC_TOKENS || normalizedFolder in PROTECTED_GENERIC_TOKENS) {
            return null
        }

        if (rawFolder in searchTokens || (normalizedFolder.length >= 4 && normalizedFolder in searchTokens)) {
            return MatchConfidence.MEDIUM
        }

        return null
    }

    fun isOrphanPackageDirectoryName(name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.length < 5 || !trimmed.contains('.')) return false
        return PACKAGE_NAME_REGEX.matches(trimmed)
    }

    private fun normalizeToken(value: String): String {
        return value.lowercase(Locale.ROOT).replace(NON_ALNUM_REGEX, "")
    }

    private fun normalizePath(path: String): String {
        val trimmed = path.trim()
        return if (trimmed.length > 1) trimmed.trimEnd('/') else trimmed
    }

    private val NON_ALNUM_REGEX = Regex("[^a-z0-9]")
    private val PACKAGE_NAME_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")
}
