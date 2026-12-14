package com.toolbox.allinone.reader

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.GZIPOutputStream

/** Standalone JVM smoke checks for bounded Reader source HTTP response decoding. */
fun main() {
    val chinese = "清风工具箱阅读器：书源搜索、书籍详情、目录和正文"
    val gbk = chinese.toByteArray(Charset.forName("GBK"))
    val gbkHtml = "<meta charset=\"gbk\"><title>".toByteArray(Charsets.US_ASCII) +
        gbk + "</title>".toByteArray(Charsets.US_ASCII)
    val checks = mutableListOf<Pair<String, Boolean>>()
    checks += "HTML meta charset detects GBK" to (
        ReaderSourceResponseDecoder.decode(gbkHtml, "text/html") == "<meta charset=\"gbk\"><title>$chinese</title>"
    )
    checks += "explicit response charset detects GBK" to (
        ReaderSourceResponseDecoder.decode(gbk, "text/plain", "GBK") == chinese
    )
    checks += "HTTP charset is honored" to (
        ReaderSourceResponseDecoder.decode(gbk, "text/plain; charset=GBK") == chinese
    )
    val utf8Bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + chinese.toByteArray(Charsets.UTF_8)
    checks += "UTF-8 BOM is removed and honored" to (
        ReaderSourceResponseDecoder.decode(utf8Bom, "text/plain; charset=GBK") == chinese
    )

    val gzipBytes = ByteArrayOutputStream().also { out ->
        GZIPOutputStream(out).use { it.write(chinese.toByteArray(Charsets.UTF_8)) }
    }.toByteArray()
    val gzipDecoded = ReaderSourceResponseDecoder.readBoundedResponse(ByteArrayInputStream(gzipBytes), "gzip", 4096)
    checks += "gzip response is decompressed" to (
        ReaderSourceResponseDecoder.decode(gzipDecoded, "text/plain") == chinese
    )

    val deflateBytes = ByteArrayOutputStream().also { out ->
        DeflaterOutputStream(out).use { it.write(chinese.toByteArray(Charsets.UTF_8)) }
    }.toByteArray()
    val deflateDecoded = ReaderSourceResponseDecoder.readBoundedResponse(ByteArrayInputStream(deflateBytes), "deflate", 4096)
    checks += "zlib deflate response is decompressed" to (
        ReaderSourceResponseDecoder.decode(deflateDecoded, "text/plain") == chinese
    )

    val rawDeflate = ByteArrayOutputStream().also { out ->
        DeflaterOutputStream(out, Deflater(Deflater.DEFAULT_COMPRESSION, true)).use {
            it.write(chinese.toByteArray(Charsets.UTF_8))
        }
    }.toByteArray()
    val rawDeflateDecoded = ReaderSourceResponseDecoder.readBoundedResponse(ByteArrayInputStream(rawDeflate), "deflate", 4096)
    checks += "raw deflate response is decompressed" to (
        ReaderSourceResponseDecoder.decode(rawDeflateDecoded, "text/plain") == chinese
    )

    val gzipBomb = ByteArrayOutputStream().also { out ->
        GZIPOutputStream(out).use { it.write(ByteArray(8192) { 65 }) }
    }.toByteArray()
    checks += "decompressed response limit blocks expansion" to runCatching {
        ReaderSourceResponseDecoder.readBoundedResponse(ByteArrayInputStream(gzipBomb), "gzip", 1024)
    }.isFailure

    checks.forEach { (label, passed) -> println("${if (passed) "PASS" else "FAIL"} $label") }
    check(checks.all { it.second }) { "${checks.count { it.second }}/${checks.size} Reader response decoder checks passed" }
    println("${checks.size}/${checks.size} Round120 response decoder smoke checks passed")
}
