package com.toolbox.reader.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.Charset

class TxtChapterDetectorTest {

    private fun rules(): List<TocRule> {
        val json = javaClass.classLoader!!
            .getResourceAsStream("reader/txt_toc_rules.json")!!
            .bufferedReader()
            .use { it.readText() }
        return LegadoTocRules.parse(json)
    }

    @Test
    fun `detects conventional chinese chapter titles`() {
        val text = buildString {
            append("书名：测试小说\n作者：某人\n\n")
            append("第一章 起点\n")
            append("第一章正文。".repeat(50))
            append("\n\n第二章 转折\n")
            append("第二章正文。".repeat(50))
            append("\n\n第三章 结局\n")
            append("第三章正文。".repeat(50))
        }
        val chapters = TxtChapterDetector.detect(text, rules())
        assertTrue("应至少识别出 3 章：$chapters", chapters.size >= 3)
        assertEquals("前言", chapters.first().title)
        val titles = chapters.map { it.title }
        assertTrue(titles.contains("第一章 起点"))
        assertTrue(titles.contains("第二章 转折"))
        assertEquals(0, chapters.first().start)
        // 章节区间必须连续且覆盖全文
        chapters.zipWithNext().forEach { (a, b) -> assertEquals(a.end, b.start) }
        assertEquals(text.length, chapters.last().end)
        // 正文区间应包含章节标题本身（Legado 语义）
        val second = chapters.first { it.title == "第二章 转折" }
        assertTrue(text.substring(second.start, second.end).startsWith("第二章 转折"))
    }

    @Test
    fun `falls back to fixed blocks when no title matches`() {
        val text = "没有章节标题的纯文本。\n".repeat(2000)
        val chapters = TxtChapterDetector.detect(text, rules())
        println("fallback chapters=" + chapters.take(6).map { it.title })
        assertTrue(chapters.isNotEmpty())
        val bad = chapters.filterNot { it.title.startsWith("第") && it.title.endsWith("章") }
        assertTrue("非预期标题：" + bad.take(5).map { it.title } + " 共" + chapters.size + "章", bad.isEmpty())
        assertEquals(text.length, chapters.last().end)
    }

    @Test
    fun `charset probe handles utf8 gbk and bom`() {
        val chinese = "第一章 测试编码\n正文内容，包含中文标点。".repeat(20)
        val utf8 = chinese.toByteArray(Charsets.UTF_8)
        assertEquals(Charsets.UTF_8, BookCharsetProbe.detect(utf8.copyOf(4096)).charset)

        val gbk = chinese.toByteArray(Charset.forName("GBK"))
        val detected = BookCharsetProbe.detect(gbk.copyOf(4096))
        assertEquals(chinese, BookCharsetProbe.decode(gbk, detected).take(chinese.length))

        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + utf8
        val bomDetection = BookCharsetProbe.detect(bom.copyOf(4096))
        assertEquals(3, bomDetection.bomBytes)
        assertEquals(chinese, BookCharsetProbe.decode(bom, bomDetection).take(chinese.length))
    }

    @Test
    fun `utf8 sample cut inside a multibyte character still detects utf8`() {
        val text = "第1章 采样截断\n正文。".repeat(300)
        val bytes = text.toByteArray(Charsets.UTF_8)
        // 8192 字节窗口正好切在汉字中间：旧逻辑会误判成 GB18030
        val window = bytes.copyOf(minOf(8192, bytes.size))
        assertEquals(Charsets.UTF_8, BookCharsetProbe.detect(window).charset)
    }

    @Test
    fun `bomless utf16 chinese is detected as utf16le`() {
        val text = "第一章 无BOM的UTF16文本，中文占多数内容。".repeat(40)
        val bytes = text.toByteArray(Charsets.UTF_16LE)
        val detection = BookCharsetProbe.detect(bytes.copyOf(minOf(8192, bytes.size)))
        assertEquals(Charsets.UTF_16LE, detection.charset)
    }
}
