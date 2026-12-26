package com.vainve.androidmacnotify.network

import java.net.Inet4Address
import java.net.NetworkInterface

internal object LocalLanInterfaceFilter {
    private val blockedPrefixes = listOf(
        "rmnet", "ccmni", "pdp", "wwan", "clat",
        "tun", "tap", "ppp", "wg", "ipsec", "v4-", "dummy", "lo",
    )

    private val allowedPrefixes = listOf(
        "wlan", "swlan", "ap", "softap", "wifi", "rndis", "usb", "eth", "p2p", "bt-pan",
    )

    fun isAllowedLanInterfaceName(name: String): Boolean {
        val normalized = name.trim().lowercase()
        if (normalized.isEmpty()) return false
        if (blockedPrefixes.any { normalized.startsWith(it) }) return false
        return allowedPrefixes.any { normalized.startsWith(it) }
    }

    fun collectLocalLanIpv4Addresses(): List<String> {
        return runCatching {
            val addressesFound = mutableListOf<String>()
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (iface.isLoopback || !iface.isUp) continue
                if (!isAllowedLanInterfaceName(iface.name)) continue
                val addresses = iface.inetAddresses
                while (addresses.hasMoreElements()) {
                    val addr = addresses.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        val hostAddress = addr.hostAddress
                        if (!hostAddress.isNullOrBlank() && !hostAddress.startsWith("169.254.")) {
                            addressesFound.add(hostAddress)
                        }
                    }
                }
            }
            addressesFound.distinct().sorted()
        }.getOrDefault(emptyList())
    }
}
