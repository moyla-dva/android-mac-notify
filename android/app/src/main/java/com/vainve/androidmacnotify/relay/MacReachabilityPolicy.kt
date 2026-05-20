package com.vainve.androidmacnotify.relay

import com.vainve.androidmacnotify.data.MacReachabilityStatus
import com.vainve.androidmacnotify.network.HeartbeatRelayResponse
import com.vainve.androidmacnotify.network.isMacReceiverPaused
import com.vainve.androidmacnotify.network.isPermanentRelayAuthFailure
import com.vainve.androidmacnotify.network.toRelayStatusMessage

internal data class MacReachabilityUpdate(
    val status: MacReachabilityStatus,
    val message: String? = null,
)

internal object MacReachabilityPolicy {
    private const val stalePairingMessage = "旧配对已失效，请重新连接 Mac"
    private const val macPausedMessage = "Mac 已暂停接收，重新开始后会继续接力"
    private const val localRelayPausedMessage = "接力已暂停"

    fun forLocalRelayPaused(): MacReachabilityUpdate {
        return MacReachabilityUpdate(
            status = MacReachabilityStatus.Paused,
            message = localRelayPausedMessage,
        )
    }

    fun forHeartbeatSuccess(response: HeartbeatRelayResponse): MacReachabilityUpdate {
        return when {
            !response.acceptsSession -> MacReachabilityUpdate(
                status = MacReachabilityStatus.AuthFailed,
                message = stalePairingMessage,
            )
            response.sessionState == "mac_paused" -> MacReachabilityUpdate(
                status = MacReachabilityStatus.MacPaused,
                message = macPausedMessage,
            )
            response.sessionState == "paused" -> forLocalRelayPaused()
            else -> MacReachabilityUpdate(status = MacReachabilityStatus.Reachable)
        }
    }

    fun forRelayFailure(error: Throwable, targetName: String): MacReachabilityUpdate {
        val status = when {
            error.isPermanentRelayAuthFailure() -> MacReachabilityStatus.AuthFailed
            error.isMacReceiverPaused() -> MacReachabilityStatus.MacPaused
            else -> MacReachabilityStatus.Unreachable
        }
        val message = when (status) {
            MacReachabilityStatus.AuthFailed -> stalePairingMessage
            MacReachabilityStatus.MacPaused -> macPausedMessage
            else -> error.toRelayStatusMessage("无法连接到 $targetName")
        }
        return MacReachabilityUpdate(status, message)
    }
}
