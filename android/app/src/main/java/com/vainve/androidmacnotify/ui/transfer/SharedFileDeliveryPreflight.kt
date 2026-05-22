package com.vainve.androidmacnotify.ui.transfer

import com.vainve.androidmacnotify.ui.PairingUiState
import com.vainve.androidmacnotify.ui.relayConnectionTargetOrNull

internal data class SharedFileDeliveryTarget(
    val host: String,
    val port: Int,
    val deviceToken: String,
    val deviceId: String,
)

internal sealed class SharedFileDeliveryPreflightResult {
    data class Ready(val target: SharedFileDeliveryTarget) : SharedFileDeliveryPreflightResult()
    data class Failed(
        val message: String,
        val canRetry: Boolean,
    ) : SharedFileDeliveryPreflightResult()
}

internal object SharedFileDeliveryPreflight {
    fun check(snapshot: PairingUiState): SharedFileDeliveryPreflightResult {
        val relayTarget = snapshot.relayConnectionTargetOrNull()
        return when {
            !snapshot.relayEnabled -> SharedFileDeliveryPreflightResult.Failed(
                message = "手机端已暂停接力，恢复后再投递文件",
                canRetry = true,
            )
            relayTarget == null -> {
                SharedFileDeliveryPreflightResult.Failed(
                    message = "请先连接并配对 Mac 后再投递文件",
                    canRetry = false,
                )
            }
            else -> SharedFileDeliveryPreflightResult.Ready(
                target = SharedFileDeliveryTarget(
                    host = relayTarget.host,
                    port = relayTarget.port,
                    deviceToken = relayTarget.deviceToken,
                    deviceId = relayTarget.deviceId,
                )
            )
        }
    }
}
