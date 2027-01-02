package com.vainve.androidmacnotify.notify

import com.vainve.androidmacnotify.data.AppConfig
import com.vainve.androidmacnotify.data.MacReachabilityStatus

internal enum class NotificationLiveDeliveryDecision {
    DeliverNow,
    SkipDisabledOrUnpaired,
    SkipMacUnavailable,
    SkipExpired,
}

/**
 * Prevents OTP notifications received away from the Mac (or on untrusted external networks)
 * from being blindly transmitted or queued for hours and replayed once the user returns home.
 */
internal object NotificationRelayDeliveryPolicy {
    const val MAX_RELAY_AGE_MILLIS = 90_000L

    fun evaluateLiveDelivery(
        config: AppConfig,
        hasLocalNetworkRoute: Boolean,
        postedAt: Long,
        now: Long,
    ): NotificationLiveDeliveryDecision {
        if (!config.relayEnabled || config.deviceToken.isNullOrBlank() || config.host.isBlank()) {
            return NotificationLiveDeliveryDecision.SkipDisabledOrUnpaired
        }
        if (!hasLocalNetworkRoute) {
            return NotificationLiveDeliveryDecision.SkipMacUnavailable
        }
        when (config.macReachabilityStatus) {
            MacReachabilityStatus.Reachable,
            MacReachabilityStatus.Unknown,
            -> Unit
            MacReachabilityStatus.Unreachable,
            MacReachabilityStatus.AuthFailed,
            MacReachabilityStatus.MacPaused,
            MacReachabilityStatus.Paused,
            -> return NotificationLiveDeliveryDecision.SkipMacUnavailable
        }
        if (!isFresh(postedAt = postedAt, now = now)) {
            return NotificationLiveDeliveryDecision.SkipExpired
        }
        return NotificationLiveDeliveryDecision.DeliverNow
    }

    fun isFresh(postedAt: Long, now: Long): Boolean {
        if (postedAt <= 0L) return true
        val ageMillis = now - postedAt
        return ageMillis <= MAX_RELAY_AGE_MILLIS
    }

    fun shouldEnqueueAfterRetryableFailure(postedAt: Long, now: Long): Boolean {
        return isFresh(postedAt = postedAt, now = now)
    }
}
