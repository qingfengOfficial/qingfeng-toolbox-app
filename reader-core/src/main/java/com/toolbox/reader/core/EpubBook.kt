package com.toolbox.reader.core

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.w3c.dom.Node
import java.io.Closeable
import java.io.File
import java.net.URLDecoder
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory

data class EpubMetadata(
    val title: String?,
    val author: String?,
    val description: String?,
    val coverPath: String?,
)

/** EPUB 目录项；`path` 为包内规范化路径，`fragment` 为 `#id` 片段。 */
data class EpubTocEntry(
    val title: String,
    val path: String,
    val fragment: String?,
    val level: Int,
)

/**
 * EPUB 本地书解析（Legado `EpubFile` 的轻量移植）。
 *
 * 上游依赖 epublib；这里直接读 Zip + OPF + NCX/nav，保留 Legado 的关键语义：
 * 目录优先 TOC，缺失时按 spine 顺序兜底；正文按 XHTML 文档抽取纯文本。
 * 不依赖 Android API，可在 JVM 单元测试中直接验证。
 */
class EpubBook private constructor(
    private val zip: ZipFile,
    private val opfPath: String,
    private val packageBase: String,
    private val manifest: Map<String, ManifestItem>,
    private val spineIds: List<String>,
    private val tocId: String?,
) : Closeable {

    data class ManifestItem(
        val id: String,
        val path: String,
        val mediaType: String,
        val properties: String,
    )

    val metadata: EpubMetadata by lazy { readMetadata() }

    /** spine 顺序下的正文文档路径。 */
    val spinePaths: List<String> by lazy {
        spineIds.mapNotNull { id ->
            manifest[id]?.takeIf { it.isHtml }?.path
        }.distinct()
    }

    /** 目录项；TOC 缺失/损坏时回退为 spine 顺序 + 文档 title。 */
    val toc: List<EpubTocEntry> by lazy { readToc() }

    fun readEntry(path: String): ByteArray? {
        val normalized = normalize(path) ?: return null
        val entry: ZipEntry = zip.getEntry(normalized) ?: return null
        if (entry.isDirectory || entry.size > MAX_ENTRY_BYTES) return null
        return runCatching {
            zip.getInputStream(entry).use { input ->
                val bytes = input.readBytes()
                if (bytes.size > MAX_ENTRY_BYTES) null else bytes
            }
        }.getOrNull()
    }

    fun readText(path: String): String? {
        val bytes = readEntry(path) ?: return null
        return decodeXhtml(bytes)
    }

    /** 抽取一章的正文纯文本；同一文档内的多个 TOC 片段按锚点截取。 */
    fun chapterText(path: String, fragment: String? = null, endFragment: String? = null): String? {
        val html = readText(path) ?: return null
        val document = Jsoup.parse(html)
        document.select("script, style, head, title").remove()
        val body = document.body() ?: return null
        body.select("script, style").remove()
        val range = sliceByFragments(body, fragment, endFragment)
        return htmlToPlainText(range)
    }

    override fun close() {
        runCatching { zip.close() }
    }

    private fun readMetadata(): EpubMetadata {
        val opfBytes = readEntry(opfPath)
        val opf = opfBytes?.let { runCatching { parseXml(it) }.getOrNull() }
        var title: String? = null
        var author: String? = null
        var description: String? = null
        var coverPath: String? = null
        if (opf != null) {
            title = opf.firstText("title")?.trim()?.takeIf { it.isNotEmpty() }
            author = opf.firstText("creator")?.trim()?.takeIf { it.isNotEmpty() }
            description = opf.firstText("description")?.trim()?.takeIf { it.isNotEmpty() }
            val coverId = opf.getElementsByTagName("meta").let { list ->
                (0 until list.length).map { list.item(it) }
                    .firstOrNull { it.attrValue("name") == "cover" }
                    ?.attrValue("content")
            }
            coverPath = coverId?.let { manifest[it]?.path }
        }
        return EpubMetadata(title, author, description, coverPath)
    }

    private fun readToc(): List<EpubTocEntry> {
        val ncxPath = tocId?.let { manifest[it]?.path }
            ?: manifest.values.firstOrNull { it.mediaType == "application/x-dtbncx+xml" }?.path
        if (ncxPath != null) {
            val entries = readNcx(ncxPath)
            if (entries.isNotEmpty()) return entries
        }
        val navPath = manifest.values.firstOrNull { it.properties.split(' ').contains("nav") }?.path
        if (navPath != null) {
            val entries = readNav(navPath)
            if (entries.isNotEmpty()) return entries
        }
        return spinePaths.mapIndexed { index, path ->
            val docTitle = readText(path)?.let { html ->
                runCatching { Jsoup.parse(html).title() }.getOrNull()
            }?.trim().orEmpty()
            EpubTocEntry(
                title = docTitle.ifBlank { if (index == 0) "封面" else "第${index + 1}节" },
                path = path,
                fragment = null,
                level = 0,
            )
        }
    }

    private fun readNcx(path: String): List<EpubTocEntry> {
        val bytes = readEntry(path) ?: return emptyList()
        val doc = runCatching { parseXml(bytes) }.getOrNull() ?: return emptyList()
        val navMap = doc.getElementsByTagName("navMap").item(0) ?: return emptyList()
        val result = ArrayList<EpubTocEntry>()
        walkNavPoints(navMap, 0, path, result)
        return result
    }

    private fun walkNavPoints(parent: Node, level: Int, basePath: String, out: MutableList<EpubTocEntry>) {
        var child = parent.firstChild
        while (child != null) {
            when (child.nodeName) {
                "navPoint" -> {
                    val label = child.childNamed("navLabel")?.childNamed("text")
                        ?: child.descendantNamed("text")
                    val content = child.childNamed("content") ?: child.descendantNamed("content")
                    val src = content?.attrValue("src")
                    val title = label?.textContent?.trim().orEmpty()
                    if (!src.isNullOrBlank() && title.isNotEmpty()) {
                        val resolved = resolveReference(basePath, src)
                        if (resolved != null) {
                            out.add(EpubTocEntry(title, resolved.first, resolved.second, level))
                        }
                    }
                    walkNavPoints(child, level + 1, basePath, out)
                }
                else -> walkNavPoints(child, level, basePath, out)
            }
            child = child.nextSibling
        }
    }

    private fun readNav(path: String): List<EpubTocEntry> {
        val html = readText(path) ?: return emptyList()
        val doc = Jsoup.parse(html)
        val navs = doc.select("nav")
        val nav = navs.firstOrNull { it.attr("epub:type").contains("toc") } ?: navs.firstOrNull()
            ?: return emptyList()
        val out = ArrayList<EpubTocEntry>()
        nav.select("a[href]").forEach { anchor ->
            val href = anchor.attr("href").trim()
            if (href.isEmpty()) return@forEach
            val resolved = resolveReference(path, href) ?: return@forEach
            out.add(EpubTocEntry(anchor.text().trim().ifBlank { resolved.first },
                resolved.first, resolved.second, 0))
        }
        return out
    }

    private fun sliceByFragments(body: Element, start: String?, end: String?): Element {
        if (start.isNullOrBlank() && end.isNullOrBlank()) return body.clone()
        val clone = body.clone()
        if (!start.isNullOrBlank()) {
            val anchor = findAnchor(clone, start)
            if (anchor != null) {
                // 移除锚点之前的所有内容，只保留从锚点开始的正文。
                pruneBefore(clone, anchor)
            }
        }
        if (!end.isNullOrBlank() && end != start) {
            val anchor = findAnchor(clone, end)
            if (anchor != null) pruneFrom(clone, anchor)
        }
        return clone
    }

    private fun findAnchor(body: Element, id: String): Element? {
        return body.getElementById(id) ?: body.select("a[name=$id]").firstOrNull()
    }

    private fun pruneBefore(root: Element, target: Element) {
        var node: Element? = target
        while (node != null && node !== root) {
            val parent = node.parent() ?: break
            val siblings = parent.children()
            val index = siblings.indexOf(node)
            if (index > 0) {
                for (i in index - 1 downTo 0) siblings[i].remove()
            }
            node = parent
        }
    }

    private fun pruneFrom(root: Element, target: Element) {
        var cursor: Element? = target
        while (cursor != null && cursor !== root) {
            val parent = cursor.parent() ?: break
            val siblings = parent.children()
            val index = siblings.indexOf(cursor)
            for (i in siblings.size - 1 downTo index + 1) siblings[i].remove()
            cursor = parent
        }
        target.remove()
    }

    private fun htmlToPlainText(body: Element): String {
        body.select("br").forEach { it.after("\n") }
        body.select("p, div, h1, h2, h3, h4, h5, h6, li, blockquote, tr").forEach {
            it.prepend("\n\u2003\u2003")
            it.append("\n")
        }
        body.select("img").forEach { img ->
            val alt = img.attr("alt").trim()
            if (alt.isNotEmpty()) img.after("\n[图片：$alt]\n")
        }
        val raw = body.wholeText()
        return raw.replace("\r\n", "\n")
            .replace(Regex("[ \\t]+\n"), "\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun decodeXhtml(bytes: ByteArray): String {
        val head = String(bytes.copyOf(minOf(bytes.size, 512)), Charsets.UTF_8)
        val declared = Regex("(?i)encoding\\s*=\\s*[\"']([\\w-]+)[\"']").find(head)?.groupValues?.get(1)
            ?: Regex("(?i)charset\\s*=\\s*[\"']([\\w-]+)[\"']").find(head)?.groupValues?.get(1)
        val charset = declared?.let { runCatching { java.nio.charset.Charset.forName(it) }.getOrNull() }
        return if (charset != null && charset != Charsets.UTF_8) {
            String(bytes, charset)
        } else {
            BookCharsetProbe.decode(bytes)
        }
    }

    private fun resolveReference(baseFile: String, href: String): Pair<String, String?>? {
        val decoded = runCatching { URLDecoder.decode(href, "UTF-8") }.getOrDefault(href)
        val fragment = decoded.substringAfter('#', "").takeIf { it.isNotBlank() }
        val filePart = decoded.substringBefore('#')
        if (filePart.isBlank()) {
            return baseFile to fragment
        }
        val baseDir = baseFile.substringBeforeLast('/', "")
        val combined = if (baseDir.isBlank()) filePart else "$baseDir/$filePart"
        val normalized = normalize(combined) ?: return null
        return normalized to fragment
    }

    private fun normalize(path: String): String? {
        val parts = ArrayList<String>()
        for (segment in path.replace('\\', '/').split('/')) {
            when (segment) {
                "", "." -> Unit
                ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.size - 1) else return null
                else -> parts.add(segment)
            }
        }
        return parts.joinToString("/").takeIf { it.isNotEmpty() }
    }

    private fun parseXml(bytes: ByteArray): org.w3c.dom.Document {
        val factory = DocumentBuilderFactory.newInstance()
        runCatching { factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { factory.setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        factory.isNamespaceAware = false
        return factory.newDocumentBuilder().parse(bytes.inputStream())
    }

    private fun org.w3c.dom.Document.firstText(tag: String): String? {
        val all = getElementsByTagName("*")
        for (i in 0 until all.length) {
            val node = all.item(i)
            val name = node.nodeName.substringAfter(':')
            if (name.equals(tag, ignoreCase = true) && !node.textContent.isNullOrBlank()) {
                return node.textContent
            }
        }
        return null
    }

    private val ManifestItem.isHtml: Boolean
        get() = mediaType.contains("html") || path.endsWith(".xhtml", true) ||
            path.endsWith(".html", true) || path.endsWith(".htm", true)

    companion object {
        private const val MAX_ENTRY_BYTES = 8 * 1024 * 1024

        fun open(file: File): EpubBook {
            require(file.isFile) { "EPUB 文件不存在" }
            val zip = ZipFile(file)
            return try {
                val containerBytes = zip.getEntry("META-INF/container.xml")?.let { entry ->
                    zip.getInputStream(entry).use { it.readBytes() }
                }
                val containerDoc = containerBytes?.let { bytes ->
                    runCatching {
                        val factory = DocumentBuilderFactory.newInstance()
                        factory.isNamespaceAware = false
                        factory.newDocumentBuilder().parse(bytes.inputStream())
                    }.getOrNull()
                }
                val rootFile = containerDoc?.getElementsByTagName("rootfile")?.item(0)
                    ?.attrValue("full-path")
                val opfPath = (rootFile ?: zip.entries().asSequence().firstOrNull {
                    it.name.endsWith(".opf", true)
                }?.name) ?: error("EPUB 缺少 OPF")
                val opfEntry = zip.getEntry(opfPath) ?: error("EPUB OPF 路径无效：$opfPath")
                val opfBytes = zip.getInputStream(opfEntry).use { it.readBytes() }
                val parser = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = false }
                    .newDocumentBuilder()
                val opf = parser.parse(opfBytes.inputStream())
                val packageBase = opfPath.substringBeforeLast('/', "")
                val manifest = LinkedHashMap<String, ManifestItem>()
                val items = opf.getElementsByTagName("item")
                for (i in 0 until items.length) {
                    val node = items.item(i)
                    val id = node.attrValue("id") ?: continue
                    val href = node.attrValue("href") ?: continue
                    val path = resolvePath(packageBase, href) ?: continue
                    manifest[id] = ManifestItem(
                        id = id,
                        path = path,
                        mediaType = node.attrValue("media-type").orEmpty().lowercase(),
                        properties = node.attrValue("properties").orEmpty(),
                    )
                }
                val spine = opf.getElementsByTagName("spine").item(0)
                val tocId = spine?.attrValue("toc")
                val spineIds = ArrayList<String>()
                val itemRefs = opf.getElementsByTagName("itemref")
                for (i in 0 until itemRefs.length) {
                    itemRefs.item(i).attrValue("idref")?.let(spineIds::add)
                }
                EpubBook(zip, opfPath, packageBase, manifest, spineIds, tocId)
            } catch (cause: Exception) {
                runCatching { zip.close() }
                throw IllegalStateException("EPUB 解析失败：${cause.message}", cause)
            }
        }

        private fun resolvePath(base: String, href: String): String? {
            val decoded = runCatching { URLDecoder.decode(href.substringBefore('#'), "UTF-8") }
                .getOrDefault(href.substringBefore('#'))
            val combined = if (base.isBlank()) decoded else "$base/$decoded"
            val parts = ArrayList<String>()
            for (segment in combined.replace('\\', '/').split('/')) {
                when (segment) {
                    "", "." -> Unit
                    ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.size - 1) else return null
                    else -> parts.add(segment)
                }
            }
            return parts.joinToString("/").takeIf { it.isNotEmpty() }
        }
    }
}

private fun Node.childNamed(name: String): Node? {
    var child = firstChild
    while (child != null) {
        if (child.nodeName == name) return child
        child = child.nextSibling
    }
    return null
}

private fun Node.attrValue(name: String): String? = attributes?.getNamedItem(name)?.nodeValue

private fun Node.descendantNamed(name: String): Node? {
    val children = childNodes
    for (i in 0 until children.length) {
        val node = children.item(i)
        if (node.nodeName == name) return node
        node.descendantNamed(name)?.let { return it }
    }
    return null
}
