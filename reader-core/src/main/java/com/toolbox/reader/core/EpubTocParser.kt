package com.toolbox.reader.core

import org.jsoup.Jsoup

/**
 * EPUB 目录（NCX / nav.xhtml）解析，供已经在内存里持有 ZIP 条目的调用方复用。
 *
 * Legado 的 `EpubFile` 依赖 epublib 才能拿到 TOC；这里把 NCX 与 EPUB3 nav 的解析
 * 抽成纯字符串函数，既能服务 [EpubBook]，也能让宿主工程的流式 EPUB 解析器
 * （不解包到临时文件）拿到真实章节标题。
 */
object EpubTocParser {

    /** 解析 NCX XML；返回按文档顺序的目录项，`level` 表示嵌套层级。 */
    fun parseNcx(xml: String?, baseDir: String = ""): List<EpubTocEntry> {
        if (xml.isNullOrBlank()) return emptyList()
        val doc = runCatching { Jsoup.parse(xml, "", org.jsoup.parser.Parser.xmlParser()) }.getOrNull()
            ?: return emptyList()
        val out = ArrayList<EpubTocEntry>()
        doc.select("navPoint").forEach { navPoint ->
            if (navPoint.parents().any { it.tagName() == "navPoint" }) return@forEach
            walkNavPoint(navPoint, 0, baseDir, out)
        }
        return out
    }

    /** 解析 EPUB3 `nav[epub:type=toc]` 目录页。 */
    fun parseNav(html: String?, baseDir: String = ""): List<EpubTocEntry> {
        if (html.isNullOrBlank()) return emptyList()
        val doc = runCatching { Jsoup.parse(html) }.getOrNull() ?: return emptyList()
        val navs = doc.select("nav")
        val nav = navs.firstOrNull { it.attr("epub:type").contains("toc") } ?: navs.firstOrNull()
            ?: return emptyList()
        val out = ArrayList<EpubTocEntry>()
        nav.select("a[href]").forEach { anchor ->
            val href = anchor.attr("href").trim()
            if (href.isEmpty()) return@forEach
            val path = href.substringBefore('#').ifBlank { null } ?: return@forEach
            val fragment = href.substringAfter('#', "").takeIf { it.isNotBlank() }
            out.add(
                EpubTocEntry(
                    title = anchor.text().trim().ifBlank { path.substringAfterLast('/') },
                    path = joinPath(baseDir, path),
                    fragment = fragment,
                    level = 0,
                ),
            )
        }
        return out
    }

    private fun walkNavPoint(navPoint: org.jsoup.nodes.Element, level: Int, baseDir: String, out: MutableList<EpubTocEntry>) {
        val title = navPoint.selectFirst("navLabel > text")?.text()?.trim()
            ?: navPoint.selectFirst("text")?.text()?.trim().orEmpty()
        val content = navPoint.selectFirst("content")
        val src = content?.attr("src").orEmpty().trim()
        if (src.isNotEmpty() && title.isNotEmpty()) {
            val path = src.substringBefore('#')
            val fragment = src.substringAfter('#', "").takeIf { it.isNotBlank() }
            if (path.isNotEmpty()) {
                out.add(EpubTocEntry(title, joinPath(baseDir, path), fragment, level))
            }
        }
        navPoint.children().filter { it.tagName() == "navPoint" }.forEach { child ->
            walkNavPoint(child, level + 1, baseDir, out)
        }
    }

    private fun joinPath(baseDir: String, path: String): String {
        if (baseDir.isBlank()) return path
        if (path.startsWith("/")) return path.trimStart('/')
        val parts = ArrayList<String>()
        for (segment in "$baseDir/$path".replace('\\', '/').split('/')) {
            when (segment) {
                "", "." -> Unit
                ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.size - 1)
                else -> parts.add(segment)
            }
        }
        return parts.joinToString("/")
    }
}
