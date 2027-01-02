package com.vainve.androidmacnotify.data

import android.content.Context
import android.provider.Settings
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.util.UUID
import com.vainve.androidmacnotify.notify.WifiHelper

private const val DATASTORE_NAME = "android_mac_notify_config"
private const val MAX_SHARED_FILE_DELIVERY_RECORDS = 10
private const val MAX_SUCCESS_SHARED_FILE_DELIVERY_RECORDS = 4
private const val MAX_RELAY_ACTIVITY_RECORDS = 20

private val Context.dataStore by preferencesDataStore(name = DATASTORE_NAME)

open class AppConfigStore(private val context: Context) {
    private val defaultDeviceId: String by lazy { buildStableDeviceId(context) }
    private val defaultDeviceDisplayName: String by lazy {
        android.os.Build.MODEL.orEmpty().ifBlank { "Android Device" }
    }

    private object Keys {
        val deviceId = stringPreferencesKey("device_id")
        val deviceDisplayName = stringPreferencesKey("device_display_name")
        val host = stringPreferencesKey("host")
        val port = intPreferencesKey("port")
        val pairingToken = stringPreferencesKey("pairing_token")
        val deviceToken = stringPreferencesKey("device_token")
        val macDeviceId = stringPreferencesKey("mac_device_id")
        val macDisplayName = stringPreferencesKey("mac_display_name")
        val relayEnabled = booleanPreferencesKey("relay_enabled")
        val notificationServiceLastActiveAt = longPreferencesKey("notification_service_last_active_at")
        val macReachabilityStatus = stringPreferencesKey("mac_reachability_status")
        val macReachabilityCheckedAt = longPreferencesKey("mac_reachability_checked_at")
        val macReachabilityMessage = stringPreferencesKey("mac_reachability_message")
        val pendingNotificationEvents = stringPreferencesKey("pending_notification_events")
        val relayActivityRecords = stringPreferencesKey("relay_activity_records")
        val sharedFileDeliveryRecords = stringPreferencesKey("shared_file_delivery_records")
        val pendingMacOutboundFiles = stringPreferencesKey("pending_mac_outbound_files")
        val isCheckingMacOutboundFiles = booleanPreferencesKey("is_checking_mac_outbound_files")
        val isReceivingMacOutboundFile = booleanPreferencesKey("is_receiving_mac_outbound_file")
        val macOutboundStatus = stringPreferencesKey("mac_outbound_status")
        val lastSavedMacOutboundFile = stringPreferencesKey("last_saved_mac_outbound_file")
        val tlsSha256Fingerprint = stringPreferencesKey("tls_sha256_fingerprint")
        val pairedWifiSsid = stringPreferencesKey("paired_wifi_ssid")
        val latestNotificationSkipDiagnostic = stringPreferencesKey("latest_notification_skip_diagnostic")
    }

    open val configFlow: Flow<AppConfig>
        get() = context.dataStore.data.map { preferences ->
            AppConfig(
                deviceId = preferences[Keys.deviceId] ?: defaultDeviceId,
                deviceDisplayName = preferences[Keys.deviceDisplayName] ?: defaultDeviceDisplayName,
                host = preferences[Keys.host] ?: "",
                port = preferences[Keys.port] ?: 38471,
                pairingToken = preferences[Keys.pairingToken] ?: "",
                deviceToken = preferences[Keys.deviceToken],
                macDeviceId = preferences[Keys.macDeviceId],
                macDisplayName = preferences[Keys.macDisplayName],
                relayEnabled = preferences[Keys.relayEnabled] ?: true,
                notificationServiceLastActiveAt = preferences[Keys.notificationServiceLastActiveAt] ?: 0L,
                macReachabilityStatus = AppConfigCodecs.decodeMacReachabilityStatus(preferences[Keys.macReachabilityStatus]),
                macReachabilityCheckedAt = preferences[Keys.macReachabilityCheckedAt] ?: 0L,
                macReachabilityMessage = preferences[Keys.macReachabilityMessage],
                pendingMacOutboundFiles = AppConfigCodecs.decodeMacOutboundFiles(preferences[Keys.pendingMacOutboundFiles]),
                isCheckingMacOutboundFiles = preferences[Keys.isCheckingMacOutboundFiles] ?: false,
                isReceivingMacOutboundFile = preferences[Keys.isReceivingMacOutboundFile] ?: false,
                macOutboundStatus = preferences[Keys.macOutboundStatus],
                lastSavedMacOutboundFile = AppConfigCodecs.decodeLastSavedMacOutboundFile(
                    preferences[Keys.lastSavedMacOutboundFile]
                ),
                tlsSha256Fingerprint = preferences[Keys.tlsSha256Fingerprint],
                pairedWifiSsid = preferences[Keys.pairedWifiSsid],
                latestNotificationSkipDiagnostic = AppConfigCodecs.decodeNotificationRelaySkipDiagnostic(
                    preferences[Keys.latestNotificationSkipDiagnostic]
                ),
            )
        }

    val sharedFileDeliveryRecordsFlow: Flow<List<SharedFileDeliveryRecord>>
        get() = context.dataStore.data.map { preferences ->
            AppConfigCodecs.trimSharedFileDeliveryRecords(
                records = AppConfigCodecs.decodeSharedFileDeliveryRecords(preferences[Keys.sharedFileDeliveryRecords].orEmpty()),
                maxSize = MAX_SHARED_FILE_DELIVERY_RECORDS,
                maxSuccessSize = MAX_SUCCESS_SHARED_FILE_DELIVERY_RECORDS,
            )
        }

    val relayActivityRecordsFlow: Flow<List<RelayActivityRecord>>
        get() = context.dataStore.data.map { preferences ->
            AppConfigCodecs.decodeRelayActivityRecords(preferences[Keys.relayActivityRecords].orEmpty())
                .sortedByDescending { it.relayedAt }
                .take(MAX_RELAY_ACTIVITY_RECORDS)
        }

    suspend fun initializeIfNeeded() {
        context.dataStore.edit { preferences ->
            if (preferences[Keys.deviceId] == null) {
                preferences[Keys.deviceId] = defaultDeviceId
            }
            if (preferences[Keys.deviceDisplayName] == null) {
                preferences[Keys.deviceDisplayName] = defaultDeviceDisplayName
            }
            if (preferences[Keys.port] == null) {
                preferences[Keys.port] = 38471
            }
            // Clear transient transfer flags on process/service start so killed downloads never wedge sync
            preferences[Keys.isCheckingMacOutboundFiles] = false
            preferences[Keys.isReceivingMacOutboundFile] = false
        }
    }

    suspend fun updateConnectionFields(
        host: String,
        port: Int,
        pairingToken: String,
        deviceDisplayName: String,
        tlsSha256Fingerprint: String? = null,
        clearTlsSha256Fingerprint: Boolean = false,
    ) {
        context.dataStore.edit { preferences ->
            val normalizedFingerprint = tlsSha256Fingerprint?.takeIf { it.isNotBlank() }
            preferences[Keys.host] = host.trim()
            preferences[Keys.port] = port
            preferences[Keys.pairingToken] = pairingToken.trim()
            preferences[Keys.deviceDisplayName] = deviceDisplayName.trim()
            if (normalizedFingerprint != null) {
                preferences[Keys.tlsSha256Fingerprint] = normalizedFingerprint
            } else if (clearTlsSha256Fingerprint) {
                preferences.remove(Keys.tlsSha256Fingerprint)
            }
        }
    }

    open suspend fun updateDiscoveredMacEndpoint(
        host: String,
        port: Int,
        macDisplayName: String? = null,
        tlsSha256Fingerprint: String? = null,
        clearTlsSha256Fingerprint: Boolean = false,
    ) {
        val trimmedHost = host.trim()
        if (trimmedHost.isBlank() || port <= 0) return

        context.dataStore.edit { preferences ->
            val normalizedFingerprint = tlsSha256Fingerprint?.takeIf { it.isNotBlank() }
            preferences[Keys.host] = trimmedHost
            preferences[Keys.port] = port
            macDisplayName?.trim()?.takeIf { it.isNotBlank() }?.let {
                preferences[Keys.macDisplayName] = it
            }
            if (normalizedFingerprint != null) {
                preferences[Keys.tlsSha256Fingerprint] = normalizedFingerprint
            } else if (clearTlsSha256Fingerprint) {
                preferences.remove(Keys.tlsSha256Fingerprint)
            }
        }
    }

    suspend fun saveRegistration(
        deviceToken: String,
        macDeviceId: String,
        macDisplayName: String,
        tlsSha256Fingerprint: String? = null,
    ) {
        val currentSsid = WifiHelper.getCurrentWifiSsid(context)
        context.dataStore.edit { preferences ->
            val normalizedFingerprint = tlsSha256Fingerprint?.takeIf { it.isNotBlank() }
            preferences[Keys.deviceToken] = deviceToken
            preferences[Keys.macDeviceId] = macDeviceId
            preferences[Keys.macDisplayName] = macDisplayName
            preferences[Keys.relayEnabled] = true
            preferences[Keys.macReachabilityStatus] = MacReachabilityStatus.Reachable.name
            preferences[Keys.macReachabilityCheckedAt] = System.currentTimeMillis()
            preferences.remove(Keys.macReachabilityMessage)
            if (normalizedFingerprint != null) {
                preferences[Keys.tlsSha256Fingerprint] = normalizedFingerprint
            } else {
                preferences.remove(Keys.tlsSha256Fingerprint)
            }
            if (currentSsid != null) {
                preferences[Keys.pairedWifiSsid] = currentSsid
            } else {
                preferences.remove(Keys.pairedWifiSsid)
            }
        }
    }

    suspend fun setRelayEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[Keys.relayEnabled] = enabled
            preferences[Keys.macReachabilityStatus] = if (enabled) {
                MacReachabilityStatus.Unknown.name
            } else {
                MacReachabilityStatus.Paused.name
            }
            preferences[Keys.macReachabilityCheckedAt] = System.currentTimeMillis()
            if (enabled) {
                preferences.remove(Keys.macReachabilityMessage)
            } else {
                preferences[Keys.macReachabilityMessage] = "接力已暂停"
            }
        }
    }

    open suspend fun updateMacReachability(
        status: MacReachabilityStatus,
        message: String? = null,
        checkedAt: Long = System.currentTimeMillis(),
    ) {
        context.dataStore.edit { preferences ->
            preferences[Keys.macReachabilityStatus] = status.name
            preferences[Keys.macReachabilityCheckedAt] = checkedAt
            if (message.isNullOrBlank()) {
                preferences.remove(Keys.macReachabilityMessage)
            } else {
                preferences[Keys.macReachabilityMessage] = message
            }
        }
    }

    suspend fun recordNotificationServiceActive(activeAt: Long = System.currentTimeMillis()) {
        context.dataStore.edit { preferences ->
            preferences[Keys.notificationServiceLastActiveAt] = activeAt
        }
    }

    suspend fun forgetMacRegistration() {
        context.dataStore.edit { preferences ->
            preferences.remove(Keys.host)
            preferences[Keys.port] = 38471
            preferences.remove(Keys.deviceToken)
            preferences.remove(Keys.macDeviceId)
            preferences.remove(Keys.macDisplayName)
            preferences[Keys.relayEnabled] = true
            preferences.remove(Keys.macReachabilityStatus)
            preferences.remove(Keys.macReachabilityCheckedAt)
            preferences.remove(Keys.macReachabilityMessage)
            preferences.remove(Keys.tlsSha256Fingerprint)
            preferences.remove(Keys.pairedWifiSsid)
            preferences[Keys.isCheckingMacOutboundFiles] = false
            preferences[Keys.isReceivingMacOutboundFile] = false
            preferences.remove(Keys.pendingMacOutboundFiles)
            preferences.remove(Keys.macOutboundStatus)
            preferences.remove(Keys.lastSavedMacOutboundFile)
        }
    }

    suspend fun pendingNotificationEvents(): List<PendingNotificationEvent> {
        val preferences = context.dataStore.data.first()
        return AppConfigCodecs.decodePendingNotificationEvents(preferences[Keys.pendingNotificationEvents].orEmpty())
    }

    suspend fun enqueuePendingNotification(
        event: PendingNotificationEvent,
        maxSize: Int = 50,
    ) {
        context.dataStore.edit { preferences ->
            val current = AppConfigCodecs.decodePendingNotificationEvents(preferences[Keys.pendingNotificationEvents].orEmpty())
            val next = (current.filterNot { it.eventId == event.eventId } + event).takeLast(maxSize)
            preferences[Keys.pendingNotificationEvents] = AppConfigCodecs.encodePendingNotificationEvents(next)
        }
    }

    suspend fun removePendingNotification(eventId: String) {
        context.dataStore.edit { preferences ->
            val current = AppConfigCodecs.decodePendingNotificationEvents(preferences[Keys.pendingNotificationEvents].orEmpty())
            val next = current.filterNot { it.eventId == eventId }
            if (next.isEmpty()) {
                preferences.remove(Keys.pendingNotificationEvents)
            } else {
                preferences[Keys.pendingNotificationEvents] = AppConfigCodecs.encodePendingNotificationEvents(next)
            }
        }
    }

    suspend fun pruneExpiredPendingNotifications(cutoffPostedAt: Long) {
        context.dataStore.edit { preferences ->
            val current = AppConfigCodecs.decodePendingNotificationEvents(preferences[Keys.pendingNotificationEvents].orEmpty())
            if (current.isEmpty()) return@edit
            val next = current.filter { event ->
                event.postedAt <= 0L || event.postedAt >= cutoffPostedAt
            }
            if (next.size == current.size) return@edit
            if (next.isEmpty()) {
                preferences.remove(Keys.pendingNotificationEvents)
            } else {
                preferences[Keys.pendingNotificationEvents] = AppConfigCodecs.encodePendingNotificationEvents(next)
            }
        }
    }

    suspend fun recordRelayActivity(
        record: RelayActivityRecord,
        maxSize: Int = MAX_RELAY_ACTIVITY_RECORDS,
    ) {
        context.dataStore.edit { preferences ->
            val current = AppConfigCodecs.decodeRelayActivityRecords(preferences[Keys.relayActivityRecords].orEmpty())
            val next = (listOf(record) + current.filterNot { it.eventId == record.eventId })
                .sortedByDescending { it.relayedAt }
                .take(maxSize.coerceAtLeast(1))
            preferences[Keys.relayActivityRecords] = AppConfigCodecs.encodeRelayActivityRecords(next)
        }
    }

    suspend fun recordNotificationRelaySkipDiagnostic(diagnostic: NotificationRelaySkipDiagnostic) {
        context.dataStore.edit { preferences ->
            preferences[Keys.latestNotificationSkipDiagnostic] =
                AppConfigCodecs.encodeNotificationRelaySkipDiagnostic(diagnostic)
        }
    }

    suspend fun recordSharedFileDelivery(
        record: SharedFileDeliveryRecord,
        maxSize: Int = MAX_SHARED_FILE_DELIVERY_RECORDS,
        maxSuccessSize: Int = MAX_SUCCESS_SHARED_FILE_DELIVERY_RECORDS,
    ) {
        context.dataStore.edit { preferences ->
            val current = AppConfigCodecs.decodeSharedFileDeliveryRecords(preferences[Keys.sharedFileDeliveryRecords].orEmpty())
            val next = AppConfigCodecs.nextSharedFileDeliveryRecords(
                current = current,
                record = record,
                maxSize = maxSize,
                maxSuccessSize = maxSuccessSize,
            )
            preferences[Keys.sharedFileDeliveryRecords] = AppConfigCodecs.encodeSharedFileDeliveryRecords(next)
        }
    }

    suspend fun clearSharedFileDeliveryRecords() {
        context.dataStore.edit { preferences ->
            preferences.remove(Keys.sharedFileDeliveryRecords)
        }
    }

    suspend fun removeSharedFileDeliveryRecord(recordId: String) {
        val trimmedRecordId = recordId.trim()
        if (trimmedRecordId.isBlank()) return

        context.dataStore.edit { preferences ->
            val current = AppConfigCodecs.decodeSharedFileDeliveryRecords(
                preferences[Keys.sharedFileDeliveryRecords].orEmpty()
            )
            val next = current.filterNot { it.recordId == trimmedRecordId }
            if (next.isEmpty()) {
                preferences.remove(Keys.sharedFileDeliveryRecords)
            } else {
                preferences[Keys.sharedFileDeliveryRecords] = AppConfigCodecs.encodeSharedFileDeliveryRecords(next)
            }
        }
    }

    open suspend fun updateMacOutboundFileTransferState(
        pendingFiles: List<MacOutboundFileUi>? = null,
        isChecking: Boolean? = null,
        isReceiving: Boolean? = null,
        status: String? = null,
        clearStatus: Boolean = false,
        lastSavedFile: LastSavedMacOutboundFile? = null,
    ) {
        context.dataStore.edit { preferences ->
            pendingFiles?.let {
                preferences[Keys.pendingMacOutboundFiles] = AppConfigCodecs.encodeMacOutboundFiles(it)
            }
            isChecking?.let {
                preferences[Keys.isCheckingMacOutboundFiles] = it
            }
            isReceiving?.let {
                preferences[Keys.isReceivingMacOutboundFile] = it
            }
            if (clearStatus) {
                preferences.remove(Keys.macOutboundStatus)
                preferences.remove(Keys.lastSavedMacOutboundFile)
            } else if (status != null) {
                preferences[Keys.macOutboundStatus] = status
            }
            if (!clearStatus && lastSavedFile != null) {
                preferences[Keys.lastSavedMacOutboundFile] =
                    AppConfigCodecs.encodeLastSavedMacOutboundFile(lastSavedFile)
            }
        }
    }

}

private fun buildStableDeviceId(context: Context): String {
    val androidId = runCatching {
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
    }.getOrNull()?.takeIf { it.isNotBlank() && it != "9774d56d682e549c" }
    val seed = androidId ?: UUID.randomUUID().toString()
    val packageName = runCatching { context.packageName }.getOrDefault("unknown")
    val digest = MessageDigest.getInstance("SHA-256")
        .digest("$packageName|$seed".toByteArray(Charsets.UTF_8))
        .joinToString(separator = "") { byte ->
            (byte.toInt() and 0xff).toString(16).padStart(2, '0')
        }
    return "android-${digest.take(12)}"
}
