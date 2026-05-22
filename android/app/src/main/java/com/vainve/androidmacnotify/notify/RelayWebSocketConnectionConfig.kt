package com.vainve.androidmacnotify.notify

import com.vainve.androidmacnotify.data.MacReachabilityStatus
import com.vainve.androidmacnotify.network.localWebSocketUrl

internal data class RelayWebSocketConnectionConfig(
    val host: String,
    val port: Int,
    val deviceToken: String?,
    val relayEnabled: Boolean,
    val reachabilityStatus: MacReachabilityStatus,
    val tlsSha256Fingerprint: String?,
    val isWifi: Boolean,
    val currentSsid: String?,
    val pairedWifiSsid: String?,
) {
    fun shouldConnect(): Boolean {
        val baseCheck = relayEnabled &&
            host.isNotBlank() &&
            port != 0 &&
            !deviceToken.isNullOrBlank() &&
            reachabilityStatus != MacReachabilityStatus.AuthFailed

        if (!baseCheck) return false
        if (!isWifi) return false
        if (pairedWifiSsid != null && currentSsid != null && pairedWifiSsid != currentSsid) {
            return false
        }
        return true
    }

    fun webSocketUrl(): String {
        return localWebSocketUrl(host, port, "/api/v1/session/ws", tlsSha256Fingerprint)
    }
}
