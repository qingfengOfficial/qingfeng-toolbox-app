package com.toolbox.reader.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class EpubBookTest {

    private fun buildEpub(): File {
        val file = File.createTempFile("reader-core-test", ".epub")
        file.deleteOnExit()
        ZipOutputStream(file.outputStream()).use { zip ->
            fun put(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            put("mimetype", "application/epub+zip")
            put(
                "META-INF/container.xml",
                """<?xml version="1.0"?>
                   <container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                     <rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/></rootfiles>
                   </container>""",
            )
            put(
                "OEBPS/content.opf",
                """<?xml version="1.0" encoding="utf-8"?>
                   <package xmlns="http://www.idpf.org/2007/opf" version="2.0">
                     <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                       <dc:title>移植测试书</dc:title>
                       <dc:creator>测试作者</dc:creator>
                       <dc:description>用于验证 EPUB 解析。</dc:description>
                     </metadata>
                     <manifest>
                       <item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>
                       <item id="c1" href="text/ch1.xhtml" media-type="application/xhtml+xml"/>
                       <item id="c2" href="text/ch2.xhtml" media-type="application/xhtml+xml"/>
                     </manifest>
                     <spine toc="ncx"><itemref idref="c1"/><itemref idref="c2"/></spine>
                   </package>""",
            )
            put(
                "OEBPS/toc.ncx",
                """<?xml version="1.0"?>
                   <ncx xmlns="http://www.daisy.org/z3986/2005/ncx/">
                     <navMap>
                       <navPoint id="n1"><navLabel><text>第一章 启程</text></navLabel><content src="text/ch1.xhtml"/></navPoint>
                       <navPoint id="n2"><navLabel><text>第二章 抵达</text></navLabel><content src="text/ch2.xhtml#part"/></navPoint>
                     </navMap>
                   </ncx>""",
            )
            put(
                "OEBPS/text/ch1.xhtml",
                """<html xmlns="http://www.w3.org/1999/xhtml"><head><title>第一章</title></head>
                   <body><h1>第一章 启程</h1><p>这是第一章的正文。</p></body></html>""",
            )
            put(
                "OEBPS/text/ch2.xhtml",
                """<html xmlns="http://www.w3.org/1999/xhtml"><head><title>第二章</title></head>
                   <body><p>第二章之前的引子。</p><h2 id="part">第二章 抵达</h2><p>这是第二章的正文。</p></body></html>""",
            )
        }
        return file
    }

    @Test
    fun `reads metadata toc and chapter text`() {
        EpubBook.open(buildEpub()).use { book ->
            assertEquals("移植测试书", book.metadata.title)
            assertEquals("测试作者", book.metadata.author)
            assertEquals(2, book.spinePaths.size)
            assertEquals(2, book.toc.size)
            assertEquals("第一章 启程", book.toc[0].title)
            assertEquals("OEBPS/text/ch2.xhtml", book.toc[1].path)
            assertEquals("part", book.toc[1].fragment)

            val ch1 = book.chapterText(book.toc[0].path, book.toc[0].fragment).orEmpty()
            assertTrue(ch1.contains("这是第一章的正文"))

            val ch2 = book.chapterText(book.toc[1].path, book.toc[1].fragment).orEmpty()
            assertTrue("片段章节应从锚点开始：$ch2", ch2.contains("这是第二章的正文"))
            assertTrue("片段章节不应包含锚点前内容：$ch2", !ch2.contains("第二章之前的引子"))
        }
    }
}

class EpubTocParserTest {

    @Test
    fun `parses ncx with nested nav points`() {
        val xml = """<?xml version="1.0"?>
            <ncx xmlns="http://www.daisy.org/z3986/2005/ncx/">
              <navMap>
                <navPoint><navLabel><text>卷一</text></navLabel><content src="text/v1.xhtml"/>
                  <navPoint><navLabel><text>第一章</text></navLabel><content src="text/c1.xhtml#p1"/></navPoint>
                </navPoint>
                <navPoint><navLabel><text>第二章</text></navLabel><content src="text/c2.xhtml"/></navPoint>
              </navMap>
            </ncx>"""
        val entries = EpubTocParser.parseNcx(xml, "OEBPS")
        assertEquals(listOf("卷一", "第一章", "第二章"), entries.map { it.title })
        assertEquals("OEBPS/text/c1.xhtml", entries[1].path)
        assertEquals("p1", entries[1].fragment)
        assertEquals(1, entries[1].level)
    }

    @Test
    fun `parses epub3 nav document`() {
        val html = """<html><body>
            <nav epub:type="toc"><ol>
              <li><a href="ch1.xhtml">开始</a></li>
              <li><a href="ch2.xhtml#sec">继续</a></li>
            </ol></nav></body></html>"""
        val entries = EpubTocParser.parseNav(html, "OPS/text")
        assertEquals(listOf("开始", "继续"), entries.map { it.title })
        assertEquals("OPS/text/ch2.xhtml", entries[1].path)
        assertEquals("sec", entries[1].fragment)
    }
}
