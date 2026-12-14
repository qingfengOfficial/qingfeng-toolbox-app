package com.toolbox.allinone.reader

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipInputStream

/**
 * 本地 CBZ/漫画包读取：只解图片，不联网，不写回原包。
 *
 * 结构参考 roxycon-dev/Ciallo-Reader（MIT）的本地 CBZ 阅读思路，代码未复制。
 * 解包后的图片放在应用私有缓存，HTML 只引用缓存里的 file:// 路径；
 * `data-qf-page-break` 由 ReaderHtmlPagination 识别为“整页图”，保证一图一页。
 */
object ReaderCbzLoader {
    private const val CACHE_ROOT = "reader_cbz"
    private const val COVER_ROOT = "reader_cbz_covers"
    private const val MAX_ENTRIES = 2_000
    private const val MAX_PAGES = 1_200
    private const val MAX_IMAGE_BYTES = 24 * 1024 * 1024
    private const val MAX_TOTAL_BYTES = 512L * 1024 * 1024
    private const val COVER_MAX_EDGE = 480
    private const val COPY_BUFFER = 16 * 1024

    private val IMAGE_EXTENSIONS = setOf(
        "jpg", "jpeg", "jfif", "png", "webp", "gif", "bmp", "avif", "heic", "heif",
    )
    private val IGNORED_SEGMENTS = setOf("__MACOSX", ".DS_Store", "Thumbs.db", "desktop.ini")

    fun load(
        context: Context,
        resolver: ContentResolver,
        uri: Uri,
        fallbackTitle: String,
    ): LocalBookContent {
        val cacheDir = cacheDirectory(context, uri)
        val pages = extractPages(resolver, uri, cacheDir).sortedWith { left, right ->
            ReaderCbzOrder.compare(left.entryName, right.entryName)
        }
        if (pages.isEmpty()) error("CBZ 里没有找到可阅读的图片")
        prune(cacheDir, pages)
        val title = fallbackTitle.substringBeforeLast('.').trim().ifBlank { "本地漫画" }
        return LocalBookContent(
            title = title,
            text = pages.joinToString("\n") { "\uFFFC" },
            truncated = false,
            paginationContent = buildHtml(pages),
            trustedLocalAssetRoot = cacheDir.absolutePath,
            htmlBaseUri = "",
            chapterTitles = emptyList(),
        )
    }

    /**
     * 书架封面：只读压缩包里的第一张图片，缩到 480px 后写 JPEG。
     * 封面失败不影响阅读；调用方按 null 处理即可。
     */
    fun cover(context: Context, resolver: ContentResolver, uri: Uri): String? = runCatching {
        val root = File(context.cacheDir, COVER_ROOT).apply {
            if (!exists() && !mkdirs()) return@runCatching null
        }.canonicalFile
        val key = sha256(uri.toString().toByteArray(Charsets.UTF_8)).take(24)
        val target = File(root, "$key.jpg").canonicalFile
        if (target.isFile && target.length() > 0L) return@runCatching target.toURI().toString()

        val bytes = firstImageBytes(resolver, uri) ?: return@runCatching null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, COVER_MAX_EDGE)
        }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            ?: return@runCatching null
        val longest = maxOf(decoded.width, decoded.height)
        val scaled = if (longest > COVER_MAX_EDGE) {
            val scale = COVER_MAX_EDGE.toFloat() / longest
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            decoded
        }
        try {
            val temp = File(root, "$key.tmp")
            FileOutputStream(temp).use { output ->
                check(scaled.compress(Bitmap.CompressFormat.JPEG, 84, output)) { "封面编码失败" }
                output.fd.sync()
            }
            if (target.exists() && !target.delete()) error("无法替换旧封面")
            if (!temp.renameTo(target)) {
                temp.delete()
                error("无法写入封面缓存")
            }
        } finally {
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()
        }
        target.takeIf { it.isFile && it.length() > 0L }?.toURI()?.toString()
    }.getOrNull()

    private fun extractPages(
        resolver: ContentResolver,
        uri: Uri,
        cacheDir: File,
    ): List<CbzPage> {
        val pages = ArrayList<CbzPage>()
        var entryCount = 0
        var totalBytes = 0L
        val source = resolver.openInputStream(uri) ?: error("无法打开 CBZ 文件")
        try {
            BufferedInputStream(source).use { buffered ->
                ZipInputStream(buffered).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        entryCount++
                        if (entryCount > MAX_ENTRIES) error("CBZ 条目超过 $MAX_ENTRIES 个安全上限")
                        if (entry.isDirectory) {
                            zip.closeEntry()
                            continue
                        }
                        val entryName = entry.name.replace('\\', '/')
                        val extension = imageExtension(entryName)
                        if (extension == null || shouldIgnore(entryName)) {
                            zip.closeEntry()
                            continue
                        }
                        if (pages.size >= MAX_PAGES) error("CBZ 页数超过 $MAX_PAGES 页安全上限")
                        if (entry.size > MAX_IMAGE_BYTES) error("CBZ 单张图片超过 24 MB 安全上限")
                        val remaining = MAX_TOTAL_BYTES - totalBytes
                        if (remaining <= 0L) error("CBZ 解压内容超过 512 MB 安全上限")
                        val bytes = readEntryBounded(
                            input = zip,
                            maxBytes = minOf(remaining, MAX_IMAGE_BYTES.toLong()).toInt(),
                        )
                        totalBytes += bytes.size
                        if (bytes.isEmpty()) {
                            zip.closeEntry()
                            continue
                        }
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                            zip.closeEntry()
                            continue
                        }
                        val digest = sha256(bytes).take(16)
                        val target = File(cacheDir, "item-$digest.$extension").canonicalFile
                        if (!target.path.startsWith(cacheDir.path + File.separator)) {
                            error("CBZ 缓存路径越界")
                        }
                        writeIfNeeded(target, bytes)
                        pages += CbzPage(
                            entryName = entryName,
                            file = target,
                            width = bounds.outWidth,
                            height = bounds.outHeight,
                        )
                        zip.closeEntry()
                    }
                }
            }
        } catch (failure: java.util.zip.ZipException) {
            error("CBZ 无法解压：文件可能加密、损坏或不是标准 ZIP（${failure.message ?: "未知错误"}）")
        }
        return pages
    }

    private fun firstImageBytes(resolver: ContentResolver, uri: Uri): ByteArray? {
        val source = resolver.openInputStream(uri) ?: return null
        BufferedInputStream(source).use { buffered ->
            ZipInputStream(buffered).use { zip ->
                var entryCount = 0
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entryCount++
                    if (entryCount > MAX_ENTRIES) return null
                    if (entry.isDirectory) {
                        zip.closeEntry()
                        continue
                    }
                    val entryName = entry.name.replace('\\', '/')
                    if (imageExtension(entryName) == null || shouldIgnore(entryName)) {
                        zip.closeEntry()
                        continue
                    }
                    if (entry.size > MAX_IMAGE_BYTES) return null
                    return runCatching {
                        readEntryBounded(zip, MAX_IMAGE_BYTES)
                    }.getOrNull()?.takeIf { it.isNotEmpty() }
                }
            }
        }
        return null
    }

    private fun readEntryBounded(input: InputStream, maxBytes: Int): ByteArray {
        require(maxBytes > 0) { "CBZ 条目超过解压上限" }
        val output = ByteArrayOutputStream(minOf(maxBytes, 64 * 1024))
        val buffer = ByteArray(COPY_BUFFER)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) error("CBZ 条目超过解压上限")
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun writeIfNeeded(target: File, bytes: ByteArray) {
        if (target.isFile && target.length() == bytes.size.toLong()) return
        val parent = target.parentFile ?: error("CBZ 缓存目录无效")
        if (!parent.exists() && !parent.mkdirs()) error("无法创建 CBZ 缓存目录")
        val temp = File(parent, target.name + ".tmp")
        try {
            FileOutputStream(temp).use { output ->
                output.write(bytes)
                output.fd.sync()
            }
            if (target.exists() && !target.delete()) error("无法替换旧 CBZ 缓存")
            if (!temp.renameTo(target)) error("无法写入 CBZ 缓存")
        } finally {
            if (temp.exists()) temp.delete()
        }
    }

    private fun prune(cacheDir: File, pages: List<CbzPage>) {
        val used = pages.mapTo(HashSet()) { it.file.name }
        cacheDir.listFiles()?.forEach { file ->
            if (file.isFile && file.name !in used) file.delete()
        }
    }

    private fun cacheDirectory(context: Context, uri: Uri): File {
        val key = sha256(uri.toString().toByteArray(Charsets.UTF_8)).take(24)
        val root = File(context.cacheDir, CACHE_ROOT).apply {
            if (!exists() && !mkdirs()) error("无法创建 CBZ 缓存根目录")
        }.canonicalFile
        val target = File(root, key).canonicalFile
        if (!target.path.startsWith(root.path + File.separator)) error("CBZ 缓存路径越界")
        if (!target.exists() && !target.mkdirs()) error("无法创建 CBZ 缓存目录")
        return target
    }

    private fun buildHtml(pages: List<CbzPage>): String = buildString {
        append("<!doctype html><html><head><meta charset=\"utf-8\">")
        append("<style>html,body{margin:0;padding:0;background:transparent;}img{display:block;margin:0 auto;}</style>")
        append("</head><body>")
        pages.forEachIndexed { index, page ->
            append("<div class=\"qf-cbz-page\"><img src=\"")
            append(escapeHtml(page.file.toURI().toString()))
            append("\" width=\"").append(page.width)
            append("\" height=\"").append(page.height)
            append("\" alt=\"第 ").append(index + 1)
            append(" 页\" data-qf-page-break=\"true\"/></div>")
        }
        append("</body></html>")
    }

    private fun escapeHtml(value: String): String = buildString(value.length) {
        value.forEach { ch ->
            when (ch) {
                '&' -> append("&amp;")
                '"' -> append("&quot;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                else -> append(ch)
            }
        }
    }

    private fun imageExtension(name: String): String? {
        val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return extension.takeIf { it in IMAGE_EXTENSIONS }
    }

    private fun shouldIgnore(name: String): Boolean {
        val normalized = name.replace('\\', '/')
        if (normalized.startsWith("/") || normalized.contains("../")) return true
        val parts = normalized.split('/')
        if (parts.any { it.isBlank() || it == "." || it == ".." }) return true
        return parts.any { part -> part in IGNORED_SEGMENTS || part.startsWith(".") }
    }

    /** 封面解码采样：先按 2 倍目标边解码，再精确缩到 480px，避免整张大图进内存。 */
    private fun sampleSize(width: Int, height: Int, maxEdge: Int): Int {
        var sample = 1
        while (maxOf(width / sample, height / sample) > maxEdge * 2) sample *= 2
        return sample
    }

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes)
        .joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    private data class CbzPage(
        val entryName: String,
        val file: File,
        val width: Int,
        val height: Int,
    )
}
