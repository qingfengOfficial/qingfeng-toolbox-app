/*
 * FastShare v1 protocol portions adapted from XNova-FastShare
 * (https://github.com/XNova65/XNova-FastShare), Copyright (c) 2026 XNova65.
 * Licensed under the MIT License; see app/src/main/assets/licenses/FASTSHARE_MIT.txt.
 */
package com.toolbox.allinone.filetools.direct

import android.content.Context
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.SocketException
import java.util.concurrent.atomic.AtomicBoolean

/**
 * UDP broadcast discovery on the FastShare v1 port. Beacons carry no secret: the TLS
 * certificate fingerprint is pinned when the sender connects.
 */
internal class DirectDiscovery(private val context: Context) {
    @Volatile private var onPeer: ((DirectPeer) -> Unit)? = null
    @Volatile private var session: DirectSession? = null
    @Volatile private var running = false
    private var socket: DatagramSocket? = null
    private var thread: Thread? = null
    @Volatile private var lastAnnounce = 0L

    fun start(session: DirectSession) {
        if (running) return
        this.session = session
        running = true
        val udp = try {
            DatagramSocket(null).apply {
                reuseAddress = true
                broadcast = true
                bind(InetSocketAddress(DirectProtocol.DISCOVERY_PORT))
                soTimeout = 1_000
            }
        } catch (_: Throwable) {
            running = false
            return
        }
        socket = udp
        thread = Thread({
            val buffer = ByteArray(8 * 1024)
            while (running) {
                try {
                    val packet = DatagramPacket(buffer, buffer.size)
                    udp.receive(packet)
                    handle(packet)
                } catch (_: java.net.SocketTimeoutException) {
                    // Periodic beacon below.
                } catch (_: SocketException) {
                    break
                } catch (_: Throwable) {
                    // One malformed packet never stops discovery.
                }
                val now = System.currentTimeMillis()
                if (now - lastAnnounce >= 3_000L) {
                    lastAnnounce = now
                    announce()
                }
            }
        }, "qf-direct-discovery").apply {
            isDaemon = true
            start()
        }
    }

    fun setPeerCallback(callback: ((DirectPeer) -> Unit)?) {
        onPeer = callback
    }

    fun query() {
        send(JSONObject().apply {
            put("type", "query")
            put("protocolVersion", DirectProtocol.VERSION)
        })
    }

    private fun announce() {
        val current = session ?: return
        send(JSONObject().apply {
            put("type", "advertise")
            put("protocolVersion", DirectProtocol.VERSION)
            put("deviceId", current.deviceId)
            put("displayName", current.displayName)
            put("address", current.address)
            put("sessionId", current.sessionId)
            put("port", current.port)
            put("certificateFingerprint", current.certificateFingerprint)
            put("platform", "android")
        })
    }

    private fun send(message: JSONObject) {
        val udp = socket ?: return
        val payload = message.toString().toByteArray(Charsets.UTF_8)
        broadcastAddresses().forEach { address ->
            runCatching {
                udp.send(DatagramPacket(payload, payload.size, address, DirectProtocol.DISCOVERY_PORT))
            }
        }
    }

    private fun handle(packet: DatagramPacket) {
        val message = runCatching {
            JSONObject(packet.data.copyOfRange(packet.offset, packet.offset + packet.length).toString(Charsets.UTF_8))
        }.getOrNull() ?: return
        val type = message.optString("type")
        if (type == "query") {
            announce()
            return
        }
        if (type != "advertise") return
        val current = session ?: return
        val deviceId = message.optString("deviceId")
        if (!deviceId.matches(Regex("[0-9a-fA-F]{32}")) || deviceId.equals(current.deviceId, ignoreCase = true)) return
        val certificate = DirectProtocol.normalizeFingerprint(message.optString("certificateFingerprint"))
        if (!certificate.matches(Regex("[0-9a-f]{64}"))) return
        val address = message.optString("address").ifBlank { packet.address?.hostAddress.orEmpty() }
        if (address.isBlank()) return
        val port = message.optInt("port", DirectProtocol.TCP_PORT)
        if (port !in 1..65535) return
        val sessionId = message.optString("sessionId")
        if (!sessionId.matches(Regex("[0-9a-fA-F]{32}"))) return
        val name = message.optString("displayName").ifBlank { "附近设备" }.take(80)
        onPeer?.invoke(
            DirectPeer(
                deviceId = deviceId.take(64),
                name = name,
                address = address,
                port = port,
                sessionId = sessionId.take(64),
                certificateFingerprint = certificate,
                platform = message.optString("platform").ifBlank { null },
            ),
        )
    }

    private fun broadcastAddresses(): List<InetAddress> {
        val result = mutableListOf<InetAddress>()
        runCatching {
            NetworkInterface.getNetworkInterfaces().toList().forEach { network ->
                if (!network.isUp || network.isLoopback) return@forEach
                network.interfaceAddresses.forEach { interfaceAddress ->
                    val broadcast = interfaceAddress.broadcast
                    if (broadcast is Inet4Address) result += broadcast
                }
            }
        }
        if (result.isEmpty()) result += InetAddress.getByName("255.255.255.255")
        return result.distinct()
    }

    fun stop() {
        running = false
        onPeer = null
        runCatching { socket?.close() }
        socket = null
        thread = null
        session = null
    }
}
