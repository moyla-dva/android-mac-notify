package com.vainve.androidmacnotify.ui

import com.vainve.androidmacnotify.data.MacReachabilityStatus
import com.vainve.androidmacnotify.data.NotificationRelaySkipDiagnostic
import com.vainve.androidmacnotify.data.RelayActivityRecord
import com.vainve.androidmacnotify.ui.discovery.DiscoveredMacDeviceUi
import com.vainve.androidmacnotify.ui.transfer.FileTransferUiState

data class PairingUiState(
    val deviceId: String = "",
    val deviceDisplayName: String = "",
    val host: String = "",
    val port: String = "38471",
    val pairingToken: String = "",
    val deviceToken: String = "",
    val macDeviceId: String = "",
    val macDisplayName: String = "",
    val discovery: DiscoveryUiState = DiscoveryUiState(),
    val registration: PairingRegistrationUiState = PairingRegistrationUiState(),
    val systemReliability: SystemReliabilityUiState = SystemReliabilityUiState(),
    val relayEnabled: Boolean = true,
    val notificationServiceLastActiveAt: Long = 0L,
    val macReachabilityStatus: MacReachabilityStatus = MacReachabilityStatus.Unknown,
    val macReachabilityCheckedAt: Long = 0L,
    val macReachabilityMessage: String? = null,
    val latestNotificationSkipDiagnostic: NotificationRelaySkipDiagnostic? = null,
    val fileTransfer: FileTransferUiState = FileTransferUiState(),
    val recentRelayActivities: List<RelayActivityRecord> = emptyList(),
)

data class SystemReliabilityUiState(
    val notificationAccessEnabled: Boolean = false,
    val postNotificationsGranted: Boolean = true,
    val batteryOptimizationIgnored: Boolean = true,
)

data class DiscoveryUiState(
    val discoveredDevices: List<DiscoveredMacDeviceUi> = emptyList(),
    val isDiscovering: Boolean = false,
    val status: String = "正在查找附近的 Mac...",
)

data class PairingRegistrationUiState(
    val requestId: String = "",
    val status: String = "尚未注册到 Mac",
    val isRegistering: Boolean = false,
)

data class RelayConnectionTarget(
    val host: String,
    val port: Int,
    val deviceToken: String,
    val deviceId: String,
)

val PairingUiState.isPaired: Boolean
    get() = deviceToken.isNotBlank()

val PairingUiState.isWaitingForMac: Boolean
    get() = registration.isRegistering || registration.requestId.isNotBlank()

val PairingUiState.parsedPort: Int?
    get() = port.toIntOrNull()

val PairingUiState.hasDraftAddress: Boolean
    get() = host.isNotBlank() && port.isNotBlank()

fun PairingUiState.targetNameOrNull(): String? {
    return macDisplayName.takeIf { it.isNotBlank() }
        ?: host.takeIf { it.isNotBlank() }
}

fun PairingUiState.displayTargetName(fallback: String): String {
    return targetNameOrNull() ?: fallback
}

fun PairingUiState.relayConnectionTargetOrNull(): RelayConnectionTarget? {
    val host = host.trim().takeIf { it.isNotBlank() } ?: return null
    val port = parsedPort ?: return null
    val deviceToken = deviceToken.takeIf { it.isNotBlank() } ?: return null
    val deviceId = deviceId.takeIf { it.isNotBlank() } ?: return null
    return RelayConnectionTarget(
        host = host,
        port = port,
        deviceToken = deviceToken,
        deviceId = deviceId,
    )
}
