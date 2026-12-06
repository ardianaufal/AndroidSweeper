package com.androidsweeper.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.androidsweeper.app.data.PermissionStatus
import com.androidsweeper.app.shizuku.ShizukuState

@Composable
fun PermissionBanner(
    permissionStatus: PermissionStatus,
    shizukuState: ShizukuState,
    showShizukuCard: Boolean,
    onGrantUsageAccess: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onGrantAllFiles: () -> Unit,
    onShizukuAction: () -> Unit,
    onDismissShizukuCard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val needsShizukuRow = showShizukuCard && shizukuState != ShizukuState.Ready
    if (permissionStatus.hasUsageAccess &&
        permissionStatus.hasAllFilesAccess &&
        !needsShizukuRow
    ) {
        return
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(18.dp)
            ),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!permissionStatus.hasUsageAccess) {
                PermissionRow(
                    icon = Icons.Rounded.QueryStats,
                    title = "Usage Access",
                    subtitle = "Needed for full app data, cache & last-opened. Sideloaded on Android 13+? Tap ⋮ → Allow restricted settings in App Info.",
                    actionLabel = "Grant",
                    onGrant = onGrantUsageAccess,
                    secondaryLabel = "App Info",
                    onSecondaryAction = onOpenAppInfo
                )
            }
            if (!permissionStatus.hasAllFilesAccess) {
                PermissionRow(
                    icon = Icons.Rounded.FolderOpen,
                    title = "All Files Access",
                    subtitle = "Measures Android/media & shared app folders and sweeps leftovers",
                    actionLabel = "Grant",
                    onGrant = onGrantAllFiles
                )
            }
            if (needsShizukuRow) {
                val (shizukuSubtitle, shizukuAction) = when (shizukuState) {
                    ShizukuState.PermissionRequired ->
                        "Service active via Wireless Debugging / ADB · Tap Authorize for full data & 1-tap sweep" to "Authorize"
                    ShizukuState.Connecting ->
                        "Connecting to Shizuku shell service…" to "Retry"
                    ShizukuState.NotRunning ->
                        "Installed · Start via Wireless Debugging (no root required)" to "Open & Retry"
                    ShizukuState.NotInstalled ->
                        "Unlock full app data/media sizes & silent batch sweep without root" to "Set up"
                    ShizukuState.Ready -> "" to ""
                }
                PermissionRow(
                    icon = Icons.Rounded.Bolt,
                    title = "Shizuku (No Root)",
                    subtitle = shizukuSubtitle,
                    actionLabel = shizukuAction,
                    onGrant = onShizukuAction,
                    onDismiss = onDismissShizukuCard
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String,
    onGrant: () -> Unit,
    secondaryLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (secondaryLabel != null && onSecondaryAction != null) {
                Text(
                    text = secondaryLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable(onClick = onSecondaryAction)
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable(onClick = onGrant)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            )
            if (onDismiss != null) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss Shizuku prompt",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
