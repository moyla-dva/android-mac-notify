package com.vainve.androidmacnotify.network

import org.junit.Assert.assertEquals
import org.junit.Test

class NetworkUrlTest {
    @Test
    fun localHttpUrl_usesHttpWhenFingerprintIsMissing() {
        assertEquals(
            "http://192.168.1.100:38471/api/v1/discovery",
            localHttpUrl(
                host = "192.168.1.100",
                port = 38471,
                path = "/api/v1/discovery",
                tlsSha256Fingerprint = null,
            ),
        )
    }

    @Test
    fun localHttpUrl_usesHttpsWhenFingerprintIsPresent() {
        assertEquals(
            "https://192.168.1.100:38471/api/v1/discovery",
            localHttpUrl(
                host = "192.168.1.100",
                port = 38471,
                path = "/api/v1/discovery",
                tlsSha256Fingerprint = "abc123",
            ),
        )
    }

    @Test
    fun localWebSocketUrl_usesWsWhenFingerprintIsBlank() {
        assertEquals(
            "ws://192.168.1.100:38471/api/v1/session/ws",
            localWebSocketUrl(
                host = "192.168.1.100",
                port = 38471,
                path = "api/v1/session/ws",
                tlsSha256Fingerprint = "   ",
            ),
        )
    }

    @Test
    fun localWebSocketUrl_wrapsIpv6Host() {
        assertEquals(
            "wss://[fe80::1%25en0]:38471/api/v1/session/ws",
            localWebSocketUrl(
                host = "fe80::1%en0",
                port = 38471,
                path = "/api/v1/session/ws",
                tlsSha256Fingerprint = "abc123",
            ),
        )
    }
}
