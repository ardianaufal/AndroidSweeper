package com.androidsweeper.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.androidsweeper.app.domain.ByteFormatter
import com.androidsweeper.app.model.InstalledApp
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDetailsSheet(
    app: InstalledApp?,
    isSelected: Boolean,
    hasUsagePermission: Boolean,
    onToggleSelect: () -> Unit,
    onOpenSystemAppInfo: (String) -> Unit,
    onDismiss: () -> Unit
) {
    if (app == null) return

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
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "${app.packageName} · v${app.versionName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Size breakdown bar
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
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Total Footprint",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = ByteFormatter.formatBytes(app.totalBytes, 2),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    val totalSafe = app.totalBytes.coerceAtLeast(1L).toFloat()
                    val apkFrac = (app.apkBytes / totalSafe).coerceIn(0f, 1f)
                    val dataFrac = (app.dataBytes / totalSafe).coerceIn(0f, 1f)
                    val cacheFrac = (app.cacheBytes / totalSafe).coerceIn(0f, 1f)
                    val otherFrac = (app.otherBytes / totalSafe).coerceIn(0f, 1f)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        if (apkFrac > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(apkFrac.coerceAtLeast(0.01f))
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                        if (dataFrac > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(dataFrac.coerceAtLeast(0.01f))
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.tertiary)
                            )
                        }
                        if (cacheFrac > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(cacheFrac.coerceAtLeast(0.01f))
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.secondary)
                            )
                        }
                        if (otherFrac > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(otherFrac.coerceAtLeast(0.01f))
                                    .fillMaxHeight()
                                    .background(com.androidsweeper.app.ui.theme.OledTokens.LiveGreen)
                            )
                        }
                    }

                    DetailMetricRow("App APK", ByteFormatter.formatBytes(app.apkBytes, 1))
                    DetailMetricRow("User Data", ByteFormatter.formatBytes(app.dataBytes, 1))
                    DetailMetricRow("Cache", ByteFormatter.formatBytes(app.cacheBytes, 1))
                    DetailMetricRow("Media & Other", ByteFormatter.formatBytes(app.otherBytes, 1))
                }
            }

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
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val lastOpened = if (!hasUsagePermission) {
                        "Grant Usage Access"
                    } else if (app.lastUsedTimestampMs > 0L) {
                        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                            .format(Date(app.lastUsedTimestampMs))
                    } else {
                        "Never opened (last 365d)"
                    }
                    val installedAt = if (app.firstInstallTimeMs > 0L) {
                        DateFormat.getDateInstance(DateFormat.MEDIUM)
                            .format(Date(app.firstInstallTimeMs))
                    } else {
                        "Unknown"
                    }
                    DetailMetricRow("Last opened", lastOpened)
                    DetailMetricRow("Installed", installedAt)
                    DetailMetricRow("Sweep Score", "${app.sweepScore} / 100")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onOpenSystemAppInfo(app.packageName) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("App Info")
                }
                Button(
                    onClick = {
                        onToggleSelect()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isSelected) "Deselect" else "Select to Sweep")
                }
            }
        }
    }
}

@Composable
private fun DetailMetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
