package com.toolbox.allinone.filetools

import org.mozilla.universalchardet.UniversalDetector
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * Defensive local text decoder for mixed Android / Windows / legacy Chinese files.
 * It prefers BOM and valid UTF-8, then falls back to common local encodings.
 */
data class DecodedText(
    val text: String,
    val encoding: String
)

object FileTextDecoder {
    private val fallbackCharsets = listOf(
        "GB18030",
        "GBK",
        "Big5",
        "windows-1252",
        "ISO-8859-1"
    ).mapNotNull { name -> runCatching { Charset.forName(name) }.getOrNull() }

    fun decode(data: ByteArray): DecodedText {
        if (data.isEmpty()) return DecodedText("", "UTF-8")
        bom(data)?.let { return it }
        if (isValidUtf8(data)) return DecodedText(normalize(String(data, Charsets.UTF_8)), "UTF-8")

        val detected = detectCharset(data)
        val pool = (listOfNotNull(detected) + fallbackCharsets).distinctBy { it.name() }
        val candidates = pool.map { charset ->
            charset to score(String(data, charset))
        }.sortedByDescending { it.second }
        val best = candidates.firstOrNull()?.first ?: Charsets.UTF_8
        val label = best.name().uppercase()
        return DecodedText(normalize(String(data, best)), label)
    }

    private fun bom(data: ByteArray): DecodedText? = when {
        data.size >= 3 && data[0] == 0xEF.toByte() && data[1] == 0xBB.toByte() && data[2] == 0xBF.toByte() ->
            DecodedText(normalize(String(data, 3, data.size - 3, Charsets.UTF_8)), "UTF-8 BOM")
        data.size >= 2 && data[0] == 0xFF.toByte() && data[1] == 0xFE.toByte() ->
            DecodedText(normalize(String(data, 2, data.size - 2, Charsets.UTF_16LE)), "UTF-16 LE")
        data.size >= 2 && data[0] == 0xFE.toByte() && data[1] == 0xFF.toByte() ->
            DecodedText(normalize(String(data, 2, data.size - 2, Charsets.UTF_16BE)), "UTF-16 BE")
        else -> null
    }

    private fun detectCharset(data: ByteArray): Charset? {
        val name = runCatching {
            UniversalDetector.detectCharset(ByteArrayInputStream(data))
        }.getOrNull() ?: return null
        return runCatching { Charset.forName(name) }.getOrNull()
    }

    private fun isValidUtf8(data: ByteArray): Boolean = runCatching {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(data))
        true
    }.getOrDefault(false)

    private fun score(value: String): Int {
        if (value.isEmpty()) return 0
        var score = 0
        value.forEach { ch ->
            when {
                ch == '\uFFFD' -> score -= 20
                ch == '\u0000' -> score -= 10
                Character.isISOControl(ch) && ch != '\n' && ch != '\r' && ch != '\t' -> score -= 4
                ch in '\u4E00'..'\u9FFF' -> score += 3
                ch.isLetterOrDigit() || ch.isWhitespace() -> score += 1
            }
        }
        return score
    }

    fun normalize(value: String): String = buildString(value.length) {
        value.replace('\uFEFF', ' ')
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .forEach { ch ->
                when {
                    ch == '\u0000' -> Unit
                    ch == '\u00A0' -> append(' ')
                    else -> append(ch)
                }
            }
    }.trimEnd()
}
