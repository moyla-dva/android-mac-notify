package com.vainve.androidmacnotify.ui

import com.vainve.androidmacnotify.data.AppConfig
import com.vainve.androidmacnotify.data.LastSavedMacOutboundFile
import com.vainve.androidmacnotify.data.MacOutboundFileUi
import com.vainve.androidmacnotify.data.MacReachabilityStatus
import com.vainve.androidmacnotify.data.NotificationRelaySkipDiagnostic
import com.vainve.androidmacnotify.ui.transfer.updateFileTransfer

internal data class PairingConfigProjection(
    val deviceId: String,
    val deviceDisplayName: String,
    val host: String,
    val port: String,
    val pairingToken: String,
    val deviceToken: String,
    val macDeviceId: String,
    val macDisplayName: String,
    val relayEnabled: Boolean,
    val notificationServiceLastActiveAt: Long,
    val macReachabilityStatus: MacReachabilityStatus,
    val macReachabilityCheckedAt: Long,
    val macReachabilityMessage: String?,
    val latestNotificationSkipDiagnostic: NotificationRelaySkipDiagnostic?,
    val registrationStatus: String,
    val sharedFileTargetName: String?,
    val pendingMacOutboundFiles: List<MacOutboundFileUi>,
    val isCheckingMacOutboundFiles: Boolean,
    val isReceivingMacOutboundFile: Boolean,
    val macOutboundStatus: String?,
    val lastSavedMacOutboundFile: LastSavedMacOutboundFile?,
)

internal fun AppConfig.toPairingConfigProjection(): PairingConfigProjection {
    val targetName = listOfNotNull(
        macDisplayName,
        host.takeIf { it.isNotBlank() },
    ).firstOrNull()
    return PairingConfigProjection(
        deviceId = deviceId,
        deviceDisplayName = deviceDisplayName,
        host = host,
        port = port.toString(),
        pairingToken = pairingToken,
        deviceToken = deviceToken.orEmpty(),
        macDeviceId = macDeviceId.orEmpty(),
        macDisplayName = macDisplayName.orEmpty(),
        relayEnabled = relayEnabled,
        notificationServiceLastActiveAt = notificationServiceLastActiveAt,
        macReachabilityStatus = macReachabilityStatus,
        macReachabilityCheckedAt = macReachabilityCheckedAt,
        macReachabilityMessage = macReachabilityMessage,
        latestNotificationSkipDiagnostic = latestNotificationSkipDiagnostic,
        registrationStatus = registrationStatusForConfig(),
        sharedFileTargetName = targetName,
        pendingMacOutboundFiles = pendingMacOutboundFiles,
        isCheckingMacOutboundFiles = isCheckingMacOutboundFiles,
        isReceivingMacOutboundFile = isReceivingMacOutboundFile,
        macOutboundStatus = macOutboundStatus,
        lastSavedMacOutboundFile = lastSavedMacOutboundFile,
    )
}

internal fun PairingUiState.applyConfigProjection(
    projection: PairingConfigProjection,
): PairingUiState {
    return copy(
        deviceId = projection.deviceId,
        deviceDisplayName = projection.deviceDisplayName,
        host = projection.host,
        port = projection.port,
        pairingToken = projection.pairingToken,
        deviceToken = projection.deviceToken,
        macDeviceId = projection.macDeviceId,
        macDisplayName = projection.macDisplayName,
        relayEnabled = projection.relayEnabled,
        notificationServiceLastActiveAt = projection.notificationServiceLastActiveAt,
        macReachabilityStatus = projection.macReachabilityStatus,
        macReachabilityCheckedAt = projection.macReachabilityCheckedAt,
        macReachabilityMessage = projection.macReachabilityMessage,
        latestNotificationSkipDiagnostic = projection.latestNotificationSkipDiagnostic,
        registration = registration.copy(
            status = if (keepsTransientRegistrationStatus(projection)) {
                registration.status
            } else {
                projection.registrationStatus
            },
        ),
    ).updateFileTransfer { fileTransfer ->
        fileTransfer.copy(
            sharedFileTransfer = fileTransfer.sharedFileTransfer?.copy(
                targetName = projection.sharedFileTargetName
            ),
            pendingMacOutboundFiles = projection.pendingMacOutboundFiles,
            isCheckingMacOutboundFiles = projection.isCheckingMacOutboundFiles,
            isReceivingMacOutboundFile = projection.isReceivingMacOutboundFile,
            macOutboundStatus = projection.macOutboundStatus,
            lastSavedMacOutboundFile = projection.lastSavedMacOutboundFile,
        )
    }
}

private fun PairingUiState.keepsTransientRegistrationStatus(
    projection: PairingConfigProjection,
): Boolean {
    return registration.isRegistering || projection.deviceToken.isBlank()
}

private fun AppConfig.registrationStatusForConfig(): String {
    val targetName = macDisplayName ?: host.takeIf { it.isNotBlank() } ?: "Mac"
    return when {
        !relayEnabled -> "已暂停接力"
        macReachabilityStatus == MacReachabilityStatus.Reachable -> "已连接到 $targetName"
        macReachabilityStatus == MacReachabilityStatus.AuthFailed -> "配对已失效，请重新连接 Mac"
        macReachabilityStatus == MacReachabilityStatus.MacPaused -> "Mac 已暂停接收"
        macReachabilityStatus == MacReachabilityStatus.Unreachable -> {
            macReachabilityMessage ?: "无法连接到 $targetName"
        }
        macReachabilityStatus == MacReachabilityStatus.Paused -> "已暂停接力"
        else -> "已注册到 $targetName，正在确认连接状态"
    }
}
