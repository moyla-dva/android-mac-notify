package com.vainve.androidmacnotify.notify

import android.content.Context
import android.util.Log
import com.vainve.androidmacnotify.data.AppConfigStore
import com.vainve.androidmacnotify.network.LocalNetworkClientHelper
import com.vainve.androidmacnotify.ui.transfer.MacOutboundFileCoordinator
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import okhttp3.*

internal class RelayWebSocketService(
    private val context: Context,
    private val configStore: AppConfigStore,
    private val macOutboundFileCoordinator: MacOutboundFileCoordinator,
    private val scope: CoroutineScope,
) {
    private companion object {
        const val TAG = "RelayWebSocketService"
        const val MIN_BACKOFF_MS = 1000L
        const val MAX_BACKOFF_MS = 30000L
    }

    private var connectionJob: Job? = null
    private var configJob: Job? = null
    private var webSocket: WebSocket? = null
    private val networkCallback = RelayNetworkCallback(context)

    fun start() {
        if (configJob?.isActive == true) return
        networkCallback.register()
        configJob = scope.launch {
            combine(
                configStore.configFlow,
                networkCallback.networkStateFlow
            ) { config, networkState ->
                RelayWebSocketConnectionConfig(
                    host = config.host,
                    port = config.port,
                    deviceToken = config.deviceToken,
                    relayEnabled = config.relayEnabled,
                    reachabilityStatus = config.macReachabilityStatus,
                    tlsSha256Fingerprint = config.tlsSha256Fingerprint,
                    isWifi = networkState.isWifi,
                    currentSsid = networkState.wifiSsid,
                    pairedWifiSsid = config.pairedWifiSsid
                )
            }
            .distinctUntilChanged()
            .collectLatest { wsConfig ->
                stopActiveConnection()
                if (wsConfig.shouldConnect()) {
                    startConnectionLoop(wsConfig)
                }
            }
        }
    }

    fun stop() {
        configJob?.cancel()
        configJob = null
        stopActiveConnection()
        networkCallback.unregister()
    }

    private fun startConnectionLoop(wsConfig: RelayWebSocketConnectionConfig) {
        connectionJob = scope.launch(Dispatchers.IO) {
            var backoffMs = MIN_BACKOFF_MS
            while (isActive) {
                val client = LocalNetworkClientHelper.createPinnedWebSocketClient(wsConfig.tlsSha256Fingerprint)
                val url = wsConfig.webSocketUrl()
                Log.d(TAG, "Connecting to WebSocket: $url")

                val request = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer ${wsConfig.deviceToken}")
                    .build()

                val connectionLatch = CompletableDeferred<Unit>()

                val listener = object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        Log.i(TAG, "WebSocket connection opened successfully")
                        backoffMs = MIN_BACKOFF_MS
                        syncMacOutboundFiles()
                    }

                    override fun onMessage(webSocket: WebSocket, text: String) {
                        Log.d(TAG, "WebSocket text message received: $text")
                        if (RelayWebSocketEventCodec.shouldSyncOutbox(text)) {
                            Log.d(TAG, "WebSocket event: outbox_changed, triggering sync")
                            syncMacOutboundFiles()
                        }
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        Log.w(TAG, "WebSocket closed: $code / $reason")
                        connectionLatch.complete(Unit)
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        Log.w(TAG, "WebSocket failure: ${t.message}", t)
                        connectionLatch.complete(Unit)
                    }
                }

                webSocket = client.newWebSocket(request, listener)

                // Wait until the connection closes or is failed
                connectionLatch.await()

                if (!isActive) break

                Log.d(TAG, "Reconnecting WebSocket in ${backoffMs}ms")
                delay(backoffMs)
                backoffMs = (backoffMs * 2).coerceAtMost(MAX_BACKOFF_MS)
            }
        }
    }

    private fun stopActiveConnection() {
        webSocket?.close(1000, "Service stopped or configuration changed")
        webSocket = null
        connectionJob?.cancel()
        connectionJob = null
        Log.d(TAG, "Stopped active WebSocket connection")
    }

    private fun syncMacOutboundFiles() {
        scope.launch {
            macOutboundFileCoordinator.syncOnce(
                receiveAutomatically = true,
                showChecking = false,
                quietWhenUnavailable = true,
            )
        }
    }
}
