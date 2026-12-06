package com.androidsweeper.app.ui.screen

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.androidsweeper.app.data.PermissionStatusHelper
import com.androidsweeper.app.model.SortMode
import com.androidsweeper.app.shizuku.ShizukuState
import com.androidsweeper.app.ui.SweeperViewModel
import com.androidsweeper.app.ui.components.AppDetailsSheet
import com.androidsweeper.app.ui.components.AppListRow
import com.androidsweeper.app.ui.components.BatchActionBar
import com.androidsweeper.app.ui.components.BatchUninstallSheet
import com.androidsweeper.app.ui.components.LiveStorageHeader
import com.androidsweeper.app.ui.components.PermissionBanner
import com.androidsweeper.app.ui.components.SettingsAndShizukuSheet
import com.androidsweeper.app.ui.components.SortAndFilterBar
import com.androidsweeper.app.ui.theme.OledTokens
import com.androidsweeper.app.ui.theme.SweeperMotion

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SweeperScreen(viewModel: SweeperViewModel) {
    val context = LocalContext.current

    val displayedApps by viewModel.displayedApps.collectAsStateWithLifecycle()
    val selectedPackages by viewModel.selectedPackages.collectAsStateWithLifecycle()
    val selectedTotalBytes by viewModel.selectedTotalBytes.collectAsStateWithLifecycle()
    val sortConfig by viewModel.sortConfig.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val isSearchOpen by viewModel.isSearchOpen.collectAsStateWithLifecycle()
    val showSystemApps by viewModel.showSystemApps.collectAsStateWithLifecycle()
    val isLoadingApps by viewModel.isLoadingApps.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val permissionStatus by viewModel.permissionStatus.collectAsStateWithLifecycle()
    val shizukuState by viewModel.shizukuState.collectAsStateWithLifecycle()
    val shizukuUid by viewModel.shizukuUid.collectAsStateWithLifecycle()
    val isShizukuBannerDismissed by viewModel.isShizukuBannerDismissed.collectAsStateWithLifecycle()
    val preferShizukuSilent by viewModel.preferShizukuSilent.collectAsStateWithLifecycle()
    val batchState by viewModel.batchState.collectAsStateWithLifecycle()
    val inspectedApp by viewModel.inspectedApp.collectAsStateWithLifecycle()
    val showSettingsSheet by viewModel.showSettingsSheet.collectAsStateWithLifecycle()

    SweeperScreenContent(
        displayedApps = displayedApps,
        selectedPackages = selectedPackages,
        selectedTotalBytes = selectedTotalBytes,
        sortConfig = sortConfig,
        searchQuery = searchQuery,
        isSearchOpen = isSearchOpen,
        showSystemApps = showSystemApps,
        isLoadingApps = isLoadingApps,
        isRefreshing = isRefreshing,
        permissionStatus = permissionStatus,
        shizukuState = shizukuState,
        shizukuUid = shizukuUid,
        isShizukuBannerDismissed = isShizukuBannerDismissed,
        preferShizukuSilent = preferShizukuSilent,
        batchState = batchState,
        inspectedApp = inspectedApp,
        showSettingsSheet = showSettingsSheet,
        storageSlot = {
            LiveStorageSlot(
                viewModel = viewModel,
                selectedTotalBytes = selectedTotalBytes
            )
        },
        loadIcon = viewModel::loadAppIcon,
        onOpenSearch = { viewModel.setSearchOpen(true) },
        onCloseSearch = { viewModel.setSearchOpen(false) },
        onSearchQueryChange = viewModel::updateSearchQuery,
        onOpenSettings = { viewModel.setShowSettingsSheet(true) },
        onCloseSettings = { viewModel.setShowSettingsSheet(false) },
        onRefresh = { viewModel.loadApps(isUserRefresh = true) },
        onGrantUsageAccess = {
            runCatching {
                context.startActivity(PermissionStatusHelper.createUsageAccessIntent(context))
            }
        },
        onOpenAppInfo = {
            runCatching {
                context.startActivity(
                    PermissionStatusHelper.createAppInfoIntent(context.packageName)
                )
            }
        },
        onGrantAllFiles = {
            runCatching {
                context.startActivity(PermissionStatusHelper.createAllFilesAccessIntent(context))
            }
        },
        onDismissShizukuBanner = viewModel::dismissShizukuBanner,
        onOpenDeveloperOptions = {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
            }.onFailure {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_SETTINGS))
                }
            }
        },
        onGrantPermissionsViaShizuku = viewModel::grantPermissionsViaShizuku,
        onSelectSortMode = viewModel::setSortMode,
        onToggleDirection = viewModel::toggleSortDirection,
        onUpdateSizeWeight = viewModel::updateSizeWeight,
        onSelectAll = viewModel::selectAllDisplayed,
        onClearSelection = viewModel::clearSelection,
        onToggleAppSelection = viewModel::toggleAppSelection,
        onInspectApp = viewModel::inspectApp,
        onStartBatchUninstall = viewModel::startBatchUninstall,
        onSkipCurrentUninstall = viewModel::skipCurrentUninstall,
        onCancelRemainingUninstalls = viewModel::cancelRemainingUninstalls,
        onToggleLeftoverSelection = viewModel::toggleLeftoverSelection,
        onSelectAllLeftovers = viewModel::selectAllLeftovers,
        onSelectHighConfidenceLeftovers = viewModel::selectHighConfidenceLeftovers,
        onConfirmDeleteLeftovers = viewModel::confirmDeleteSelectedLeftovers,
        onSkipLeftoverCleanup = viewModel::skipLeftoverCleanup,
        onDismissBatchSheet = viewModel::dismissBatchSheet,
        onTogglePreferShizuku = viewModel::setPreferShizukuSilent,
        onToggleShowSystemApps = viewModel::setShowSystemApps,
        onRequestShizukuPermission = viewModel::requestShizukuPermission,
        onRefreshShizuku = viewModel::refreshShizukuState,
        onOpenShizukuAppOrStore = {
            val launch = context.packageManager
                .getLaunchIntentForPackage("moe.shizuku.privileged.api")
            val intent = launch ?: Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://shizuku.rikka.app/")
            )
            runCatching { context.startActivity(intent) }
        },
        onScanOrphanFolders = viewModel::startOrphanScan,
        onOpenSystemAppInfo = { pkg ->
            runCatching {
                context.startActivity(PermissionStatusHelper.createAppInfoIntent(pkg))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SweeperScreenContent(
    displayedApps: List<com.androidsweeper.app.model.InstalledApp>,
    selectedPackages: Set<String>,
    selectedTotalBytes: Long,
    sortConfig: com.androidsweeper.app.model.SortConfig,
    searchQuery: String,
    isSearchOpen: Boolean,
    showSystemApps: Boolean,
    isLoadingApps: Boolean,
    isRefreshing: Boolean,
    permissionStatus: com.androidsweeper.app.data.PermissionStatus,
    shizukuState: ShizukuState,
    shizukuUid: Int = -1,
    isShizukuBannerDismissed: Boolean = false,
    preferShizukuSilent: Boolean,
    batchState: com.androidsweeper.app.model.BatchFlowState,
    inspectedApp: com.androidsweeper.app.model.InstalledApp?,
    showSettingsSheet: Boolean,
    storageSlot: @Composable () -> Unit,
    loadIcon: suspend (String) -> androidx.compose.ui.graphics.ImageBitmap?,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onCloseSettings: () -> Unit,
    onRefresh: () -> Unit,
    onGrantUsageAccess: () -> Unit,
    onOpenAppInfo: () -> Unit = {},
    onGrantAllFiles: () -> Unit,
    onDismissShizukuBanner: () -> Unit = {},
    onOpenDeveloperOptions: () -> Unit = {},
    onGrantPermissionsViaShizuku: () -> Unit = {},
    onSelectSortMode: (SortMode) -> Unit,
    onToggleDirection: () -> Unit,
    onUpdateSizeWeight: (Float) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onToggleAppSelection: (String) -> Unit,
    onInspectApp: (com.androidsweeper.app.model.InstalledApp?) -> Unit,
    onStartBatchUninstall: () -> Unit,
    onSkipCurrentUninstall: () -> Unit,
    onCancelRemainingUninstalls: () -> Unit,
    onToggleLeftoverSelection: (String) -> Unit,
    onSelectAllLeftovers: () -> Unit,
    onSelectHighConfidenceLeftovers: () -> Unit,
    onConfirmDeleteLeftovers: () -> Unit,
    onSkipLeftoverCleanup: () -> Unit,
    onDismissBatchSheet: () -> Unit,
    onTogglePreferShizuku: (Boolean) -> Unit,
    onToggleShowSystemApps: (Boolean) -> Unit,
    onRequestShizukuPermission: () -> Unit,
    onRefreshShizuku: () -> Unit,
    onOpenShizukuAppOrStore: () -> Unit,
    onScanOrphanFolders: () -> Unit,
    onOpenSystemAppInfo: (String) -> Unit,
    nowMsOverride: Long? = null
) {
    val isShizukuSilentReady = shizukuState == ShizukuState.Ready && preferShizukuSilent
    val displayedTotalBytes = remember(displayedApps) {
        displayedApps.sumOf { it.totalBytes }
    }
    val nowMs = nowMsOverride ?: remember(displayedApps) { System.currentTimeMillis() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SweeperTopBar(
                isSearchOpen = isSearchOpen,
                searchQuery = searchQuery,
                shizukuState = shizukuState,
                shizukuUid = shizukuUid,
                preferShizukuSilent = preferShizukuSilent,
                onOpenSearch = onOpenSearch,
                onCloseSearch = onCloseSearch,
                onSearchQueryChange = onSearchQueryChange,
                onOpenSettings = onOpenSettings
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
                val bottomExtra = if (selectedPackages.isNotEmpty()) 104.dp else 24.dp

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = bottomExtra
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "live_storage_header") {
                        storageSlot()
                    }

                    val showShizukuCard = !isShizukuBannerDismissed &&
                        shizukuState != ShizukuState.Ready
                    if (!permissionStatus.hasUsageAccess ||
                        !permissionStatus.hasAllFilesAccess ||
                        showShizukuCard
                    ) {
                        item(key = "permission_banner") {
                            PermissionBanner(
                                permissionStatus = permissionStatus,
                                shizukuState = shizukuState,
                                showShizukuCard = showShizukuCard,
                                onGrantUsageAccess = onGrantUsageAccess,
                                onOpenAppInfo = onOpenAppInfo,
                                onGrantAllFiles = onGrantAllFiles,
                                onShizukuAction = {
                                    when (shizukuState) {
                                        ShizukuState.PermissionRequired -> onRequestShizukuPermission()
                                        ShizukuState.Connecting -> onRefreshShizuku()
                                        ShizukuState.NotRunning -> {
                                            onOpenShizukuAppOrStore()
                                            onRefreshShizuku()
                                        }
                                        ShizukuState.NotInstalled -> onOpenSettings()
                                        ShizukuState.Ready -> Unit
                                    }
                                },
                                onDismissShizukuCard = onDismissShizukuBanner
                            )
                        }
                    }

                    item(key = "sort_and_filter") {
                        SortAndFilterBar(
                            sortConfig = sortConfig,
                            displayedCount = displayedApps.size,
                            displayedTotalBytes = displayedTotalBytes,
                            selectedCount = selectedPackages.size,
                            onSelectSortMode = onSelectSortMode,
                            onToggleDirection = onToggleDirection,
                            onUpdateSizeWeight = onUpdateSizeWeight,
                            onSelectAll = onSelectAll,
                            onClearSelection = onClearSelection
                        )
                    }

                    if (isLoadingApps && displayedApps.isEmpty()) {
                        item(key = "loading_state") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = "Scanning installed apps…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else if (displayedApps.isEmpty()) {
                        item(key = "empty_state") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (searchQuery.isNotBlank()) {
                                        "No apps match \"$searchQuery\""
                                    } else {
                                        "No apps found"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(
                            items = displayedApps,
                            key = { it.packageName }
                        ) { app ->
                            AppListRow(
                                app = app,
                                isSelected = app.packageName in selectedPackages,
                                showSweepScore = sortConfig.mode == SortMode.SWEEP_SCORE,
                                hasUsagePermission = permissionStatus.hasUsageAccess,
                                nowMs = nowMs,
                                loadIcon = loadIcon,
                                onToggleSelect = { onToggleAppSelection(app.packageName) },
                                onLongPress = { onInspectApp(app) },
                                modifier = Modifier.animateItem(
                                    fadeInSpec = SweeperMotion.ListFadeInSpec,
                                    placementSpec = SweeperMotion.ListPlacementSpring,
                                    fadeOutSpec = SweeperMotion.ListFadeOutSpec
                                )
                            )
                        }
                    }
                }
            }

            BatchActionBar(
                selectedCount = selectedPackages.size,
                selectedBytes = selectedTotalBytes,
                isShizukuSilentReady = isShizukuSilentReady,
                onClear = onClearSelection,
                onUninstallClick = onStartBatchUninstall,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    BatchUninstallSheet(
        batchState = batchState,
        onSkipCurrent = onSkipCurrentUninstall,
        onCancelRemaining = onCancelRemainingUninstalls,
        onToggleLeftover = onToggleLeftoverSelection,
        onSelectAllLeftovers = onSelectAllLeftovers,
        onSelectHighConfidence = onSelectHighConfidenceLeftovers,
        onConfirmDeleteLeftovers = onConfirmDeleteLeftovers,
        onSkipLeftovers = onSkipLeftoverCleanup,
        onDismiss = onDismissBatchSheet
    )

    if (showSettingsSheet) {
        SettingsAndShizukuSheet(
            shizukuState = shizukuState,
            shizukuUid = shizukuUid,
            preferShizukuSilent = preferShizukuSilent,
            showSystemApps = showSystemApps,
            permissionStatus = permissionStatus,
            onTogglePreferShizuku = onTogglePreferShizuku,
            onToggleShowSystemApps = onToggleShowSystemApps,
            onRequestShizukuPermission = onRequestShizukuPermission,
            onRefreshShizuku = onRefreshShizuku,
            onOpenShizukuAppOrStore = onOpenShizukuAppOrStore,
            onOpenDeveloperOptions = onOpenDeveloperOptions,
            onGrantPermissionsViaShizuku = onGrantPermissionsViaShizuku,
            onGrantUsageAccess = onGrantUsageAccess,
            onGrantAllFiles = onGrantAllFiles,
            onScanOrphanFolders = onScanOrphanFolders,
            onDismiss = onCloseSettings
        )
    }

    AppDetailsSheet(
        app = inspectedApp,
        isSelected = inspectedApp?.packageName in selectedPackages,
        hasUsagePermission = permissionStatus.hasUsageAccess,
        onToggleSelect = {
            inspectedApp?.let { onToggleAppSelection(it.packageName) }
        },
        onOpenSystemAppInfo = onOpenSystemAppInfo,
        onDismiss = { onInspectApp(null) }
    )
}

/**
 * Isolated slot collecting the 1-second storage ticker so the parent LazyColumn
 * does not recompose every second.
 */
@Composable
private fun LiveStorageSlot(
    viewModel: SweeperViewModel,
    selectedTotalBytes: Long
) {
    val storageInfo by viewModel.storageInfo.collectAsStateWithLifecycle()
    LiveStorageHeader(
        storageInfo = storageInfo,
        selectedReclaimBytes = selectedTotalBytes
    )
}

@Composable
private fun SweeperTopBar(
    isSearchOpen: Boolean,
    searchQuery: String,
    shizukuState: ShizukuState,
    shizukuUid: Int = -1,
    preferShizukuSilent: Boolean,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    AnimatedContent(
        targetState = isSearchOpen,
        transitionSpec = { SweeperMotion.fastStageTransform() },
        label = "topBarSearch",
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) { searchActive ->
        if (searchActive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Search apps or package name…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                IconButton(
                    onClick = onCloseSearch,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "AndroidSweeper",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    val isSilentReady = shizukuState == ShizukuState.Ready && preferShizukuSilent
                    val pillText = when {
                        isSilentReady && shizukuUid == 2000 -> "Shizuku · No Root"
                        isSilentReady -> "Shizuku"
                        else -> "Standard"
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .border(
                                width = 1.dp,
                                color = if (isSilentReady) {
                                    OledTokens.LiveGreen.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                shape = RoundedCornerShape(999.dp)
                            )
                            .clickable(onClick = onOpenSettings)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        if (isSilentReady) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = OledTokens.LiveGreen,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                        }
                        Text(
                            text = pillText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSilentReady) {
                                OledTokens.LiveGreen
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenSearch) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search apps",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Sweeper settings",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }
    }
}
