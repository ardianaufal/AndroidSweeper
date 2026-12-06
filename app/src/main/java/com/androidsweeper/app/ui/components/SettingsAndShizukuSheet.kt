package com.androidsweeper.app.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.androidsweeper.app.data.PermissionStatus
import com.androidsweeper.app.shizuku.ShizukuState
import com.androidsweeper.app.ui.theme.OledTokens

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsAndShizukuSheet(
    shizukuState: ShizukuState,
    shizukuUid: Int,
    preferShizukuSilent: Boolean,
    showSystemApps: Boolean,
    permissionStatus: PermissionStatus,
    onTogglePreferShizuku: (Boolean) -> Unit,
    onToggleShowSystemApps: (Boolean) -> Unit,
    onRequestShizukuPermission: () -> Unit,
    onRefreshShizuku: () -> Unit,
    onOpenShizukuAppOrStore: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onGrantPermissionsViaShizuku: () -> Unit,
    onGrantUsageAccess: () -> Unit,
    onGrantAllFiles: () -> Unit,
    onScanOrphanFolders: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Sweeper Settings",
                style = MaterialTheme.typography.headlineSmall
            )

            // Shizuku Silent Batch Card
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
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = if (shizukuState == ShizukuState.Ready) {
                                    OledTokens.LiveGreen
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Shizuku (No Root)",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                val statusText = when (shizukuState) {
                                    ShizukuState.Ready -> when (shizukuUid) {
                                        2000 -> "Connected · No Root (Wireless Debugging / ADB) · Full data scan & 1-tap sweep"
                                        0 -> "Connected · Root Shell · Full data scan & 1-tap sweep"
                                        else -> "Connected · 1-tap silent uninstall & deep Android/data scan"
                                    }
                                    ShizukuState.Connecting -> "Connecting to Shizuku shell service…"
                                    ShizukuState.PermissionRequired -> "Shizuku running · Tap Authorize to enable"
                                    ShizukuState.NotRunning -> "Shizuku installed · Start service via Wireless Debugging"
                                    ShizukuState.NotInstalled -> "No root needed · Start via Wireless Debugging for full storage sizes & silent uninstall"
                                }
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (shizukuState == ShizukuState.Ready) {
                            Switch(
                                checked = preferShizukuSilent,
                                onCheckedChange = onTogglePreferShizuku
                            )
                        }
                    }

                    if (shizukuState == ShizukuState.Ready &&
                        (!permissionStatus.hasUsageAccess || !permissionStatus.hasAllFilesAccess)
                    ) {
                        FilledTonalButton(
                            onClick = onGrantPermissionsViaShizuku,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Auto-Grant Usage & Storage via Shizuku")
                        }
                    }

                    if (shizukuState != ShizukuState.Ready) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "No-Root Shizuku Setup (Android 11+)",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "1. Enable Wireless Debugging in Developer Options\n" +
                                        "2. Open Shizuku → Pairing → enter the 6-digit code\n" +
                                        "3. Tap Start in Shizuku, then Authorize here",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            when (shizukuState) {
                                ShizukuState.PermissionRequired -> {
                                    Button(
                                        onClick = onRequestShizukuPermission,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Authorize Shizuku")
                                    }
                                }
                                ShizukuState.NotRunning -> {
                                    OutlinedButton(
                                        onClick = onOpenShizukuAppOrStore,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Open Shizuku")
                                    }
                                    TextButton(onClick = onRefreshShizuku) {
                                        Text("Retry")
                                    }
                                }
                                ShizukuState.NotInstalled -> {
                                    OutlinedButton(
                                        onClick = onOpenShizukuAppOrStore,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Get Shizuku")
                                    }
                                }
                                else -> Unit
                            }

                            OutlinedButton(
                                onClick = onOpenDeveloperOptions,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Developer Options")
                            }
                        }
                    }
                }
            }

            // System apps toggle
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Show System Apps",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Include preinstalled apps (useful with Shizuku)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = showSystemApps,
                        onCheckedChange = onToggleShowSystemApps
                    )
                }
            }

            // Permissions card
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
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Permissions",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    PermissionSettingRow(
                        label = "Usage Access",
                        granted = permissionStatus.hasUsageAccess,
                        onOpen = onGrantUsageAccess
                    )
                    PermissionSettingRow(
                        label = "All Files Access",
                        granted = permissionStatus.hasAllFilesAccess,
                        onOpen = onGrantAllFiles
                    )
                }
            }

            // Orphan leftover scanner
            Button(
                onClick = onScanOrphanFolders,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CleaningServices,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Scan Orphaned Leftover Folders")
            }
        }
    }
}

@Composable
private fun PermissionSettingRow(
    label: String,
    granted: Boolean,
    onOpen: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (granted) {
            Text(
                text = "Granted",
                style = MaterialTheme.typography.labelMedium,
                color = OledTokens.LiveGreen
            )
        } else {
            TextButton(onClick = onOpen) {
                Text("Grant")
            }
        }
    }
}
