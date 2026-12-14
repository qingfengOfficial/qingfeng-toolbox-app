package com.toolbox.allinone.reader

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 阅读页出现「文字代码」的回归测试：内联 CSS、脚本、二次转义标签都不能进入正文。
 */
class ReaderContentSanitizerTest {

    @Test
    fun plainTextDropsInlineCss() {
        val html = """
            <style>
              .content p { color:#333; font-size:16px; }
              body { background:#fff; }
            </style>
            <div class="content"><p>第一段正文。</p><p>第二段正文。</p></div>
        """.trimIndent()
        val text = ReaderHtmlPagination.extractPlainText(html)
        assertTrue(text.contains("第一段正文。"))
        assertTrue(text.contains("第二段正文。"))
        assertFalse(text.contains("color:"))
        assertFalse(text.contains("background:"))
        assertFalse(text.contains("font-size"))
    }

    @Test
    fun plainTextDropsScriptAndHead() {
        val html = """
            <head><title>章节</title><meta charset="utf-8"></head>
            <body><p>正文开始了。</p><script>var a=1;function f(){return a;}</script></body>
        """.trimIndent()
        val text = ReaderHtmlPagination.extractPlainText(html)
        assertTrue(text.contains("正文开始了。"))
        assertFalse(text.contains("function"))
        assertFalse(text.contains("var a"))
    }

    @Test
    fun escapedMarkupIsRecognisedAsHtml() {
        val escaped = "&lt;p&gt;他抬头看去。&lt;/p&gt;&lt;p&gt;雨停了。&lt;/p&gt;"
        assertFalse(ReaderHtmlPagination.looksLikeHtml(escaped))
        val decoded = org.jsoup.parser.Parser.unescapeEntities(escaped, false)
        assertTrue(ReaderHtmlPagination.looksLikeHtml(decoded))
        val text = ReaderHtmlPagination.extractPlainText(decoded)
        assertTrue(text.contains("他抬头看去。"))
        assertFalse(text.contains("<p>"))
    }

    @Test
    fun styleWithoutDeclarationsIsIgnored() {
        val html = "<style></style><p>只有正文。</p>"
        val text = ReaderHtmlPagination.extractPlainText(html)
        assertTrue(text.contains("只有正文。"))
        assertTrue(text.trim().length < 12)
    }
}