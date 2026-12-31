package com.toolbox.allinone.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.Locale

/**
 * Wake-on-LAN magic packet: 6 bytes of 0xFF followed by the 6-byte MAC repeated 16 times.
 * Implementation follows the standard AMD magic-packet layout used by open-source WOL clients.
 */
object WakeOnLan {
    const val DEFAULT_BROADCAST = "255.255.255.255"
    const val DEFAULT_PORT = 9

    /** Parses AA:BB:CC:DD:EE:FF, AA-BB-... or a plain 12-digit hex MAC. Returns null if invalid. */
    fun parseMac(input: String): ByteArray? {
        val hex = input.trim().replace(":", "").replace("-", "").replace(".", "").replace(" ", "")
        if (hex.length != 12 || hex.any { Character.digit(it, 16) < 0 }) return null
        return ByteArray(6) { index ->
            hex.substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
    }

    fun buildMagicPacket(mac: ByteArray): ByteArray {
        require(mac.size == 6) { "MAC 地址必须为 6 字节" }
        val packet = ByteArray(6 + 6 * 16)
        for (index in 0 until 6) packet[index] = 0xFF.toByte()
        for (repeat in 0 until 16) {
            System.arraycopy(mac, 0, packet, 6 + repeat * 6, 6)
        }
        return packet
    }

    /** Sends the magic packet to UDP port 9; returns the broadcast endpoint or a readable error. */
    suspend fun send(
        macInput: String,
        broadcast: String = DEFAULT_BROADCAST,
        port: Int = DEFAULT_PORT,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val mac = parseMac(macInput) ?: error("MAC 地址格式不正确，例如 AA:BB:CC:DD:EE:FF")
            val addressText = broadcast.trim().ifBlank { DEFAULT_BROADCAST }
            val address = InetAddress.getByName(addressText)
            val packetBytes = buildMagicPacket(mac)
            DatagramSocket().use { socket ->
                socket.broadcast = true
                val packet = DatagramPacket(packetBytes, packetBytes.size, address, port)
                socket.send(packet)
            }
            String.format(Locale.US, "%s:%d · %d 字节魔术包", address.hostAddress, port, packetBytes.size)
        }
    }
}