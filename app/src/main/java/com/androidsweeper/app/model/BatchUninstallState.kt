package com.androidsweeper.app.model

data class UninstallTarget(
    val packageName: String,
    val appName: String,
    val totalBytes: Long,
    val isSystemApp: Boolean
)

enum class UninstallStatus {
    SUCCESS,
    CANCELLED,
    FAILED,
    SKIPPED
}

data class UninstallOutcome(
    val target: UninstallTarget,
    val status: UninstallStatus
)

sealed interface BatchFlowState {
    data object Idle : BatchFlowState

    data class Uninstalling(
        val targets: List<UninstallTarget>,
        val currentIndex: Int,
        val outcomes: List<UninstallOutcome>,
        val isShizukuMode: Boolean,
        val awaitingSystemDialog: Boolean
    ) : BatchFlowState

    data class ScanningLeftovers(
        val outcomes: List<UninstallOutcome>,
        val scanningMessage: String
    ) : BatchFlowState

    data class ReviewingLeftovers(
        val outcomes: List<UninstallOutcome>,
        val leftovers: List<ResidualFileItem>,
        val hasAllFilesPermission: Boolean,
        val isShizukuActive: Boolean
    ) : BatchFlowState

    data class CleaningLeftovers(
        val outcomes: List<UninstallOutcome>,
        val totalToClean: Int,
        val cleanedCount: Int,
        val currentPath: String
    ) : BatchFlowState

    data class Completed(
        val outcomes: List<UninstallOutcome>,
        val deletedLeftoversCount: Int,
        val freedAppBytes: Long,
        val freedLeftoverBytes: Long,
        val failedDeletions: Int
    ) : BatchFlowState
}
