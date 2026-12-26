package com.vainve.androidmacnotify.notify

import com.vainve.androidmacnotify.data.AppConfig
import com.vainve.androidmacnotify.data.MacReachabilityStatus
import com.vainve.androidmacnotify.network.MacDiscoveryResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class RelayMacEndpointResolverTest {

    private fun pairedConfig(
        host: String = "192.168.43.158",
        port: Int = 38471,
        macDeviceId: String = "mac-123",
        macDisplayName: String = "My MacBook",
        deviceToken: String? = "token-abc",
        relayEnabled: Boolean = true,
        reachabilityStatus: MacReachabilityStatus = MacReachabilityStatus.Reachable,
        tlsSha256Fingerprint: String? = "aabbccdd",
    ): AppConfig {
        return AppConfig(
            deviceId = "android-1",
            deviceDisplayName = "OCE-AN10",
            host = host,
            port = port,
            pairingToken = "",
            deviceToken = deviceToken,
            macDeviceId = macDeviceId,
            macDisplayName = macDisplayName,
            relayEnabled = relayEnabled,
            notificationServiceLastActiveAt = 0L,
            macReachabilityStatus = reachabilityStatus,
            macReachabilityCheckedAt = 0L,
            macReachabilityMessage = null,
            tlsSha256Fingerprint = tlsSha256Fingerprint,
        )
    }

    private fun discoveredMac(
        macDeviceId: String = "mac-123",
        macDisplayName: String = "My MacBook",
        host: String = "192.168.1.105",
        port: Int = 38471,
        tlsSha256Fingerprint: String? = "aabbccdd",
    ): MacDiscoveryResult {
        return MacDiscoveryResult(
            serviceName = macDisplayName,
            macDeviceId = macDeviceId,
            macDisplayName = macDisplayName,
            host = host,
            port = port,
            protocolVersion = 1,
            serviceType = "_amnotify._tcp.",
            tlsSha256Fingerprint = tlsSha256Fingerprint,
        )
    }

    private class FakeDiscoveryRunner(
        private val onStartBehavior: (startIndex: Int, emit: (MacDiscoveryResult) -> Unit) -> Unit,
    ) : BackgroundMacDiscoveryRunner {
        val startCount = AtomicInteger(0)
        val stopCount = AtomicInteger(0)

        override fun start(onDevice: (MacDiscoveryResult) -> Unit): BackgroundDiscoveryHandle {
            val index = startCount.incrementAndGet()
            onStartBehavior(index, onDevice)
            return BackgroundDiscoveryHandle {
                stopCount.incrementAndGet()
            }
        }
    }

    @Test
    fun policy_rejectsSpoofedOrDowngradedTlsFingerprint() {
        val config = pairedConfig(tlsSha256Fingerprint = "aabbccdd")

        assertTrue(RelayMacEndpointMatchPolicy.isTrustedMatch(config, discoveredMac(tlsSha256Fingerprint = "AABBCCDD")))
        assertFalse(RelayMacEndpointMatchPolicy.isTrustedMatch(config, discoveredMac(tlsSha256Fingerprint = "11223344")))
        assertFalse(RelayMacEndpointMatchPolicy.isTrustedMatch(config, discoveredMac(tlsSha256Fingerprint = null)))
        assertFalse(RelayMacEndpointMatchPolicy.isTrustedMatch(config, discoveredMac(macDeviceId = "other-mac")))
    }

    @Test
    fun policy_detectsIpv4SubnetMatchAccurately() {
        assertTrue(RelayMacEndpointMatchPolicy.isHostOnLocalSubnet("192.168.1.105", listOf("192.168.1.42")))
        assertFalse(RelayMacEndpointMatchPolicy.isHostOnLocalSubnet("192.168.43.158", listOf("192.168.1.42")))
        assertFalse(RelayMacEndpointMatchPolicy.isHostOnLocalSubnet("", listOf("192.168.1.42")))
        assertFalse(RelayMacEndpointMatchPolicy.isHostOnLocalSubnet("192.168.1.105", emptyList()))
    }

    @Test
    fun networkSwitchFromHotspotToHomeWifi_updatesEndpointAndTriggersCallback() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            var config = pairedConfig(host = "192.168.43.158")
            val updatedHosts = CopyOnWriteArrayList<String>()
            val resolvedLatch = CountDownLatch(1)
            var resolvedConfig: AppConfig? = null

            val runner = FakeDiscoveryRunner { _, emit ->
                // First emit an untrusted device with wrong TLS fingerprint, then the real paired Mac
                emit(discoveredMac(host = "192.168.1.200", tlsSha256Fingerprint = "evil"))
                emit(discoveredMac(host = "192.168.1.105", tlsSha256Fingerprint = "aabbccdd"))
            }

            val resolver = RelayMacEndpointResolver(
                discoveryRunner = runner,
                scope = scope,
                currentConfig = { config },
                updateDiscoveredEndpoint = { host, port, displayName, fingerprint ->
                    updatedHosts.add(host)
                    config = config.copy(
                        host = host,
                        port = port,
                        macDisplayName = displayName ?: config.macDisplayName,
                        tlsSha256Fingerprint = fingerprint ?: config.tlsSha256Fingerprint,
                    )
                },
                onEndpointResolved = { updated ->
                    resolvedConfig = updated
                    resolvedLatch.countDown()
                },
                scanWindowMs = 1_000L,
                settleDelayMs = 0L,
            )

            resolver.onNetworkStateChanged(
                RelayNetworkCallback.NetworkState(
                    isWifi = true,
                    wifiSsid = "HomeWifi",
                    hasLocalNetworkRoute = true,
                    localIpv4Addresses = listOf("192.168.1.42"),
                )
            )

            assertTrue(resolvedLatch.await(3, TimeUnit.SECONDS))
            assertEquals(listOf("192.168.1.105"), updatedHosts)
            assertEquals("192.168.1.105", resolvedConfig?.host)
            assertTrue(runner.stopCount.get() >= 1)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun cellularWithoutLocalRoute_neverScansOnHeartbeatFailure() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val runner = FakeDiscoveryRunner { _, _ -> }
            val resolver = RelayMacEndpointResolver(
                discoveryRunner = runner,
                scope = scope,
                currentConfig = { pairedConfig() },
                updateDiscoveredEndpoint = { _, _, _, _ -> },
                onEndpointResolved = {},
                hasLiveLocalRoute = { false },
                scanWindowMs = 200L,
                settleDelayMs = 0L,
            )

            resolver.onNetworkStateChanged(
                RelayNetworkCallback.NetworkState(
                    isWifi = false,
                    wifiSsid = null,
                    hasLocalNetworkRoute = false,
                    localIpv4Addresses = emptyList(),
                )
            )
            resolver.onHeartbeatTemporarilyFailed()
            withTimeout(500L) {
                kotlinx.coroutines.delay(150L)
            }

            assertEquals(0, runner.startCount.get())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun emptyScanBacksOffOnSameWifiAndResetsWhenSwitchingToNewWifi() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            var nowMs = 100_000L
            val firstScanFinished = CountDownLatch(1)
            val secondScanStarted = CountDownLatch(1)
            val resolvedLatch = CountDownLatch(1)

            val runner = FakeDiscoveryRunner { startIndex, emit ->
                if (startIndex == 1) {
                    // Simulate café Wi-Fi: no Mac found
                    firstScanFinished.countDown()
                } else if (startIndex == 2) {
                    secondScanStarted.countDown()
                    emit(discoveredMac(host = "192.168.1.105"))
                }
            }

            val resolver = RelayMacEndpointResolver(
                discoveryRunner = runner,
                scope = scope,
                currentConfig = { pairedConfig(host = "192.168.43.158") },
                updateDiscoveredEndpoint = { _, _, _, _ -> },
                onEndpointResolved = { resolvedLatch.countDown() },
                clock = { nowMs },
                scanWindowMs = 80L,
                settleDelayMs = 0L,
            )

            // 1. Join Café Wi-Fi: triggers scan #1 which finds nothing
            resolver.onNetworkStateChanged(
                RelayNetworkCallback.NetworkState(
                    isWifi = true,
                    wifiSsid = "CafeWifi",
                    hasLocalNetworkRoute = true,
                    localIpv4Addresses = listOf("10.0.5.22"),
                )
            )
            assertTrue(firstScanFinished.await(2, TimeUnit.SECONDS))
            kotlinx.coroutines.delay(150L)

            // 2. Heartbeat fails 10s later on the same Café Wi-Fi -> suppressed by 60s backoff
            nowMs += 10_000L
            resolver.onHeartbeatTemporarilyFailed()
            kotlinx.coroutines.delay(100L)
            assertEquals(1, runner.startCount.get())

            // 3. Switch to Home Wi-Fi -> backoff resets immediately and triggers scan #2
            resolver.onNetworkStateChanged(
                RelayNetworkCallback.NetworkState(
                    isWifi = true,
                    wifiSsid = "HomeWifi",
                    hasLocalNetworkRoute = true,
                    localIpv4Addresses = listOf("192.168.1.42"),
                )
            )
            assertTrue(secondScanStarted.await(2, TimeUnit.SECONDS))
            assertTrue(resolvedLatch.await(2, TimeUnit.SECONDS))
            assertEquals(2, runner.startCount.get())
        } finally {
            scope.cancel()
        }
    }
}
