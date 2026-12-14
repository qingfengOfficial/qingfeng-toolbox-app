package com.toolbox.allinone.reader

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.Charset
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream

/**
 * Bounded HTTP response decoding shared by the Reader source transport and java.ajax bridge.
 *
 * The byte limit is applied to the compressed input and again after every decompression layer,
 * preventing a small compressed response from expanding without bound in the app process.
 */
internal object ReaderSourceResponseDecoder {
    private val contentTypeCharset = Regex("(?i)(?:^|;)\\s*charset\\s*=\\s*[\\\"']?([^;\\\"'\\s]+)")
    private val htmlMetaCharset = Regex("(?i)<meta\\b[^>]*?charset\\s*=\\s*[\\\"']?([a-z0-9._:-]+)")
    private val htmlMetaContentCharset = Regex("(?i)<meta\\b[^>]*?content\\s*=\\s*[\\\"'][^\\\"']*?charset\\s*=\\s*([a-z0-9._:-]+)")
    private val xmlCharset = Regex("(?i)<\\?xml\\b[^>]*?encoding\\s*=\\s*[\\\"']([a-z0-9._:-]+)[\\\"']")

    fun readBoundedResponse(input: InputStream, contentEncoding: String?, maxBytes: Int): ByteArray {
        require(maxBytes > 0) { "响应大小上限必须大于 0" }
        val compressed = readBounded(input, maxBytes, "来源返回内容超过安全上限")
        val encodings = contentEncoding.orEmpty()
            .split(',')
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotBlank() && it != "identity" }
        if (encodings.isEmpty()) return compressed

        var decoded = compressed
        for (encoding in encodings.asReversed()) {
            decoded = when (encoding) {
                "gzip", "x-gzip" -> GZIPInputStream(ByteArrayInputStream(decoded)).use {
                    readBounded(it, maxBytes, "解压后的书源响应超过安全上限")
                }
                "deflate" -> inflateDeflate(decoded, maxBytes)
                else -> throw IllegalArgumentException("书源返回了暂不支持的压缩格式：$encoding")
            }
        }
        return decoded
    }

    fun decode(bytes: ByteArray, contentType: String?, preferredCharset: String? = null): String {
        if (bytes.isEmpty()) return ""
        val (bomCharset, bomLength) = detectBom(bytes)
        val headerCharset = contentTypeCharset.find(contentType.orEmpty())?.groupValues?.getOrNull(1)
            ?.let(::safeCharset)
        val preferred = preferredCharset?.let(::safeCharset)
        val prefix = bytes.copyOfRange(0, minOf(bytes.size, 8192)).toString(Charsets.ISO_8859_1)
        val metaCharset = htmlMetaCharset.find(prefix)?.groupValues?.getOrNull(1)?.let(::safeCharset)
            ?: htmlMetaContentCharset.find(prefix)?.groupValues?.getOrNull(1)?.let(::safeCharset)
            ?: xmlCharset.find(prefix)?.groupValues?.getOrNull(1)?.let(::safeCharset)
        val charset = bomCharset ?: headerCharset ?: preferred ?: metaCharset ?: Charsets.UTF_8
        return String(bytes, bomLength, bytes.size - bomLength, charset)
    }

    private fun detectBom(bytes: ByteArray): Pair<Charset?, Int> = when {
        bytes.size >= 4 && bytes[0] == 0x00.toByte() && bytes[1] == 0x00.toByte() &&
            bytes[2] == 0xFE.toByte() && bytes[3] == 0xFF.toByte() -> safeCharset("UTF-32BE")?.let { it to 4 } ?: (null to 0)
        bytes.size >= 4 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() &&
            bytes[2] == 0x00.toByte() && bytes[3] == 0x00.toByte() -> safeCharset("UTF-32LE")?.let { it to 4 } ?: (null to 0)
        bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() -> Charsets.UTF_8 to 3
        bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() -> Charsets.UTF_16BE to 2
        bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() -> Charsets.UTF_16LE to 2
        else -> null to 0
    }

    private fun safeCharset(name: String): Charset? = runCatching {
        Charset.forName(name.trim().trim('"', '\''))
    }.getOrNull()

    private fun inflateDeflate(bytes: ByteArray, maxBytes: Int): ByteArray {
        val zlibResult = runCatching {
            InflaterInputStream(ByteArrayInputStream(bytes), Inflater()).use {
                readBounded(it, maxBytes, "解压后的书源响应超过安全上限")
            }
        }
        if (zlibResult.isSuccess) return zlibResult.getOrThrow()
        // A small number of older servers use raw DEFLATE instead of the zlib-wrapped form.
        return InflaterInputStream(ByteArrayInputStream(bytes), Inflater(true)).use {
            readBounded(it, maxBytes, "解压后的书源响应超过安全上限")
        }
    }

    private fun readBounded(input: InputStream, maxBytes: Int, errorMessage: String): ByteArray {
        val output = ByteArrayOutputStream(minOf(maxBytes, 16 * 1024))
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count == 0) continue
            total += count
            require(total <= maxBytes) { errorMessage }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }
}
