package com.androidsweeper.app.ui

import android.app.Application
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.androidsweeper.app.data.InstalledAppsRepository
import com.androidsweeper.app.data.PermissionStatus
import com.androidsweeper.app.data.PermissionStatusHelper
import com.androidsweeper.app.data.ResidualFilesScanner
import com.androidsweeper.app.data.StorageMonitor
import com.androidsweeper.app.domain.SweepScoreCalculator
import com.androidsweeper.app.model.BatchFlowState
import com.androidsweeper.app.model.InstalledApp
import com.androidsweeper.app.model.MatchConfidence
import com.androidsweeper.app.model.SortConfig
import com.androidsweeper.app.model.SortDirection
import com.androidsweeper.app.model.SortMode
import com.androidsweeper.app.model.StorageInfo
import com.androidsweeper.app.model.UninstallOutcome
import com.androidsweeper.app.model.UninstallStatus
import com.androidsweeper.app.model.UninstallTarget
import com.androidsweeper.app.shizuku.ShizukuBridge
import com.androidsweeper.app.shizuku.ShizukuState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SweeperViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val storageMonitor = StorageMonitor()
    val shizukuBridge = ShizukuBridge(appContext)
    private val appsRepository = InstalledAppsRepository(appContext, shizukuBridge)
    private val residualScanner = ResidualFilesScanner(appContext, shizukuBridge)

    val storageInfo: StateFlow<StorageInfo> = storageMonitor
        .observeStorage(intervalMs = 1000L)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = storageMonitor.snapshot()
        )

    val shizukuState: StateFlow<ShizukuState> = shizukuBridge.state
    val shizukuUid: StateFlow<Int> = shizukuBridge.shellUid

    private val _isShizukuBannerDismissed = MutableStateFlow(false)
    val isShizukuBannerDismissed: StateFlow<Boolean> = _isShizukuBannerDismissed.asStateFlow()

    private val _permissionStatus = MutableStateFlow(PermissionStatusHelper.checkPermissions(appContext))
    val permissionStatus: StateFlow<PermissionStatus> = _permissionStatus.asStateFlow()

    private val _preferShizukuSilent = MutableStateFlow(true)
    val preferShizukuSilent: StateFlow<Boolean> = _preferShizukuSilent.asStateFlow()

    private val _rawApps = MutableStateFlow<List<InstalledApp>>(emptyList())

    private val _sortConfig = MutableStateFlow(SortConfig())
    val sortConfig: StateFlow<SortConfig> = _sortConfig.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isSearchOpen = MutableStateFlow(false)
    val isSearchOpen: StateFlow<Boolean> = _isSearchOpen.asStateFlow()

    private val _showSystemApps = MutableStateFlow(false)
    val showSystemApps: StateFlow<Boolean> = _showSystemApps.asStateFlow()

    private val _selectedPackages = MutableStateFlow<Set<String>>(emptySet())
    val selectedPackages: StateFlow<Set<String>> = _selectedPackages.asStateFlow()

    private val _isLoadingApps = MutableStateFlow(true)
    val isLoadingApps: StateFlow<Boolean> = _isLoadingApps.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _batchState = MutableStateFlow<BatchFlowState>(BatchFlowState.Idle)
    val batchState: StateFlow<BatchFlowState> = _batchState.asStateFlow()

    private val _inspectedApp = MutableStateFlow<InstalledApp?>(null)
    val inspectedApp: StateFlow<InstalledApp?> = _inspectedApp.asStateFlow()

    private val _showSettingsSheet = MutableStateFlow(false)
    val showSettingsSheet: StateFlow<Boolean> = _showSettingsSheet.asStateFlow()

    private val _pendingSystemUninstallPackage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val pendingSystemUninstallPackage: SharedFlow<String> = _pendingSystemUninstallPackage.asSharedFlow()

    private var batchJob: Job? = null

    val displayedApps: StateFlow<List<InstalledApp>> = combine(
        _rawApps,
        _sortConfig,
        _searchQuery
    ) { apps, config, query ->
        val nowMs = System.currentTimeMillis()
        val scored = SweepScoreCalculator.computeWithScores(apps, config.sizeWeight, nowMs)
        val filtered = if (query.isBlank()) {
            scored
        } else {
            val q = query.trim()
            scored.filter {
                it.appName.contains(q, ignoreCase = true) ||
                    it.packageName.contains(q, ignoreCase = true)
            }
        }
        SweepScoreCalculator.sortScoredApps(filtered, config, nowMs)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    val selectedTotalBytes: StateFlow<Long> = combine(
        _rawApps,
        _selectedPackages
    ) { apps, selected ->
        if (selected.isEmpty()) 0L
        else apps.sumOf { if (it.packageName in selected) it.totalBytes else 0L }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = 0L
    )

    init {
        loadApps(isUserRefresh = false)
        viewModelScope.launch {
            var wasReady = false
            shizukuBridge.state.collect { state ->
                if (state == ShizukuState.Ready) {
                    if (!wasReady) {
                        wasReady = true
                        val currentPerms = PermissionStatusHelper.checkPermissions(appContext)
                        if (!currentPerms.hasUsageAccess || !currentPerms.hasAllFilesAccess) {
                            shizukuBridge.grantSelfPermissions()
                            _permissionStatus.value =
                                PermissionStatusHelper.checkPermissions(appContext)
                        }
                        loadApps(isUserRefresh = false)
                    }
                } else {
                    wasReady = false
                }
            }
        }
    }

    fun onResumeLifecycle() {
        val prevPerms = _permissionStatus.value
        val updatedPerms = PermissionStatusHelper.checkPermissions(appContext)
        _permissionStatus.value = updatedPerms
        shizukuBridge.refreshState()

        if (prevPerms.hasUsageAccess != updatedPerms.hasUsageAccess ||
            prevPerms.hasAllFilesAccess != updatedPerms.hasAllFilesAccess
        ) {
            loadApps(isUserRefresh = false)
        }
    }

    fun loadApps(isUserRefresh: Boolean = true) {
        viewModelScope.launch {
            if (isUserRefresh) {
                _isRefreshing.value = true
            } else if (_rawApps.value.isEmpty()) {
                _isLoadingApps.value = true
            }

            val perms = PermissionStatusHelper.checkPermissions(appContext)
            _permissionStatus.value = perms

            val loaded = appsRepository.loadInstalledApps(
                includeSystemApps = _showSystemApps.value,
                hasUsageAccess = perms.hasUsageAccess,
                hasAllFilesAccess = perms.hasAllFilesAccess,
                isShizukuReady = shizukuBridge.isReady()
            )
            _rawApps.value = loaded

            val installedSet = loaded.mapTo(HashSet()) { it.packageName }
            _selectedPackages.value = _selectedPackages.value.intersect(installedSet)

            _isLoadingApps.value = false
            _isRefreshing.value = false
        }
    }

    fun dismissShizukuBanner() {
        _isShizukuBannerDismissed.value = true
    }

    fun grantPermissionsViaShizuku() {
        viewModelScope.launch {
            if (shizukuBridge.isReady()) {
                shizukuBridge.grantSelfPermissions()
                _permissionStatus.value = PermissionStatusHelper.checkPermissions(appContext)
                loadApps(isUserRefresh = true)
            }
        }
    }

    fun setSortMode(mode: SortMode) {
        val current = _sortConfig.value
        if (current.mode == mode) {
            toggleSortDirection()
        } else {
            _sortConfig.value = current.copy(
                mode = mode,
                direction = SortDirection.DESCENDING
            )
        }
    }

    fun toggleSortDirection() {
        val current = _sortConfig.value
        val flipped = if (current.direction == SortDirection.DESCENDING) {
            SortDirection.ASCENDING
        } else {
            SortDirection.DESCENDING
        }
        _sortConfig.value = current.copy(direction = flipped)
    }

    fun updateSizeWeight(weight: Float) {
        _sortConfig.value = _sortConfig.value.copy(sizeWeight = weight.coerceIn(0f, 1f))
    }

    fun setSearchOpen(open: Boolean) {
        _isSearchOpen.value = open
        if (!open) {
            _searchQuery.value = ""
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setShowSystemApps(show: Boolean) {
        if (_showSystemApps.value != show) {
            _showSystemApps.value = show
            loadApps(isUserRefresh = false)
        }
    }

    fun setPreferShizukuSilent(prefer: Boolean) {
        _preferShizukuSilent.value = prefer
    }

    fun toggleAppSelection(packageName: String) {
        val current = _selectedPackages.value
        _selectedPackages.value = if (packageName in current) {
            current - packageName
        } else {
            current + packageName
        }
    }

    fun selectAllDisplayed() {
        val visiblePackages = displayedApps.value.map { it.packageName }
        _selectedPackages.value = _selectedPackages.value + visiblePackages
    }

    fun clearSelection() {
        _selectedPackages.value = emptySet()
    }

    fun inspectApp(app: InstalledApp?) {
        _inspectedApp.value = app
    }

    fun setShowSettingsSheet(show: Boolean) {
        _showSettingsSheet.value = show
    }

    fun requestShizukuPermission() {
        shizukuBridge.requestPermission()
    }

    fun refreshShizukuState() {
        shizukuBridge.refreshState()
    }

    suspend fun loadAppIcon(packageName: String): ImageBitmap? {
        return appsRepository.loadAppIcon(packageName)
    }

    fun startBatchUninstall() {
        val selected = _selectedPackages.value
        if (selected.isEmpty()) return

        val orderedTargets = displayedApps.value
            .filter { it.packageName in selected }
            .ifEmpty { _rawApps.value.filter { it.packageName in selected } }
            .map {
                UninstallTarget(
                    packageName = it.packageName,
                    appName = it.appName,
                    totalBytes = it.totalBytes,
                    isSystemApp = it.isSystemApp
                )
            }
        if (orderedTargets.isEmpty()) return

        val useShizuku = shizukuBridge.isReady() && _preferShizukuSilent.value
        batchJob?.cancel()

        _batchState.value = BatchFlowState.Uninstalling(
            targets = orderedTargets,
            currentIndex = 0,
            outcomes = emptyList(),
            isShizukuMode = useShizuku,
            awaitingSystemDialog = !useShizuku
        )

        if (useShizuku) {
            batchJob = viewModelScope.launch {
                val outcomes = mutableListOf<UninstallOutcome>()
                for ((index, target) in orderedTargets.withIndex()) {
                    val active = _batchState.value as? BatchFlowState.Uninstalling ?: return@launch
                    _batchState.value = active.copy(
                        currentIndex = index,
                        outcomes = outcomes.toList()
                    )

                    val removed = shizukuBridge.uninstallPackage(
                        packageName = target.packageName,
                        isSystemApp = target.isSystemApp
                    )
                    val stillPresent = if (!target.isSystemApp && removed) {
                        delay(120)
                        appsRepository.isPackageInstalled(target.packageName)
                    } else {
                        !removed
                    }

                    val status = if (removed && !stillPresent) {
                        UninstallStatus.SUCCESS
                    } else {
                        UninstallStatus.FAILED
                    }
                    outcomes.add(UninstallOutcome(target, status))
                }
                proceedToLeftoverScan(outcomes)
            }
        } else {
            _pendingSystemUninstallPackage.tryEmit(orderedTargets[0].packageName)
        }
    }

    fun onSystemUninstallResult(packageName: String? = null) {
        val current = _batchState.value as? BatchFlowState.Uninstalling ?: return
        if (current.isShizukuMode) return
        val currentTarget = current.targets.getOrNull(current.currentIndex) ?: return
        val resolvedPackage = packageName ?: currentTarget.packageName
        if (currentTarget.packageName != resolvedPackage) return

        batchJob?.cancel()
        batchJob = viewModelScope.launch {
            var stillInstalled = true
            repeat(4) { attempt ->
                stillInstalled = appsRepository.isPackageInstalled(resolvedPackage)
                if (!stillInstalled) return@repeat
                if (attempt < 3) delay(200)
            }

            val status = if (!stillInstalled) UninstallStatus.SUCCESS else UninstallStatus.CANCELLED
            val updatedOutcomes = current.outcomes + UninstallOutcome(currentTarget, status)
            val nextIndex = current.currentIndex + 1

            if (nextIndex < current.targets.size) {
                _batchState.value = current.copy(
                    currentIndex = nextIndex,
                    outcomes = updatedOutcomes,
                    awaitingSystemDialog = true
                )
                _pendingSystemUninstallPackage.tryEmit(current.targets[nextIndex].packageName)
            } else {
                proceedToLeftoverScan(updatedOutcomes)
            }
        }
    }

    fun skipCurrentUninstall() {
        val current = _batchState.value as? BatchFlowState.Uninstalling ?: return
        if (current.isShizukuMode) return
        val target = current.targets.getOrNull(current.currentIndex) ?: return

        val updatedOutcomes = current.outcomes + UninstallOutcome(target, UninstallStatus.SKIPPED)
        val nextIndex = current.currentIndex + 1
        if (nextIndex < current.targets.size) {
            _batchState.value = current.copy(
                currentIndex = nextIndex,
                outcomes = updatedOutcomes,
                awaitingSystemDialog = true
            )
            _pendingSystemUninstallPackage.tryEmit(current.targets[nextIndex].packageName)
        } else {
            batchJob?.cancel()
            batchJob = viewModelScope.launch {
                proceedToLeftoverScan(updatedOutcomes)
            }
        }
    }

    fun cancelRemainingUninstalls() {
        val current = _batchState.value as? BatchFlowState.Uninstalling ?: return
        batchJob?.cancel()

        val succeeded = current.outcomes.filter { it.status == UninstallStatus.SUCCESS }
        if (succeeded.isNotEmpty()) {
            val remainingCancelled = current.targets
                .drop(current.outcomes.size)
                .map { UninstallOutcome(it, UninstallStatus.CANCELLED) }
            batchJob = viewModelScope.launch {
                proceedToLeftoverScan(current.outcomes + remainingCancelled)
            }
        } else {
            _batchState.value = BatchFlowState.Idle
        }
    }

    private suspend fun proceedToLeftoverScan(outcomes: List<UninstallOutcome>) {
        val succeededTargets = outcomes
            .filter { it.status == UninstallStatus.SUCCESS }
            .map { it.target }

        if (succeededTargets.isEmpty()) {
            _batchState.value = BatchFlowState.Completed(
                outcomes = outcomes,
                deletedLeftoversCount = 0,
                freedAppBytes = 0L,
                freedLeftoverBytes = 0L,
                failedDeletions = 0
            )
            loadApps(isUserRefresh = false)
            return
        }

        val succeededPkgs = succeededTargets.mapTo(HashSet()) { it.packageName }
        _selectedPackages.value = _selectedPackages.value - succeededPkgs

        _batchState.value = BatchFlowState.ScanningLeftovers(
            outcomes = outcomes,
            scanningMessage = "Scanning storage for leftover files & folders…"
        )

        val leftovers = residualScanner.scanForTargets(succeededTargets)
        val perms = PermissionStatusHelper.checkPermissions(appContext)
        _permissionStatus.value = perms

        _batchState.value = BatchFlowState.ReviewingLeftovers(
            outcomes = outcomes,
            leftovers = leftovers,
            hasAllFilesPermission = perms.hasAllFilesAccess,
            isShizukuActive = shizukuBridge.isReady()
        )
    }

    fun startOrphanScan() {
        _showSettingsSheet.value = false
        batchJob?.cancel()
        batchJob = viewModelScope.launch {
            _batchState.value = BatchFlowState.ScanningLeftovers(
                outcomes = emptyList(),
                scanningMessage = "Scanning Android/data, obb & media for orphaned folders…"
            )
            val installed = appsRepository.getInstalledPackageNames()
            val orphans = residualScanner.scanOrphanedPackageFolders(installed)
            val perms = PermissionStatusHelper.checkPermissions(appContext)
            _permissionStatus.value = perms

            _batchState.value = BatchFlowState.ReviewingLeftovers(
                outcomes = emptyList(),
                leftovers = orphans,
                hasAllFilesPermission = perms.hasAllFilesAccess,
                isShizukuActive = shizukuBridge.isReady()
            )
        }
    }

    fun toggleLeftoverSelection(path: String) {
        val current = _batchState.value as? BatchFlowState.ReviewingLeftovers ?: return
        val updated = current.leftovers.map {
            if (it.path == path) it.copy(isSelected = !it.isSelected) else it
        }
        _batchState.value = current.copy(leftovers = updated)
    }

    fun selectAllLeftovers() {
        val current = _batchState.value as? BatchFlowState.ReviewingLeftovers ?: return
        _batchState.value = current.copy(
            leftovers = current.leftovers.map { it.copy(isSelected = true) }
        )
    }

    fun selectHighConfidenceLeftovers() {
        val current = _batchState.value as? BatchFlowState.ReviewingLeftovers ?: return
        _batchState.value = current.copy(
            leftovers = current.leftovers.map {
                it.copy(isSelected = it.confidence == MatchConfidence.HIGH)
            }
        )
    }

    fun confirmDeleteSelectedLeftovers() {
        val current = _batchState.value as? BatchFlowState.ReviewingLeftovers ?: return
        val toDelete = current.leftovers.filter { it.isSelected }
        if (toDelete.isEmpty()) {
            skipLeftoverCleanup()
            return
        }

        batchJob?.cancel()
        batchJob = viewModelScope.launch {
            var deletedCount = 0
            var freedLeftoverBytes = 0L
            var failedDeletions = 0

            for ((index, item) in toDelete.withIndex()) {
                _batchState.value = BatchFlowState.CleaningLeftovers(
                    outcomes = current.outcomes,
                    totalToClean = toDelete.size,
                    cleanedCount = index,
                    currentPath = item.displayPath
                )
                val deleted = residualScanner.deleteResidualItem(item)
                if (deleted) {
                    deletedCount++
                    freedLeftoverBytes += item.sizeBytes
                } else {
                    failedDeletions++
                }
            }

            val freedApps = current.outcomes
                .filter { it.status == UninstallStatus.SUCCESS }
                .sumOf { it.target.totalBytes }

            _batchState.value = BatchFlowState.Completed(
                outcomes = current.outcomes,
                deletedLeftoversCount = deletedCount,
                freedAppBytes = freedApps,
                freedLeftoverBytes = freedLeftoverBytes,
                failedDeletions = failedDeletions
            )
            loadApps(isUserRefresh = false)
        }
    }

    fun skipLeftoverCleanup() {
        val current = _batchState.value as? BatchFlowState.ReviewingLeftovers ?: return
        val freedApps = current.outcomes
            .filter { it.status == UninstallStatus.SUCCESS }
            .sumOf { it.target.totalBytes }
        _batchState.value = BatchFlowState.Completed(
            outcomes = current.outcomes,
            deletedLeftoversCount = 0,
            freedAppBytes = freedApps,
            freedLeftoverBytes = 0L,
            failedDeletions = 0
        )
        loadApps(isUserRefresh = false)
    }

    fun dismissBatchSheet() {
        val current = _batchState.value
        if (current is BatchFlowState.CleaningLeftovers || current is BatchFlowState.ScanningLeftovers) {
            return
        }
        batchJob?.cancel()
        _batchState.value = BatchFlowState.Idle
        loadApps(isUserRefresh = false)
    }

    override fun onCleared() {
        shizukuBridge.unbind()
        super.onCleared()
    }
}
