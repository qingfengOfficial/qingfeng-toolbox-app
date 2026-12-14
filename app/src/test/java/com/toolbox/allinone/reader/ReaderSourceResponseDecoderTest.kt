package com.toolbox.allinone.reader

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.GZIPOutputStream

/**
 * JVM coverage for the bounded HTTP response decoder used by reader book sources.
 * These tests exercise the real decoding code, not source-text contracts.
 */
class ReaderSourceResponseDecoderTest {

    @Test
    fun decodesUtf8Bom() {
        val text = "你好，书源"
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
            text.toByteArray(Charsets.UTF_8)
        assertEquals(text, ReaderSourceResponseDecoder.decode(bytes, "text/html"))
    }

    @Test
    fun contentTypeCharsetWinsOverMeta() {
        val gbk = Charset.forName("GBK")
        val payload = "<html><head><meta charset=\"utf-8\"></head><body>中文测试</body></html>"
        val bytes = payload.toByteArray(gbk)
        assertEquals(payload, ReaderSourceResponseDecoder.decode(bytes, "text/html; charset=GBK"))
    }

    @Test
    fun htmlMetaCharsetIsUsedWhenHeaderMissing() {
        val gbk = Charset.forName("GBK")
        val payload = "<html><head><meta charset=\"gbk\"></head><body>中文内容</body></html>"
        val bytes = payload.toByteArray(gbk)
        assertEquals(payload, ReaderSourceResponseDecoder.decode(bytes, null))
    }

    @Test
    fun preferredCharsetIsUsedWhenNoBomOrHeaderOrMeta() {
        val gbk = Charset.forName("GBK")
        val text = "偏好编码"
        val bytes = text.toByteArray(gbk)
        assertEquals(text, ReaderSourceResponseDecoder.decode(bytes, null, "GBK"))
    }

    @Test
    fun gzipResponseIsDecoded() {
        val text = "压缩正文".toByteArray(Charsets.UTF_8)
        val compressed = gzip(text)
        val decoded = ReaderSourceResponseDecoder.readBoundedResponse(
            ByteArrayInputStream(compressed),
            "gzip",
            4096,
        )
        assertArrayEquals(text, decoded)
    }

    @Test
    fun zlibDeflateResponseIsDecoded() {
        val text = "deflate 正文".toByteArray(Charsets.UTF_8)
        val compressed = zlibDeflate(text)
        val decoded = ReaderSourceResponseDecoder.readBoundedResponse(
            ByteArrayInputStream(compressed),
            "deflate",
            4096,
        )
        assertArrayEquals(text, decoded)
    }

    @Test
    fun rawDeflateResponseIsDecodedAsFallback() {
        val text = "raw deflate".toByteArray(Charsets.UTF_8)
        val compressed = rawDeflate(text)
        val decoded = ReaderSourceResponseDecoder.readBoundedResponse(
            ByteArrayInputStream(compressed),
            "deflate",
            4096,
        )
        assertArrayEquals(text, decoded)
    }

    @Test
    fun oversizedCompressedInputIsRejected() {
        val failure = runCatching {
            ReaderSourceResponseDecoder.readBoundedResponse(
                ByteArrayInputStream(ByteArray(2048)),
                null,
                1024,
            )
        }
        assertTrue(failure.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun oversizedDecompressedInputIsRejected() {
        val failure = runCatching {
            ReaderSourceResponseDecoder.readBoundedResponse(
                ByteArrayInputStream(gzip(ByteArray(2048))),
                "gzip",
                1024,
            )
        }
        assertTrue(failure.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun unsupportedContentEncodingIsRejected() {
        val failure = runCatching {
            ReaderSourceResponseDecoder.readBoundedResponse(
                ByteArrayInputStream(byteArrayOf(1, 2, 3)),
                "br",
                1024,
            )
        }
        assertTrue(failure.exceptionOrNull() is IllegalArgumentException)
    }

    private fun gzip(data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(data) }
        return out.toByteArray()
    }

    private fun zlibDeflate(data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        DeflaterOutputStream(out).use { it.write(data) }
        return out.toByteArray()
    }

    private fun rawDeflate(data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        DeflaterOutputStream(out, Deflater(Deflater.DEFAULT_COMPRESSION, true)).use { it.write(data) }
        return out.toByteArray()
    }
}
