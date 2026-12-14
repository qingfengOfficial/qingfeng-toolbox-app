/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * QRC/KRC lyric decoding follows the publicly documented formats used by
 * Lyrico/Lyrics-Helper and Lyrix:
 *   - QRC: hex ciphertext -> QQ Music non-standard Triple DES/ECB -> zlib
 *   - KRC: Base64/binary -> skip 4-byte magic -> XOR -> zlib
 * The QQ DES S-box implementation is a Kotlin port of the Apache-2.0
 * Lyrix `parsers/decrypt/qrc.rs` reference. See THIRD_PARTY_NOTICES.md.
 */
package com.toolbox.allinone.media

import android.util.Base64
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.DataFormatException
import java.util.zip.Inflater

/**
 * 解码 QQ QRC / 酷狗 KRC 歌词，并抽取 QRC XML 里的 LyricContent。
 *
 * 这两个格式在网盘、音乐下载器和部分音源接口里仍会直接返回；播放器如果只按
 * 普通 LRC 读，会得到二进制乱码或整首“暂无歌词”。本对象只做纯解码，不联网。
 */
object LyricCodec {
    private const val QQ_KEY = "!@#)(*$%123ZXC!@!@#)(NHL"
    private val KRC_KEY = byteArrayOf(
        0x40, 0x47, 0x61, 0x77, 0x5e, 0x32, 0x74, 0x47,
        0x51, 0x36, 0x31, 0x2d, 0xce.toByte(), 0xd2.toByte(), 0x6e, 0x69,
    )
    private const val DES_ENCRYPT = 1
    private const val DES_DECRYPT = 0

    /** 本地文件入口：先按二进制识别 KRC 魔数，再退回 UTF-8/QRC/Base64。 */
    fun decodeBytes(bytes: ByteArray): String {
        if (bytes.size > 4 && String(bytes, 0, 4, StandardCharsets.US_ASCII) == "krc1") {
            runCatching { decodeKrcBytes(bytes) }.getOrNull()?.let { return it }
        }
        return decodeAuto(String(bytes, StandardCharsets.UTF_8))
    }

    /** 自动识别明文/XML/十六进制 QRC/Base64 KRC；识别不了原样返回。 */
    fun decodeAuto(raw: String): String {
        val text = raw.trim().removePrefix("\uFEFF")
        if (text.isEmpty()) return raw
        if (text.startsWith("<")) {
            return extractQrcContent(text).ifBlank { raw }
        }
        if (text.matches(Regex("""(?is)^[0-9a-f\s]{16,}$""")) && text.replace(Regex("\\s"), "").length % 2 == 0) {
            runCatching { decodeQrc(text) }.getOrNull()?.let { return it }
        }
        if (text.length >= 16 && text.matches(Regex("""(?is)^[a-z0-9+/=\s]+$"""))) {
            runCatching { decodeKrcBase64(text) }.getOrNull()?.let { return it }
        }
        return raw
    }

    /** QRC 可能是 XML 明文，也可能是十六进制 3DES+deflate 密文。 */
    fun decodeQrc(encryptedOrXml: String): String {
        val text = encryptedOrXml.trim()
        if (text.startsWith("<")) return extractQrcContent(text)
        val cipher = hexToBytes(text) ?: error("QRC 不是合法十六进制")
        require(cipher.size % 8 == 0) { "QRC 密文长度不是 8 字节对齐" }
        val schedule = tripleDesKeySetup(QQ_KEY.toByteArray(StandardCharsets.US_ASCII), DES_DECRYPT)
        val plain = ByteArray(cipher.size)
        cipher.copyInto(plain)
        for (offset in cipher.indices step 8) {
            val block = cipher.copyOfRange(offset, offset + 8)
            val decoded = tripleDesCrypt(block, schedule)
            decoded.copyInto(plain, offset)
        }
        val inflated = inflate(plain)
        val xml = String(inflated, StandardCharsets.UTF_8)
        return extractQrcContent(xml).ifBlank { error("QRC 解压后没有 LyricContent") }
    }

    /** KRC 通常是 Base64；也允许直接传解密前的二进制字节。 */
    fun decodeKrcBase64(encoded: String): String {
        val clean = encoded.filterNot { it.isWhitespace() }
        val bytes = runCatching { Base64.decode(clean, Base64.DEFAULT) }
            .getOrElse { error("KRC Base64 解码失败") }
        return decodeKrcBytes(bytes)
    }

    fun decodeKrcBytes(bytes: ByteArray): String {
        require(bytes.size > 4) { "KRC 数据太短" }
        val data = bytes.copyOfRange(4, bytes.size)
        for (i in data.indices) {
            data[i] = (data[i].toInt() xor KRC_KEY[i % KRC_KEY.size].toInt()).toByte()
        }
        val inflated = inflate(data)
        val skip = when {
            inflated.size >= 3 &&
                inflated[0] == 0xEF.toByte() &&
                inflated[1] == 0xBB.toByte() &&
                inflated[2] == 0xBF.toByte() -> 3
            // 标准 KRC 开头可能有一个 0x01 前缀；但部分接口直接以 '[' 开头，不能盲跳。
            inflated.isNotEmpty() && inflated[0] == 0x01.toByte() -> 1
            inflated.isNotEmpty() && (
                inflated[0] == '['.code.toByte() ||
                    inflated[0] == '{'.code.toByte() ||
                    inflated[0] == '<'.code.toByte()
                ) -> 0
            else -> 1
        }
        require(inflated.size > skip) { "KRC 解压后为空" }
        return String(inflated, skip, inflated.size - skip, StandardCharsets.UTF_8)
    }

    /** QRC 的正文是 XML 属性，换行/引号被实体化；不能直接把整段 XML 当 LRC 解析。 */
    fun extractQrcContent(xml: String): String {
        val match = Regex("(?is)LyricContent\\s*=\\s*\"([^\"]*)\"").find(xml)
            ?: Regex("(?is)LyricContent\\s*=\\s*'([^']*)'").find(xml)
            ?: return ""
        return unescapeXml(match.groupValues[1])
    }

    private fun unescapeXml(value: String): String = value
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&amp;", "&")
        .replace("&#10;", "\n")
        .replace("&#13;", "\r")
        .replace("&#9;", "\t")
        .replace(Regex("""&#x([0-9a-fA-F]+);""")) { it.groupValues[1].toInt(16).toChar().toString() }
        .replace(Regex("""&#(\d+);""")) { it.groupValues[1].toInt().toChar().toString() }
        .replace("\\n", "\n")

    private fun hexToBytes(value: String): ByteArray? {
        val clean = value.replace(Regex("\\s"), "")
        if (clean.length % 2 != 0 || !clean.matches(Regex("[0-9a-fA-F]+"))) return null
        val out = ByteArray(clean.length / 2)
        for (i in out.indices) {
            out[i] = clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        return out
    }

    private fun inflate(data: ByteArray): ByteArray {
        inflateOnce(data, nowrap = false)?.let { return it }
        inflateOnce(data, nowrap = true)?.let { return it }
        error("zlib/deflate 解压失败")
    }

    private fun inflateOnce(data: ByteArray, nowrap: Boolean): ByteArray? {
        val inflater = Inflater(nowrap)
        return try {
            inflater.setInput(data)
            val out = ByteArrayOutputStream(data.size.coerceAtLeast(64) * 3)
            val buffer = ByteArray(8 * 1024)
            var guard = 0
            while (!inflater.finished() && guard++ < 10_000) {
                val count = try {
                    inflater.inflate(buffer)
                } catch (_: DataFormatException) {
                    return null
                }
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                    continue
                }
                out.write(buffer, 0, count)
            }
            if (out.size() == 0) null else out.toByteArray()
        } finally {
            inflater.end()
        }
    }

    // ===== QQ Music 非标准 Triple DES（Lyrix Apache-2.0 参考实现的 Kotlin 移植） =====

    private val SBOX1 = intArrayOf(
        14, 4, 13, 1, 2, 15, 11, 8, 3, 10, 6, 12, 5, 9, 0, 7,
        0, 15, 7, 4, 14, 2, 13, 1, 10, 6, 12, 11, 9, 5, 3, 8,
        4, 1, 14, 8, 13, 6, 2, 11, 15, 12, 9, 7, 3, 10, 5, 0,
        15, 12, 8, 2, 4, 9, 1, 7, 5, 11, 3, 14, 10, 0, 6, 13,
    )
    private val SBOX2 = intArrayOf(
        15, 1, 8, 14, 6, 11, 3, 4, 9, 7, 2, 13, 12, 0, 5, 10,
        3, 13, 4, 7, 15, 2, 8, 15, 12, 0, 1, 10, 6, 9, 11, 5,
        0, 14, 7, 11, 10, 4, 13, 1, 5, 8, 12, 6, 9, 3, 2, 15,
        13, 8, 10, 1, 3, 15, 4, 2, 11, 6, 7, 12, 0, 5, 14, 9,
    )
    private val SBOX3 = intArrayOf(
        10, 0, 9, 14, 6, 3, 15, 5, 1, 13, 12, 7, 11, 4, 2, 8,
        13, 7, 0, 9, 3, 4, 6, 10, 2, 8, 5, 14, 12, 11, 15, 1,
        13, 6, 4, 9, 8, 15, 3, 0, 11, 1, 2, 12, 5, 10, 14, 7,
        1, 10, 13, 0, 6, 9, 8, 7, 4, 15, 14, 3, 11, 5, 2, 12,
    )
    private val SBOX4 = intArrayOf(
        7, 13, 14, 3, 0, 6, 9, 10, 1, 2, 8, 5, 11, 12, 4, 15,
        13, 8, 11, 5, 6, 15, 0, 3, 4, 7, 2, 12, 1, 10, 14, 9,
        10, 6, 9, 0, 12, 11, 7, 13, 15, 1, 3, 14, 5, 2, 8, 4,
        3, 15, 0, 6, 10, 10, 13, 8, 9, 4, 5, 11, 12, 7, 2, 14,
    )
    private val SBOX5 = intArrayOf(
        2, 12, 4, 1, 7, 10, 11, 6, 8, 5, 3, 15, 13, 0, 14, 9,
        14, 11, 2, 12, 4, 7, 13, 1, 5, 0, 15, 10, 3, 9, 8, 6,
        4, 2, 1, 11, 10, 13, 7, 8, 15, 9, 12, 5, 6, 3, 0, 14,
        11, 8, 12, 7, 1, 14, 2, 13, 6, 15, 0, 9, 10, 4, 5, 3,
    )
    private val SBOX6 = intArrayOf(
        12, 1, 10, 15, 9, 2, 6, 8, 0, 13, 3, 4, 14, 7, 5, 11,
        10, 15, 4, 2, 7, 12, 9, 5, 6, 1, 13, 14, 0, 11, 3, 8,
        9, 14, 15, 5, 2, 8, 12, 3, 7, 0, 4, 10, 1, 13, 11, 6,
        4, 3, 2, 12, 9, 5, 15, 10, 11, 14, 1, 7, 6, 0, 8, 13,
    )
    private val SBOX7 = intArrayOf(
        4, 11, 2, 14, 15, 0, 8, 13, 3, 12, 9, 7, 5, 10, 6, 1,
        13, 0, 11, 7, 4, 9, 1, 10, 14, 3, 5, 12, 2, 15, 8, 6,
        1, 4, 11, 13, 12, 3, 7, 14, 10, 15, 6, 8, 0, 5, 9, 2,
        6, 11, 13, 8, 1, 4, 10, 7, 9, 5, 0, 15, 14, 2, 3, 12,
    )
    private val SBOX8 = intArrayOf(
        13, 2, 8, 4, 6, 15, 11, 1, 10, 9, 3, 14, 5, 0, 12, 7,
        1, 15, 13, 8, 10, 3, 7, 4, 12, 5, 6, 11, 0, 14, 9, 2,
        7, 11, 4, 1, 9, 12, 14, 2, 0, 6, 10, 13, 15, 3, 5, 8,
        2, 1, 14, 7, 4, 10, 8, 13, 15, 12, 9, 0, 3, 5, 6, 11,
    )
    private val KEY_RND_SHIFT = intArrayOf(1, 1, 2, 2, 2, 2, 2, 2, 1, 2, 2, 2, 2, 2, 2, 1)
    private val KEY_PERM_C = intArrayOf(
        56, 48, 40, 32, 24, 16, 8, 0, 57, 49, 41, 33, 25, 17, 9, 1,
        58, 50, 42, 34, 26, 18, 10, 2, 59, 51, 43, 35,
    )
    private val KEY_PERM_D = intArrayOf(
        62, 54, 46, 38, 30, 22, 14, 6, 61, 53, 45, 37, 29, 21, 13, 5,
        60, 52, 44, 36, 28, 20, 12, 4, 27, 19, 11, 3,
    )
    private val KEY_COMPRESSION = intArrayOf(
        13, 16, 10, 23, 0, 4, 2, 27, 14, 5, 20, 9, 22, 18, 11, 3,
        25, 7, 15, 6, 26, 19, 12, 1, 40, 51, 30, 36, 46, 54, 29, 39,
        50, 44, 32, 47, 43, 48, 38, 55, 33, 52, 45, 41, 49, 35, 28, 31,
    )

    private fun bitnum(a: ByteArray, b: Int, c: Int): Int =
        (((a[b / 32 * 4 + 3 - (b % 32) / 8].toInt() ushr (7 - (b % 8))) and 1) shl c)

    private fun bitnumIntr(a: Int, b: Int, c: Int): Int =
        ((a ushr (31 - b)) and 1) shl c

    private fun bitnumIntl(a: Int, b: Int, c: Int): Int =
        ((a shl b) and 0x80000000.toInt()) ushr c

    private fun sboxbit(a: Int): Int =
        (a and 0x20) or ((a and 0x1f) ushr 1) or ((a and 1) shl 4)

    private fun keySchedule(key: ByteArray, mode: Int): Array<ByteArray> {
        var c = 0
        var d = 0
        var bit = 31
        for (i in 0 until 28) {
            c = c or bitnum(key, KEY_PERM_C[i], bit)
            bit--
        }
        bit = 31
        for (i in 0 until 28) {
            d = d or bitnum(key, KEY_PERM_D[i], bit)
            bit--
        }
        val schedule = Array(16) { ByteArray(6) }
        for (i in 0 until 16) {
            val shift = KEY_RND_SHIFT[i]
            c = ((c shl shift) or (c ushr (28 - shift))) and 0xfffffff0.toInt()
            d = ((d shl shift) or (d ushr (28 - shift))) and 0xfffffff0.toInt()
            val target = if (mode == DES_DECRYPT) 15 - i else i
            val out = schedule[target]
            for (j in 0 until 24) {
                out[j / 8] = (out[j / 8].toInt() or bitnumIntr(c, KEY_COMPRESSION[j], 7 - (j % 8))).toByte()
            }
            for (j in 24 until 48) {
                out[j / 8] = (out[j / 8].toInt() or bitnumIntr(d, KEY_COMPRESSION[j] - 27, 7 - (j % 8))).toByte()
            }
        }
        return schedule
    }

    private fun ip(input: ByteArray): IntArray {
        val state = IntArray(2)
        state[0] = bitnum(input, 57, 31) or bitnum(input, 49, 30) or bitnum(input, 41, 29) or
            bitnum(input, 33, 28) or bitnum(input, 25, 27) or bitnum(input, 17, 26) or
            bitnum(input, 9, 25) or bitnum(input, 1, 24) or bitnum(input, 59, 23) or
            bitnum(input, 51, 22) or bitnum(input, 43, 21) or bitnum(input, 35, 20) or
            bitnum(input, 27, 19) or bitnum(input, 19, 18) or bitnum(input, 11, 17) or
            bitnum(input, 3, 16) or bitnum(input, 61, 15) or bitnum(input, 53, 14) or
            bitnum(input, 45, 13) or bitnum(input, 37, 12) or bitnum(input, 29, 11) or
            bitnum(input, 21, 10) or bitnum(input, 13, 9) or bitnum(input, 5, 8) or
            bitnum(input, 63, 7) or bitnum(input, 55, 6) or bitnum(input, 47, 5) or
            bitnum(input, 39, 4) or bitnum(input, 31, 3) or bitnum(input, 23, 2) or
            bitnum(input, 15, 1) or bitnum(input, 7, 0)
        state[1] = bitnum(input, 56, 31) or bitnum(input, 48, 30) or bitnum(input, 40, 29) or
            bitnum(input, 32, 28) or bitnum(input, 24, 27) or bitnum(input, 16, 26) or
            bitnum(input, 8, 25) or bitnum(input, 0, 24) or bitnum(input, 58, 23) or
            bitnum(input, 50, 22) or bitnum(input, 42, 21) or bitnum(input, 34, 20) or
            bitnum(input, 26, 19) or bitnum(input, 18, 18) or bitnum(input, 10, 17) or
            bitnum(input, 2, 16) or bitnum(input, 60, 15) or bitnum(input, 52, 14) or
            bitnum(input, 44, 13) or bitnum(input, 36, 12) or bitnum(input, 28, 11) or
            bitnum(input, 20, 10) or bitnum(input, 12, 9) or bitnum(input, 4, 8) or
            bitnum(input, 62, 7) or bitnum(input, 54, 6) or bitnum(input, 46, 5) or
            bitnum(input, 38, 4) or bitnum(input, 30, 3) or bitnum(input, 22, 2) or
            bitnum(input, 14, 1) or bitnum(input, 6, 0)
        return state
    }

    private fun invIp(state: IntArray): ByteArray {
        val out = ByteArray(8)
        out[3] = (bitnumIntr(state[1], 7, 7) or bitnumIntr(state[0], 7, 6) or
            bitnumIntr(state[1], 15, 5) or bitnumIntr(state[0], 15, 4) or
            bitnumIntr(state[1], 23, 3) or bitnumIntr(state[0], 23, 2) or
            bitnumIntr(state[1], 31, 1) or bitnumIntr(state[0], 31, 0)).toByte()
        out[2] = (bitnumIntr(state[1], 6, 7) or bitnumIntr(state[0], 6, 6) or
            bitnumIntr(state[1], 14, 5) or bitnumIntr(state[0], 14, 4) or
            bitnumIntr(state[1], 22, 3) or bitnumIntr(state[0], 22, 2) or
            bitnumIntr(state[1], 30, 1) or bitnumIntr(state[0], 30, 0)).toByte()
        out[1] = (bitnumIntr(state[1], 5, 7) or bitnumIntr(state[0], 5, 6) or
            bitnumIntr(state[1], 13, 5) or bitnumIntr(state[0], 13, 4) or
            bitnumIntr(state[1], 21, 3) or bitnumIntr(state[0], 21, 2) or
            bitnumIntr(state[1], 29, 1) or bitnumIntr(state[0], 29, 0)).toByte()
        out[0] = (bitnumIntr(state[1], 4, 7) or bitnumIntr(state[0], 4, 6) or
            bitnumIntr(state[1], 12, 5) or bitnumIntr(state[0], 12, 4) or
            bitnumIntr(state[1], 20, 3) or bitnumIntr(state[0], 20, 2) or
            bitnumIntr(state[1], 28, 1) or bitnumIntr(state[0], 28, 0)).toByte()
        out[7] = (bitnumIntr(state[1], 3, 7) or bitnumIntr(state[0], 3, 6) or
            bitnumIntr(state[1], 11, 5) or bitnumIntr(state[0], 11, 4) or
            bitnumIntr(state[1], 19, 3) or bitnumIntr(state[0], 19, 2) or
            bitnumIntr(state[1], 27, 1) or bitnumIntr(state[0], 27, 0)).toByte()
        out[6] = (bitnumIntr(state[1], 2, 7) or bitnumIntr(state[0], 2, 6) or
            bitnumIntr(state[1], 10, 5) or bitnumIntr(state[0], 10, 4) or
            bitnumIntr(state[1], 18, 3) or bitnumIntr(state[0], 18, 2) or
            bitnumIntr(state[1], 26, 1) or bitnumIntr(state[0], 26, 0)).toByte()
        out[5] = (bitnumIntr(state[1], 1, 7) or bitnumIntr(state[0], 1, 6) or
            bitnumIntr(state[1], 9, 5) or bitnumIntr(state[0], 9, 4) or
            bitnumIntr(state[1], 17, 3) or bitnumIntr(state[0], 17, 2) or
            bitnumIntr(state[1], 25, 1) or bitnumIntr(state[0], 25, 0)).toByte()
        out[4] = (bitnumIntr(state[1], 0, 7) or bitnumIntr(state[0], 0, 6) or
            bitnumIntr(state[1], 8, 5) or bitnumIntr(state[0], 8, 4) or
            bitnumIntr(state[1], 16, 3) or bitnumIntr(state[0], 16, 2) or
            bitnumIntr(state[1], 24, 1) or bitnumIntr(state[0], 24, 0)).toByte()
        return out
    }

    private fun f(input: Int, key: ByteArray): Int {
        val lrg = ByteArray(6)
        val t1 = bitnumIntl(input, 31, 0) or ((input and 0xf0000000.toInt()) ushr 1) or
            bitnumIntl(input, 4, 5) or bitnumIntl(input, 3, 6) or
            ((input and 0x0f000000) ushr 3) or bitnumIntl(input, 8, 11) or
            bitnumIntl(input, 7, 12) or ((input and 0x00f00000) ushr 5) or
            bitnumIntl(input, 12, 17) or bitnumIntl(input, 11, 18) or
            ((input and 0x000f0000) ushr 7) or bitnumIntl(input, 16, 23)
        val t2 = bitnumIntl(input, 15, 0) or ((input and 0x0000f000) shl 15) or
            bitnumIntl(input, 20, 5) or bitnumIntl(input, 19, 6) or
            ((input and 0x00000f00) shl 13) or bitnumIntl(input, 24, 11) or
            bitnumIntl(input, 23, 12) or ((input and 0x000000f0) shl 11) or
            bitnumIntl(input, 28, 17) or bitnumIntl(input, 27, 18) or
            ((input and 0x0000000f) shl 9) or bitnumIntl(input, 0, 23)
        lrg[0] = ((t1 ushr 24) and 0xff).toByte()
        lrg[1] = ((t1 ushr 16) and 0xff).toByte()
        lrg[2] = ((t1 ushr 8) and 0xff).toByte()
        lrg[3] = ((t2 ushr 24) and 0xff).toByte()
        lrg[4] = ((t2 ushr 16) and 0xff).toByte()
        lrg[5] = ((t2 ushr 8) and 0xff).toByte()
        for (i in 0 until 6) {
            lrg[i] = (lrg[i].toInt() xor key[i].toInt()).toByte()
        }
        val v = (SBOX1[sboxbit((lrg[0].toInt() and 0xff) ushr 2)] shl 28) or
            (SBOX2[sboxbit(((lrg[0].toInt() and 0x03) shl 4) or ((lrg[1].toInt() and 0xff) ushr 4))] shl 24) or
            (SBOX3[sboxbit(((lrg[1].toInt() and 0x0f) shl 2) or ((lrg[2].toInt() and 0xff) ushr 6))] shl 20) or
            (SBOX4[sboxbit(lrg[2].toInt() and 0x3f)] shl 16) or
            (SBOX5[sboxbit((lrg[3].toInt() and 0xff) ushr 2)] shl 12) or
            (SBOX6[sboxbit(((lrg[3].toInt() and 0x03) shl 4) or ((lrg[4].toInt() and 0xff) ushr 4))] shl 8) or
            (SBOX7[sboxbit(((lrg[4].toInt() and 0x0f) shl 2) or ((lrg[5].toInt() and 0xff) ushr 6))] shl 4) or
            SBOX8[sboxbit(lrg[5].toInt() and 0x3f)]
        return bitnumIntl(v, 15, 0) or bitnumIntl(v, 6, 1) or bitnumIntl(v, 19, 2) or
            bitnumIntl(v, 20, 3) or bitnumIntl(v, 28, 4) or bitnumIntl(v, 11, 5) or
            bitnumIntl(v, 27, 6) or bitnumIntl(v, 16, 7) or bitnumIntl(v, 0, 8) or
            bitnumIntl(v, 14, 9) or bitnumIntl(v, 22, 10) or bitnumIntl(v, 25, 11) or
            bitnumIntl(v, 4, 12) or bitnumIntl(v, 17, 13) or bitnumIntl(v, 30, 14) or
            bitnumIntl(v, 9, 15) or bitnumIntl(v, 1, 16) or bitnumIntl(v, 7, 17) or
            bitnumIntl(v, 23, 18) or bitnumIntl(v, 13, 19) or bitnumIntl(v, 31, 20) or
            bitnumIntl(v, 26, 21) or bitnumIntl(v, 2, 22) or bitnumIntl(v, 8, 23) or
            bitnumIntl(v, 18, 24) or bitnumIntl(v, 12, 25) or bitnumIntl(v, 29, 26) or
            bitnumIntl(v, 5, 27) or bitnumIntl(v, 21, 28) or bitnumIntl(v, 10, 29) or
            bitnumIntl(v, 3, 30) or bitnumIntl(v, 24, 31)
    }

    private fun cryptBlock(input: ByteArray, key: Array<ByteArray>): ByteArray {
        var state = ip(input)
        for (i in 0 until 15) {
            val t = state[1]
            state[1] = f(state[1], key[i]) xor state[0]
            state[0] = t
        }
        state[0] = state[0] xor f(state[1], key[15])
        return invIp(state)
    }

    private fun tripleDesKeySetup(key: ByteArray, mode: Int): Array<Array<ByteArray>> {
        require(key.size == 24)
        val out = Array(3) { Array(16) { ByteArray(6) } }
        if (mode == DES_ENCRYPT) {
            out[0] = keySchedule(key.copyOfRange(0, 8), mode)
            out[1] = keySchedule(key.copyOfRange(8, 16), DES_DECRYPT)
            out[2] = keySchedule(key.copyOfRange(16, 24), mode)
        } else {
            out[2] = keySchedule(key.copyOfRange(0, 8), mode)
            out[1] = keySchedule(key.copyOfRange(8, 16), DES_ENCRYPT)
            out[0] = keySchedule(key.copyOfRange(16, 24), mode)
        }
        return out
    }

    private fun tripleDesCrypt(input: ByteArray, schedule: Array<Array<ByteArray>>): ByteArray {
        val tmp1 = cryptBlock(input, schedule[0])
        val tmp2 = cryptBlock(tmp1, schedule[1])
        return cryptBlock(tmp2, schedule[2])
    }
}
