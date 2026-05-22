package com.vainve.androidmacnotify.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PairingUiStateTest {
    @Test
    fun relayConnectionTargetTrimsHostAndParsesPort() {
        val target = PairingUiState(
            host = " 192.168.1.20 ",
            port = "38471",
            deviceToken = "device-token",
            deviceId = "device-id",
        ).relayConnectionTargetOrNull()

        assertEquals("192.168.1.20", target?.host)
        assertEquals(38471, target?.port)
        assertEquals("device-token", target?.deviceToken)
        assertEquals("device-id", target?.deviceId)
    }

    @Test
    fun relayConnectionTargetRequiresCompleteConnectionFields() {
        assertNull(
            PairingUiState(
                host = "",
                port = "38471",
                deviceToken = "device-token",
                deviceId = "device-id",
            ).relayConnectionTargetOrNull()
        )
        assertNull(
            PairingUiState(
                host = "192.168.1.20",
                port = "not-a-port",
                deviceToken = "device-token",
                deviceId = "device-id",
            ).relayConnectionTargetOrNull()
        )
        assertNull(
            PairingUiState(
                host = "192.168.1.20",
                port = "38471",
                deviceToken = "",
                deviceId = "device-id",
            ).relayConnectionTargetOrNull()
        )
    }
}
