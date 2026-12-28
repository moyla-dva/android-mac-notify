package com.vainve.androidmacnotify.notify

import android.content.Context
import android.util.Log
import com.vainve.androidmacnotify.data.AppConfigStore
import com.vainve.androidmacnotify.data.MacReachabilityStatus
import com.vainve.androidmacnotify.network.LocalLanInterfaceFilter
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
    private val sharedNetworkCallback: RelayNetworkCallback? = null,
) {
    private companion object {
        const val TAG = "RelayWebSocketService"
        const val MIN_BACKOFF_MS = 1000L
        const val MAX_BACKOFF_MS = 30000L
    }

    private var connectionJob: Job? = null
    private var configJob: Job? = null
    @Volatile
    private var webSocket: WebSocket? = null
    private val ownedNetworkCallback: RelayNetworkCallback? = if (sharedNetworkCallback == null) {
        RelayNetworkCallback(context)
    } else {
        null
    }
    private val networkCallback: RelayNetworkCallback
        get() = sharedNetworkCallback ?: ownedNetworkCallback!!

    fun start() {
        if (configJob?.isActive == true) return
        ownedNetworkCallback?.register()
        configJob = scope.launch {
            combine(
                configStore.configFlow,
                networkCallback.networkStateFlow
            ) { config, networkState ->
                val reachableOverPrivateLan = config.macReachabilityStatus == MacReachabilityStatus.Reachable &&
                    LocalLanInterfaceFilter.isPrivateLanIpv4(config.host)
                RelayWebSocketConnectionConfig(
                    host = config.host,
                    port = config.port,
                    deviceToken = config.deviceToken,
                    relayEnabled = config.relayEnabled,
                    isAuthFailed = config.macReachabilityStatus == MacReachabilityStatus.AuthFailed,
                    tlsSha256Fingerprint = config.tlsSha256Fingerprint,
                    isWifi = networkState.isWifi,
                    hasLocalNetworkRoute = networkState.hasLocalNetworkRoute || reachableOverPrivateLan,
                    networkRouteKey = networkState.routeKey,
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
        ownedNetworkCallback?.unregister()
    }

    private fun startConnectionLoop(wsConfig: RelayWebSocketConnectionConfig) {
        connectionJob = scope.launch(Dispatchers.IO) {
            val client = LocalNetworkClientHelper.createPinnedWebSocketClient(wsConfig.tlsSha256Fingerprint)
            var backoffMs = MIN_BACKOFF_MS
            var currentSocket: WebSocket? = null
            try {
                while (isActive) {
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
                            val decoded = RelayWebSocketEventCodec.decode(text)
                            Log.d(TAG, "WebSocket event received: ${decoded?.event ?: "unknown"} (${text.length} chars)")
                            if (decoded?.event == RelayWebSocketEventCodec.OUTBOX_CHANGED) {
                                syncMacOutboundFiles()
                            } else {
                                RelayWebSocketEventCodec.extractSharedText(text)?.let { sharedText ->
                                    MacReceivedItemNotifier.notifySharedTextReceived(context, sharedText)
                                }
                            }
                        }

                        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                            Log.w(TAG, "WebSocket closed: $code / $reason")
                            connectionLatch.complete(Unit)
                        }

                        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                            Log.w(TAG, "WebSocket failure: ${t.message}")
                            connectionLatch.complete(Unit)
                        }
                    }

                    currentSocket = client.newWebSocket(request, listener)
                    webSocket = currentSocket

                    // Wait until the connection closes or is failed
                    connectionLatch.await()

                    if (!isActive) break

                    Log.d(TAG, "Reconnecting WebSocket in ${backoffMs}ms")
                    delay(backoffMs)
                    backoffMs = (backoffMs * 2).coerceAtMost(MAX_BACKOFF_MS)
                }
            } finally {
                currentSocket?.cancel()
                if (webSocket === currentSocket) {
                    webSocket = null
                }
                client.dispatcher.executorService.shutdown()
                client.connectionPool.evictAll()
            }
        }
    }

    private fun stopActiveConnection() {
        webSocket?.cancel()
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
