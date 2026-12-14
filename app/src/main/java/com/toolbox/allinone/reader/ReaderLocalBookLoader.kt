package com.toolbox.allinone.reader

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.toolbox.allinone.filetools.FileParser
import com.toolbox.allinone.filetools.FileKind
import com.toolbox.allinone.filetools.FileSecurityGuard
import com.toolbox.allinone.filetools.FileTypeDetector
import com.toolbox.allinone.filetools.FileTextDecoder
import com.toolbox.allinone.filetools.ParseResult
import com.toolbox.reader.core.BookCharsetProbe
import com.toolbox.reader.core.EpubBook
import com.toolbox.reader.core.EpubTocParser
import java.util.zip.ZipInputStream
import java.security.MessageDigest
import java.io.File
import java.io.FileOutputStream
import org.jsoup.Jsoup
import java.io.BufferedInputStream
import java.io.InputStreamReader
import java.nio.charset.Charset
import java.util.Locale

/** Reads TXT/HTML/Markdown and EPUB safely through Storage Access Framework permissions. */
object ReaderLocalBookLoader {
    suspend fun load(context: Context, uri: Uri, assetTreeUri: String? = null): LocalBookContent {
        val resolver = context.contentResolver
        FileSecurityGuard.ensureReadable(resolver, uri)
        val name = displayName(resolver, uri).ifBlank { "本地书籍" }
        val descriptor = FileTypeDetector.detect(resolver, uri, name)
        FileSecurityGuard.validateHeader(resolver, descriptor)
        if (descriptor.extension.equals("cbz", ignoreCase = true)) {
            return ReaderCbzLoader.load(context, resolver, uri, name)
        }
        if (descriptor.extension.equals("epub", ignoreCase = true)) {
            // 先走保留图片/CSS/脚注的完整渲染路径；遇到加密、异常 OPF 或超大条目时，
            // 回退到 :reader-core 移植的 EpubBook（Legado EpubFile）保证至少能读正文。
            val epub = runCatching { loadEpub(context, uri) }.getOrElse { failure ->
                loadEpubViaPortedCore(context, uri, name) ?: throw failure
            }
            return epub.copy(title = epub.title.ifBlank { name.substringBeforeLast('.') })
        }
        if (descriptor.kind in setOf(FileKind.TEXT, FileKind.HTML, FileKind.MARKDOWN, FileKind.XML, FileKind.JSON)) {
            // Plain TXT/Markdown files are loaded incrementally so opening a multi-hundred-MB
            // novel does not allocate both a full byte[] and a full decoded String immediately.
            if (descriptor.kind == FileKind.TEXT || descriptor.kind == FileKind.MARKDOWN) {
                val firstChunk = readTextChunk(context, uri, startOffset = 0, maxChars = INITIAL_TEXT_CHUNK_CHARS)
                return LocalBookContent(
                    title = name.substringBeforeLast('.'),
                    text = firstChunk.text,
                    truncated = firstChunk.hasMore,
                    textSourceUri = uri.toString(),
                    nextSourceCharOffset = firstChunk.nextSourceCharOffset,
                )
            }
            val decoded = readWholeTextStreaming(resolver, uri) ?: error("无法打开本地文本文件")
            if (descriptor.kind == FileKind.HTML || descriptor.extension.equals("xhtml", true)) {
                val prepared = ReaderSafAssetResolver.prepare(context, uri, assetTreeUri, decoded)
                val html = prepared?.html ?: decoded
                val assetRoot = prepared?.trustedAssetRoot ?: trustedLocalAssetRoot(uri)
                return LocalBookContent(
                    title = name.substringBeforeLast('.'),
                    text = ReaderHtmlPagination.extractPlainText(html, assetRoot, uri.toString()),
                    truncated = false,
                    paginationContent = html,
                    htmlBaseUri = uri.toString(),
                    trustedLocalAssetRoot = assetRoot,
                    supportsSafAssetFolder = uri.scheme == "content",
                )
            }
            return LocalBookContent(title = name.substringBeforeLast('.'), text = decoded, truncated = false)
        }
        return when (val result = FileParser.parse(resolver, descriptor)) {
            is ParseResult.Text -> if (descriptor.kind == FileKind.HTML) {
                val prepared = ReaderSafAssetResolver.prepare(context, uri, assetTreeUri, result.text)
                val html = prepared?.html ?: result.text
                val assetRoot = prepared?.trustedAssetRoot ?: trustedLocalAssetRoot(uri)
                LocalBookContent(
                    title = name.substringBeforeLast('.'),
                    text = ReaderHtmlPagination.extractPlainText(html, assetRoot, uri.toString()),
                    truncated = result.truncated,
                    paginationContent = html,
                    htmlBaseUri = uri.toString(),
                    trustedLocalAssetRoot = assetRoot,
                    supportsSafAssetFolder = uri.scheme == "content",
                )
            } else LocalBookContent(name.substringBeforeLast('.'), result.text, result.truncated)
            is ParseResult.Office -> LocalBookContent(name.substringBeforeLast('.'), result.textPreview.ifBlank { "这个 Office 文件没有可提取的正文预览。" })
            is ParseResult.Error -> error(result.message)
            else -> error("暂不支持此文件的内置小说阅读。请使用 TXT、EPUB、CBZ、HTML 或 Markdown 文件。")
        }
    }

    /** Read a bounded character window from a SAF URI without buffering the whole file. */
    fun readTextChunk(context: Context, uri: Uri, startOffset: Int, maxChars: Int = INITIAL_TEXT_CHUNK_CHARS): LocalTextChunk {
        require(startOffset >= 0) { "正文偏移不能为负数" }
        require(maxChars in 1..200_000) { "正文分段大小无效" }
        val resolver = context.contentResolver
        val raw = resolver.openInputStream(uri) ?: error("无法打开本地文本文件")
        return raw.use { stream ->
            val input = BufferedInputStream(stream)
            input.use inputUse@ {
                input.mark(8192)
                val sample = ByteArray(8192)
                val sampleLength = input.read(sample).coerceAtLeast(0)
                input.reset()
                val (charset, bomBytes) = detectStreamingCharset(sample.copyOf(sampleLength))
                repeat(bomBytes) {
                    if (input.read() < 0) return@inputUse LocalTextChunk("", startOffset, false)
                }
                InputStreamReader(input, charset).use readerUse@ { reader ->
                    var skipped = 0L
                    val targetSkip = startOffset.toLong()
                    while (skipped < targetSkip) {
                        val amount = reader.skip(targetSkip - skipped)
                        if (amount <= 0L) {
                            if (reader.read() < 0) return@readerUse LocalTextChunk("", startOffset, false)
                            skipped++
                        } else skipped += amount
                    }
                    val content = StringBuilder(minOf(maxChars, 64 * 1024))
                    var readCount = 0
                    while (readCount < maxChars) {
                        val ch = reader.read()
                        if (ch < 0) break
                        content.append(ch.toChar())
                        readCount++
                    }
                    val hasMore = reader.read() >= 0
                    return@readerUse LocalTextChunk(content.toString(), startOffset + readCount, hasMore)
                }
            }
        }
    }

    /** Stream-decodes non-chunkable formats without allocating a second full-sized byte array. */
    private fun readWholeTextStreaming(resolver: ContentResolver, uri: Uri): String? {
        val raw = resolver.openInputStream(uri) ?: return null
        return raw.use { stream ->
            val input = BufferedInputStream(stream)
            input.use inputUse@ {
                input.mark(8192)
                val sample = ByteArray(8192)
                val count = input.read(sample).coerceAtLeast(0)
                input.reset()
                val (charset, bomBytes) = detectStreamingCharset(sample.copyOf(count))
                repeat(bomBytes) { if (input.read() < 0) return@inputUse "" }
                InputStreamReader(input, charset).use { reader ->
                    val result = StringBuilder()
                    val chars = CharArray(8192)
                    while (true) {
                        val read = reader.read(chars)
                        if (read < 0) break
                        result.append(chars, 0, read)
                    }
                    FileTextDecoder.normalize(result.toString())
                }
            }
        }
    }

    /**
     * 编码探测改为移植实现（Legado `EncodingDetect`）：BOM → 无 BOM UTF-16 零字节特征 →
     * UTF-8 严格校验（允许采样截断）→ GB18030 兜底。返回 (字符集, 需要跳过的 BOM 字节)。
     */
    private fun detectStreamingCharset(sample: ByteArray): Pair<Charset, Int> {
        val detection = BookCharsetProbe.detect(sample)
        return detection.charset to detection.bomBytes
    }

    private fun displayName(resolver: ContentResolver, uri: Uri): String = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0).orEmpty() else ""
        }.orEmpty()
    }.getOrDefault("")

    private fun loadEpub(context: Context, uri: Uri): LocalBookContent {
        val resolver = context.contentResolver
        val entries = LinkedHashMap<String, ByteArray>()
        var totalBytes = 0
        resolver.openInputStream(uri)?.use { source ->
            ZipInputStream(source).use { zip ->
                var count = 0
                while (true) {
                    val entry = zip.nextEntry ?: break
                    count++
                    if (count > MAX_EPUB_ENTRIES) error("EPUB 文件条目数量超过安全上限")
                    if (entry.isDirectory) {
                        zip.closeEntry()
                        continue
                    }
                    val normalizedName = ReaderEpubPathResolver.normalizeArchiveEntry(entry.name)
                    val extension = normalizedName?.substringAfterLast('.', "")?.lowercase().orEmpty()
                    val isImage = extension in EPUB_IMAGE_EXTENSIONS
                    val isUseful = normalizedName != null && (
                        normalizedName.equals("META-INF/container.xml", true) ||
                            extension in setOf("opf", "xhtml", "html", "htm", "css", "ncx") || isImage
                        )
                    val remainingBudget = (MAX_EPUB_TOTAL_BYTES - totalBytes).coerceAtLeast(0)
                    val entryLimit = when {
                        isImage -> MAX_EPUB_IMAGE_BYTES
                        extension == "css" -> MAX_EPUB_CSS_BYTES
                        isUseful -> MAX_EPUB_ENTRY_BYTES
                        else -> MAX_EPUB_TOTAL_BYTES
                    }
                    val (bytes, expandedBytes) = consumeEntryBounded(
                        input = zip,
                        maxBytes = minOf(remainingBudget, entryLimit),
                        capture = isUseful,
                    )
                    totalBytes += expandedBytes
                    if (totalBytes > MAX_EPUB_TOTAL_BYTES) error("EPUB 内容超过安全读取上限")
                    if (isUseful && normalizedName != null) entries[normalizedName] = bytes
                    zip.closeEntry()
                }
            }
        } ?: error("无法打开 EPUB 文件")

        val container = entries["META-INF/container.xml"]?.toString(Charsets.UTF_8).orEmpty()
        val opfPathRaw = Regex("(?is)full-path\\s*=\\s*[\"']([^\"']+)[\"']")
            .find(container)?.groupValues?.getOrNull(1)
        val opfPath = opfPathRaw?.let { ReaderEpubPathResolver.normalizeArchiveEntry(it) }
            ?: entries.keys.firstOrNull { it.endsWith(".opf", true) }
        val opf = opfPath?.let(entries::get)?.toString(Charsets.UTF_8).orEmpty()
        val title = Regex("(?is)<dc:title\\b[^>]*>(.*?)</dc:title>")
            .find(opf)?.groupValues?.getOrNull(1)?.let(::stripMarkup).orEmpty()
        val packageBase = opfPath?.substringBeforeLast('/', "").orEmpty()
        val manifest = LinkedHashMap<String, EpubManifestItem>()
        Regex("(?is)<item\\b([^>]*)/?>").findAll(opf).forEach { match ->
            val attrs = Regex("([\\w:-]+)\\s*=\\s*[\"']([^\"']*)[\"']").findAll(match.groupValues[1])
                .associate { it.groupValues[1].lowercase(Locale.ROOT) to it.groupValues[2] }
            val id = attrs["id"]?.takeIf(String::isNotBlank) ?: return@forEach
            val href = attrs["href"]?.takeIf(String::isNotBlank) ?: return@forEach
            val path = ReaderEpubPathResolver.resolvePackageReference(packageBase, href) ?: return@forEach
            manifest[id] = EpubManifestItem(
                id = id, path = path, mediaType = attrs["media-type"].orEmpty().lowercase(Locale.ROOT),
                properties = attrs["properties"].orEmpty(),
            )
        }
        val orderedPaths = Regex("(?is)<itemref\\b([^>]*)/?>").findAll(opf).mapNotNull { match ->
            val idref = Regex("(?i)idref\\s*=\\s*[\"']([^\"']+)[\"']")
                .find(match.groupValues[1])?.groupValues?.get(1)
            manifest[idref]?.takeIf { it.mediaType.contains("html") || it.path.endsWith(".xhtml", true) || it.path.endsWith(".html", true) }?.path
        }.toList()
        val fallbackHtmlPaths = manifest.values
            .filter { it.path.endsWith(".xhtml", true) || it.path.endsWith(".html", true) || it.path.endsWith(".htm", true) }
            .map { it.path }
        val htmlItems = (orderedPaths.ifEmpty { fallbackHtmlPaths })
            .distinct().filter(entries::containsKey).take(MAX_EPUB_CHAPTERS)
        if (htmlItems.isEmpty()) error("EPUB 没有找到可读取的章节正文")

        val bookKey = sha256(uri.toString().toByteArray(Charsets.UTF_8)).take(24)
        val assetRoot = File(context.cacheDir, "reader_epub/$bookKey/assets").apply {
            if (!exists() && !mkdirs()) error("无法创建 EPUB 图片缓存目录")
        }.canonicalFile
        val imageFiles = LinkedHashMap<String, File>()
        entries.forEach { (path, bytes) ->
            val ext = path.substringAfterLast('.', "").lowercase(Locale.ROOT)
            if (ext !in EPUB_IMAGE_EXTENSIONS || bytes.isEmpty()) return@forEach
            val safeExt = ext.take(8)
            val fileName = sha256(path.toByteArray(Charsets.UTF_8)).take(20) + "-" + sha256(bytes).take(12) + ".$safeExt"
            val target = File(assetRoot, fileName).canonicalFile
            if (!target.path.startsWith(assetRoot.path + File.separator)) return@forEach
            if (!target.isFile || target.length() != bytes.size.toLong()) {
                val temp = File(assetRoot, "$fileName.tmp")
                FileOutputStream(temp).use { output -> output.write(bytes); output.fd.sync() }
                if (!temp.renameTo(target)) {
                    temp.delete()
                    error("无法写入 EPUB 图片缓存")
                }
            }
            imageFiles[path] = target
        }

        val stylesheets = manifest.values
            .filter { it.mediaType == "text/css" || it.path.endsWith(".css", true) }
            .mapNotNull { item -> entries[item.path]?.toString(Charsets.UTF_8)?.let { css -> item.path to css } }
            .toMap()
        // EPUB 目录：优先 NCX（EPUB2），其次 nav 文档（EPUB3），都没有时按 spine 顺序编号。
        val ncxPath = Regex("(?is)<item\\b[^>]*media-type\\s*=\\s*[\"']application/x-dtbncx\\+xml[\"'][^>]*>")
            .find(opf)?.value?.let { item ->
                Regex("(?i)href\\s*=\\s*[\"']([^\"']+)[\"']").find(item)?.groupValues?.getOrNull(1)
            }?.let { ReaderEpubPathResolver.resolvePackageReference(packageBase, it) }
        val tocEntries = ncxPath?.let { path ->
            EpubTocParser.parseNcx(entries[path]?.toString(Charsets.UTF_8), packageBase)
        }.orEmpty().ifEmpty {
            val navPath = manifest.values.firstOrNull { it.properties.split(' ').contains("nav") }?.path
            navPath?.let { path ->
                EpubTocParser.parseNav(entries[path]?.toString(Charsets.UTF_8), packageBase)
            }.orEmpty()
        }
        val tocTitles = tocEntries.groupBy { it.path }.mapValues { (_, list) -> list.first().title }
        val orderedTitles = tocEntries.map { it.title }.filter { it.isNotBlank() }.distinct()
        val chapterTitles = if (orderedTitles.size >= 2) {
            orderedTitles
        } else {
            htmlItems.mapIndexed { index, path -> tocTitles[path] ?: "第${index + 1}节" }
        }
        val chapterPairs = htmlItems.mapNotNull { chapterPath ->
            val raw = entries[chapterPath]?.toString(Charsets.UTF_8) ?: return@mapNotNull null
            chapterPath to rewriteEpubChapter(raw, chapterPath, imageFiles, stylesheets, htmlItems.toSet())
        }.filter { it.second.isNotBlank() }
        val separator = "\n<hr class=\"epub-chapter-separator\"/>\n"
        val htmlParts = chapterPairs.map { it.second }
        val paginationHtml = htmlParts.joinToString(separator)
        val plainText = ReaderHtmlPagination.extractPlainText(paginationHtml, assetRoot.absolutePath)
        if (plainText.isBlank()) error("EPUB 章节解析后没有可阅读正文")
        val internalLinks = LinkedHashMap<String, Int>()
        chapterPairs.forEachIndexed { chapterIndex, (chapterPath, chapterHtml) ->
            val priorHtml = htmlParts.take(chapterIndex).joinToString(separator)
            val chapterPrefix = if (priorHtml.isBlank()) "" else priorHtml + separator
            val document = Jsoup.parse(chapterHtml)
            val bodyHtml = document.body().html()
            val stylePrefix = document.select("style").joinToString("\n") { it.outerHtml() }
                .let { if (it.isBlank()) "" else it + "\n" }
            internalLinks[ReaderEpubPathResolver.anchorKey(chapterPath, "")] =
                ReaderHtmlPagination.extractPlainText(chapterPrefix + stylePrefix, assetRoot.absolutePath).length
            document.select("[id],a[name]").forEach anchorLoop@ { anchor ->
                val fragment = anchor.attr("id").ifBlank { anchor.attr("name") }.takeIf(String::isNotBlank)
                    ?: return@anchorLoop
                val marker = anchor.outerHtml()
                val index = bodyHtml.indexOf(marker)
                if (index < 0) return@anchorLoop
                val prefixBody = bodyHtml.substring(0, index)
                val targetPrefix = chapterPrefix + stylePrefix + prefixBody
                val offset = ReaderHtmlPagination.extractPlainText(targetPrefix, assetRoot.absolutePath).length
                internalLinks[ReaderEpubPathResolver.anchorKey(chapterPath, fragment)] = offset
            }
        }
        return LocalBookContent(
            title = title.ifBlank { uri.lastPathSegment?.substringBeforeLast('.') ?: "EPUB 书籍" },
            text = plainText,
            truncated = false,
            paginationContent = paginationHtml,
            trustedLocalAssetRoot = assetRoot.absolutePath,
            internalLinkOffsets = internalLinks,
            chapterTitles = chapterTitles,
        )
    }

    /**
     * 回退路径：用移植的 [EpubBook] 解析（不处理图片与样式），只保证目录与纯文本可读。
     * 仅在完整渲染路径失败时调用，避免正常书籍重复解包。
     */
    private fun loadEpubViaPortedCore(context: Context, uri: Uri, displayName: String): LocalBookContent? = runCatching {
        val resolver = context.contentResolver
        val cacheDir = File(context.cacheDir, "reader_epub").apply { mkdirs() }
        val temp = File(cacheDir, "fallback-" + sha256(uri.toString().toByteArray()).take(24) + ".epub")
        try {
            resolver.openInputStream(uri)?.use { input ->
                temp.outputStream().buffered().use { output ->
                    val copied = input.copyTo(output, bufferSize = 64 * 1024)
                    if (copied > MAX_FALLBACK_EPUB_BYTES) error("EPUB 超过回退解析上限")
                }
            } ?: return@runCatching null
            EpubBook.open(temp).use { book ->
                val chapters = book.spinePaths.mapNotNull { path ->
                    book.chapterText(path)?.takeIf { it.isNotBlank() }
                }
                if (chapters.isEmpty()) return@runCatching null
                val titles = book.toc.map { it.title.trim() }.filter { it.isNotEmpty() }.distinct()
                val chapterTitles = if (titles.size >= 2) {
                    titles
                } else {
                    book.spinePaths.mapIndexed { index, _ -> "第${index + 1}节" }
                }
                val text = chapters.joinToString("\n\n")
                LocalBookContent(
                    title = book.metadata.title?.takeIf { it.isNotBlank() } ?: displayName.substringBeforeLast('.'),
                    text = text,
                    truncated = false,
                    chapterTitles = chapterTitles,
                )
            }
        } finally {
            runCatching { temp.delete() }
        }
    }.getOrNull()

    private data class EpubManifestItem(
        val id: String,
        val path: String,
        val mediaType: String,
        val properties: String,
    )

    private fun rewriteEpubChapter(
        html: String,
        chapterPath: String,
        imageFiles: Map<String, File>,
        stylesheets: Map<String, String>,
        spinePaths: Set<String>,
    ): String {
        val document = Jsoup.parse(html)
        document.select("script,noscript,iframe,frame,frameset,object,embed,form,input,button,textarea,select,option,nav,svg,canvas,math,video,audio,source,track").remove()
        document.select("img, image").forEach { image ->
            val raw = sequenceOf("src", "xlink:href", "href", "data-src", "data-original")
                .map { image.attr(it).trim() }.firstOrNull(String::isNotBlank).orEmpty()
            val resolved = ReaderEpubPathResolver.resolvePackageReference(chapterPath.substringBeforeLast('/', ""), raw)
            val local = resolved?.let(imageFiles::get)
            if (local != null && local.isFile) {
                image.tagName("img")
                image.attr("src", local.toURI().toString())
                image.removeAttr("xlink:href")
                image.removeAttr("href")
                image.removeAttr("data-src")
                image.removeAttr("data-original")
            } else if (!raw.startsWith("http://", true) && !raw.startsWith("https://", true) && !raw.startsWith("data:image/", true)) {
                image.removeAttr("src")
                image.removeAttr("xlink:href")
            }
        }
        document.select("a[href]").forEach { anchor ->
            val rawHref = anchor.attr("href").trim()
            val parsed = runCatching { java.net.URI(rawHref) }.getOrNull() ?: return@forEach
            if (parsed.isAbsolute || parsed.rawAuthority != null) return@forEach
            val targetPath = if (parsed.rawPath.isNullOrBlank()) chapterPath else
                ReaderEpubPathResolver.resolvePackageReference(chapterPath.substringBeforeLast('/', ""), rawHref)
            val fragment = parsed.rawFragment?.let { runCatching { java.net.URLDecoder.decode(it.replace("+", "%2B"), "UTF-8") }.getOrDefault(it) }.orEmpty()
            if (targetPath != null && targetPath in spinePaths) {
                anchor.attr("href", ReaderEpubPathResolver.internalAnchorUri(targetPath, fragment))
            } else {
                // Publication-relative targets outside the reading spine are not handed to an
                // external browser as file:// or arbitrary schemes.
                anchor.removeAttr("href")
            }
        }
        val linkedCss = mutableListOf<String>()
        document.select("link[rel][href]").forEach { link ->
            val relTokens = link.attr("rel").split(Regex("\\s+")).map { it.lowercase(Locale.ROOT) }
            if ("stylesheet" in relTokens) {
                val path = ReaderEpubPathResolver.resolvePackageReference(
                    chapterPath.substringBeforeLast('/', ""), link.attr("href"),
                )
                path?.let(stylesheets::get)?.let(linkedCss::add)
                link.remove()
            }
        }
        val embeddedCss = document.select("style").joinToString("\n") { it.data().ifBlank { it.html() } }
        val styles = (linkedCss + embeddedCss).filter(String::isNotBlank).joinToString("\n")
            .replace(Regex("(?i)</style"), "<\\/style")
        val body = document.body().html()
        return buildString {
            if (styles.isNotBlank()) append("<style>").append(styles).append("</style>\n")
            append(body)
        }
    }

    /** File-scheme HTML may reference sibling images; SAF single-document URIs are not widened. */
    private fun trustedLocalAssetRoot(uri: Uri): String? {
        if (!uri.scheme.equals("file", true)) return null
        val path = uri.path?.takeIf(String::isNotBlank) ?: return null
        return runCatching { File(path).canonicalFile.parentFile?.canonicalPath }.getOrNull()
    }

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    /** Count every expanded ZIP entry to bound zip-bomb input, but retain memory only for XML/XHTML. */
    private fun consumeEntryBounded(
        input: java.io.InputStream,
        maxBytes: Int,
        capture: Boolean,
    ): Pair<ByteArray, Int> {
        val output = if (capture) java.io.ByteArrayOutputStream() else null
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (total + read > maxBytes) error("EPUB 内部文件或展开内容超过安全读取上限")
            output?.write(buffer, 0, read)
            total += read
        }
        return (output?.toByteArray() ?: ByteArray(0)) to total
    }

    private fun htmlToText(html: String): String = html
        .replace(Regex("(?is)<(script|style|svg|nav)\\b.*?</\\1>"), " ")
        .replace(Regex("(?i)<br\\s*/?>|</p>|</div>|</h[1-6]>|</li>|</section>|</article>"), "\n")
        .replace(Regex("(?is)<[^>]+>"), "")
        .replace("&nbsp;", " ").replace("&#160;", " ")
        .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
        .replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'")
        .replace(Regex("&#(\\d+);")) { match -> match.groupValues[1].toIntOrNull()?.toChar()?.toString().orEmpty() }
        .replace(Regex("\\n[ \\t]+"), "\n")
        .replace(Regex("\\n{3,}"), "\n\n")
        .trim()

    private fun stripMarkup(text: String) = text.replace(Regex("(?is)<[^>]+>"), " ").replace("&amp;", "&").trim()

    private const val MAX_FALLBACK_EPUB_BYTES = 512L * 1024L * 1024L
    private const val INITIAL_TEXT_CHUNK_CHARS = 60_000
    private const val MAX_EPUB_ENTRIES = 1500
    private const val MAX_EPUB_ENTRY_BYTES = 4 * 1024 * 1024
    private const val MAX_EPUB_IMAGE_BYTES = 6 * 1024 * 1024
    private const val MAX_EPUB_CSS_BYTES = 1 * 1024 * 1024
    private const val MAX_EPUB_TOTAL_BYTES = 24 * 1024 * 1024
    private const val MAX_EPUB_CHAPTERS = 300
    private val EPUB_IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp")
}

data class LocalBookContent(
    val title: String,
    val text: String,
    val truncated: Boolean = false,
    /** Non-null only when more text can safely be streamed from the original plain-text SAF URI. */
    val textSourceUri: String? = null,
    val nextSourceCharOffset: Int = text.length,
    /** Optional source markup rendered by the Legado measured-page HTML adapter. */
    val paginationContent: String? = null,
    /** Canonical private cache directory for assets extracted from a validated local EPUB. */
    val trustedLocalAssetRoot: String? = null,
    /** Base URI for resolving local/remote HTML links and relative resource references. */
    val htmlBaseUri: String = "",
    /** EPUB spine-internal fragment targets mapped to measured chapter UTF-16 offsets. */
    val internalLinkOffsets: Map<String, Int> = emptyMap(),
    /** True for SAF-opened standalone HTML files that may use an explicitly selected sibling folder. */
    val supportsSafAssetFolder: Boolean = false,
    /** EPUB 目录标题（按 spine 顺序）；本地 TXT 为空时由目录规则实时识别。 */
    val chapterTitles: List<String> = emptyList(),
)

data class LocalTextChunk(val text: String, val nextSourceCharOffset: Int, val hasMore: Boolean)
