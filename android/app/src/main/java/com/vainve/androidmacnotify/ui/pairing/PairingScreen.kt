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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vainve.androidmacnotify.data.MacReachabilityStatus
import com.vainve.androidmacnotify.data.RelayActivityRecord
import com.vainve.androidmacnotify.ui.DiscoveryUiState
import com.vainve.androidmacnotify.ui.PairingUiState
import com.vainve.androidmacnotify.ui.hasDraftAddress
import com.vainve.androidmacnotify.ui.isPaired
import com.vainve.androidmacnotify.ui.isWaitingForMac
import com.vainve.androidmacnotify.ui.discovery.DiscoveredMacDeviceUi
import com.vainve.androidmacnotify.ui.theme.AndroidMacNotifyTheme
import com.vainve.androidmacnotify.ui.theme.RelayMono
import java.util.Calendar

@Composable
private fun RelayActivityFeed(
    recentActivities: List<RelayActivityRecord>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "最近活跃日志",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        ) {
            val displayList = recentActivities.sortedByDescending { it.relayedAt }.take(5)
            if (displayList.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "暂无最近接力日志",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "短信验证码接力至 Mac 后，将在此显示",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    displayList.forEachIndexed { index, activity ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = androidx.compose.foundation.shape.CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = activity.appName.firstOrNull()?.uppercase() ?: "•",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                val itemTitle = if (activity.title.isNotBlank()) {
                                    "${activity.appName} - ${activity.title}"
                                } else {
                                    activity.appName
                                }
                                Text(
                                    text = itemTitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = activity.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            val relativeTime = DateUtils.getRelativeTimeSpanString(
                                activity.relayedAt,
                                System.currentTimeMillis(),
                                DateUtils.SECOND_IN_MILLIS
                            ).toString()

                            Text(
                                text = relativeTime,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                            )
                        }

                        if (index < displayList.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PairingSetupScreen(
    uiState: PairingUiState,
    onRegister: () -> Unit,
    onSetRelayEnabled: (Boolean) -> Unit,
    onRefreshConnectionStatus: () -> Unit,
    onRefreshDiscovery: () -> Unit,
    onSelectDiscoveredDevice: (DiscoveredMacDeviceUi) -> Unit,
    onOpenSettings: () -> Unit,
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
            onOpenSettings = onOpenSettings,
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
    onOpenSettings: () -> Unit,
) {
    val isPaired = uiState.isPaired
    val isWaitingForMac = uiState.isWaitingForMac

    LaunchedEffect(uiState.deviceToken, uiState.relayEnabled) {
        if (isPaired && uiState.relayEnabled) {
            onRefreshConnectionStatus()
        }
    }

    if (isPaired) {
        AppHeader(
            title = "Android Mac Notify",
            subtitle = if (uiState.relayEnabled) "仅接力短信验证码 · 静默待命" else "接力已暂停",
        )
        RelayConnectionPanel(
            uiState = uiState,
            onSetRelayEnabled = onSetRelayEnabled,
            onRefreshConnectionStatus = onRefreshConnectionStatus,
        )
        RelayRunSnapshot(uiState = uiState)
        RelayActivityFeed(recentActivities = uiState.recentRelayActivities)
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
            onOpenSettings = onOpenSettings,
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
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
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
    val isOnline = isRunning && uiState.macReachabilityStatus.isOnlineEnough()
    val statusColor = when {
        !isRunning -> MaterialTheme.colorScheme.tertiary
        uiState.macReachabilityStatus == MacReachabilityStatus.Reachable -> MaterialTheme.colorScheme.secondary
        uiState.macReachabilityStatus == MacReachabilityStatus.AuthFailed ||
            uiState.macReachabilityStatus == MacReachabilityStatus.Unreachable -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.tertiary
    }
    val statusHeadline = when {
        !isRunning -> "接力已暂停"
        uiState.macReachabilityStatus == MacReachabilityStatus.Reachable -> "已连接 ${uiState.connectedMacName()}"
        uiState.macReachabilityStatus == MacReachabilityStatus.MacPaused -> "Mac 端已暂停"
        uiState.macReachabilityStatus == MacReachabilityStatus.AuthFailed -> "配对已失效"
        uiState.macReachabilityStatus == MacReachabilityStatus.Unreachable -> "暂时无法连接"
        else -> "正在检查连接"
    }
    val statusDetail = when {
        !isRunning -> "暂停期间不会转发验证码或自动收发文件，保留现有配对。"
        uiState.macReachabilityStatus == MacReachabilityStatus.Reachable ->
            "同一 Wi-Fi 或个人热点下自动接力短信验证码与文件。"
        uiState.macReachabilityStatus == MacReachabilityStatus.MacPaused ->
            "在 Mac 菜单栏恢复接力后会立即继续。"
        uiState.macReachabilityStatus == MacReachabilityStatus.AuthFailed ->
            "请前往设置重新发起与 Mac 的配对确认。"
        uiState.macReachabilityStatus == MacReachabilityStatus.Unreachable ->
            uiState.macReachabilityMessage ?: "Mac 暂时不可达，后台会继续自动重连。"
        else -> "正在确认与 ${uiState.connectedMacName()} 的局域网通道..."
    }
    val endpointLabel = buildString {
        if (uiState.host.isNotBlank()) {
            append(uiState.host.trim())
            if (uiState.port.isNotBlank()) {
                append(":")
                append(uiState.port.trim())
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isOnline) {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.24f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = statusColor,
                    modifier = Modifier.size(8.dp),
                ) {}
                Text(
                    text = statusHeadline,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (endpointLabel.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = endpointLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = RelayMono,
                                fontFeatureSettings = "tnum",
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            Text(
                text = statusDetail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { onSetRelayEnabled(!isRunning) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Text(if (isRunning) "暂停接力" else "恢复接力")
                }
                OutlinedButton(
                    onClick = onRefreshConnectionStatus,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Text("重新连接")
                }
            }
        }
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
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = RelayMono,
                fontFeatureSettings = "tnum",
            ),
            fontWeight = FontWeight.SemiBold,
            color = if (highlight) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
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
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Computer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
            Text(
                text = "连接到 Mac",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "在同一局域网内找到目标 Mac，\n点击配对完成首次连接确认",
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
    onOpenSettings: () -> Unit,
) {
    val discoveredDevices = uiState.discovery.discoveredDevices
    val preferredDevice = discoveredDevices.firstOrNull {
        it.host == uiState.host && it.port.toString() == uiState.port
    } ?: discoveredDevices.firstOrNull { it.isCurrentTarget }
        ?: discoveredDevices.firstOrNull()
    val hasDraftAddress = uiState.hasDraftAddress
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
            onClick = onOpenSettings,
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
                discovery = DiscoveryUiState(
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
                ),
            ),
            onRegister = {},
            onSetRelayEnabled = {},
            onRefreshConnectionStatus = {},
            onRefreshDiscovery = {},
            onSelectDiscoveredDevice = {},
            onOpenSettings = {},
        )
    }
}
