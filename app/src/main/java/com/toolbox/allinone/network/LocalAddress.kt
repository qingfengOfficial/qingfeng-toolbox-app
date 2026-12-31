package com.toolbox.allinone.network

import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface

/** 返回当前可用的站点本地 IPv4 地址（Wi-Fi / 热点 / 以太网），供局域网服务展示。 */
internal fun pickLanIpv4(): InetAddress? {
    val candidates = mutableListOf<InetAddress>()
    runCatching {
        val interfaces = NetworkInterface.getNetworkInterfaces()
        while (interfaces.hasMoreElements()) {
            val nif = interfaces.nextElement()
            if (!nif.isUp || nif.isLoopback) continue
            val addrs = nif.inetAddresses
            while (addrs.hasMoreElements()) {
                val address = addrs.nextElement()
                if (address is Inet4Address && !address.isLoopbackAddress && !address.isLinkLocalAddress) {
                    candidates.add(address)
                }
            }
        }
    }
    return candidates.firstOrNull { it.isSiteLocalAddress } ?: candidates.firstOrNull()
}