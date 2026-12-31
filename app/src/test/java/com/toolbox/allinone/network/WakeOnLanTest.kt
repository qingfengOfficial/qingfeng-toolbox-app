package com.toolbox.allinone.network

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WakeOnLanTest {
    @Test
    fun parsesCommonMacFormats() {
        val expected = byteArrayOf(0xAA.toByte(), 0xBB.toByte(), 0xCC.toByte(), 0xDD.toByte(), 0xEE.toByte(), 0xFF.toByte())
        assertArrayEquals(expected, WakeOnLan.parseMac("AA:BB:CC:DD:EE:FF"))
        assertArrayEquals(expected, WakeOnLan.parseMac("aa-bb-cc-dd-ee-ff"))
        assertArrayEquals(expected, WakeOnLan.parseMac("aabb.ccdd.eeff"))
        assertNull(WakeOnLan.parseMac("AA:BB:CC:DD:EE"))
        assertNull(WakeOnLan.parseMac("GG:BB:CC:DD:EE:FF"))
    }

    @Test
    fun builds102ByteMagicPacketWithSixteenMacRepeats() {
        val mac = byteArrayOf(1, 2, 3, 4, 5, 6)
        val packet = WakeOnLan.buildMagicPacket(mac)
        assertEquals(102, packet.size)
        for (index in 0 until 6) assertEquals(0xFF.toByte(), packet[index])
        for (repeat in 0 until 16) {
            assertArrayEquals(mac, packet.copyOfRange(6 + repeat * 6, 12 + repeat * 6))
        }
    }
}
