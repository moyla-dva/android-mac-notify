package com.vainve.androidmacnotify.data

data class AppConfig(
    val deviceId: String,
    val deviceDisplayName: String,
    val host: String,
    val port: Int,
    val pairingToken: String,
    val deviceToken: String?,
    val macDeviceId: String?,
    val macDisplayName: String?,
    val relayEnabled: Boolean,
    val notificationServiceLastActiveAt: Long,
    val macReachabilityStatus: MacReachabilityStatus,
    val macReachabilityCheckedAt: Long,
    val macReachabilityMessage: String?,
    val pendingMacOutboundFiles: List<MacOutboundFileUi> = emptyList(),
    val isCheckingMacOutboundFiles: Boolean = false,
    val isReceivingMacOutboundFile: Boolean = false,
    val macOutboundStatus: String? = null,
    val lastSavedMacOutboundFile: LastSavedMacOutboundFile? = null,
    val tlsSha256Fingerprint: String? = null,
    val pairedWifiSsid: String? = null,
    val latestNotificationSkipDiagnostic: NotificationRelaySkipDiagnostic? = null,
)

enum class MacReachabilityStatus {
    Unknown,
    Reachable,
    Unreachable,
    AuthFailed,
    Paused,
    MacPaused,
}

data class PendingNotificationEvent(
    val eventId: String,
    val deviceId: String,
    val appPackage: String,
    val appName: String,
    val title: String,
    val text: String,
    val decisionText: String? = null,
    val postedAt: Long,
    val notificationKey: String,
)

data class RelayActivityRecord(
    val eventId: String,
    val appPackage: String,
    val appName: String,
    val title: String,
    val text: String,
    val postedAt: Long,
    val relayedAt: Long,
)

data class NotificationRelaySkipDiagnostic(
    val packageName: String,
    val reason: String,
    val titleLength: Int,
    val textLength: Int,
    val decisionTextLength: Int,
    val hasVerificationKeyword: Boolean,
    val hasCodeToken: Boolean,
    val isOngoing: Boolean,
    val category: String?,
    val recordedAt: Long,
)

enum class SharedFileDeliveryRecordStatus {
    Success,
    Failed,
    Cancelled,
}

data class SharedFileDeliveryRecord(
    val recordId: String,
    val fileName: String,
    val fileCount: Int,
    val completedCount: Int,
    val totalBytes: Long?,
    val sourceUris: List<String> = emptyList(),
    val targetName: String?,
    val status: SharedFileDeliveryRecordStatus,
    val message: String,
    val canRetry: Boolean = true,
    val finishedAt: Long,
)

data class MacOutboundFileUi(
    val id: String,
    val fileName: String,
    val size: Long,
    val mimeType: String?,
    val createdAt: Long,
)

data class LastSavedMacOutboundFile(
    val fileName: String,
    val contentUri: String?,
    val mimeType: String?,
    val savedAt: Long,
    val savedCount: Int = 1,
)
