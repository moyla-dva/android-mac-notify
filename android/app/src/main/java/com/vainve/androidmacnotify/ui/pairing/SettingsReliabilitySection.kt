package com.vainve.androidmacnotify.ui.pairing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vainve.androidmacnotify.data.NotificationRelaySkipDiagnostic
import com.vainve.androidmacnotify.ui.PairingUiState
import java.text.DateFormat
import java.util.Date

private const val RELAY_SERVICE_ACTIVE_FRESH_MILLIS = 90_000L

@Composable
internal fun ReliabilitySettingsSection(
    uiState: PairingUiState,
    onOpenNotificationAccess: () -> Unit,
    onRequestPostNotificationsPermission: () -> Unit,
    onOpenBatteryOptimizationSettings: () -> Unit,
) {
    val serviceDisplay = relayServiceDisplay(uiState.notificationServiceLastActiveAt)
    val systemReliability = uiState.systemReliability

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "后台运行与可靠性",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium,
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "放行以下权限，确保锁屏和后台运行时接力不中断。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                ReliabilityRowItem(
                    icon = Icons.Default.Notifications,
                    title = "接力后台服务",
                    status = serviceDisplay.status,
                    isReady = serviceDisplay.isReady,
                    actionLabel = null,
                    onAction = {},
                )

                Spacer(modifier = Modifier.height(2.dp))

                ReliabilityRowItem(
                    icon = Icons.Default.Notifications,
                    title = "读取验证码权限",
                    status = if (systemReliability.notificationAccessEnabled) "已开启" else "待开启",
                    isReady = systemReliability.notificationAccessEnabled,
                    actionLabel = if (systemReliability.notificationAccessEnabled) null else "去开启",
                    onAction = onOpenNotificationAccess,
                )

                Spacer(modifier = Modifier.height(2.dp))

                ReliabilityRowItem(
                    icon = Icons.Default.Notifications,
                    title = "前台常驻通知",
                    status = if (systemReliability.postNotificationsGranted) "已允许" else "待允许",
                    isReady = systemReliability.postNotificationsGranted,
                    actionLabel = if (systemReliability.postNotificationsGranted) null else "允许",
                    onAction = onRequestPostNotificationsPermission,
                )

                Spacer(modifier = Modifier.height(2.dp))

                ReliabilityRowItem(
                    icon = Icons.Default.BatteryChargingFull,
                    title = "后台运行白名单",
                    status = if (systemReliability.batteryOptimizationIgnored) "无限制" else "建议放行",
                    isReady = systemReliability.batteryOptimizationIgnored,
                    actionLabel = if (systemReliability.batteryOptimizationIgnored) null else "去放行",
                    onAction = onOpenBatteryOptimizationSettings,
                )

                uiState.latestNotificationSkipDiagnostic?.let { diagnostic ->
                    Spacer(modifier = Modifier.height(2.dp))
                    NotificationSkipDiagnosticView(diagnostic)
                }
            }
        }
    }
}

@Composable
private fun NotificationSkipDiagnosticView(
    diagnostic: NotificationRelaySkipDiagnostic,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "最近跳过通知",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = diagnostic.displayText(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ReliabilityRowItem(
    icon: ImageVector,
    title: String,
    status: String,
    isReady: Boolean,
    actionLabel: String?,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isReady) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(18.dp),
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatusBadge(
                label = status,
                isPositive = isReady,
                isWarning = !isReady,
            )

            if (actionLabel != null) {
                OutlinedButton(
                    onClick = onAction,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(30.dp),
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

private data class RelayServiceDisplay(
    val status: String,
    val isReady: Boolean,
)

private fun relayServiceDisplay(
    lastActiveAt: Long,
    now: Long = System.currentTimeMillis(),
): RelayServiceDisplay {
    if (lastActiveAt <= 0L) {
        return RelayServiceDisplay(
            status = "已暂停",
            isReady = false,
        )
    }

    val elapsed = (now - lastActiveAt).coerceAtLeast(0L)
    return if (elapsed <= RELAY_SERVICE_ACTIVE_FRESH_MILLIS) {
        RelayServiceDisplay(
            status = "活跃运行",
            isReady = true,
        )
    } else {
        RelayServiceDisplay(
            status = "可能受限",
            isReady = false,
        )
    }
}

private fun NotificationRelaySkipDiagnostic.displayText(): String {
    val keywordText = if (hasVerificationKeyword) "有关键词" else "无关键词"
    val codeText = if (hasCodeToken) "有数字片段" else "无数字片段"
    val categoryText = category?.takeIf { it.isNotBlank() } ?: "无类别"
    val timeText = if (recordedAt > 0L) {
        DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(recordedAt))
    } else {
        "未知时间"
    }
    return "$timeText · $packageName · $reason · $categoryText · 标题$titleLength/正文$textLength/判断$decisionTextLength · $keywordText/$codeText"
}
