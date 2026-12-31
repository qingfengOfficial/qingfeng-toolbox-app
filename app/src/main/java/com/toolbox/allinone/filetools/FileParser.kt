package com.toolbox.allinone.filetools

import android.content.ContentResolver
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.os.ParcelFileDescriptor
import com.github.junrar.Archive
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import org.brotli.dec.BrotliInputStream
import java.util.zip.ZipInputStream
import java.util.Locale
import kotlin.math.min

sealed class ParseResult {
    data class Text(val text: String, val encoding: String, val truncated: Boolean = false) : ParseResult()
    data class Image(val width: Int, val height: Int, val config: String) : ParseResult()
    data class Pdf(val pages: Int, val pageWidth: Int, val pageHeight: Int) : ParseResult()
    data class Media(val durationMs: Long, val width: Int, val height: Int, val codec: String, val bitrate: String) : ParseResult()
    data class Archive(val entries: List<ArchiveEntry>) : ParseResult()
    data class Office(val packageType: String, val entryCount: Int, val importantFiles: List<String>, val textPreview: String = "") : ParseResult()
    data class Binary(val hex: String, val printable: String) : ParseResult()
    data class Error(val message: String) : ParseResult()
}

data class ArchiveEntry(val name: String, val size: Long, val directory: Boolean)

object FileParser {
    private const val MAX_TEXT_BYTES = 1024 * 1024
    private const val MAX_ARCHIVE_ENTRIES = 500

    fun parse(resolver: ContentResolver, file: FileDescriptor): ParseResult = runCatching {
        FileSecurityGuard.validateSize(file)
        FileSecurityGuard.validateHeader(resolver, file)
        FileSecurityGuard.ensureReadable(resolver, file.uri)
        when (file.kind) {
            FileKind.TEXT, FileKind.JSON, FileKind.CSV, FileKind.XML, FileKind.HTML, FileKind.MARKDOWN -> parseText(resolver, file)
            FileKind.IMAGE -> parseImage(resolver, file)
            FileKind.PDF -> parsePdf(resolver, file)
            FileKind.AUDIO, FileKind.VIDEO -> parseMedia(resolver, file)
            FileKind.ZIP -> parseZip(resolver, file)
            FileKind.GZIP -> if (file.name.lowercase(Locale.ROOT).endsWith(".tar.gz")) {
                parseTar(resolver, file, TarCompression.GZIP)
            } else {
                parseBinary(resolver, file)
            }
            FileKind.ARCHIVE -> {
                val lowerName = file.name.lowercase(Locale.ROOT)
                when {
                    lowerName.endsWith(".epub") -> parseZip(resolver, file)
                    lowerName.endsWith(".rar") -> parseRar(resolver, file)
                    lowerName.endsWith(".tar") -> parseTar(resolver, file, TarCompression.NONE)
                    lowerName.endsWith(".tar.gz") || lowerName.endsWith(".tgz") ->
                        parseTar(resolver, file, TarCompression.GZIP)
                    lowerName.endsWith(".tar.xz") || lowerName.endsWith(".txz") ->
                        parseTar(resolver, file, TarCompression.XZ)
                    lowerName.endsWith(".tar.br") ->
                        parseTar(resolver, file, TarCompression.BROTLI)
                    else -> parseBinary(resolver, file)
                }
            }
            FileKind.OFFICE -> {
                when (file.extension.lowercase(Locale.ROOT)) {
                    "docx", "xlsx", "pptx", "odt", "ods", "odp" -> parseOffice(resolver, file)
                    else -> ParseResult.Error("${file.extension.uppercase(Locale.ROOT)} 为旧版/未内置解析的 Office 格式，请使用系统打开")
                }
            }
            else -> parseBinary(resolver, file)
        }
    }.getOrElse { ParseResult.Error(it.message ?: "无法解析文件") }

    private fun parseText(resolver: ContentResolver, file: FileDescriptor): ParseResult {
        val bytes = resolver.openInputStream(file.uri)?.use { it.readBytesLimited(MAX_TEXT_BYTES + 1) }
            ?: return ParseResult.Error("无法读取文件")
        val truncated = bytes.size > MAX_TEXT_BYTES
        val data = bytes.copyOf(min(bytes.size, MAX_TEXT_BYTES))
        val decoded = FileTextDecoder.decode(data)
        return ParseResult.Text(decoded.text, decoded.encoding, truncated)
    }

    private fun parseImage(resolver: ContentResolver, file: FileDescriptor): ParseResult {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(file.uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return ParseResult.Error("无法读取图片尺寸")
        return ParseResult.Image(opts.outWidth, opts.outHeight, opts.outMimeType ?: "image")
    }

    private fun parsePdf(resolver: ContentResolver, file: FileDescriptor): ParseResult {
        val pfd = resolver.openFileDescriptor(file.uri, "r") ?: return ParseResult.Error("无法打开 PDF")
        pfd.use { fd ->
            PdfRenderer(fd).use { renderer ->
                val page = if (renderer.pageCount > 0) renderer.openPage(0) else null
                val result = ParseResult.Pdf(renderer.pageCount, page?.width ?: 0, page?.height ?: 0)
                page?.close()
                return result
            }
        }
    }

    private fun parseMedia(resolver: ContentResolver, file: FileDescriptor): ParseResult {
        val retriever = MediaMetadataRetriever()
        return try {
            val afd = resolver.openAssetFileDescriptor(file.uri, "r") ?: return ParseResult.Error("无法打开文件")
            afd.use { retriever.setDataSource(it.fileDescriptor) }
            ParseResult.Media(
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L,
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0,
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0,
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE).orEmpty(),
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE).orEmpty()
            )
        } finally {
            retriever.release()
        }
    }

    private fun parseZip(resolver: ContentResolver, file: FileDescriptor): ParseResult {
        val entries = mutableListOf<ArchiveEntry>()
        resolver.openInputStream(file.uri)?.use { raw ->
            ZipInputStream(raw).use { zip ->
                while (entries.size < MAX_ARCHIVE_ENTRIES) {
                    val e = zip.nextEntry ?: break
                    entries += ArchiveEntry(e.name.orEmpty(), e.size, e.isDirectory)
                    zip.closeEntry()
                }
            }
        } ?: return ParseResult.Error("无法打开 ZIP")
        return ParseResult.Archive(entries)
    }

    private fun parseRar(resolver: ContentResolver, file: FileDescriptor): ParseResult {
        val entries = mutableListOf<ArchiveEntry>()
        return try {
            resolver.openInputStream(file.uri)?.use { input ->
                val archive = Archive(input)
                try {
                    for (header in archive.fileHeaders) {
                        if (entries.size >= MAX_ARCHIVE_ENTRIES) break
                        entries += ArchiveEntry(
                            header.fileName.orEmpty(),
                            header.fullUnpackSize,
                            header.isDirectory
                        )
                    }
                } finally {
                    runCatching { archive.close() }
                }
            } ?: return ParseResult.Error("无法打开 RAR")
            ParseResult.Archive(entries)
        } catch (_: Exception) {
            ParseResult.Error("RAR 已加密或无法读取，可在文件菜单中输入密码解压")
        }
    }

    private enum class TarCompression { NONE, GZIP, XZ, BROTLI }

    private fun parseTar(resolver: ContentResolver, file: FileDescriptor, compression: TarCompression): ParseResult {
        val entries = mutableListOf<ArchiveEntry>()
        resolver.openInputStream(file.uri)?.use { raw ->
            val decompressed: java.io.InputStream = when (compression) {
                TarCompression.NONE -> raw
                TarCompression.GZIP -> GzipCompressorInputStream(raw)
                TarCompression.XZ -> XZCompressorInputStream(raw)
                TarCompression.BROTLI -> BrotliInputStream(raw)
            }
            decompressed.use { stream ->
                TarArchiveInputStream(stream).use { tar ->
                    while (entries.size < MAX_ARCHIVE_ENTRIES) {
                        val entry = tar.nextEntry ?: break
                        entries += ArchiveEntry(entry.name.orEmpty(), entry.size, entry.isDirectory)
                    }
                }
            }
        } ?: return ParseResult.Error("无法打开 TAR 压缩包")
        return ParseResult.Archive(entries)
    }

    private fun parseOffice(resolver: ContentResolver, file: FileDescriptor): ParseResult {
        val entries = mutableListOf<ArchiveEntry>()
        resolver.openInputStream(file.uri)?.use { raw ->
            ZipInputStream(raw).use { zip ->
                while (entries.size < MAX_ARCHIVE_ENTRIES) {
                    val e = zip.nextEntry ?: break
                    entries += ArchiveEntry(e.name.orEmpty(), e.size, e.isDirectory)
                    zip.closeEntry()
                }
            }
        } ?: return ParseResult.Error("无法打开 Office 文件")
        val important = entries.map { it.name }.filter {
            it == "[Content_Types].xml" || it.startsWith("word/") || it.startsWith("xl/") || it.startsWith("ppt/") || it == "content.xml"
        }.take(20)
        val preview = extractOfficeText(resolver, file, entries)
        return ParseResult.Office(file.extension.uppercase(), entries.size, important, preview)
    }

    private fun extractOfficeText(resolver: ContentResolver, file: FileDescriptor, entries: List<ArchiveEntry>): String {
        val wanted = when (file.extension.lowercase(Locale.ROOT)) {
            "docx" -> entries.firstOrNull { it.name == "word/document.xml" }?.name
            "xlsx" -> entries.firstOrNull { it.name == "xl/sharedStrings.xml" }?.name
                ?: entries.firstOrNull { it.name.startsWith("xl/worksheets/") && it.name.endsWith(".xml") }?.name
            "pptx" -> entries.firstOrNull { it.name.startsWith("ppt/slides/slide") && it.name.endsWith(".xml") }?.name
            "odt", "ods", "odp" -> entries.firstOrNull { it.name == "content.xml" }?.name
            else -> null
        } ?: return ""
        return runCatching {
            resolver.openInputStream(file.uri)?.use { raw ->
                ZipInputStream(raw).use { zip ->
                    while (true) {
                        val e = zip.nextEntry ?: break
                        if (e.name == wanted) {
                            val bytes = zip.readBytesLimited(512 * 1024)
                            val xml = String(bytes, Charsets.UTF_8)
                            return@runCatching cleanOfficeMarkup(xml).take(12000)
                        }
                        zip.closeEntry()
                    }
                }
            }
            ""
        }.getOrDefault("")
    }

    private fun cleanOfficeMarkup(source: String): String {
        var text = source
            .replace(Regex("(?is)<(w:tab|w:br|a:br|text:line-break)\\s*/?>"), "\n")
            .replace(Regex("(?is)</w:tc>"), "\t")
            .replace(Regex("(?is)</(w:p|w:tr|text:p|text:h|a:p)>"), "\n")
            .replace(Regex("(?is)<[^>]+>"), "")
        text = FileTextDecoder.normalize(
            text
                .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&apos;", "'")
        )
        return text.lines().map { it.trimEnd() }.filter { it.isNotBlank() }.joinToString("\n")
    }

    private fun parseBinary(resolver: ContentResolver, file: FileDescriptor): ParseResult {
        val data = resolver.openInputStream(file.uri)?.use { it.readBytesLimited(512) }
            ?: return ParseResult.Error("无法读取文件")
        val hex = data.joinToString(" ") { "%02X".format(it) }
        val printable = data.map { b -> if (b in 32..126) b.toInt().toChar() else '·' }.joinToString("")
        return ParseResult.Binary(hex, printable)
    }


}

private fun java.io.InputStream.readBytesLimited(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (out.size() <= limit) {
        val read = read(buffer)
        if (read <= 0) break
        out.write(buffer, 0, read)
        if (out.size() >= limit) break
    }
    return out.toByteArray()
}
