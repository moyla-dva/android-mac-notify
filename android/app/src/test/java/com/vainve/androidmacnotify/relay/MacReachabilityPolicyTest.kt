package com.vainve.androidmacnotify.relay

import com.vainve.androidmacnotify.data.MacReachabilityStatus
import com.vainve.androidmacnotify.network.HeartbeatRelayResponse
import com.vainve.androidmacnotify.network.RelayApiException
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MacReachabilityPolicyTest {
    @Test
    fun localRelayPausedUsesStablePausedMessage() {
        val update = MacReachabilityPolicy.forLocalRelayPaused()

        assertEquals(MacReachabilityStatus.Paused, update.status)
        assertEquals("接力已暂停", update.message)
    }

    @Test
    fun unpairedHeartbeatMarksRegistrationFailed() {
        val update = MacReachabilityPolicy.forHeartbeatSuccess(
            heartbeatResponse(ok = true, sessionState = "unpaired"),
        )

        assertEquals(MacReachabilityStatus.AuthFailed, update.status)
        assertEquals("旧配对已失效，请重新连接 Mac", update.message)
    }

    @Test
    fun macPausedHeartbeatKeepsMacPausedStatus() {
        val update = MacReachabilityPolicy.forHeartbeatSuccess(
            heartbeatResponse(ok = true, sessionState = "mac_paused"),
        )

        assertEquals(MacReachabilityStatus.MacPaused, update.status)
        assertEquals("Mac 已暂停接收，重新开始后会继续接力", update.message)
    }

    @Test
    fun pausedHeartbeatKeepsLocalRelayPausedStatus() {
        val update = MacReachabilityPolicy.forHeartbeatSuccess(
            heartbeatResponse(ok = true, sessionState = "paused"),
        )

        assertEquals(MacReachabilityStatus.Paused, update.status)
        assertEquals("接力已暂停", update.message)
    }

    @Test
    fun activeHeartbeatMarksMacReachable() {
        val update = MacReachabilityPolicy.forHeartbeatSuccess(
            heartbeatResponse(ok = true, sessionState = "active"),
        )

        assertEquals(MacReachabilityStatus.Reachable, update.status)
        assertNull(update.message)
    }

    @Test
    fun permanentAuthFailureMarksRegistrationFailed() {
        val update = MacReachabilityPolicy.forRelayFailure(
            error = relayError(statusCode = 401, code = "INVALID_DEVICE_TOKEN"),
            targetName = "Valnve 的 MacBook Air",
        )

        assertEquals(MacReachabilityStatus.AuthFailed, update.status)
        assertEquals("旧配对已失效，请重新连接 Mac", update.message)
    }

    @Test
    fun macReceiverPausedFailureKeepsMacPausedStatus() {
        val update = MacReachabilityPolicy.forRelayFailure(
            error = relayError(statusCode = 409, code = "MAC_RECEIVER_PAUSED"),
            targetName = "Valnve 的 MacBook Air",
        )

        assertEquals(MacReachabilityStatus.MacPaused, update.status)
        assertEquals("Mac 已暂停接收，重新开始后会继续接力", update.message)
    }

    @Test
    fun genericFailureMarksMacUnreachableWithTargetName() {
        val update = MacReachabilityPolicy.forRelayFailure(
            error = IOException(),
            targetName = "Valnve 的 MacBook Air",
        )

        assertEquals(MacReachabilityStatus.Unreachable, update.status)
        assertEquals("无法连接到 Valnve 的 MacBook Air", update.message)
    }

    @Test
    fun serverMessageIsPreservedForGenericRelayFailure() {
        val update = MacReachabilityPolicy.forRelayFailure(
            error = relayError(
                statusCode = 503,
                code = "SERVER_BUSY",
                serverMessage = "Mac 接收端暂时不可用",
            ),
            targetName = "Mac",
        )

        assertEquals(MacReachabilityStatus.Unreachable, update.status)
        assertEquals("Mac 接收端暂时不可用", update.message)
    }

    private fun heartbeatResponse(
        ok: Boolean,
        sessionState: String,
    ): HeartbeatRelayResponse {
        return HeartbeatRelayResponse(
            ok = ok,
            serverTime = 1_700_000_000_000L,
            sessionState = sessionState,
        )
    }

    private fun relayError(
        statusCode: Int,
        code: String,
        serverMessage: String? = null,
    ): RelayApiException {
        return RelayApiException(
            statusCode = statusCode,
            code = code,
            serverMessage = serverMessage,
            retryable = true,
            operation = "Heartbeat",
            responseBody = "",
        )
    }
}
