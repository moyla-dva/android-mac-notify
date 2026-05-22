package com.vainve.androidmacnotify.network

import org.junit.Test
import java.net.Inet4Address
import java.net.NetworkInterface

class MacDiscoveryBrowserTest {

    @Test
    fun testGetLocalIpAddresses() {
        val ips = mutableListOf<String>()
        val interfaces = NetworkInterface.getNetworkInterfaces()
        if (interfaces == null) {
            println("No network interfaces found")
            return
        }
        while (interfaces.hasMoreElements()) {
            val iface = interfaces.nextElement()
            println("Interface: ${iface.name}, isLoopback: ${iface.isLoopback}, isUp: ${iface.isUp}")
            val addresses = iface.inetAddresses
            while (addresses.hasMoreElements()) {
                val addr = addresses.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress) {
                    val hostAddress = addr.hostAddress
                    if (!hostAddress.isNullOrEmpty() && !hostAddress.startsWith("169.254")) {
                        ips.add(hostAddress)
                        println("  IPv4 Address: $hostAddress")
                    }
                }
            }
        }
        println("Discovered IPs: $ips")
    }
}
