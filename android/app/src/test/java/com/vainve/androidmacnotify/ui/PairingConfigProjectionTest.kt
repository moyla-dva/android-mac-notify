package com.vainve.androidmacnotify.ui

import com.vainve.androidmacnotify.data.AppConfig
import com.vainve.androidmacnotify.data.MacOutboundFileUi
import com.vainve.androidmacnotify.data.MacReachabilityStatus
import com.vainve.androidmacnotify.data.NotificationRelaySkipDiagnostic
import com.vainve.androidmacnotify.ui.discovery.DiscoveredMacDeviceUi
import com.vainve.androidmacnotify.ui.transfer.FileTransferUiState
import com.vainve.androidmacnotify.ui.transfer.SharedFileDeliveryStage
import com.vainve.androidmacnotify.ui.transfer.SharedFileTransferUi
import org.junit.Assert.assertEquals
import org.junit.Test

class PairingConfigProjectionTest {
    @Test
    fun pairedConfigUpdatesPersistentFieldsAndStableRegistrationStatus() {
        val state = PairingUiState(
            registration = PairingRegistrationUiState(status = "旧状态"),
            fileTransfer = FileTransferUiState(
                sharedFileTransfer = sharedFileTransfer(targetName = "旧 Mac"),
            ),
        )

        val next = state.applyConfigProjection(
            appConfig(
                macDisplayName = "Studio",
                macReachabilityStatus = MacReachabilityStatus.Reachable,
            ).toPairingConfigProjection()
        )

        assertEquals("device-id", next.deviceId)
        assertEquals("Android", next.deviceDisplayName)
        assertEquals("192.168.1.2", next.host)
        assertEquals("38471", next.port)
        assertEquals("device-token", next.deviceToken)
        assertEquals("mac-id", next.macDeviceId)
        assertEquals("Studio", next.macDisplayName)
        assertEquals("已连接到 Studio", next.registration.status)
        assertEquals("Studio", next.fileTransfer.sharedFileTransfer?.targetName)
    }

    @Test
    fun registeringStateKeepsTransientRegistrationStatus() {
        val next = PairingUiState(
            registration = PairingRegistrationUiState(
                isRegistering = true,
                status = "等待 Mac 确认中...",
            ),
        ).applyConfigProjection(
            appConfig(
                macDisplayName = "Studio",
                macReachabilityStatus = MacReachabilityStatus.Reachable,
            ).toPairingConfigProjection()
        )

        assertEquals("等待 Mac 确认中...", next.registration.status)
    }

    @Test
    fun unpairedConfigKeepsExistingRegistrationStatus() {
        val next = PairingUiState(
            registration = PairingRegistrationUiState(status = "配置已保存"),
        ).applyConfigProjection(
            appConfig(
                deviceToken = null,
                macDeviceId = null,
                macDisplayName = null,
                macReachabilityStatus = MacReachabilityStatus.Unknown,
            ).toPairingConfigProjection()
        )

        assertEquals("", next.deviceToken)
        assertEquals("", next.macDeviceId)
        assertEquals("", next.macDisplayName)
        assertEquals("配置已保存", next.registration.status)
    }

    @Test
    fun outboundFileStateComesFromConfigWithoutDroppingActiveSharedTransfer() {
        val pending = listOf(
            MacOutboundFileUi(
                id = "out-1",
                fileName = "note.txt",
                size = 42,
                mimeType = "text/plain",
                createdAt = 123L,
            )
        )
        val next = PairingUiState(
            fileTransfer = FileTransferUiState(
                sharedFileTransfer = sharedFileTransfer(targetName = "旧 Mac"),
            ),
        ).applyConfigProjection(
            appConfig(
                pendingMacOutboundFiles = pending,
                isCheckingMacOutboundFiles = true,
                isReceivingMacOutboundFile = true,
                macOutboundStatus = "正在接收 1 项",
            ).toPairingConfigProjection()
        )

        assertEquals(pending, next.fileTransfer.pendingMacOutboundFiles)
        assertEquals(true, next.fileTransfer.isCheckingMacOutboundFiles)
        assertEquals(true, next.fileTransfer.isReceivingMacOutboundFile)
        assertEquals("正在接收 1 项", next.fileTransfer.macOutboundStatus)
        assertEquals("Mac Studio", next.fileTransfer.sharedFileTransfer?.targetName)
    }

    @Test
    fun unreachableStatusUsesConfigMessageWhenAvailable() {
        val next = PairingUiState().applyConfigProjection(
            appConfig(
                macReachabilityStatus = MacReachabilityStatus.Unreachable,
                macReachabilityMessage = "无法访问局域网",
            ).toPairingConfigProjection()
        )

        assertEquals("无法访问局域网", next.registration.status)
    }

    @Test
    fun configProjectionKeepsSystemReliabilityRuntimeState() {
        val systemReliability = SystemReliabilityUiState(
            notificationAccessEnabled = true,
            postNotificationsGranted = false,
            batteryOptimizationIgnored = false,
        )

        val next = PairingUiState(
            systemReliability = systemReliability,
        ).applyConfigProjection(
            appConfig().toPairingConfigProjection()
        )

        assertEquals(systemReliability, next.systemReliability)
    }

    @Test
    fun configProjectionCarriesLatestNotificationSkipDiagnostic() {
        val diagnostic = NotificationRelaySkipDiagnostic(
            packageName = "com.android.mms",
            reason = "NoExecutableRelayAction",
            titleLength = 4,
            textLength = 0,
            decisionTextLength = 4,
            hasVerificationKeyword = true,
            hasCodeToken = false,
            isOngoing = false,
            category = null,
            recordedAt = 123L,
        )

        val next = PairingUiState().applyConfigProjection(
            appConfig(latestNotificationSkipDiagnostic = diagnostic).toPairingConfigProjection()
        )

        assertEquals(diagnostic, next.latestNotificationSkipDiagnostic)
    }

    @Test
    fun configProjectionKeepsDiscoveryRuntimeState() {
        val discovery = DiscoveryUiState(
            discoveredDevices = listOf(
                DiscoveredMacDeviceUi(
                    serviceName = "Mac Studio",
                    macDeviceId = "mac-id",
                    macDisplayName = "Mac Studio",
                    host = "192.168.1.2",
                    port = 38471,
                    isPaired = true,
                    isCurrentTarget = true,
                    status = "已配对，可自动连接",
                )
            ),
            isDiscovering = true,
            status = "正在查找附近的 Mac...",
        )

        val next = PairingUiState(
            discovery = discovery,
        ).applyConfigProjection(
            appConfig().toPairingConfigProjection()
        )

        assertEquals(discovery, next.discovery)
    }

    private fun appConfig(
        deviceToken: String? = "device-token",
        macDeviceId: String? = "mac-id",
        macDisplayName: String? = "Mac Studio",
        relayEnabled: Boolean = true,
        macReachabilityStatus: MacReachabilityStatus = MacReachabilityStatus.Reachable,
        macReachabilityMessage: String? = null,
        pendingMacOutboundFiles: List<MacOutboundFileUi> = emptyList(),
        isCheckingMacOutboundFiles: Boolean = false,
        isReceivingMacOutboundFile: Boolean = false,
        macOutboundStatus: String? = null,
        latestNotificationSkipDiagnostic: NotificationRelaySkipDiagnostic? = null,
    ): AppConfig {
        return AppConfig(
            deviceId = "device-id",
            deviceDisplayName = "Android",
            host = "192.168.1.2",
            port = 38471,
            pairingToken = "pairing-token",
            deviceToken = deviceToken,
            macDeviceId = macDeviceId,
            macDisplayName = macDisplayName,
            relayEnabled = relayEnabled,
            notificationServiceLastActiveAt = 100L,
            macReachabilityStatus = macReachabilityStatus,
            macReachabilityCheckedAt = 200L,
            macReachabilityMessage = macReachabilityMessage,
            pendingMacOutboundFiles = pendingMacOutboundFiles,
            isCheckingMacOutboundFiles = isCheckingMacOutboundFiles,
            isReceivingMacOutboundFile = isReceivingMacOutboundFile,
            macOutboundStatus = macOutboundStatus,
            latestNotificationSkipDiagnostic = latestNotificationSkipDiagnostic,
        )
    }

    private fun sharedFileTransfer(targetName: String?): SharedFileTransferUi {
        return SharedFileTransferUi(
            fileName = "note.txt",
            sizeLabel = "42 B",
            targetName = targetName,
            stage = SharedFileDeliveryStage.Sending,
            message = "发送中",
            transferId = "transfer-1",
        )
    }
}
