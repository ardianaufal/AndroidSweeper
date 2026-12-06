package com.androidsweeper.app.data

import android.Manifest
import android.app.Application
import android.os.Environment
import androidx.test.core.app.ApplicationProvider
import com.androidsweeper.app.domain.ResidualPathMatcher
import com.androidsweeper.app.model.MatchConfidence
import com.androidsweeper.app.model.ResidualFileItem
import com.androidsweeper.app.model.UninstallTarget
import com.androidsweeper.app.shizuku.ShizukuBridge
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowEnvironment
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class ResidualFilesScannerTest {

    @Test
    fun scansAndDeletesTargetedLeftoversWithoutTouchingUnrelatedUserFiles() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        ShadowEnvironment.setExternalStorageState(Environment.MEDIA_MOUNTED)
        Shadows.shadowOf(app).grantPermissions(
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        )

        val root = Environment.getExternalStorageDirectory()
        root.mkdirs()

        // Create simulated leftovers for uninstalled app
        val androidDataDir = File(root, "Android/data/com.demo.game").apply { mkdirs() }
        File(androidDataDir, "cache.bin").writeBytes(ByteArray(2048))

        val androidObbDir = File(root, "Android/obb/com.demo.game").apply { mkdirs() }
        File(androidObbDir, "main.obb").writeBytes(ByteArray(4096))

        val sharedDocsDir = File(root, "Documents/Demo Game").apply { mkdirs() }
        File(sharedDocsDir, "save.dat").writeBytes(ByteArray(512))

        // Unrelated user files that MUST remain untouched
        val cameraDir = File(root, "DCIM/Camera").apply { mkdirs() }
        val photo = File(cameraDir, "vacation.jpg").apply { writeBytes(ByteArray(1024)) }
        val downloadDir = File(root, "Download").apply { mkdirs() }
        val notes = File(downloadDir, "notes.pdf").apply { writeBytes(ByteArray(1024)) }

        val shizukuBridge = ShizukuBridge(app)
        try {
            val scanner = ResidualFilesScanner(app, shizukuBridge)
            val targets = listOf(
                UninstallTarget(
                    packageName = "com.demo.game",
                    appName = "Demo Game",
                    totalBytes = 50_000_000L,
                    isSystemApp = false
                )
            )

            val found = scanner.scanForTargets(targets)
            assertEquals(3, found.size)

            val highItems = found.filter { it.confidence == MatchConfidence.HIGH }
            val mediumItems = found.filter { it.confidence == MatchConfidence.MEDIUM }
            assertEquals(2, highItems.size)
            assertEquals(1, mediumItems.size)
            assertTrue(highItems.all { it.isSelected })
            assertTrue(mediumItems.none { it.isSelected })

            // Verify byte totals and file counts
            assertEquals(6656L, found.sumOf { it.sizeBytes })
            assertEquals(3, found.sumOf { it.fileCount })

            // Delete all found leftover folders
            for (item in found) {
                assertTrue("Expected deletion to succeed for ${item.path}", scanner.deleteResidualItem(item))
            }

            assertFalse(androidDataDir.exists())
            assertFalse(androidObbDir.exists())
            assertFalse(sharedDocsDir.exists())

            // Verify unrelated user data is untouched
            assertTrue(photo.exists())
            assertTrue(notes.exists())

            // Verify protected system paths are refused even if passed manually
            val protectedAttempt = ResidualFileItem(
                path = cameraDir.absolutePath,
                displayPath = "DCIM/Camera",
                ownerPackage = "com.demo.game",
                ownerAppName = "Demo Game",
                sizeBytes = 1024L,
                fileCount = 1,
                isDirectory = true,
                confidence = MatchConfidence.MEDIUM,
                requiresShizuku = false,
                isSelected = true
            )
            assertFalse(ResidualPathMatcher.isSafeToDelete(cameraDir.canonicalPath, listOf(root.canonicalPath)))
            assertFalse(scanner.deleteResidualItem(protectedAttempt))
            assertTrue(photo.exists())
        } finally {
            shizukuBridge.unbind()
        }
    }
}
