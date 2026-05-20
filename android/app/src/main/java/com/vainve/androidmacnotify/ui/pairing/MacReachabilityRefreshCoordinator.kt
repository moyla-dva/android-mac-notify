package com.vainve.androidmacnotify.ui.pairing

import com.vainve.androidmacnotify.data.AppConfigStore
import com.vainve.androidmacnotify.data.MacReachabilityStatus
import com.vainve.androidmacnotify.network.HeartbeatRelayResponse
import com.vainve.androidmacnotify.network.RelayApi
import com.vainve.androidmacnotify.relay.MacReachabilityPolicy
import com.vainve.androidmacnotify.ui.PairingUiState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class MacReachabilityRefreshTarget(
    val host: String,
    val port: Int,
    val deviceToken: String,
    val deviceId: String,
    val macDisplayName: String,
) {
    val displayName: String
        get() = macDisplayName.ifBlank { "Mac" }
}

internal class MacReachabilityRefreshCoordinator(
    private val relayApi: RelayApi,
    private val configStore: AppConfigStore,
    private val scope: CoroutineScope,
    private val readState: () -> PairingUiState,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val minimumIntervalMillis: Long = REACHABILITY_REFRESH_MIN_INTERVAL_MILLIS,
    private val heartbeat: suspend (MacReachabilityRefreshTarget) -> Result<HeartbeatRelayResponse> = { target ->
        relayApi.sendHeartbeat(
            host = target.host,
            port = target.port,
            deviceToken = target.deviceToken,
            deviceId = target.deviceId,
            networkType = "foreground",
        )
    },
) {
    private var lastRefreshAt = 0L

    fun refresh(force: Boolean = false) {
        val now = nowMillis()
        if (!force && now - lastRefreshAt < minimumIntervalMillis) {
            return
        }
        lastRefreshAt = now

        scope.launch {
            val snapshot = readState()
            if (!snapshot.relayEnabled) return@launch
            if (snapshot.macReachabilityStatus == MacReachabilityStatus.AuthFailed) return@launch
            val target = snapshot.toReachabilityTargetOrNull() ?: return@launch

            val result = withContext(ioDispatcher) {
                heartbeat(target)
            }
            val update = result.fold(
                onSuccess = MacReachabilityPolicy::forHeartbeatSuccess,
                onFailure = { error ->
                    MacReachabilityPolicy.forRelayFailure(error, target.displayName)
                },
            )
            configStore.updateMacReachability(update.status, update.message)
        }
    }

    private fun PairingUiState.toReachabilityTargetOrNull(): MacReachabilityRefreshTarget? {
        val host = host.takeIf { it.isNotBlank() } ?: return null
        val port = port.toIntOrNull() ?: return null
        val deviceToken = deviceToken.takeIf { it.isNotBlank() } ?: return null
        val deviceId = deviceId.takeIf { it.isNotBlank() } ?: return null
        return MacReachabilityRefreshTarget(
            host = host,
            port = port,
            deviceToken = deviceToken,
            deviceId = deviceId,
            macDisplayName = macDisplayName,
        )
    }

    private companion object {
        const val REACHABILITY_REFRESH_MIN_INTERVAL_MILLIS = 5_000L
    }
}
