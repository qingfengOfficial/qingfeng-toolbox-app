package com.toolbox.allinone.infrared.protocol

/** Renders parsed protocol records from remote libraries into Android IR raw timings. */
object IrProtocolRenderer {
    fun render(protocol: String, address: ByteArray, command: ByteArray): IntArray? = when (protocol.uppercase()) {
        "NEC" -> renderNec(address.firstOrNull()?.toInt() ?: 0, command.firstOrNull()?.toInt() ?: 0, false)
        "NECEXT", "NEC2" -> {
            val a = (address.getOrNull(0)?.toInt() ?: 0) and 0xFF or (((address.getOrNull(1)?.toInt() ?: 0) and 0xFF) shl 8)
            val c = command.firstOrNull()?.toInt() ?: 0
            renderNec(a and 0xFFFF, c and 0xFF, true)
        }
        "SAMSUNG32", "SAMSUNG" -> renderSamsung32(address.firstOrNull()?.toInt() ?: 0, command.firstOrNull()?.toInt() ?: 0)
        "SIRC", "SIRC12" -> renderSirc(address.firstOrNull()?.toInt() ?: 0, command.firstOrNull()?.toInt() ?: 0, 12)
        "SIRC15" -> renderSirc(address.firstOrNull()?.toInt() ?: 0, command.firstOrNull()?.toInt() ?: 0, 15)
        "SIRC20" -> renderSirc(address.firstOrNull()?.toInt() ?: 0, command.firstOrNull()?.toInt() ?: 0, 20)
        "RC6" -> renderRc6(address.firstOrNull()?.toInt() ?: 0, command.firstOrNull()?.toInt() ?: 0)
        "KASEIKYO" -> renderKaseikyo(
            ((address.getOrNull(0)?.toInt() ?: 0) and 0xFF) or
                (((address.getOrNull(1)?.toInt() ?: 0) and 0xFF) shl 8) or
                (((address.getOrNull(2)?.toInt() ?: 0) and 0xFF) shl 16) or
                (((address.getOrNull(3)?.toInt() ?: 0) and 0xFF) shl 24),
            ((command.getOrNull(0)?.toInt() ?: 0) and 0xFF) or
                (((command.getOrNull(1)?.toInt() ?: 0) and 0xFF) shl 8)
        )
        else -> null
    }

    /** SIRC：cmd(7) + addr(5/8/13)，LSB first，载波 40kHz，preamble 2400/600，bit0=600/600，bit1=1200/600 */
    private fun renderSirc(address: Int, command: Int, bits: Int): IntArray {
        val addrBits = when (bits) { 12 -> 5; 15 -> 8; else -> 13 }
        val timings = ArrayList<Int>(2 + bits * 2)
        timings += 2400
        timings += 600
        fun bit(one: Boolean) {
            timings += if (one) 1200 else 600
            timings += 600
        }
        repeat(7) { bit((command and (1 shl it)) != 0) }
        repeat(addrBits) { bit((address and (1 shl it)) != 0) }
        return timings.toIntArray()
    }

    /** RC6：preamble 2666/889 + 曼彻斯特 21bit（start1+mode000+toggle+rev(addr8)+rev(cmd8)），toggle 位时长×2，载波 36kHz */
    private fun renderRc6(address: Int, command: Int): IntArray {
        val bits = ArrayList<Boolean>(21)
        bits += true              // start bit
        bits += false; bits += false; bits += false  // mode=000
        bits += false             // toggle
        val addrRev = reverseBits(address and 0xFF, 8)
        repeat(8) { bits += (addrRev and (1 shl it)) != 0 }
        val cmdRev = reverseBits(command and 0xFF, 8)
        repeat(8) { bits += (cmdRev and (1 shl it)) != 0 }
        val timings = ArrayList<Int>(2 + bits.size * 2)
        timings += 2666
        timings += 889
        bits.forEachIndexed { i, b ->
            val duo = if (i == 4) 888 else 444
            timings += duo   // level = logic
            timings += duo   // level = !logic
        }
        return timings.toIntArray()
    }

    private fun reverseBits(value: Int, n: Int): Int {
        var v = value
        var r = 0
        repeat(n) {
            r = (r shl 1) or (v and 1)
            v = v ushr 1
        }
        return r
    }

    /** Kaseikyo：preamble 3456/1728，6 字节 48bit（含校验），unit 432，bit1 space 1296，载波 38kHz */
    private fun renderKaseikyo(address: Int, command: Int): IntArray {
        val id = (address ushr 24) and 3
        val vendor = (address ushr 8) and 0xFFFF
        val genre1 = (address ushr 4) and 0xF
        val genre2 = address and 0xF
        val d0 = vendor and 0xFF
        val d1 = (vendor ushr 8) and 0xFF
        var vp = (d0 xor d1) and 0xFF
        vp = (vp and 0xF) xor (vp ushr 4)
        val d2 = (vp and 0xF) or (genre1 shl 4)
        val d3 = (genre2 and 0xF) or ((command and 0xF) shl 4)
        val d4 = (id shl 6) or ((command ushr 4) and 0x3F)
        val d5 = d2 xor d3 xor d4
        val data = intArrayOf(d0, d1, d2, d3, d4, d5)
        val timings = ArrayList<Int>(2 + 48 * 2)
        timings += 3456
        timings += 1728
        data.forEach { byte ->
            repeat(8) { bit ->
                val one = (byte and (1 shl bit)) != 0
                timings += 432
                timings += if (one) 1296 else 432
            }
        }
        return timings.toIntArray()
    }

    /** Samsung32：与 NEC 不同——引导码 4500/4500，数据为 addr(8) + addr(8) + cmd(8) + ~cmd(8)，停止位 550 */
    private fun renderSamsung32(address: Int, command: Int): IntArray {
        val timings = ArrayList<Int>(68)
        timings += 4500
        timings += 4500
        fun bit(one: Boolean) {
            timings += 550
            timings += if (one) 1650 else 550
        }
        fun byteValue(value: Int) {
            repeat(8) { bit((value and (1 shl it)) != 0) }
        }
        byteValue(address and 0xFF)
        byteValue(address and 0xFF) // Samsung32 地址重复两次
        byteValue(command and 0xFF)
        byteValue(command.inv() and 0xFF) // 命令反码
        timings += 550
        return timings.toIntArray()
    }

    private fun renderNec(address: Int, command: Int, extendedAddress: Boolean): IntArray {
        val timings = ArrayList<Int>(68)
        timings += 9000
        timings += 4500
        fun bit(one: Boolean) {
            timings += 560
            timings += if (one) 1690 else 560
        }
        fun byteValue(value: Int) {
            repeat(8) { bit((value and (1 shl it)) != 0) }
        }
        if (extendedAddress) {
            byteValue(address and 0xFF)
            byteValue((address shr 8) and 0xFF)
            byteValue(command and 0xFF)
            byteValue(command.inv() and 0xFF)
        } else {
            byteValue(address and 0xFF)
            byteValue((address.inv()) and 0xFF)
            byteValue(command and 0xFF)
            byteValue(command.inv() and 0xFF)
        }
        timings += 560
        return timings.toIntArray()
    }

    fun parseHexBytes(value: String): ByteArray {
        return value.trim().split(Regex("\\s+|,")).filter { it.isNotBlank() }.mapNotNull {
            it.toIntOrNull(16)?.and(0xFF)?.toByte()
        }.toByteArray()
    }
}
