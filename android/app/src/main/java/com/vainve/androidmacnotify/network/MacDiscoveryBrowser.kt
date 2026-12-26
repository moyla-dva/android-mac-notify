package com.vainve.androidmacnotify.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.Collections
import java.util.UUID

class MacDiscoveryBrowser(
    context: Context,
    private val scope: CoroutineScope,
    private val discoveryApi: DiscoveryApi = DiscoveryApi(),
    private val discoveryPort: Int = DEFAULT_DISCOVERY_PORT,
) {
    companion object {
        const val SERVICE_TYPE = "_amnotify._tcp."
        const val DEFAULT_DISCOVERY_PORT = 38471
        private const val TAG = "MacDiscoveryBrowser"
    }

    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private val resolvingServices = Collections.synchronizedSet(mutableSetOf<String>())
    private var subnetScanJob: Job? = null
    private val fastDiscoveryApi = DiscoveryApi(DiscoveryApi.fastClient)
    @Volatile
    private var activeScanTag: String? = null

    fun start(
        onStatus: (String) -> Unit,
        onDevice: (MacDiscoveryResult) -> Unit,
        onLost: (String) -> Unit,
    ) {
        stop()

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {
                onStatus("正在查找附近的 Mac...")
            }

            override fun onServiceFound(service: NsdServiceInfo) {
                if (!sameServiceType(service.serviceType, SERVICE_TYPE)) return
                resolve(service, onStatus, onDevice)
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                resolvingServices.remove(service.serviceName)
                onLost(service.serviceName)
            }

            override fun onDiscoveryStopped(serviceType: String) {
                onStatus("已停止查找 Mac")
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                onStatus("查找 Mac 失败: $errorCode")
                runCatching { nsdManager.stopServiceDiscovery(this) }
                if (discoveryListener === this) {
                    discoveryListener = null
                }
                resolvingServices.clear()
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                Log.w(TAG, "Stop discovery failed: $errorCode")
                runCatching { nsdManager.stopServiceDiscovery(this) }
            }
        }

        discoveryListener = listener
        val scanTag = "scan-${UUID.randomUUID()}"
        activeScanTag = scanTag
        nsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)

        subnetScanJob = scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val localIps = LocalLanInterfaceFilter.collectLocalLanIpv4Addresses()
                    Log.d(TAG, "Local LAN IPs for subnet scan: $localIps")
                    val bases = localIps.mapNotNull { ip ->
                        val dot = ip.lastIndexOf('.')
                        if (dot != -1) {
                            val base = ip.substring(0, dot + 1)
                            val ownLastOctet = ip.substring(dot + 1).toIntOrNull() ?: -1
                            base to ownLastOctet
                        } else {
                            null
                        }
                    }.distinctBy { it.first }

                    val targets = mutableListOf<String>()
                    for ((base, ownLastOctet) in bases) {
                        for (i in 1..254) {
                            if (i != ownLastOctet) {
                                targets.add("$base$i")
                            }
                        }
                    }

                    Log.d(TAG, "Subnet scan targets count: ${targets.size}, port=$discoveryPort")
                    val semaphore = Semaphore(30)
                    coroutineScope {
                        val jobs = targets.map { targetIp ->
                            async {
                                if (!isActive) return@async
                                semaphore.withPermit {
                                    if (!isActive) return@withPermit
                                    fastDiscoveryApi.fetchDiscovery(targetIp, discoveryPort, requestTag = scanTag)
                                        .onSuccess { result ->
                                            if (isActive) {
                                                Log.i(TAG, "Subnet scan found ${result.macDisplayName} at $targetIp:$discoveryPort")
                                                onDevice(result.copy(serviceName = ""))
                                            }
                                        }
                                        .onFailure { error ->
                                            if (isActive) {
                                                Log.v(TAG, "Subnet probe miss for $targetIp:$discoveryPort (${error.javaClass.simpleName})")
                                            }
                                        }
                                }
                            }
                        }
                        jobs.awaitAll()
                    }
                }
            }.onFailure { e ->
                Log.d(TAG, "Subnet scan ended: ${e.message}")
            }
        }
    }

    fun stop() {
        val listener = discoveryListener
        if (listener != null) {
            runCatching { nsdManager.stopServiceDiscovery(listener) }
            discoveryListener = null
        }
        resolvingServices.clear()
        subnetScanJob?.cancel()
        subnetScanJob = null
        activeScanTag?.let { tag ->
            fastDiscoveryApi.cancelTaggedCalls(tag)
            discoveryApi.cancelTaggedCalls(tag)
        }
        activeScanTag = null
    }

    private fun resolve(
        service: NsdServiceInfo,
        onStatus: (String) -> Unit,
        onDevice: (MacDiscoveryResult) -> Unit,
    ) {
        val key = service.serviceName
        if (!resolvingServices.add(key)) return

        nsdManager.resolveService(
            service,
            object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    resolvingServices.remove(key)
                    onStatus("发现 ${serviceInfo.serviceName}，但解析失败: $errorCode")
                }

                override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                    resolvingServices.remove(key)
                    val host = serviceInfo.host?.hostAddress ?: return
                    val port = serviceInfo.port.takeIf { it > 0 } ?: return

                    scope.launch(Dispatchers.IO) {
                        discoveryApi.fetchDiscovery(host, port)
                            .onSuccess { result ->
                                onDevice(result.copy(serviceName = serviceInfo.serviceName))
                            }
                            .onFailure { error ->
                                Log.w(TAG, "Discovery endpoint failed for $host:$port", error)
                                onStatus("发现 ${serviceInfo.serviceName}，但无法读取设备信息")
                            }
                    }
                }
            },
        )
    }

    private fun sameServiceType(lhs: String?, rhs: String): Boolean {
        return lhs.orEmpty().trimEnd('.') == rhs.trimEnd('.')
    }
}
