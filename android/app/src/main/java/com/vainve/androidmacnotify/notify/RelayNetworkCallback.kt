package com.vainve.androidmacnotify.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.vainve.androidmacnotify.network.LocalLanInterfaceFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class RelayNetworkCallback(private val context: Context) : ConnectivityManager.NetworkCallback() {
    private companion object {
        const val TAG = "RelayNetworkCallback"
        const val ACTION_TETHER_STATE_CHANGED = "android.net.conn.TETHER_STATE_CHANGED"
        const val ACTION_WIFI_AP_STATE_CHANGED = "android.net.wifi.WIFI_AP_STATE_CHANGED"
    }

    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private var tetherReceiverRegistered = false
    private val tetherReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            updateCurrentState()
        }
    }

    data class NetworkState(
        val isWifi: Boolean = false,
        val wifiSsid: String? = null,
        val hasLocalNetworkRoute: Boolean = false,
        val localIpv4Addresses: List<String> = emptyList(),
    ) {
        val routeKey: String
            get() = "${isWifi}|${localIpv4Addresses.joinToString(",")}"
    }

    private val _networkStateFlow = MutableStateFlow(NetworkState())
    val networkStateFlow: StateFlow<NetworkState> = _networkStateFlow.asStateFlow()

    fun register() {
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
            .build()
        try {
            connectivityManager.registerNetworkCallback(request, this)
            registerTetherReceiver()
            updateCurrentState()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register network callback", e)
        }
    }

    fun unregister() {
        try {
            connectivityManager.unregisterNetworkCallback(this)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to unregister network callback", e)
        }
        unregisterTetherReceiver()
    }

    override fun onAvailable(network: Network) {
        updateCurrentState()
    }

    override fun onLost(network: Network) {
        updateCurrentState()
    }

    override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
        updateCurrentState()
    }

    private fun registerTetherReceiver() {
        if (tetherReceiverRegistered) return
        runCatching {
            val filter = IntentFilter().apply {
                addAction(ACTION_TETHER_STATE_CHANGED)
                addAction(ACTION_WIFI_AP_STATE_CHANGED)
            }
            ContextCompat.registerReceiver(
                context.applicationContext,
                tetherReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED,
            )
            tetherReceiverRegistered = true
        }
    }

    private fun unregisterTetherReceiver() {
        if (!tetherReceiverRegistered) return
        runCatching {
            context.applicationContext.unregisterReceiver(tetherReceiver)
        }
        tetherReceiverRegistered = false
    }

    private fun updateCurrentState() {
        val activeNetwork = connectivityManager.activeNetwork
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork)
        val localIpv4s = LocalLanInterfaceFilter.collectLocalLanIpv4Addresses()

        if (capabilities != null && capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            var ssid: String? = null

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val wifiInfo = capabilities.transportInfo as? WifiInfo
                ssid = wifiInfo?.ssid
            }

            if (ssid.isNullOrBlank() || ssid == "<unknown ssid>") {
                val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                val info = wifiManager?.connectionInfo
                ssid = info?.ssid
            }

            val cleanSsid = ssid?.trim('"')?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }

            _networkStateFlow.value = NetworkState(
                isWifi = true,
                wifiSsid = cleanSsid,
                hasLocalNetworkRoute = true,
                localIpv4Addresses = localIpv4s,
            )
            Log.d(TAG, "Network state updated: Wi-Fi connected, localIps=$localIpv4s")
        } else {
            val hasLocalRoute = localIpv4s.isNotEmpty()
            _networkStateFlow.value = NetworkState(
                isWifi = false,
                wifiSsid = null,
                hasLocalNetworkRoute = hasLocalRoute,
                localIpv4Addresses = localIpv4s,
            )
            Log.d(TAG, "Network state updated: Not on Wi-Fi, localRoute=$hasLocalRoute, localIps=$localIpv4s")
        }
    }

    fun hasLiveLocalNetworkRoute(): Boolean {
        return networkStateFlow.value.isWifi || LocalLanInterfaceFilter.collectLocalLanIpv4Addresses().isNotEmpty()
    }
}

object WifiHelper {
    fun getCurrentWifiSsid(context: Context): String? {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return null
        val activeNetwork = connectivityManager.activeNetwork
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return null
        if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            var ssid: String? = null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val wifiInfo = capabilities.transportInfo as? WifiInfo
                ssid = wifiInfo?.ssid
            }
            if (ssid.isNullOrBlank() || ssid == "<unknown ssid>") {
                val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                ssid = wifiManager?.connectionInfo?.ssid
            }
            return ssid?.trim('"')?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }
        }
        return null
    }
}
