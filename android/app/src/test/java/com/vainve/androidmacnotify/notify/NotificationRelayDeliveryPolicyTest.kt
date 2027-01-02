package com.vainve.androidmacnotify.notify

import com.vainve.androidmacnotify.data.AppConfig
import com.vainve.androidmacnotify.data.MacReachabilityStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationRelayDeliveryPolicyTest {
    @Test
    fun deliversWhenPairedReachableOnLanAndFresh() {
        val now = 1_000_000L
        val decision = NotificationRelayDeliveryPolicy.evaluateLiveDelivery(
            config = pairedConfig(status = MacReachabilityStatus.Reachable),
            hasLocalNetworkRoute = true,
            postedAt = now - 5_000L,
            now = now,
        )

        assertEquals(NotificationLiveDeliveryDecision.DeliverNow, decision)
    }

    @Test
    fun skipsWhenAwayFromLocalNetwork() {
        val now = 1_000_000L
        val decision = NotificationRelayDeliveryPolicy.evaluateLiveDelivery(
            config = pairedConfig(status = MacReachabilityStatus.Reachable),
            hasLocalNetworkRoute = false,
            postedAt = now - 1_000L,
            now = now,
        )

        assertEquals(NotificationLiveDeliveryDecision.SkipMacUnavailable, decision)
    }

    @Test
    fun skipsWhenMacIsUnreachableEvenOnPublicWifi() {
        val now = 1_000_000L
        val decision = NotificationRelayDeliveryPolicy.evaluateLiveDelivery(
            config = pairedConfig(status = MacReachabilityStatus.Unreachable),
            hasLocalNetworkRoute = true,
            postedAt = now - 1_000L,
            now = now,
        )

        assertEquals(NotificationLiveDeliveryDecision.SkipMacUnavailable, decision)
    }

    @Test
    fun skipsWhenMacOrLocalRelayIsPausedOrAuthFailed() {
        val now = 1_000_000L
        for (status in listOf(
            MacReachabilityStatus.MacPaused,
            MacReachabilityStatus.Paused,
            MacReachabilityStatus.AuthFailed,
        )) {
            val decision = NotificationRelayDeliveryPolicy.evaluateLiveDelivery(
                config = pairedConfig(status = status),
                hasLocalNetworkRoute = true,
                postedAt = now - 1_000L,
                now = now,
            )
            assertEquals("Expected SkipMacUnavailable for $status", NotificationLiveDeliveryDecision.SkipMacUnavailable, decision)
        }
    }

    @Test
    fun skipsWhenNotificationIsOlderThanTtl() {
        val now = 1_000_000L
        val decision = NotificationRelayDeliveryPolicy.evaluateLiveDelivery(
            config = pairedConfig(status = MacReachabilityStatus.Reachable),
            hasLocalNetworkRoute = true,
            postedAt = now - NotificationRelayDeliveryPolicy.MAX_RELAY_AGE_MILLIS - 1L,
            now = now,
        )

        assertEquals(NotificationLiveDeliveryDecision.SkipExpired, decision)
    }

    @Test
    fun freshCheckAllowsBoundaryAndRejectsStaleEvents() {
        val now = 500_000L
        assertTrue(NotificationRelayDeliveryPolicy.isFresh(now - 90_000L, now))
        assertFalse(NotificationRelayDeliveryPolicy.isFresh(now - 90_001L, now))
        assertTrue(NotificationRelayDeliveryPolicy.shouldEnqueueAfterRetryableFailure(now - 30_000L, now))
        assertFalse(NotificationRelayDeliveryPolicy.shouldEnqueueAfterRetryableFailure(now - 120_000L, now))
    }

    private fun pairedConfig(status: MacReachabilityStatus): AppConfig {
        return AppConfig(
            deviceId = "android-test",
            deviceDisplayName = "OCE-AN10",
            host = "192.168.43.158",
            port = 38471,
            pairingToken = "",
            deviceToken = "dev_token",
            macDeviceId = "mac-1",
            macDisplayName = "MacBook Air",
            relayEnabled = true,
            notificationServiceLastActiveAt = 0L,
            macReachabilityStatus = status,
            macReachabilityCheckedAt = 0L,
            macReachabilityMessage = null,
        )
    }
}
