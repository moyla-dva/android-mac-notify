package com.vainve.androidmacnotify.notify

import android.content.Context
import android.util.Log
import com.vainve.androidmacnotify.data.AppConfig
import com.vainve.androidmacnotify.data.MacReachabilityStatus
import com.vainve.androidmacnotify.network.MacDiscoveryBrowser
import com.vainve.androidmacnotify.network.MacDiscoveryResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

internal fun interface BackgroundDiscoveryHandle {
    fun stop()
}

internal interface BackgroundMacDiscoveryRunner {
    fun start(onDevice: (MacDiscoveryResult) -> Unit): BackgroundDiscoveryHandle
}

internal class NsdBackgroundMacDiscoveryRunner(
    private val context: Context,
    private val scope: CoroutineScope,
    private val discoveryPort: Int = MacDiscoveryBrowser.DEFAULT_DISCOVERY_PORT,
) : BackgroundMacDiscoveryRunner {
    override fun start(onDevice: (MacDiscoveryResult) -> Unit): BackgroundDiscoveryHandle {
        val activeBrowser = MacDiscoveryBrowser(
            context = context,
            scope = scope,
            discoveryPort = discoveryPort,
        )
        activeBrowser.start(
            onStatus = {},
            onDevice = onDevice,
            onLost = {},
        )
        return BackgroundDiscoveryHandle {
            activeBrowser.stop()
        }
    }
}

internal object RelayMacEndpointMatchPolicy {
    fun isEligibleForRediscovery(config: AppConfig): Boolean {
        return config.relayEnabled &&
            !config.deviceToken.isNullOrBlank() &&
            !config.macDeviceId.isNullOrBlank() &&
            config.macReachabilityStatus != MacReachabilityStatus.AuthFailed
    }

    fun isTrustedMatch(config: AppConfig, discovered: MacDiscoveryResult): Boolean {
        if (!isEligibleForRediscovery(config)) return false
        if (discovered.macDeviceId != config.macDeviceId) return false
        if (discovered.host.isBlank() || discovered.port <= 0) return false

        val expectedFingerprint = config.tlsSha256Fingerprint?.trim()?.takeIf { it.isNotBlank() }
        if (expectedFingerprint != null) {
            val discoveredFingerprint = discovered.tlsSha256Fingerprint?.trim()?.takeIf { it.isNotBlank() }
            if (discoveredFingerprint == null || !expectedFingerprint.equals(discoveredFingerprint, ignoreCase = true)) {
                return false
            }
        }
        return true
    }

    fun isHostOnLocalSubnet(host: String, localIpv4Addresses: List<String>): Boolean {
        val hostPrefix = ipv4Slash24Prefix(host) ?: return false
        return localIpv4Addresses.any { ipv4Slash24Prefix(it) == hostPrefix }
    }

    fun hasEndpointChanged(config: AppConfig, discovered: MacDiscoveryResult): Boolean {
        val normalizedHost = discovered.host.trim()
        val normalizedDisplayName = discovered.macDisplayName.trim().takeIf { it.isNotBlank() }
        return config.host.trim() != normalizedHost ||
            config.port != discovered.port ||
            (normalizedDisplayName != null && config.macDisplayName != normalizedDisplayName)
    }

    fun emptyScanBackoffMs(consecutiveEmptyScans: Int): Long {
        return when {
            consecutiveEmptyScans <= 0 -> 0L
            consecutiveEmptyScans == 1 -> 60_000L
            consecutiveEmptyScans == 2 -> 300_000L
            else -> 900_000L
        }
    }

    private fun ipv4Slash24Prefix(address: String): String? {
        val parts = address.trim().split('.')
        if (parts.size != 4) return null
        val octets = parts.map { it.toIntOrNull() ?: return null }
        if (octets.any { it !in 0..255 }) return null
        return "${octets[0]}.${octets[1]}.${octets[2]}."
    }
}

internal class RelayMacEndpointResolver(
    private val discoveryRunner: BackgroundMacDiscoveryRunner,
    private val scope: CoroutineScope,
    private val currentConfig: suspend () -> AppConfig,
    private val updateDiscoveredEndpoint: suspend (
        host: String,
        port: Int,
        macDisplayName: String?,
        tlsSha256Fingerprint: String?,
    ) -> Unit,
    private val onEndpointResolved: suspend (AppConfig) -> Unit,
    private val verifyCandidateEndpoint: suspend (AppConfig, MacDiscoveryResult) -> Boolean = { _, _ -> true },
    private val onSameSubnetNetworkChanged: suspend () -> Unit = {},
    private val hasLiveLocalRoute: () -> Boolean = { true },
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val scanWindowMs: Long = DEFAULT_SCAN_WINDOW_MS,
    private val settleDelayMs: Long = DEFAULT_SETTLE_DELAY_MS,
    private val logDebug: (String) -> Unit = { message -> runCatching { Log.d(TAG, message) } },
    private val logInfo: (String) -> Unit = { message -> runCatching { Log.i(TAG, message) } },
) {
    private companion object {
        const val TAG = "RelayMacEndpointResolver"
        const val DEFAULT_SCAN_WINDOW_MS = 12_000L
        const val DEFAULT_SETTLE_DELAY_MS = 800L
    }

    private val stateMutex = Mutex()
    @Volatile
    private var activeScanJob: Job? = null
    @Volatile
    private var activeDiscoveryHandle: BackgroundDiscoveryHandle? = null
    private var latestNetworkState: RelayNetworkCallback.NetworkState = RelayNetworkCallback.NetworkState()
    private var lastNetworkRouteKey: String? = null
    private var lastScanFinishedAtMs: Long = 0L
    private var consecutiveEmptyScans: Int = 0

    fun onNetworkStateChanged(networkState: RelayNetworkCallback.NetworkState) {
        scope.launch {
            var shouldScan = false
            var shouldCheckSameSubnet = false

            stateMutex.withLock {
                latestNetworkState = networkState
                val previousRouteKey = lastNetworkRouteKey
                val currentRouteKey = networkState.routeKey
                val routeChanged = previousRouteKey != null && previousRouteKey != currentRouteKey
                lastNetworkRouteKey = currentRouteKey

                if (!networkState.hasLocalNetworkRoute) {
                    cancelActiveScanImmediately()
                    consecutiveEmptyScans = 0
                    return@withLock
                }

                if (routeChanged) {
                    consecutiveEmptyScans = 0
                    lastScanFinishedAtMs = 0L
                }

                val config = currentConfig()
                if (!RelayMacEndpointMatchPolicy.isEligibleForRediscovery(config)) {
                    return@withLock
                }

                val hostMatchesSubnet = RelayMacEndpointMatchPolicy.isHostOnLocalSubnet(
                    host = config.host,
                    localIpv4Addresses = networkState.localIpv4Addresses,
                )

                if (config.host.isBlank() || !hostMatchesSubnet) {
                    shouldScan = true
                } else if (routeChanged) {
                    shouldCheckSameSubnet = true
                }
            }

            if (shouldScan) {
                startBoundedScan(initialDelayMs = settleDelayMs, force = true)
            } else if (shouldCheckSameSubnet) {
                onSameSubnetNetworkChanged()
            }
        }
    }

    fun onHeartbeatTemporarilyFailed() {
        scope.launch {
            val hasRoute = stateMutex.withLock {
                latestNetworkState.hasLocalNetworkRoute || hasLiveLocalRoute()
            }
            if (!hasRoute) return@launch
            startBoundedScan(initialDelayMs = 0L, force = false)
        }
    }

    fun stop() {
        cancelActiveScanImmediately()
    }

    private suspend fun startBoundedScan(initialDelayMs: Long, force: Boolean) {
        stateMutex.withLock {
            if (!force && activeScanJob?.isActive == true) {
                return
            }

            if (!force) {
                val backoffMs = RelayMacEndpointMatchPolicy.emptyScanBackoffMs(consecutiveEmptyScans)
                val elapsed = clock() - lastScanFinishedAtMs
                if (lastScanFinishedAtMs > 0L && elapsed < backoffMs) {
                    return
                }
            } else {
                cancelActiveScanImmediately()
            }

            activeScanJob = scope.launch {
                runBoundedScan(initialDelayMs)
            }
        }
    }

    private suspend fun runBoundedScan(initialDelayMs: Long) {
        if (initialDelayMs > 0L) {
            delay(initialDelayMs)
        }

        val hasRoute = stateMutex.withLock {
            latestNetworkState.hasLocalNetworkRoute || hasLiveLocalRoute()
        }
        if (!hasRoute) return

        val config = currentConfig()
        if (!RelayMacEndpointMatchPolicy.isEligibleForRediscovery(config)) return

        val matched = CompletableDeferred<MacDiscoveryResult>()
        val handle = discoveryRunner.start { candidate ->
            if (!RelayMacEndpointMatchPolicy.isTrustedMatch(config, candidate)) {
                return@start
            }
            scope.launch {
                if (matched.isCompleted) return@launch
                val verified = runCatching {
                    verifyCandidateEndpoint(config, candidate)
                }.getOrDefault(false)
                if (verified) {
                    matched.complete(candidate)
                }
            }
        }
        activeDiscoveryHandle = handle

        try {
            logDebug("Starting bounded background Mac discovery for ${config.macDeviceId}")

            val resolved = withTimeoutOrNull(scanWindowMs) {
                matched.await()
            }

            if (resolved != null) {
                val changed = RelayMacEndpointMatchPolicy.hasEndpointChanged(config, resolved)
                val normalizedHost = resolved.host.trim()
                val normalizedDisplayName = resolved.macDisplayName.trim().takeIf { it.isNotBlank() }
                // Never overwrite or clear an existing pinned TLS fingerprint during background rediscovery
                val preservedFingerprint = config.tlsSha256Fingerprint?.takeIf { it.isNotBlank() }

                if (changed) {
                    logInfo("Updated paired Mac endpoint in background: $normalizedHost:${resolved.port}")
                    updateDiscoveredEndpoint(
                        normalizedHost,
                        resolved.port,
                        normalizedDisplayName,
                        preservedFingerprint,
                    )
                }

                stateMutex.withLock {
                    consecutiveEmptyScans = 0
                    lastScanFinishedAtMs = clock()
                }

                val updatedConfig = config.copy(
                    host = normalizedHost,
                    port = resolved.port,
                    macDisplayName = normalizedDisplayName ?: config.macDisplayName,
                    tlsSha256Fingerprint = preservedFingerprint,
                )
                onEndpointResolved(updatedConfig)
            } else {
                stateMutex.withLock {
                    consecutiveEmptyScans += 1
                    lastScanFinishedAtMs = clock()
                }
                logDebug("Background Mac discovery timed out without finding paired Mac (emptyCount=$consecutiveEmptyScans)")
            }
        } finally {
            handle.stop()
            if (activeDiscoveryHandle === handle) {
                activeDiscoveryHandle = null
            }
        }
    }

    private fun cancelActiveScanImmediately() {
        activeScanJob?.cancel()
        activeScanJob = null
        activeDiscoveryHandle?.stop()
        activeDiscoveryHandle = null
    }
}
