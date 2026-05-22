package com.vainve.androidmacnotify.notify

import com.vainve.androidmacnotify.data.MacReachabilityStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

class RelayWebSocketServiceTest {

    private fun createBaseConfig(
        host: String = "192.168.1.100",
        port: Int = 38471,
        deviceToken: String? = "valid-token",
        relayEnabled: Boolean = true,
        reachabilityStatus: MacReachabilityStatus = MacReachabilityStatus.Reachable,
        tlsSha256Fingerprint: String? = null,
        isWifi: Boolean = true,
        currentSsid: String? = "HomeWifi",
        pairedWifiSsid: String? = "HomeWifi"
    ): RelayWebSocketConnectionConfig {
        return RelayWebSocketConnectionConfig(
            host = host,
            port = port,
            deviceToken = deviceToken,
            relayEnabled = relayEnabled,
            reachabilityStatus = reachabilityStatus,
            tlsSha256Fingerprint = tlsSha256Fingerprint,
            isWifi = isWifi,
            currentSsid = currentSsid,
            pairedWifiSsid = pairedWifiSsid
        )
    }

    @Test
    fun shouldConnect_withValidConfig_returnsTrue() {
        val config = createBaseConfig()
        assertTrue(config.shouldConnect())
    }

    @Test
    fun shouldConnect_whenRelayDisabled_returnsFalse() {
        val config = createBaseConfig(relayEnabled = false)
        assertFalse(config.shouldConnect())
    }

    @Test
    fun shouldConnect_whenHostIsBlank_returnsFalse() {
        val config = createBaseConfig(host = "   ")
        assertFalse(config.shouldConnect())
    }

    @Test
    fun shouldConnect_whenPortIsZero_returnsFalse() {
        val config = createBaseConfig(port = 0)
        assertFalse(config.shouldConnect())
    }

    @Test
    fun shouldConnect_whenDeviceTokenIsNullOrEmpty_returnsFalse() {
        val configNull = createBaseConfig(deviceToken = null)
        val configEmpty = createBaseConfig(deviceToken = "")
        assertFalse(configNull.shouldConnect())
        assertFalse(configEmpty.shouldConnect())
    }

    @Test
    fun shouldConnect_whenMacReachabilityAuthFailed_returnsFalse() {
        val config = createBaseConfig(reachabilityStatus = MacReachabilityStatus.AuthFailed)
        assertFalse(config.shouldConnect())
    }

    @Test
    fun shouldConnect_whenNotOnWifi_returnsFalse() {
        val config = createBaseConfig(isWifi = false)
        assertFalse(config.shouldConnect())
    }

    @Test
    fun shouldConnect_whenSsidMismatch_returnsFalse() {
        val config = createBaseConfig(currentSsid = "OfficeWifi", pairedWifiSsid = "HomeWifi")
        assertFalse(config.shouldConnect())
    }

    @Test
    fun shouldConnect_whenPairedSsidIsNull_returnsTrueEvenIfCurrentSsidIsNull() {
        val config = createBaseConfig(currentSsid = null, pairedWifiSsid = null)
        assertTrue(config.shouldConnect())
    }

    @Test
    fun shouldConnect_whenPairedSsidIsNotNullButCurrentSsidIsNull_returnsTrueAsFallback() {
        // Safe fallback in case of location permissions not granted yet, so user is not blocked
        val config = createBaseConfig(currentSsid = null, pairedWifiSsid = "HomeWifi")
        assertTrue(config.shouldConnect())
    }

    @Test
    fun webSocketUrl_usesPlainSessionEndpointByDefault() {
        val config = createBaseConfig()
        assertEquals(
            "ws://192.168.1.100:38471/api/v1/session/ws",
            config.webSocketUrl()
        )
    }

    @Test
    fun webSocketUrl_usesPinnedSessionEndpointWhenFingerprintPresent() {
        val config = createBaseConfig(tlsSha256Fingerprint = "some-fingerprint")
        assertEquals(
            "wss://192.168.1.100:38471/api/v1/session/ws",
            config.webSocketUrl()
        )
    }

    @Test
    fun webSocketUrl_wrapsIpv6Host() {
        val config = createBaseConfig(host = "fe80::1%en0")
        assertEquals(
            "ws://[fe80::1%25en0]:38471/api/v1/session/ws",
            config.webSocketUrl()
        )
    }
}

@RunWith(RobolectricTestRunner::class)
class RelayWebSocketEventCodecTest {
    @Test
    fun shouldSyncOutbox_whenOutboxChangedEvent_returnsTrue() {
        assertTrue(RelayWebSocketEventCodec.shouldSyncOutbox("""{"event":"outbox_changed","data":""}"""))
    }

    @Test
    fun shouldSyncOutbox_whenUnknownEvent_returnsFalse() {
        assertFalse(RelayWebSocketEventCodec.shouldSyncOutbox("""{"event":"other","data":""}"""))
    }

    @Test
    fun shouldSyncOutbox_whenMalformedJson_returnsFalse() {
        assertFalse(RelayWebSocketEventCodec.shouldSyncOutbox("not-json"))
    }

    @Test
    fun decode_preservesEventData() {
        val event = RelayWebSocketEventCodec.decode("""{"event":"outbox_changed","data":"abc"}""")

        assertEquals(RelayWebSocketEvent("outbox_changed", "abc"), event)
    }
}
