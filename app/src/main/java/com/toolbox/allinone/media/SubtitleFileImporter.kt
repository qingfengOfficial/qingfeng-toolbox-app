package com.toolbox.allinone.media

import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.Charset

/**
 * Copies user-selected subtitle documents into a bounded UTF-8 cache before giving them to
 * Media3. This avoids keeping a transient SAF grant alive for the whole playback session and
 * normalizes common UTF-8 / UTF-16 / Chinese legacy encodings.
 */
internal object SubtitleFileImporter {
    private const val MAX_SUBTITLE_BYTES = 2 * 1024 * 1024
    private const val MAX_CACHE_BYTES = 12 * 1024 * 1024L
    private const val MAX_CACHE_FILES = 12

    data class ImportedSubtitle(val file: File, val format: String)

    @Synchronized
    fun import(context: Context, source: Uri): ImportedSubtitle {
        val resolver = context.contentResolver
        val displayName = source.lastPathSegment.orEmpty().substringAfterLast('/')
        val extension = displayName.substringAfterLast('.', "").lowercase()
        val contentType = resolver.getType(source).orEmpty().lowercase()
        val inferredFormat = when {
            extension in setOf("srt", "vtt", "ass", "ssa") -> extension
            contentType.contains("subrip") -> "srt"
            contentType.contains("vtt") -> "vtt"
            contentType.contains("ssa") || contentType.contains("ass") -> "ass"
            else -> "srt"
        }

        val raw = ByteArrayOutputStream()
        resolver.openInputStream(source)?.use { input ->
            val buffer = ByteArray(8 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(raw.size() + count <= MAX_SUBTITLE_BYTES) {
                    "字幕文件超过 2 MB 限制，请选择较小的字幕文件"
                }
                raw.write(buffer, 0, count)
            }
        } ?: error("无法读取字幕文件，请重新选择")
        val bytes = raw.toByteArray()
        require(bytes.isNotEmpty()) { "字幕文件为空" }

        val decoded = decodeText(bytes)
            .replace("\u0000", "")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .trimStart('\uFEFF')
            .trim()
        require(decoded.isNotBlank()) { "字幕内容为空或编码无法识别" }
        require(decoded.length <= MAX_SUBTITLE_BYTES) { "字幕文本超过安全长度限制" }

        val format = when {
            decoded.startsWith("WEBVTT", ignoreCase = true) -> "vtt"
            decoded.contains("[Events]", ignoreCase = true) && decoded.contains("Dialogue:", ignoreCase = true) -> "ass"
            else -> inferredFormat
        }
        validateContent(decoded, format)

        val normalizedBytes = decoded.toByteArray(Charsets.UTF_8)
        val digest = MessageDigest.getInstance("SHA-256").digest(normalizedBytes)
            .joinToString("") { "%02x".format(it) }
        val directory = File(context.cacheDir, "normalized_subtitles")
        check(directory.exists() || directory.mkdirs()) { "无法创建字幕缓存目录" }
        val target = File(directory, "subtitle-$digest.$format")
        if (!target.exists() || target.length() != normalizedBytes.size.toLong()) {
            val temporary = File(directory, "${target.name}.tmp-${System.nanoTime()}")
            try {
                temporary.outputStream().buffered().use { it.write(normalizedBytes) }
                if (!temporary.renameTo(target)) {
                    temporary.copyTo(target, overwrite = true)
                    temporary.delete()
                }
            } finally {
                if (temporary.exists()) temporary.delete()
            }
        }
        pruneCache(directory, target)
        return ImportedSubtitle(target, format)
    }

    private fun decodeText(bytes: ByteArray): String {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        val utf8 = runCatching {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString()
        }.getOrNull()
        if (utf8 != null) return utf8
        val chineseCharset = runCatching { Charset.forName("GB18030") }
            .getOrElse { Charset.forName("GBK") }
        return String(bytes, chineseCharset)
    }

    private fun validateContent(text: String, format: String) {
        when (format) {
            "vtt" -> require(
                text.startsWith("WEBVTT", ignoreCase = true) && hasTimestampCue(text),
            ) { "VTT 字幕缺少文件头或有效时间轴" }
            "ass", "ssa" -> require(
                text.contains("[Events]", ignoreCase = true) && text.contains("Dialogue:", ignoreCase = true),
            ) { "ASS/SSA 字幕缺少 Events 或 Dialogue 数据" }
            else -> require(hasTimestampCue(text)) { "SRT 字幕缺少有效时间轴（例如 00:00:01,000 --> 00:00:03,000）" }
        }
    }

    private fun hasTimestampCue(text: String): Boolean =
        Regex("(?m)(?:\\d{1,2}:)?\\d{2}:\\d{2}[,.]\\d{1,3}\\s*-->\\s*(?:\\d{1,2}:)?\\d{2}:\\d{2}[,.]\\d{1,3}")
            .containsMatchIn(text)

    private fun pruneCache(directory: File, keep: File) {
        val files = directory.listFiles()?.filter { it.isFile && !it.name.contains(".tmp-") }
            ?.sortedBy { it.lastModified() }
            .orEmpty()
        var total = files.sumOf { it.length() }
        var count = files.size
        for (file in files) {
            if (count <= MAX_CACHE_FILES && total <= MAX_CACHE_BYTES) break
            if (file == keep) continue
            val length = file.length()
            if (file.delete()) {
                total -= length
                count--
            }
        }
    }
}
