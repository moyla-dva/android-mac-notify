package com.vainve.androidmacnotify.notify

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class RelayNetworkCallback(private val context: Context) : ConnectivityManager.NetworkCallback() {
    private companion object {
        const val TAG = "RelayNetworkCallback"
    }

    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    data class NetworkState(
        val isWifi: Boolean = false,
        val wifiSsid: String? = null
    )

    private val _networkStateFlow = MutableStateFlow(NetworkState())
    val networkStateFlow: StateFlow<NetworkState> = _networkStateFlow.asStateFlow()

    fun register() {
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
            .build()
        try {
            connectivityManager.registerNetworkCallback(request, this)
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

    private fun updateCurrentState() {
        val activeNetwork = connectivityManager.activeNetwork
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork)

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

            _networkStateFlow.value = NetworkState(isWifi = true, wifiSsid = cleanSsid)
            Log.d(TAG, "Network state updated: Wi-Fi connected, SSID: $cleanSsid")
        } else {
            _networkStateFlow.value = NetworkState(isWifi = false, wifiSsid = null)
            Log.d(TAG, "Network state updated: Not on Wi-Fi")
        }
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
