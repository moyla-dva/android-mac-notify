package com.vainve.androidmacnotify.notify

import com.vainve.androidmacnotify.network.LocalLanInterfaceFilter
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
        isAuthFailed: Boolean = false,
        tlsSha256Fingerprint: String? = null,
        isWifi: Boolean = true,
        hasLocalNetworkRoute: Boolean = isWifi,
    ): RelayWebSocketConnectionConfig {
        return RelayWebSocketConnectionConfig(
            host = host,
            port = port,
            deviceToken = deviceToken,
            relayEnabled = relayEnabled,
            isAuthFailed = isAuthFailed,
            tlsSha256Fingerprint = tlsSha256Fingerprint,
            isWifi = isWifi,
            hasLocalNetworkRoute = hasLocalNetworkRoute,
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
        val config = createBaseConfig(isAuthFailed = true)
        assertFalse(config.shouldConnect())
    }

    @Test
    fun shouldConnect_whenNotOnWifiAndNoLocalRoute_returnsFalse() {
        val config = createBaseConfig(isWifi = false, hasLocalNetworkRoute = false)
        assertFalse(config.shouldConnect())
    }

    @Test
    fun shouldConnect_whenHotspotLocalRouteAvailableWithoutWifi_returnsTrue() {
        val config = createBaseConfig(
            isWifi = false,
            hasLocalNetworkRoute = true,
        )
        assertTrue(config.shouldConnect())
    }

    @Test
    fun localLanInterfaceFilter_allowsWifiAndOemHotspotAndRejectsCellularAndVpn() {
        assertTrue(LocalLanInterfaceFilter.isAllowedLanInterfaceName("wlan0"))
        assertTrue(LocalLanInterfaceFilter.isAllowedLanInterfaceName("swlan0"))
        assertTrue(LocalLanInterfaceFilter.isAllowedLanInterfaceName("ap0"))
        assertTrue(LocalLanInterfaceFilter.isAllowedLanInterfaceName("softap0"))
        assertTrue(LocalLanInterfaceFilter.isAllowedLanInterfaceName("br0"))
        assertTrue(LocalLanInterfaceFilter.isAllowedLanInterfaceName("wl0.1"))
        assertTrue(LocalLanInterfaceFilter.isAllowedLanInterfaceName("hisi_ap0"))
        assertTrue(LocalLanInterfaceFilter.isAllowedLanInterfaceName("rndis0"))
        assertTrue(LocalLanInterfaceFilter.isAllowedLanInterfaceName("eth0"))

        assertFalse(LocalLanInterfaceFilter.isAllowedLanInterfaceName("rmnet_data0"))
        assertFalse(LocalLanInterfaceFilter.isAllowedLanInterfaceName("ccmni0"))
        assertFalse(LocalLanInterfaceFilter.isAllowedLanInterfaceName("seth_lte0"))
        assertFalse(LocalLanInterfaceFilter.isAllowedLanInterfaceName("pdp0"))
        assertFalse(LocalLanInterfaceFilter.isAllowedLanInterfaceName("tun0"))
        assertFalse(LocalLanInterfaceFilter.isAllowedLanInterfaceName("wg0"))
        assertFalse(LocalLanInterfaceFilter.isAllowedLanInterfaceName("ppp0"))
        assertFalse(LocalLanInterfaceFilter.isAllowedLanInterfaceName("lo"))

        assertTrue(LocalLanInterfaceFilter.isPrivateLanIpv4("192.168.43.158"))
        assertTrue(LocalLanInterfaceFilter.isPrivateLanIpv4("10.0.0.5"))
        assertTrue(LocalLanInterfaceFilter.isPrivateLanIpv4("172.20.10.2"))
        assertFalse(LocalLanInterfaceFilter.isPrivateLanIpv4("172.32.0.1"))
        assertFalse(LocalLanInterfaceFilter.isPrivateLanIpv4("8.8.8.8"))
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
    fun decode_preservesEventDataAndHandlesJsonNull() {
        val event = RelayWebSocketEventCodec.decode("""{"event":"outbox_changed","data":"abc"}""")
        assertEquals(RelayWebSocketEvent("outbox_changed", "abc"), event)

        val nullDataEvent = RelayWebSocketEventCodec.decode("""{"event":"shared_text","data":null}""")
        assertEquals(RelayWebSocketEvent("shared_text", null), nullDataEvent)
        assertEquals(null, RelayWebSocketEventCodec.extractSharedText("""{"event":"shared_text","data":null}"""))
    }

    @Test
    fun extractSharedText_returnsTrimmedPayloadForSharedTextEvent() {
        val payload = """{"event":"shared_text","data":"  https://example.com/demo  "}"""

        assertEquals("https://example.com/demo", RelayWebSocketEventCodec.extractSharedText(payload))
        assertEquals(null, RelayWebSocketEventCodec.extractSharedText("""{"event":"outbox_changed","data":"hi"}"""))
        assertEquals(null, RelayWebSocketEventCodec.extractSharedText("""{"event":"shared_text","data":"   "}"""))
    }

    @Test
    fun extractFirstUrl_handlesFullAndWwwLinks() {
        assertEquals(
            "https://www.xiaohongshu.com/explore/abc123",
            MacReceivedItemNotifier.extractFirstUrl("看看这篇笔记 https://www.xiaohongshu.com/explore/abc123，很有意思")
        )
        assertEquals(
            "https://www.apple.com",
            MacReceivedItemNotifier.extractFirstUrl("打开 www.apple.com。")
        )
        assertEquals(null, MacReceivedItemNotifier.extractFirstUrl("微信号: alice_dev"))
    }
}
