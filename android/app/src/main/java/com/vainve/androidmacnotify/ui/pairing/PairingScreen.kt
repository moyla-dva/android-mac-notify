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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vainve.androidmacnotify.data.MacReachabilityStatus
import com.vainve.androidmacnotify.ui.PairingUiState
import com.vainve.androidmacnotify.ui.discovery.DiscoveredMacDeviceUi
import com.vainve.androidmacnotify.ui.theme.AndroidMacNotifyTheme
import java.util.Calendar

@Composable
fun PairingSetupScreen(
    uiState: PairingUiState,
    onRegister: () -> Unit,
    onSetRelayEnabled: (Boolean) -> Unit,
    onRefreshConnectionStatus: () -> Unit,
    onRefreshDiscovery: () -> Unit,
    onSelectDiscoveredDevice: (DiscoveredMacDeviceUi) -> Unit,
    onOpenReliabilitySettings: () -> Unit,
    onOpenDevices: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ScreenColumn(modifier = modifier) {
        PairingSetupContent(
            uiState = uiState,
            onRegister = onRegister,
            onSetRelayEnabled = onSetRelayEnabled,
            onRefreshConnectionStatus = onRefreshConnectionStatus,
            onRefreshDiscovery = onRefreshDiscovery,
            onSelectDiscoveredDevice = onSelectDiscoveredDevice,
            onOpenReliabilitySettings = onOpenReliabilitySettings,
            onOpenDevices = onOpenDevices,
        )
    }
}

@Composable
private fun PairingSetupContent(
    uiState: PairingUiState,
    onRegister: () -> Unit,
    onSetRelayEnabled: (Boolean) -> Unit,
    onRefreshConnectionStatus: () -> Unit,
    onRefreshDiscovery: () -> Unit,
    onSelectDiscoveredDevice: (DiscoveredMacDeviceUi) -> Unit,
    onOpenReliabilitySettings: () -> Unit,
    onOpenDevices: () -> Unit,
) {
    val isPaired = uiState.deviceToken.isNotBlank()
    val isWaitingForMac = uiState.isRegistering || uiState.pairingRequestId.isNotBlank()

    LaunchedEffect(uiState.deviceToken, uiState.relayEnabled) {
        if (isPaired && uiState.relayEnabled) {
            onRefreshConnectionStatus()
        }
    }

    if (isPaired) {
        AppHeader(
            title = "Android Mac Notify",
            subtitle = if (uiState.relayEnabled) "接力运行中" else "接力已暂停",
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            ) {
                IconButton(onClick = onOpenReliabilitySettings) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "可靠性",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        RelayConnectionPanel(
            uiState = uiState,
            onSetRelayEnabled = onSetRelayEnabled,
            onRefreshConnectionStatus = onRefreshConnectionStatus,
        )
        RelayRunSnapshot(uiState = uiState)
        RelayConnectionHints(uiState = uiState)
    } else {
        AppHeader(
            title = "选择 Mac",
            subtitle = "在同一网络中发现",
        )
        PairingHeroCard()
        DiscoverySection(
            uiState = uiState,
            onRefreshDiscovery = onRefreshDiscovery,
            onSelectDiscoveredDevice = onSelectDiscoveredDevice,
        )
        PairingActionRow(
            uiState = uiState,
            isWaitingForMac = isWaitingForMac,
            onRegister = onRegister,
            onOpenDevices = onOpenDevices,
        )
    }
}

@Composable
private fun RelayRunSnapshot(uiState: PairingUiState) {
    val isRunning = uiState.relayEnabled

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RunStatCell(
                value = if (isRunning) "●" else "○",
                label = if (isRunning) "运行中" else "已暂停",
                modifier = Modifier.weight(1f),
                highlight = isRunning,
            )
            RunStatCell(
                value = "${todayRelayCount(uiState)}",
                label = "今日送达",
                modifier = Modifier.weight(1f),
            )
            RunStatCell(
                value = lastSyncText(uiState),
                label = "上次心跳",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun RelayConnectionPanel(
    uiState: PairingUiState,
    onSetRelayEnabled: (Boolean) -> Unit,
    onRefreshConnectionStatus: () -> Unit,
) {
    val isRunning = uiState.relayEnabled
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RelayNode(label = "A", active = isRunning)
                RelayConnector(
                    active = isRunning,
                    modifier = Modifier.weight(1f),
                )
                RelayNode(label = "M", active = isRunning && uiState.macReachabilityStatus.isOnlineEnough())
            }
            Text(
                text = if (isRunning) "连接中" else "已暂停",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = if (isRunning) {
                    "通知接力开启"
                } else {
                    "接力已暂停"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { onSetRelayEnabled(!isRunning) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp),
                ) {
                    Text(if (isRunning) "暂停接力" else "恢复接力")
                }
                OutlinedButton(
                    onClick = onRefreshConnectionStatus,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp),
                ) {
                    Text("重新连接")
                }
            }
        }
    }
}

@Composable
private fun RelayNode(
    label: String,
    active: Boolean,
) {
    Surface(
        modifier = Modifier.size(48.dp),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
        color = if (active) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (active) MaterialTheme.colorScheme.secondary.copy(alpha = 0.32f) else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RelayConnector(
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp),
            color = if (active) MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        ) {}
    }
}

@Composable
private fun RelayConnectionHints(uiState: PairingUiState) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        Text(
            text = "状态",
            modifier = Modifier.padding(bottom = 6.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        RelayHintRow(
            title = "Mac ${uiState.macReachabilityStatus.shortStatusText()}",
            subtitle = uiState.macReachabilityStatus.connectionDetailText(),
            trailing = "现在",
            highlight = uiState.macReachabilityStatus.isOnlineEnough(),
        )
        RelayHintRow(
            title = "可暂停",
            subtitle = "不清除配对",
            trailing = "可恢复",
            highlight = false,
        )
    }
}

@Composable
private fun RelayHintRow(
    title: String,
    subtitle: String,
    trailing: String,
    highlight: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            shape = androidx.compose.foundation.shape.CircleShape,
            color = if (highlight) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.padding(top = 4.dp),
        ) {
            Spacer(modifier = Modifier.size(8.dp))
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = trailing,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun lastSyncText(uiState: PairingUiState): String {
    if (uiState.macReachabilityCheckedAt <= 0L) {
        return "--"
    }
    return DateUtils.getRelativeTimeSpanString(
        uiState.macReachabilityCheckedAt,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS,
    ).toString()
}

private fun todayRelayCount(
    uiState: PairingUiState,
    now: Long = System.currentTimeMillis(),
): Int {
    val calendar = Calendar.getInstance()
    calendar.timeInMillis = now
    calendar.set(Calendar.HOUR_OF_DAY, 0)
    calendar.set(Calendar.MINUTE, 0)
    calendar.set(Calendar.SECOND, 0)
    calendar.set(Calendar.MILLISECOND, 0)
    val startOfDay = calendar.timeInMillis
    calendar.add(Calendar.DATE, 1)
    val startOfNextDay = calendar.timeInMillis

    return uiState.recentRelayActivities.count { activity ->
        activity.relayedAt in startOfDay until startOfNextDay
    }
}

private fun PairingUiState.connectedMacName(): String {
    return macDisplayName.ifBlank { "当前 Mac" }
}

private fun MacReachabilityStatus.isOnlineEnough(): Boolean {
    return this == MacReachabilityStatus.Reachable || this == MacReachabilityStatus.MacPaused
}

private fun MacReachabilityStatus.shortStatusText(): String {
    return when (this) {
        MacReachabilityStatus.Reachable -> "在线"
        MacReachabilityStatus.MacPaused -> "已暂停"
        MacReachabilityStatus.Paused -> "已暂停"
        MacReachabilityStatus.Unreachable -> "离线"
        MacReachabilityStatus.AuthFailed -> "需重配"
        MacReachabilityStatus.Unknown -> "待检查"
    }
}

private fun MacReachabilityStatus.connectionDetailText(): String {
    return when (this) {
        MacReachabilityStatus.Reachable -> "在线"
        MacReachabilityStatus.MacPaused -> "Mac 端暂停"
        MacReachabilityStatus.Paused -> "手机端暂停"
        MacReachabilityStatus.Unreachable -> "暂时不可达"
        MacReachabilityStatus.AuthFailed -> "需要重新配对"
        MacReachabilityStatus.Unknown -> "等待检查"
    }
}

@Composable
private fun RunStatCell(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PairingHeroCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = androidx.compose.foundation.shape.CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    text = "M",
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Text(
                text = "连接到 Mac",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "首次配对确认",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PairingActionRow(
    uiState: PairingUiState,
    isWaitingForMac: Boolean,
    onRegister: () -> Unit,
    onOpenDevices: () -> Unit,
) {
    val preferredDevice = uiState.discoveredDevices.firstOrNull {
        it.host == uiState.host && it.port.toString() == uiState.port
    } ?: uiState.discoveredDevices.firstOrNull { it.isCurrentTarget }
        ?: uiState.discoveredDevices.firstOrNull()
    val hasDraftAddress = uiState.host.isNotBlank() && uiState.port.isNotBlank()
    val primaryLabel = when {
        isWaitingForMac -> "等待 Mac 确认"
        preferredDevice != null && preferredDevice.isPaired -> "连接到当前 Mac"
        preferredDevice != null -> "连接到所选 Mac"
        hasDraftAddress -> "请求确认"
        else -> "选择一台 Mac"
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Button(
            onClick = onRegister,
            enabled = !isWaitingForMac && (preferredDevice != null || hasDraftAddress),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(primaryLabel)
        }
        OutlinedButton(
            onClick = onOpenDevices,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Keyboard,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("手动输入地址")
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PairingScreenPreview() {
    AndroidMacNotifyTheme {
        PairingSetupScreen(
            uiState = PairingUiState(
                deviceId = "android-123456",
                deviceDisplayName = "Mate40",
                host = "192.168.43.158",
                port = "38471",
                pairingToken = "pair_abcdef",
                discoveredDevices = listOf(
                    DiscoveredMacDeviceUi(
                        serviceName = "当前 Mac",
                        macDeviceId = "mac-1",
                        macDisplayName = "当前 Mac",
                        host = "192.168.43.158",
                        port = 38471,
                        isPaired = true,
                        isCurrentTarget = true,
                        status = "已配对，可自动连接",
                    ),
                ),
                registrationStatus = "尚未注册到 Mac",
            ),
            onRegister = {},
            onSetRelayEnabled = {},
            onRefreshConnectionStatus = {},
            onRefreshDiscovery = {},
            onSelectDiscoveredDevice = {},
            onOpenReliabilitySettings = {},
            onOpenDevices = {},
        )
    }
}
