package com.vainve.androidmacnotify.ui.pairing

import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vainve.androidmacnotify.data.MacReachabilityStatus
import com.vainve.androidmacnotify.ui.PairingUiState
import com.vainve.androidmacnotify.ui.displayTargetName
import com.vainve.androidmacnotify.ui.isPaired

@Composable
internal fun TrustStatusCard(
    uiState: PairingUiState,
    addressTextStyle: TextStyle,
    onRefreshConnectionStatus: (() -> Unit)?,
) {
    val isPaired = uiState.isPaired
    val targetName = uiState.displayTargetName("未连接")

    val statusColor = when {
        !isPaired -> MaterialTheme.colorScheme.outline
        uiState.macReachabilityStatus == MacReachabilityStatus.Reachable -> MaterialTheme.colorScheme.secondary
        uiState.macReachabilityStatus == MacReachabilityStatus.MacPaused ||
            uiState.macReachabilityStatus == MacReachabilityStatus.Paused -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.error
    }

    val statusContainerColor = when {
        !isPaired -> MaterialTheme.colorScheme.surfaceVariant
        uiState.macReachabilityStatus == MacReachabilityStatus.Reachable -> MaterialTheme.colorScheme.secondaryContainer
        uiState.macReachabilityStatus == MacReachabilityStatus.MacPaused ||
            uiState.macReachabilityStatus == MacReachabilityStatus.Paused -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.errorContainer
    }

    val onStatusContainerColor = when {
        !isPaired -> MaterialTheme.colorScheme.onSurfaceVariant
        uiState.macReachabilityStatus == MacReachabilityStatus.Reachable -> MaterialTheme.colorScheme.onSecondaryContainer
        uiState.macReachabilityStatus == MacReachabilityStatus.MacPaused ||
            uiState.macReachabilityStatus == MacReachabilityStatus.Paused -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onErrorContainer
    }

    val statusText = if (isPaired) {
        when (uiState.macReachabilityStatus) {
            MacReachabilityStatus.Reachable -> "在线连接"
            MacReachabilityStatus.MacPaused -> "Mac端暂停"
            MacReachabilityStatus.Paused -> "手机端暂停"
            else -> "网络离线"
        }
    } else {
        "等待配置"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = statusContainerColor,
                    modifier = Modifier.size(46.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Computer,
                            contentDescription = null,
                            tint = onStatusContainerColor,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = if (isPaired) targetName else "无受信任的 Mac",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (isPaired && uiState.host.isNotBlank()) {
                            "${uiState.host}:${uiState.port}"
                        } else {
                            "绑定后即可在设备间高速传送文件"
                        },
                        style = addressTextStyle.copy(fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusBadge(
                        label = statusText,
                        isPositive = isPaired && uiState.macReachabilityStatus == MacReachabilityStatus.Reachable,
                        isWarning = !isPaired ||
                            uiState.macReachabilityStatus == MacReachabilityStatus.MacPaused ||
                            uiState.macReachabilityStatus == MacReachabilityStatus.Paused,
                    )

                    if (isPaired && onRefreshConnectionStatus != null) {
                        IconButton(
                            onClick = onRefreshConnectionStatus,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "刷新状态",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            if (isPaired) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (uiState.macReachabilityCheckedAt > 0L) {
                            val relativeTime = DateUtils.getRelativeTimeSpanString(
                                uiState.macReachabilityCheckedAt,
                                System.currentTimeMillis(),
                                DateUtils.MINUTE_IN_MILLIS,
                            )
                            "上次检测: $relativeTime"
                        } else {
                            "尚未检测连接状态"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    )

                    if (uiState.macReachabilityMessage != null) {
                        Text(
                            text = uiState.macReachabilityMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .padding(start = 12.dp),
                        )
                    }
                }
            }
        }
    }
}
