package com.androidsweeper.app.ui

import android.app.Application
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.os.Environment
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.androidsweeper.app.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowStatFs
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MainActivityRuntimeTest {

    private val composeRule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val ruleChain: RuleChain = RuleChain
        .outerRule(object : TestWatcher() {
            override fun starting(description: Description) {
                setUpDeviceState()
            }
        })
        .around(composeRule)

    private fun setUpDeviceState() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        ShadowStatFs.registerStats(
            Environment.getDataDirectory().path,
            31_457_280, // ~120 GB at 4 KB blocks
            12_666_000, // ~48.3 GB free
            12_666_000
        )

        val apkDir = File(app.cacheDir, "test_apks").apply { mkdirs() }
        val shadowPm = Shadows.shadowOf(app.packageManager)

        val apps = listOf(
            Triple("com.miHoYo.GenshinImpact", "Genshin Impact", 4_200_000),
            Triple("com.spotify.music", "Spotify", 1_800_000),
            Triple("com.instagram.android", "Instagram", 950_000),
            Triple("com.reddit.frontpage", "Reddit", 420_000)
        )

        val baseTime = 1_750_000_000_000L
        apps.forEachIndexed { idx, (pkg, label, bytes) ->
            val dummyApk = File(apkDir, "$pkg.apk").apply {
                writeBytes(ByteArray(bytes))
            }
            val appInfo = ApplicationInfo().apply {
                packageName = pkg
                name = label
                nonLocalizedLabel = label
                flags = 0
                publicSourceDir = dummyApk.absolutePath
                sourceDir = dummyApk.absolutePath
            }
            val pkgInfo = PackageInfo().apply {
                packageName = pkg
                versionName = "1.${idx + 1}.0"
                applicationInfo = appInfo
                firstInstallTime = baseTime - (idx + 1) * 86_400_000L * 40L
                lastUpdateTime = firstInstallTime
            }
            shadowPm.installPackage(pkgInfo)
        }
    }

    @Test
    fun mainActivityRendersSortsSearchesSelectsAndTriggersBatchUninstall() {
        composeRule.waitUntil(timeoutMillis = 8_000L) {
            composeRule.onAllNodesWithText("Genshin Impact").fetchSemanticsNodes().isNotEmpty()
        }

        // Core header, 1s live storage card, Shizuku (No Root) banner, and sort pills render cleanly
        composeRule.onNodeWithText("AndroidSweeper").assertIsDisplayed()
        composeRule.onNodeWithText("Standard").assertIsDisplayed()
        composeRule.onNodeWithText("FREE STORAGE").assertIsDisplayed()
        composeRule.onNodeWithText("LIVE · 1s").assertIsDisplayed()
        composeRule.onNodeWithText("Shizuku (No Root)").assertIsDisplayed()
        composeRule.onNodeWithText("Sweep Score").assertIsDisplayed()
        composeRule.onNodeWithText("Sweep Weight").assertIsDisplayed()

        // Switch sort modes and confirm slider hides on Size/Opened and returns on Sweep Score
        composeRule.onNodeWithText("Size").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithText("Sweep Weight").fetchSemanticsNodes().size)

        composeRule.onNodeWithText("Opened").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Sweep Score").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Sweep Weight").assertIsDisplayed()

        // Exercise inline search
        composeRule.onNodeWithContentDescription("Search apps").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).performTextInput("spoti")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Spotify").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("Instagram").fetchSemanticsNodes().size)
        composeRule.onNodeWithContentDescription("Close search").performClick()
        composeRule.waitForIdle()

        // Select two apps and verify floating BatchActionBar + ACTION_DELETE launch
        composeRule.onNodeWithText("Genshin Impact").performClick()
        composeRule.onNodeWithText("Spotify").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("2 selected").assertIsDisplayed()
        composeRule.onNodeWithText("Sweep 2").assertIsDisplayed()
        composeRule.onNodeWithText("Sweep 2").performClick()
        composeRule.waitForIdle()

        // Verify BatchUninstallSheet opened and ACTION_DELETE intent was dispatched
        composeRule.onNodeWithText("Uninstalling Apps").assertIsDisplayed()
        val launched = Shadows.shadowOf(composeRule.activity).nextStartedActivityForResult
        assertNotNull("Expected ACTION_DELETE intent to be launched", launched)
        assertEquals(Intent.ACTION_DELETE, launched!!.intent.action)

        // Stop queue and open Settings sheet
        composeRule.onNodeWithText("Stop Queue").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Sweeper settings").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Sweeper Settings").assertIsDisplayed()
        composeRule.onNodeWithText("No-Root Shizuku Setup (Android 11+)").assertIsDisplayed()
        composeRule.onNodeWithText("Developer Options").assertIsDisplayed()
        composeRule.onNodeWithText("Show System Apps").assertIsDisplayed()
        composeRule.onNodeWithText("Scan Orphaned Leftover Folders").assertIsDisplayed()
    }
}
