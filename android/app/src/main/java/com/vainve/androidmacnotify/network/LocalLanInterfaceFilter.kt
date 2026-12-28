package com.vainve.androidmacnotify.network

import java.net.Inet4Address
import java.net.NetworkInterface

internal object LocalLanInterfaceFilter {
    private val blockedPrefixes = listOf(
        "rmnet", "ccmni", "pdp", "wwan", "clat", "seth_lte",
        "tun", "tap", "ppp", "wg", "ipsec", "v4-", "dummy", "lo",
    )

    /**
     * Excludes known cellular data, VPN, and tunnel interfaces while allowing all local
     * Wi-Fi, SoftAP/hotspot (including OEM-specific Huawei/HiSilicon bridge names like
     * `br0`, `wl0`, `hisi*`), USB tethering, and Ethernet interfaces.
     */
    fun isAllowedLanInterfaceName(name: String): Boolean {
        val normalized = name.trim().lowercase()
        if (normalized.isEmpty()) return false
        return blockedPrefixes.none { normalized.startsWith(it) }
    }

    fun isPrivateLanIpv4(host: String): Boolean {
        val parts = host.trim().split('.')
        if (parts.size != 4) return false
        val octets = parts.map { it.toIntOrNull() ?: return false }
        if (octets.any { it !in 0..255 }) return false
        return when (octets[0]) {
            10 -> true
            172 -> octets[1] in 16..31
            192 -> octets[1] == 168
            else -> false
        }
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
