package com.androidsweeper.app.domain

import com.androidsweeper.app.model.MatchConfidence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResidualPathMatcherTest {

    private val roots = listOf("/storage/emulated/0")

    @Test
    fun matchesExactPackageFoldersWithHighConfidence() {
        assertEquals(
            MatchConfidence.HIGH,
            ResidualPathMatcher.classifyCandidate(
                folderName = "com.spotify.music",
                parentRelativePath = "Android/data",
                packageName = "com.spotify.music",
                appName = "Spotify"
            )
        )
        assertEquals(
            MatchConfidence.HIGH,
            ResidualPathMatcher.classifyCandidate(
                folderName = "com.miHoYo.GenshinImpact",
                parentRelativePath = "Android/obb",
                packageName = "com.miHoYo.GenshinImpact",
                appName = "Genshin Impact"
            )
        )
        assertEquals(
            MatchConfidence.HIGH,
            ResidualPathMatcher.classifyCandidate(
                folderName = "com.whatsapp",
                parentRelativePath = "Android/media",
                packageName = "com.whatsapp",
                appName = "WhatsApp"
            )
        )
        assertEquals(
            MatchConfidence.HIGH,
            ResidualPathMatcher.classifyCandidate(
                folderName = ".com.example.hidden",
                parentRelativePath = "",
                packageName = "com.example.hidden",
                appName = "Hidden App"
            )
        )
    }

    @Test
    fun matchesDistinctAppNameInSharedDirsAsMediumAndRejectsGenericTokens() {
        assertEquals(
            MatchConfidence.MEDIUM,
            ResidualPathMatcher.classifyCandidate(
                folderName = "Spotify",
                parentRelativePath = "Documents",
                packageName = "com.spotify.music",
                appName = "Spotify"
            )
        )
        // Generic words like "Music", "Camera", "Downloads" must NEVER match
        assertNull(
            ResidualPathMatcher.classifyCandidate(
                folderName = "Music",
                parentRelativePath = "",
                packageName = "com.spotify.music",
                appName = "Music"
            )
        )
        assertNull(
            ResidualPathMatcher.classifyCandidate(
                folderName = "Camera",
                parentRelativePath = "DCIM",
                packageName = "com.example.camera",
                appName = "Camera"
            )
        )
    }

    @Test
    fun safeToDeleteRejectsRootsSystemFoldersAndTraversal() {
        assertFalse(ResidualPathMatcher.isSafeToDelete("/storage/emulated/0", roots))
        assertFalse(ResidualPathMatcher.isSafeToDelete("/storage/emulated/0/Android", roots))
        assertFalse(ResidualPathMatcher.isSafeToDelete("/storage/emulated/0/Android/data", roots))
        assertFalse(ResidualPathMatcher.isSafeToDelete("/storage/emulated/0/Android/obb", roots))
        assertFalse(ResidualPathMatcher.isSafeToDelete("/storage/emulated/0/DCIM", roots))
        assertFalse(ResidualPathMatcher.isSafeToDelete("/storage/emulated/0/DCIM/Camera", roots))
        assertFalse(ResidualPathMatcher.isSafeToDelete("/storage/emulated/0/Download", roots))
        assertFalse(ResidualPathMatcher.isSafeToDelete("/storage/emulated/0/Android/data/../../etc", roots))
        assertFalse(ResidualPathMatcher.isSafeToDelete("/data/local/tmp/something", roots))

        assertTrue(ResidualPathMatcher.isSafeToDelete("/storage/emulated/0/Android/data/com.spotify.music", roots))
        assertTrue(ResidualPathMatcher.isSafeToDelete("/storage/emulated/0/Documents/Spotify", roots))
    }
}
