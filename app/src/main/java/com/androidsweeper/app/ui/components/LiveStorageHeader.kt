package com.androidsweeper.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.androidsweeper.app.domain.ByteFormatter
import com.androidsweeper.app.model.StorageInfo
import com.androidsweeper.app.ui.theme.OledTokens
import com.androidsweeper.app.ui.theme.SweeperMotion

@Composable
fun LiveStorageHeader(
    storageInfo: StorageInfo,
    selectedReclaimBytes: Long,
    modifier: Modifier = Modifier
) {
    val freeText = ByteFormatter.formatBytes(storageInfo.freeBytes, decimals = 2)
    val totalText = ByteFormatter.formatCompactBytes(storageInfo.totalBytes)
    val usedText = ByteFormatter.formatBytes(storageInfo.usedBytes, decimals = 1)
    val reclaimFraction = if (storageInfo.totalBytes > 0L && selectedReclaimBytes > 0L) {
        (selectedReclaimBytes.toDouble() / storageInfo.totalBytes.toDouble())
            .toFloat()
            .coerceIn(0f, storageInfo.usedFraction)
    } else {
        0f
    }
    val remainingUsedFraction = (storageInfo.usedFraction - reclaimFraction).coerceIn(0f, 1f)

    val animatedBaseUsed by animateFloatAsState(
        targetValue = remainingUsedFraction,
        animationSpec = SweeperMotion.SnappyFloatSpring,
        label = "storageBaseUsed"
    )
    val animatedTotalUsed by animateFloatAsState(
        targetValue = storageInfo.usedFraction,
        animationSpec = SweeperMotion.SnappyFloatSpring,
        label = "storageTotalUsed"
    )
    val liveDotAlpha = remember { Animatable(1f) }
    LaunchedEffect(storageInfo.timestampMs) {
        liveDotAlpha.snapTo(1f)
        liveDotAlpha.animateTo(
            targetValue = 0.58f,
            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(22.dp)
            ),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "FREE STORAGE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .graphicsLayer { alpha = liveDotAlpha.value }
                            .clip(CircleShape)
                            .background(OledTokens.LiveGreen)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "LIVE · 1s",
                        style = MaterialTheme.typography.labelSmall,
                        color = OledTokens.LiveGreen
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedContent(
                    targetState = freeText,
                    transitionSpec = { SweeperMotion.digitTickTransform() },
                    label = "freeStorageDigits"
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Text(
                    text = "free of $totalText",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 5.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Multi-segment capacity bar (Used + Reclaimable preview)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                if (animatedTotalUsed > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(animatedTotalUsed.coerceIn(0f, 1f))
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.85f))
                    )
                }
                if (animatedBaseUsed > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(animatedBaseUsed.coerceIn(0f, 1f))
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$usedText used",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (selectedReclaimBytes > 0L) {
                    Text(
                        text = "+${ByteFormatter.formatBytes(selectedReclaimBytes)} reclaimable",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.tertiary
                    )
                } else {
                    val freePct = (storageInfo.freeFraction * 100f).toInt()
                    Text(
                        text = "$freePct% available",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
