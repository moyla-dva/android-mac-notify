package com.vainve.androidmacnotify.notify

import com.vainve.androidmacnotify.network.localWebSocketUrl

internal data class RelayWebSocketConnectionConfig(
    val host: String,
    val port: Int,
    val deviceToken: String?,
    val relayEnabled: Boolean,
    val isAuthFailed: Boolean = false,
    val tlsSha256Fingerprint: String?,
    val isWifi: Boolean,
    val hasLocalNetworkRoute: Boolean = isWifi,
    val networkRouteKey: String = "",
) {
    fun shouldConnect(): Boolean {
        val baseCheck = relayEnabled &&
            host.isNotBlank() &&
            port != 0 &&
            !deviceToken.isNullOrBlank() &&
            !isAuthFailed

        if (!baseCheck) return false
        if (!isWifi && !hasLocalNetworkRoute) return false
        return true
    }

    fun webSocketUrl(): String {
        return localWebSocketUrl(host, port, "/api/v1/session/ws", tlsSha256Fingerprint)
    }
}
