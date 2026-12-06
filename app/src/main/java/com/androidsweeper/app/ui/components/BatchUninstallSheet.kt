package com.androidsweeper.app.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderDelete
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.androidsweeper.app.domain.ByteFormatter
import com.androidsweeper.app.model.BatchFlowState
import com.androidsweeper.app.model.MatchConfidence
import com.androidsweeper.app.model.ResidualFileItem
import com.androidsweeper.app.model.UninstallStatus
import com.androidsweeper.app.ui.theme.OledTokens
import com.androidsweeper.app.ui.theme.SweeperMotion

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchUninstallSheet(
    batchState: BatchFlowState,
    onSkipCurrent: () -> Unit,
    onCancelRemaining: () -> Unit,
    onToggleLeftover: (String) -> Unit,
    onSelectAllLeftovers: () -> Unit,
    onSelectHighConfidence: () -> Unit,
    onConfirmDeleteLeftovers: () -> Unit,
    onSkipLeftovers: () -> Unit,
    onDismiss: () -> Unit
) {
    if (batchState is BatchFlowState.Idle) return

    val isLocked = batchState is BatchFlowState.ScanningLeftovers ||
        batchState is BatchFlowState.CleaningLeftovers

    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { targetValue ->
            !(isLocked && targetValue == SheetValue.Hidden)
        }
    )

    ModalBottomSheet(
        onDismissRequest = { if (!isLocked) onDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        AnimatedContent(
            targetState = batchState,
            contentKey = { it::class },
            transitionSpec = { SweeperMotion.fastStageTransform() },
            label = "batchSheetStage",
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) { state ->
            when (state) {
                is BatchFlowState.Uninstalling -> UninstallingStage(
                    state = state,
                    onSkipCurrent = onSkipCurrent,
                    onCancelRemaining = onCancelRemaining
                )
                is BatchFlowState.ScanningLeftovers -> ScanningStage(state = state)
                is BatchFlowState.ReviewingLeftovers -> ReviewingStage(
                    state = state,
                    onToggleLeftover = onToggleLeftover,
                    onSelectAll = onSelectAllLeftovers,
                    onSelectHighConfidence = onSelectHighConfidence,
                    onConfirmDelete = onConfirmDeleteLeftovers,
                    onSkip = onSkipLeftovers
                )
                is BatchFlowState.CleaningLeftovers -> CleaningStage(state = state)
                is BatchFlowState.Completed -> CompletedStage(
                    state = state,
                    onDone = onDismiss
                )
                BatchFlowState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun UninstallingStage(
    state: BatchFlowState.Uninstalling,
    onSkipCurrent: () -> Unit,
    onCancelRemaining: () -> Unit
) {
    val total = state.targets.size.coerceAtLeast(1)
    val progress = (state.outcomes.size.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    val currentTarget = state.targets.getOrNull(state.currentIndex)

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (state.isShizukuMode) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = if (state.isShizukuMode) "Silent Batch Uninstall" else "Uninstalling Apps",
                style = MaterialTheme.typography.headlineSmall
            )
        }

        Text(
            text = currentTarget?.let {
                "Processing ${state.currentIndex + 1} of $total: ${it.appName}"
            } ?: "Finishing uninstall queue…",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(state.targets.size) { index ->
                val target = state.targets[index]
                val outcome = state.outcomes.getOrNull(index)
                val isCurrent = index == state.currentIndex && outcome == null

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = target.appName,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = ByteFormatter.formatBytes(target.totalBytes, 1),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    when (outcome?.status) {
                        UninstallStatus.SUCCESS -> StatusPill("Removed", OledTokens.LiveGreen)
                        UninstallStatus.CANCELLED -> StatusPill("Cancelled", MaterialTheme.colorScheme.onSurfaceVariant)
                        UninstallStatus.FAILED -> StatusPill("Failed", MaterialTheme.colorScheme.error)
                        UninstallStatus.SKIPPED -> StatusPill("Skipped", MaterialTheme.colorScheme.onSurfaceVariant)
                        null -> if (isCurrent) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.HourglassTop,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onCancelRemaining,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("Stop Queue")
            }
            if (!state.isShizukuMode) {
                Button(
                    onClick = onSkipCurrent,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Skip App")
                }
            }
        }
    }
}

@Composable
private fun ScanningStage(state: BatchFlowState.ScanningLeftovers) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        Text(
            text = "Scanning Related Files",
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = state.scanningMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ReviewingStage(
    state: BatchFlowState.ReviewingLeftovers,
    onToggleLeftover: (String) -> Unit,
    onSelectAll: () -> Unit,
    onSelectHighConfidence: () -> Unit,
    onConfirmDelete: () -> Unit,
    onSkip: () -> Unit
) {
    val selectedItems = state.leftovers.filter { it.isSelected }
    val selectedBytes = selectedItems.sumOf { it.sizeBytes }
    val grouped = state.leftovers.groupBy { it.ownerAppName }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.FolderDelete,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column {
                Text(
                    text = if (state.leftovers.isEmpty()) "No Leftover Files Found" else "Review Leftover Files",
                    style = MaterialTheme.typography.headlineSmall
                )
                val removedCount = state.outcomes.count { it.status == UninstallStatus.SUCCESS }
                if (removedCount > 0) {
                    Text(
                        text = "$removedCount app(s) uninstalled",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (!state.hasAllFilesPermission && !state.isShizukuActive) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = "Tip: Grant All Files Access for shared folder cleanup, or enable Shizuku to scan protected Android/data & obb folders.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (state.leftovers.isEmpty()) {
            Text(
                text = "Storage looks clean — no residual folders matched the uninstalled apps.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onSkip,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Finish")
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${selectedItems.size} of ${state.leftovers.size} selected",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = onSelectHighConfidence,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("App Folders Only")
                    }
                    TextButton(
                        onClick = onSelectAll,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("Select All")
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                grouped.forEach { (appName, itemsForApp) ->
                    item(key = "header_$appName") {
                        Text(
                            text = appName,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                        )
                    }
                    items(itemsForApp, key = { it.path }) { item ->
                        LeftoverRow(
                            item = item,
                            onToggle = { onToggleLeftover(item.path) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onSkip,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(0.8f)
                ) {
                    Text("Skip")
                }
                Button(
                    onClick = onConfirmDelete,
                    enabled = selectedItems.isNotEmpty(),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.weight(1.4f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Delete (${ByteFormatter.formatCompactBytes(selectedBytes)})",
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun LeftoverRow(
    item: ResidualFileItem,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(
                width = 1.dp,
                color = if (item.isSelected) {
                    MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = item.isSelected,
            onCheckedChange = { onToggle() },
            colors = CheckboxDefaults.colors(
                checkedColor = MaterialTheme.colorScheme.error,
                checkmarkColor = MaterialTheme.colorScheme.onError
            )
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.displayPath,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val badgeText = if (item.confidence == MatchConfidence.HIGH) {
                    "App Folder"
                } else {
                    "Review · Shared"
                }
                val badgeColor = if (item.confidence == MatchConfidence.HIGH) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.primary
                }
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor
                )
                Text(
                    text = "${item.fileCount} files",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = ByteFormatter.formatBytes(item.sizeBytes, 1),
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun CleaningStage(state: BatchFlowState.CleaningLeftovers) {
    val total = state.totalToClean.coerceAtLeast(1)
    val progress = (state.cleanedCount.toFloat() / total.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Cleaning Leftover Files",
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = state.currentPath,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = MaterialTheme.colorScheme.error,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
        Text(
            text = "${state.cleanedCount} / ${state.totalToClean}",
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CompletedStage(
    state: BatchFlowState.Completed,
    onDone: () -> Unit
) {
    val uninstalledCount = state.outcomes.count { it.status == UninstallStatus.SUCCESS }
    val totalFreed = state.freedAppBytes + state.freedLeftoverBytes

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(OledTokens.LiveGreen.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = OledTokens.LiveGreen,
                modifier = Modifier.size(32.dp)
            )
        }

        Text(
            text = "Sweep Complete",
            style = MaterialTheme.typography.headlineSmall
        )

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(18.dp)
                ),
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryStatRow("Apps uninstalled", "$uninstalledCount")
                SummaryStatRow("Leftover items removed", "${state.deletedLeftoversCount}")
                SummaryStatRow(
                    "Estimated space freed",
                    ByteFormatter.formatBytes(totalFreed, decimals = 2),
                    highlight = true
                )
                if (state.failedDeletions > 0) {
                    SummaryStatRow(
                        "Protected items skipped",
                        "${state.failedDeletions}"
                    )
                }
            }
        }

        Button(
            onClick = onDone,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Done")
        }
    }
}

@Composable
private fun SummaryStatRow(
    label: String,
    value: String,
    highlight: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = if (highlight) OledTokens.LiveGreen else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun StatusPill(label: String, color: androidx.compose.ui.graphics.Color) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}
