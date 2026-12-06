package com.androidsweeper.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.androidsweeper.app.data.PermissionStatus
import com.androidsweeper.app.model.BatchFlowState
import com.androidsweeper.app.model.InstalledApp
import com.androidsweeper.app.model.MatchConfidence
import com.androidsweeper.app.model.ResidualFileItem
import com.androidsweeper.app.model.SortConfig
import com.androidsweeper.app.model.SortDirection
import com.androidsweeper.app.model.SortMode
import com.androidsweeper.app.model.StorageInfo
import com.androidsweeper.app.model.UninstallOutcome
import com.androidsweeper.app.model.UninstallStatus
import com.androidsweeper.app.model.UninstallTarget
import com.androidsweeper.app.shizuku.ShizukuState
import com.androidsweeper.app.ui.components.LiveStorageHeader
import com.androidsweeper.app.ui.screen.SweeperScreenContent
import com.androidsweeper.app.ui.theme.AndroidSweeperTheme
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SweeperScreenshotCaptureTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val outputDir = File(
        System.getProperty("previewOutputDir") ?: "build/preview-renders"
    )

    private val nowMs = 1_750_000_000_000L
    private val dayMs = 86_400_000L
    private val gb = 1024L * 1024L * 1024L
    private val mb = 1024L * 1024L

    private val sampleStorage = StorageInfo(
        freeBytes = (48.32 * gb).toLong(),
        totalBytes = 128L * gb,
        usedBytes = (79.68 * gb).toLong(),
        usedFraction = (79.68 / 128.0).toFloat(),
        freeFraction = (48.32 / 128.0).toFloat(),
        timestampMs = nowMs
    )

    private val sampleApps = listOf(
        InstalledApp(
            packageName = "com.miHoYo.GenshinImpact",
            appName = "Genshin Impact",
            versionName = "5.2.0",
            apkBytes = 420L * mb,
            dataBytes = (14.2 * gb).toLong(),
            cacheBytes = 180L * mb,
            otherBytes = 420L * mb,
            totalBytes = 420L * mb + (14.2 * gb).toLong() + 180L * mb + 420L * mb,
            isSizeEstimated = false,
            lastUsedTimestampMs = nowMs - 142L * dayMs,
            firstInstallTimeMs = nowMs - 400L * dayMs,
            lastUpdateTimeMs = nowMs - 60L * dayMs,
            isSystemApp = false,
            sweepScore = 94
        ),
        InstalledApp(
            packageName = "com.amazon.avod.thirdpartyclient",
            appName = "Prime Video",
            versionName = "3.0.380",
            apkBytes = 92L * mb,
            dataBytes = (2.25 * gb).toLong(),
            cacheBytes = 64L * mb,
            otherBytes = 0L,
            totalBytes = (2.40 * gb).toLong(),
            isSizeEstimated = false,
            lastUsedTimestampMs = nowMs - 98L * dayMs,
            firstInstallTimeMs = nowMs - 320L * dayMs,
            lastUpdateTimeMs = nowMs - 30L * dayMs,
            isSystemApp = false,
            sweepScore = 79
        ),
        InstalledApp(
            packageName = "com.duolingo",
            appName = "Duolingo",
            versionName = "6.8.1",
            apkBytes = 110L * mb,
            dataBytes = 190L * mb,
            cacheBytes = 40L * mb,
            otherBytes = 28L * mb,
            totalBytes = 368L * mb,
            isSizeEstimated = false,
            lastUsedTimestampMs = nowMs - 118L * dayMs,
            firstInstallTimeMs = nowMs - 280L * dayMs,
            lastUpdateTimeMs = nowMs - 40L * dayMs,
            isSystemApp = false,
            sweepScore = 64
        ),
        InstalledApp(
            packageName = "com.spotify.music",
            appName = "Spotify",
            versionName = "8.9.94",
            apkBytes = 135L * mb,
            dataBytes = (1.62 * gb).toLong(),
            cacheBytes = 420L * mb,
            otherBytes = 0L,
            totalBytes = (2.17 * gb).toLong(),
            isSizeEstimated = false,
            lastUsedTimestampMs = nowMs - 2L * 3_600_000L,
            firstInstallTimeMs = nowMs - 500L * dayMs,
            lastUpdateTimeMs = nowMs - 3L * dayMs,
            isSystemApp = false,
            sweepScore = 44
        ),
        InstalledApp(
            packageName = "com.instagram.android",
            appName = "Instagram",
            versionName = "358.0",
            apkBytes = 160L * mb,
            dataBytes = 640L * mb,
            cacheBytes = 290L * mb,
            otherBytes = 110L * mb,
            totalBytes = (1.17 * gb).toLong(),
            isSizeEstimated = false,
            lastUsedTimestampMs = nowMs - 600_000L,
            firstInstallTimeMs = nowMs - 600L * dayMs,
            lastUpdateTimeMs = nowMs - 2L * dayMs,
            isSystemApp = false,
            sweepScore = 33
        ),
        InstalledApp(
            packageName = "org.telegram.messenger",
            appName = "Telegram",
            versionName = "11.4.0",
            apkBytes = 84L * mb,
            dataBytes = 512L * mb,
            cacheBytes = 240L * mb,
            otherBytes = 320L * mb,
            totalBytes = 1156L * mb,
            isSizeEstimated = false,
            lastUsedTimestampMs = nowMs - 3_600_000L,
            firstInstallTimeMs = nowMs - 700L * dayMs,
            lastUpdateTimeMs = nowMs - 5L * dayMs,
            isSystemApp = false,
            sweepScore = 29
        )
    )

    private val iconColors = mapOf(
        "com.miHoYo.GenshinImpact" to (0xFF5B4BDB.toInt() to "GI"),
        "com.amazon.avod.thirdpartyclient" to (0xFF0082B8.toInt() to "PV"),
        "com.duolingo" to (0xFF39A845.toInt() to "DL"),
        "com.spotify.music" to (0xFF1DB954.toInt() to "SP"),
        "com.instagram.android" to (0xFFC13584.toInt() to "IG"),
        "org.telegram.messenger" to (0xFF229ED9.toInt() to "TG")
    )

    private val cachedIcons = mutableMapOf<String, ImageBitmap>()

    private fun fakeIconFor(packageName: String): ImageBitmap {
        return cachedIcons.getOrPut(packageName) {
            val (color, initials) = iconColors[packageName] ?: (0xFF45455A.toInt() to "AP")
            val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
            canvas.drawRoundRect(RectF(0f, 0f, 96f, 96f), 22f, 22f, bgPaint)
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = android.graphics.Color.WHITE
                textSize = 36f
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
            val fm = textPaint.fontMetrics
            val cy = 48f - (fm.ascent + fm.descent) / 2f
            canvas.drawText(initials, 48f, cy, textPaint)
            bmp.asImageBitmap()
        }
    }

    @Test
    fun capture01MainSweepScore() {
        assumeTrue(System.getProperty("capturePreviews") == "true")
        outputDir.mkdirs()

        captureComposeScreen("01_main_sweep_score.png") {
            SampleSweeperScreen(
                selectedPackages = emptySet(),
                batchState = BatchFlowState.Idle,
                showSettingsSheet = false
            )
        }
    }

    @Test
    fun capture02BatchSelection() {
        assumeTrue(System.getProperty("capturePreviews") == "true")
        outputDir.mkdirs()

        captureComposeScreen("02_batch_selection.png") {
            SampleSweeperScreen(
                selectedPackages = setOf(
                    "com.miHoYo.GenshinImpact",
                    "com.amazon.avod.thirdpartyclient",
                    "com.duolingo"
                ),
                batchState = BatchFlowState.Idle,
                showSettingsSheet = false
            )
        }
    }

    @Test
    fun capture03LeftoverReview() {
        assumeTrue(System.getProperty("capturePreviews") == "true")
        outputDir.mkdirs()

        val outcomes = listOf(
            UninstallOutcome(
                UninstallTarget("com.miHoYo.GenshinImpact", "Genshin Impact", (14.8 * gb).toLong(), false),
                UninstallStatus.SUCCESS
            ),
            UninstallOutcome(
                UninstallTarget("com.duolingo", "Duolingo", 340L * mb, false),
                UninstallStatus.SUCCESS
            )
        )
        val leftovers = listOf(
            ResidualFileItem(
                path = "/storage/emulated/0/Android/data/com.miHoYo.GenshinImpact",
                displayPath = "Android/data/com.miHoYo.GenshinImpact",
                ownerPackage = "com.miHoYo.GenshinImpact",
                ownerAppName = "Genshin Impact",
                sizeBytes = 640L * mb,
                fileCount = 412,
                isDirectory = true,
                confidence = MatchConfidence.HIGH,
                requiresShizuku = true,
                isSelected = true
            ),
            ResidualFileItem(
                path = "/storage/emulated/0/Android/obb/com.miHoYo.GenshinImpact",
                displayPath = "Android/obb/com.miHoYo.GenshinImpact",
                ownerPackage = "com.miHoYo.GenshinImpact",
                ownerAppName = "Genshin Impact",
                sizeBytes = (1.84 * gb).toLong(),
                fileCount = 3,
                isDirectory = true,
                confidence = MatchConfidence.HIGH,
                requiresShizuku = true,
                isSelected = true
            ),
            ResidualFileItem(
                path = "/storage/emulated/0/Documents/Genshin Impact",
                displayPath = "Documents/Genshin Impact",
                ownerPackage = "com.miHoYo.GenshinImpact",
                ownerAppName = "Genshin Impact",
                sizeBytes = 42L * mb,
                fileCount = 19,
                isDirectory = true,
                confidence = MatchConfidence.MEDIUM,
                requiresShizuku = false,
                isSelected = false
            ),
            ResidualFileItem(
                path = "/storage/emulated/0/Android/media/com.duolingo",
                displayPath = "Android/media/com.duolingo",
                ownerPackage = "com.duolingo",
                ownerAppName = "Duolingo",
                sizeBytes = 28L * mb,
                fileCount = 34,
                isDirectory = true,
                confidence = MatchConfidence.HIGH,
                requiresShizuku = false,
                isSelected = true
            )
        )
        captureComposeScreen("03_leftover_review.png") {
            SampleSweeperScreen(
                selectedPackages = emptySet(),
                batchState = BatchFlowState.ReviewingLeftovers(
                    outcomes = outcomes,
                    leftovers = leftovers,
                    hasAllFilesPermission = true,
                    isShizukuActive = true
                ),
                showSettingsSheet = false
            )
        }
    }

    @Test
    fun capture04SettingsShizuku() {
        assumeTrue(System.getProperty("capturePreviews") == "true")
        outputDir.mkdirs()

        captureComposeScreen("04_settings_shizuku.png") {
            SampleSweeperScreen(
                selectedPackages = emptySet(),
                batchState = BatchFlowState.Idle,
                showSettingsSheet = true
            )
        }
    }

    @Composable
    private fun SampleSweeperScreen(
        selectedPackages: Set<String>,
        batchState: BatchFlowState,
        showSettingsSheet: Boolean
    ) {
        val selectedTotalBytes = sampleApps
            .filter { it.packageName in selectedPackages }
            .sumOf { it.totalBytes }

        AndroidSweeperTheme {
            SweeperScreenContent(
                displayedApps = sampleApps,
                selectedPackages = selectedPackages,
                selectedTotalBytes = selectedTotalBytes,
                sortConfig = SortConfig(
                    mode = SortMode.SWEEP_SCORE,
                    direction = SortDirection.DESCENDING,
                    sizeWeight = 0.5f
                ),
                searchQuery = "",
                isSearchOpen = false,
                showSystemApps = false,
                isLoadingApps = false,
                isRefreshing = false,
                permissionStatus = PermissionStatus(hasUsageAccess = true, hasAllFilesAccess = true),
                shizukuState = ShizukuState.Ready,
                shizukuUid = 2000,
                preferShizukuSilent = true,
                batchState = batchState,
                inspectedApp = null,
                showSettingsSheet = showSettingsSheet,
                storageSlot = {
                    LiveStorageHeader(
                        storageInfo = sampleStorage,
                        selectedReclaimBytes = selectedTotalBytes
                    )
                },
                loadIcon = { pkg -> fakeIconFor(pkg) },
                onOpenSearch = {},
                onCloseSearch = {},
                onSearchQueryChange = {},
                onOpenSettings = {},
                onCloseSettings = {},
                onRefresh = {},
                onGrantUsageAccess = {},
                onGrantAllFiles = {},
                onSelectSortMode = {},
                onToggleDirection = {},
                onUpdateSizeWeight = {},
                onSelectAll = {},
                onClearSelection = {},
                onToggleAppSelection = {},
                onInspectApp = {},
                onStartBatchUninstall = {},
                onSkipCurrentUninstall = {},
                onCancelRemainingUninstalls = {},
                onToggleLeftoverSelection = {},
                onSelectAllLeftovers = {},
                onSelectHighConfidenceLeftovers = {},
                onConfirmDeleteLeftovers = {},
                onSkipLeftoverCleanup = {},
                onDismissBatchSheet = {},
                onTogglePreferShizuku = {},
                onToggleShowSystemApps = {},
                onRequestShizukuPermission = {},
                onRefreshShizuku = {},
                onOpenShizukuAppOrStore = {},
                onScanOrphanFolders = {},
                onOpenSystemAppInfo = {},
                nowMsOverride = nowMs
            )
        }
    }

    private fun captureComposeScreen(
        filename: String,
        content: @Composable () -> Unit
    ) {
        composeRule.runOnUiThread {
            composeRule.activity.enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
                navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK)
            )
        }
        composeRule.setContent(content)
        composeRule.waitForIdle()
        // Advance animation clock so enter transitions & spring bars settle crisply
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            val rootView = composeRule.activity.window.decorView
            val width = rootView.width.coerceAtLeast(1)
            val height = rootView.height.coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(android.graphics.Color.BLACK)

            val windowViews = WindowInspector.getGlobalWindowViews()
            if (windowViews.isEmpty()) {
                rootView.draw(canvas)
            } else {
                val scrimPaint = Paint().apply { color = 0xAA000000.toInt() }
                windowViews.forEachIndexed { index, view ->
                    if (view.visibility == View.VISIBLE && view.width > 0 && view.height > 0) {
                        if (index > 0) {
                            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)
                        }
                        val loc = IntArray(2)
                        view.getLocationOnScreen(loc)
                        canvas.save()
                        canvas.translate(loc[0].toFloat(), loc[1].toFloat())
                        view.draw(canvas)
                        canvas.restore()
                    }
                }
            }

            FileOutputStream(File(outputDir, filename)).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()
        }
    }
}
