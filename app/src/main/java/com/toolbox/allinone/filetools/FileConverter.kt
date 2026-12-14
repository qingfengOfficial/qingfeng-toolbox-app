package com.toolbox.allinone.filetools

import android.content.ContentResolver
import java.io.File
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.io.FilterOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegSession
import com.tom_roush.pdfbox.text.TextPosition
import java.io.FileOutputStream
import java.io.IOException
import java.io.StringWriter
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object FileConverter {
    private const val MAX_TEXT_INPUT_BYTES = 16 * 1024 * 1024
    private const val MAX_PDF_TEXT_CHARS = 300_000
    private const val MAX_PDF_TEXT_INPUT_BYTES = 64L * 1024L * 1024L
    private const val MAX_PDF_TEXT_PAGES = 500
    private const val MAX_PDF_PAGES_TO_IMAGE = 500
    private const val MAX_BITMAP_PIXELS = 12_000_000L
    private const val MAX_BITMAP_EDGE = 8192

    data class ConversionResult(val outputName: String, val mimeType: String, val bytes: Long)

    suspend fun convert(
        resolver: ContentResolver,
        source: FileDescriptor,
        targetExtension: String,
        output: OutputStream,
        cacheDir: File? = null,
        onMediaProgressMillis: ((Long) -> Unit)? = null,
    ): ConversionResult = withContext(Dispatchers.IO) {
        val ext = targetExtension.trim().removePrefix(".").lowercase()
        require(ext.matches(Regex("[a-z0-9]{1,10}"))) { "目标格式名称无效" }
        val counted = CountingOutputStream(output)
        val result = when {
            source.kind == FileKind.IMAGE && ext in setOf("jpg", "jpeg", "png", "webp") -> convertImage(resolver, source, ext, counted)
            source.kind == FileKind.IMAGE && ext == "pdf" -> convertImageToPdf(resolver, source, counted)
            source.kind == FileKind.PDF && ext in setOf("png", "jpg", "jpeg") -> convertPdfToImage(resolver, source, ext, counted)
            source.kind == FileKind.PDF && ext == "txt" -> convertPdfToText(resolver, source, counted)
            source.kind in setOf(FileKind.TEXT, FileKind.HTML, FileKind.MARKDOWN, FileKind.XML, FileKind.JSON, FileKind.CSV) && ext == "pdf" -> convertTextToPdf(resolver, source, counted)
            source.kind == FileKind.PDF && ext == "zip" -> convertPdfToZip(resolver, source, counted)
            source.kind in setOf(FileKind.AUDIO, FileKind.VIDEO) -> convertMedia(
                resolver, source, ext, counted, cacheDir ?: error("缺少缓存目录"), onMediaProgressMillis
            )
            source.kind == FileKind.JSON && ext == "csv" -> convertJsonToCsv(resolver, source, counted)
            source.kind == FileKind.CSV && ext == "json" -> convertCsvToJson(resolver, source, counted)
            source.kind == FileKind.OFFICE && ext == "txt" -> convertOfficeToText(resolver, source, counted)
            source.kind == FileKind.OFFICE && ext == "pdf" -> convertOfficeToPdf(resolver, source, counted)
            source.kind in setOf(FileKind.HTML, FileKind.MARKDOWN, FileKind.XML, FileKind.TEXT, FileKind.JSON, FileKind.CSV) && ext == "txt" -> copyTextNormalized(resolver, source, counted)
            ext == "zip" -> zipSingle(resolver, source, counted)
            ext == "tar" -> tarSingle(resolver, source, counted, gzip = false)
            ext == "gz" && source.kind != FileKind.GZIP -> tarSingle(resolver, source, counted, gzip = true)
            else -> throw IllegalArgumentException("当前组合暂不支持本地转换：${source.extension.ifBlank { "未知" }} → $ext")
        }
        result.copy(bytes = counted.count.takeIf { it > 0L } ?: result.bytes)
    }

    private suspend fun convertMedia(
        resolver: ContentResolver,
        source: FileDescriptor,
        ext: String,
        out: OutputStream,
        cacheDir: File,
        onProgressMillis: ((Long) -> Unit)?,
    ): ConversionResult {
        // Validate the kind/target pair before running FFmpeg. A silent -c copy fallback can
        // otherwise create a file whose extension does not match the contained media stream.
        val codecArguments = mediaCodecArguments(source.kind, ext)
        val input = File.createTempFile("qf-in-", ".${source.extension.ifBlank { "bin" }}", cacheDir)
        val output = File.createTempFile("qf-out-", ".$ext", cacheDir)
        try {
            resolver.openInputStream(source.uri)?.use { inputStream ->
                FileOutputStream(input).use { outputStream ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = inputStream.read(buffer)
                        if (read < 0) break
                        if (read > 0) outputStream.write(buffer, 0, read)
                    }
                    outputStream.fd.sync()
                }
            } ?: error("无法读取媒体文件")
            require(input.length() > 0L) { "媒体源文件为空" }
            currentCoroutineContext().ensureActive()
            val command = "-y -i ${quote(input.absolutePath)} $codecArguments ${quote(output.absolutePath)}"
            val session = executeFfmpegCancellable(command) { processedMillis ->
                onProgressMillis?.invoke(processedMillis)
            }
            val returnCode = session.returnCode
            if (returnCode?.isValueCancel == true) {
                throw CancellationException("媒体转换已取消")
            }
            if (returnCode?.isValueSuccess != true) {
                error("FFmpeg 转换失败，返回码 $returnCode")
            }
            require(output.isFile && output.length() > 0L) { "转换器没有生成有效输出文件" }
            output.inputStream().use { inputStream ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = inputStream.read(buffer)
                    if (read < 0) break
                    if (read > 0) out.write(buffer, 0, read)
                }
            }
            return ConversionResult("converted.$ext", mimeFor(ext), output.length())
        } finally {
            input.delete()
            output.delete()
        }
    }

    private fun mediaCodecArguments(kind: FileKind, ext: String): String {
        val audioTargets = setOf("mp3", "m4a", "wav", "aac", "flac", "ogg")
        val videoTargets = setOf("mp4", "mkv", "webm", "mov", "3gp", "gif")
        return when {
            kind == FileKind.AUDIO && ext in audioTargets -> when (ext) {
                "mp3" -> "-vn -c:a libmp3lame -q:a 2 -f mp3"
                "m4a" -> "-vn -c:a aac -b:a 192k -f ipod"
                "wav" -> "-vn -c:a pcm_s16le -f wav"
                "aac" -> "-vn -c:a aac -b:a 192k -f adts"
                "flac" -> "-vn -c:a flac -f flac"
                else -> "-vn -c:a libvorbis -q:a 5 -f ogg"
            }
            kind == FileKind.VIDEO && ext in audioTargets -> when (ext) {
                "mp3" -> "-map 0:a:0 -vn -c:a libmp3lame -q:a 2 -f mp3"
                "m4a" -> "-map 0:a:0 -vn -c:a aac -b:a 192k -f ipod"
                "wav" -> "-map 0:a:0 -vn -c:a pcm_s16le -f wav"
                "aac" -> "-map 0:a:0 -vn -c:a aac -b:a 192k -f adts"
                "flac" -> "-map 0:a:0 -vn -c:a flac -f flac"
                else -> "-map 0:a:0 -vn -c:a libvorbis -q:a 5 -f ogg"
            }
            kind == FileKind.VIDEO && ext in videoTargets -> when (ext) {
                "mp4" -> "-map 0:v:0 -map 0:a? -c:v mpeg4 -q:v 4 -c:a aac -b:a 160k -movflags +faststart -f mp4"
                "mkv" -> "-map 0:v:0 -map 0:a? -c:v mpeg4 -q:v 4 -c:a aac -b:a 160k -f matroska"
                "webm" -> "-map 0:v:0 -map 0:a? -c:v libvpx-vp9 -b:v 0 -crf 32 -c:a libopus -b:a 128k -f webm"
                "mov" -> "-map 0:v:0 -map 0:a? -c:v mpeg4 -q:v 4 -c:a aac -b:a 160k -f mov"
                "3gp" -> "-map 0:v:0 -map 0:a? -c:v mpeg4 -q:v 5 -c:a aac -b:a 96k -f 3gp"
                else -> "-map 0:v:0 -vf \"fps=12,scale=640:-1:flags=lanczos\" -an -f gif"
            }
            else -> throw IllegalArgumentException("不支持将 ${kind.name} 转换为 .$ext；请选择兼容的音频/视频格式")
        }
    }

    private fun quote(path: String): String = "\"${path.replace("\"", "\\\"")}\""

    private fun convertImage(resolver: ContentResolver, source: FileDescriptor, ext: String, out: OutputStream): ConversionResult {
        val format = when (ext) {
            "jpg", "jpeg" -> Bitmap.CompressFormat.JPEG
            "png" -> Bitmap.CompressFormat.PNG
            "webp" -> if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
            else -> throw IllegalArgumentException("不支持的图片输出格式：$ext")
        }
        val bitmap = decodeScaledBitmap(resolver, source)
        try {
            check(bitmap.compress(format, if (format == Bitmap.CompressFormat.PNG) 100 else 92, out)) { "图片编码失败" }
        } finally {
            bitmap.recycle()
        }
        return ConversionResult("converted.$ext", mimeFor(ext), -1)
    }

    private fun convertImageToPdf(resolver: ContentResolver, source: FileDescriptor, out: OutputStream): ConversionResult {
        val bitmap = decodeScaledBitmap(resolver, source)
        val document = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, 1).create()
            val page = document.startPage(pageInfo)
            page.canvas.drawColor(Color.WHITE)
            page.canvas.drawBitmap(bitmap, 0f, 0f, null)
            document.finishPage(page)
            document.writeTo(out)
        } finally {
            document.close()
            bitmap.recycle()
        }
        return ConversionResult("converted.pdf", "application/pdf", -1)
    }

    private fun decodeScaledBitmap(resolver: ContentResolver, source: FileDescriptor): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(source.uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            ?: error("无法读取图片")
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "图片格式无效或无法读取尺寸" }
        val pixelCount = bounds.outWidth.toLong() * bounds.outHeight.toLong()
        val requiredScale = maxOf(
            1.0,
            bounds.outWidth.toDouble() / MAX_BITMAP_EDGE,
            bounds.outHeight.toDouble() / MAX_BITMAP_EDGE,
            kotlin.math.sqrt(pixelCount.toDouble() / MAX_BITMAP_PIXELS.toDouble()),
        )
        var sample = 1
        while (sample < requiredScale && sample <= (1 shl 29)) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return resolver.openInputStream(source.uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: error("图片解码失败（可能尺寸过大或格式不受支持）")
    }

    private fun renderPdfPage(page: PdfRenderer.Page, requestedScale: Float): Bitmap {
        val pixelCount = page.width.toLong() * page.height.toLong()
        val safeScale = minOf(
            requestedScale.toDouble(),
            MAX_BITMAP_EDGE.toDouble() / page.width.toDouble(),
            MAX_BITMAP_EDGE.toDouble() / page.height.toDouble(),
            kotlin.math.sqrt(MAX_BITMAP_PIXELS.toDouble() / pixelCount.toDouble()),
        ).coerceAtLeast(1.0 / maxOf(page.width, page.height).toDouble())
        val width = (page.width * safeScale).toInt().coerceIn(1, MAX_BITMAP_EDGE)
        val height = (page.height * safeScale).toInt().coerceIn(1, MAX_BITMAP_EDGE)
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
            bitmap.eraseColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        }
    }

    private fun convertPdfToImage(resolver: ContentResolver, source: FileDescriptor, ext: String, out: OutputStream): ConversionResult {
        val pfd = resolver.openFileDescriptor(source.uri, "r") ?: error("无法打开 PDF")
        pfd.use { fd ->
            PdfRenderer(fd).use { renderer ->
                check(renderer.pageCount > 0) { "PDF 没有页面" }
                val page = renderer.openPage(0)
                try {
                    val bitmap = renderPdfPage(page, 2f)
                    try {
                        val format = if (ext == "png") Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                        check(bitmap.compress(format, 94, out)) { "PDF 页面图片编码失败" }
                    } finally {
                        bitmap.recycle()
                    }
                } finally {
                    page.close()
                }
            }
        }
        return ConversionResult("page-1.$ext", mimeFor(ext), -1)
    }

    private fun convertTextToPdf(resolver: ContentResolver, source: FileDescriptor, out: OutputStream): ConversionResult {
        val raw = readText(resolver, source)
        require(raw.length <= MAX_PDF_TEXT_CHARS) { "文本内容超过 PDF 转换上限（${MAX_PDF_TEXT_CHARS} 字符），请先拆分文件" }
        val text = when (source.kind) {
            FileKind.HTML, FileKind.XML -> raw.replace(Regex("<[^>]+>"), " ")
                .replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
            FileKind.MARKDOWN -> raw.replace(Regex("^\\s{0,3}#{1,6}\\s*", RegexOption.MULTILINE), "")
                .replace(Regex("[*_`~]"), "")
            else -> raw
        }
        return writeTextPdf(text, out)
    }

    private fun convertPdfToZip(resolver: ContentResolver, source: FileDescriptor, out: OutputStream): ConversionResult {
        val pfd = resolver.openFileDescriptor(source.uri, "r") ?: error("无法打开 PDF")
        pfd.use { fd -> PdfRenderer(fd).use { renderer ->
            check(renderer.pageCount > 0) { "PDF 没有页面" }
            require(renderer.pageCount <= MAX_PDF_PAGES_TO_IMAGE) {
                "PDF 共 ${renderer.pageCount} 页，单次批量图片导出上限为 $MAX_PDF_PAGES_TO_IMAGE 页"
            }
            ZipOutputStream(LimitedOutputStream(out, 512L * 1024L * 1024L)).use { zip ->
                for (i in 0 until renderer.pageCount) {
                    val page = renderer.openPage(i)
                    try {
                        val bitmap = renderPdfPage(page, 1.5f)
                        try {
                            zip.putNextEntry(ZipEntry("page-${i + 1}.png"))
                            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, zip)) { "第 ${i + 1} 页图片编码失败" }
                            zip.closeEntry()
                        } finally {
                            bitmap.recycle()
                        }
                    } finally {
                        page.close()
                    }
                }
            }
        } }
        return ConversionResult("pdf-pages.zip", "application/zip", -1)
    }

    private fun convertJsonToCsv(resolver: ContentResolver, source: FileDescriptor, out: OutputStream): ConversionResult {
        val parsed = org.json.JSONTokener(readText(resolver, source).trim()).nextValue()
        val rows = when (parsed) {
            is org.json.JSONArray -> (0 until parsed.length()).map { index ->
                parsed.optJSONObject(index) ?: org.json.JSONObject().put("value", parsed.opt(index))
            }
            is org.json.JSONObject -> {
                val data = parsed.opt("data")
                if (data is org.json.JSONArray) {
                    (0 until data.length()).map { index ->
                        data.optJSONObject(index) ?: org.json.JSONObject().put("value", data.opt(index))
                    }
                } else listOf(parsed)
            }
            else -> error("JSON 顶层必须是对象或数组")
        }
        require(rows.size <= 100_000) { "JSON 数据超过 100000 行转换上限" }
        if (rows.isEmpty()) {
            out.writer(StandardCharsets.UTF_8).use { it.write("") }
            return ConversionResult("converted.csv", "text/csv", 0)
        }
        val headers = linkedSetOf<String>()
        rows.forEach { row -> row.keys().forEach { headers += it } }
        val columns = headers.toList()
        out.writer(StandardCharsets.UTF_8).use { writer ->
            writer.appendLine(columns.joinToString(",") { csvEscape(it) })
            rows.forEach { row ->
                writer.appendLine(columns.joinToString(",") { key -> csvEscape(jsonValueToCsv(row.opt(key))) })
            }
        }
        return ConversionResult("converted.csv", "text/csv", -1)
    }

    private fun jsonValueToCsv(value: Any?): String = when (value) {
        null, org.json.JSONObject.NULL -> ""
        is org.json.JSONObject, is org.json.JSONArray -> value.toString()
        else -> value.toString()
    }

    private fun convertCsvToJson(resolver: ContentResolver, source: FileDescriptor, out: OutputStream): ConversionResult {
        val records = parseCsvRecords(readText(resolver, source))
            .filterNot { row -> row.size == 1 && row[0].isBlank() }
        if (records.isEmpty()) {
            out.writer(StandardCharsets.UTF_8).use { it.write("[]") }
            return ConversionResult("converted.json", "application/json", 2)
        }
        val headers = records.first().mapIndexed { index, name -> name.ifBlank { "column_${index + 1}" } }
        val dataRows = records.drop(1)
        require(dataRows.size <= 100_000) { "CSV 数据超过 100000 行转换上限" }
        val result = org.json.JSONArray()
        dataRows.forEach { values ->
            val obj = org.json.JSONObject()
            headers.forEachIndexed { index, key -> obj.put(key, values.getOrNull(index).orEmpty()) }
            result.put(obj)
        }
        out.writer(StandardCharsets.UTF_8).use { it.write(result.toString(2)) }
        return ConversionResult("converted.json", "application/json", -1)
    }

    private fun copyTextNormalized(resolver: ContentResolver, source: FileDescriptor, out: OutputStream): ConversionResult {
        val bytes = readText(resolver, source).toByteArray(StandardCharsets.UTF_8)
        out.write(bytes)
        return ConversionResult("converted.txt", "text/plain", bytes.size.toLong())
    }

    private fun convertOfficeToText(resolver: ContentResolver, source: FileDescriptor, out: OutputStream): ConversionResult {
        val parsed = FileParser.parse(resolver, source) as? ParseResult.Office
            ?: error("无法解析 Office 文档")
        val text = parsed.textPreview.trim()
        require(text.isNotEmpty()) { "当前 Office 文件没有可直接提取的文字内容" }
        val bytes = text.toByteArray(StandardCharsets.UTF_8)
        out.write(bytes)
        return ConversionResult("converted.txt", "text/plain", bytes.size.toLong())
    }

    private fun convertOfficeToPdf(resolver: ContentResolver, source: FileDescriptor, out: OutputStream): ConversionResult {
        val parsed = FileParser.parse(resolver, source) as? ParseResult.Office
            ?: error("无法解析 Office 文档")
        val text = parsed.textPreview.trim()
        require(text.isNotEmpty()) { "当前 Office 文件没有可直接排版的文字内容" }
        return writeTextPdf(text, out)
    }

    private fun writeTextPdf(text: String, out: OutputStream): ConversionResult {
        val document = PdfDocument()
        val width = 1080
        val height = 1440
        val left = 64f
        val right = 64f
        val top = 86f
        val lineHeight = 32f
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(42, 50, 60)
            textSize = 22f
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
        }
        val maxTextWidth = width - left - right
        val lines = mutableListOf<String>()
        text.replace("\r", "").lineSequence().forEach { paragraph ->
            if (paragraph.isEmpty()) {
                lines += " "
            } else {
                var current = StringBuilder()
                paragraph.forEach { char ->
                    val candidate = current.toString() + char
                    if (current.isNotEmpty() && paint.measureText(candidate) > maxTextWidth) {
                        lines += current.toString()
                        current = StringBuilder().append(char)
                    } else {
                        current.append(char)
                    }
                }
                lines += current.toString()
            }
        }
        val linesPerPage = ((height - top - 72f) / lineHeight).toInt().coerceAtLeast(1)
        val pageCount = ((lines.size + linesPerPage - 1) / linesPerPage).coerceAtLeast(1)
        require(pageCount <= 1000) { "文本排版预计生成 $pageCount 页，超过 1000 页上限，请先拆分文件" }
        lines.chunked(linesPerPage).ifEmpty { listOf(emptyList()) }.forEachIndexed { pageIndex, chunk ->
            val info = PdfDocument.PageInfo.Builder(width, height, pageIndex + 1).create()
            val page = document.startPage(info)
            var y = top
            chunk.forEach { line ->
                page.canvas.drawText(line, left, y, paint)
                y += lineHeight
            }
            document.finishPage(page)
        }
        try {
            document.writeTo(out)
        } finally {
            document.close()
        }
        return ConversionResult("converted.pdf", "application/pdf", -1)
    }

    private suspend fun convertPdfToText(resolver: ContentResolver, source: FileDescriptor, out: OutputStream): ConversionResult {
        // PDFBox needs random access. Spool to a bounded cache file first so an unknown-size SAF
        // provider cannot feed an unbounded stream into the parser.
        if (source.size > MAX_PDF_TEXT_INPUT_BYTES) {
            throw IllegalArgumentException("PDF 文件超过 ${MAX_PDF_TEXT_INPUT_BYTES / (1024 * 1024)} MB 文本提取上限")
        }
        val tempPdf = File.createTempFile("qf-pdf-text-", ".pdf")
        try {
            var copied = 0L
            resolver.openInputStream(source.uri)?.use { input ->
                FileOutputStream(tempPdf).use { fileOut ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (read > 0) {
                            copied += read
                            require(copied <= MAX_PDF_TEXT_INPUT_BYTES) {
                                "PDF 文件超过 ${MAX_PDF_TEXT_INPUT_BYTES / (1024 * 1024)} MB 文本提取上限"
                            }
                            fileOut.write(buffer, 0, read)
                        }
                    }
                    fileOut.fd.sync()
                }
            } ?: error("无法读取 PDF")
            require(copied > 0L) { "PDF 文件为空" }

            currentCoroutineContext().ensureActive()
            val activeJob = currentCoroutineContext()[Job]
            com.tom_roush.pdfbox.pdmodel.PDDocument.load(
                tempPdf,
                com.tom_roush.pdfbox.io.MemoryUsageSetting
                    .setupTempFileOnly(128L * 1024L * 1024L)
                    .setTempDir(tempPdf.parentFile)
            ).use { document ->
                val pageCount = document.numberOfPages
                require(pageCount in 1..MAX_PDF_TEXT_PAGES) {
                    "PDF 共 $pageCount 页，文本提取上限为 $MAX_PDF_TEXT_PAGES 页；请先拆分文档"
                }
                val stripper = BoundedPdfTextStripper(MAX_PDF_TEXT_CHARS) { activeJob?.isActive == false }
                val writer = StringWriter(minOf(MAX_PDF_TEXT_CHARS, 16 * 1024))
                stripper.writeText(document, writer)
                val bytes = writer.toString().toByteArray(Charsets.UTF_8)
                out.write(bytes)
                return ConversionResult("converted.txt", "text/plain", bytes.size.toLong())
            }
        } finally {
            tempPdf.delete()
        }
    }

    private fun tarSingle(resolver: ContentResolver, source: FileDescriptor, out: OutputStream, gzip: Boolean): ConversionResult {
        val baseName = source.name.substringBeforeLast('.', source.name).ifBlank { "file" }
        val targetName = if (gzip) "$baseName.tar.gz" else "$baseName.tar"
        require(source.size >= 0L) { "源文件大小未知，暂不生成 TAR 归档" }
        val stream: OutputStream = if (gzip) GzipCompressorOutputStream(out) else out
        TarArchiveOutputStream(stream).use { tar ->
            tar.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX)
            val entry = TarArchiveEntry(source.name)
            entry.size = source.size.coerceAtLeast(0L)
            tar.putArchiveEntry(entry)
            var copiedBytes = 0L
            resolver.openInputStream(source.uri)?.use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    if (read > 0) {
                        tar.write(buffer, 0, read)
                        copiedBytes += read
                    }
                }
            } ?: error("无法读取源文件")
            require(copiedBytes == source.size) { "源文件实际读取大小与文件属性不一致，已终止 TAR 封装" }
            tar.closeArchiveEntry()
            tar.finish()
        }
        return ConversionResult(targetName, if (gzip) "application/gzip" else "application/x-tar", -1)
    }

    private fun zipSingle(resolver: ContentResolver, source: FileDescriptor, out: OutputStream): ConversionResult {
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(source.name))
            resolver.openInputStream(source.uri)?.use { it.copyTo(zip, 32 * 1024) } ?: error("无法读取源文件")
            zip.closeEntry()
        }
        return ConversionResult("converted.zip", "application/zip", -1)
    }

    private fun readText(resolver: ContentResolver, source: FileDescriptor): String {
        val bytes = resolver.openInputStream(source.uri)?.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(32 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                require(total <= MAX_TEXT_INPUT_BYTES) {
                    "文本文件超过 ${MAX_TEXT_INPUT_BYTES / (1024 * 1024)} MB 处理上限，请先拆分文件"
                }
                output.write(buffer, 0, read)
            }
            output.toByteArray()
        } ?: error("无法读取文件")
        return when {
            bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() ->
                String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
            bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            else -> String(bytes, StandardCharsets.UTF_8)
        }
    }

    private fun csvEscape(value: String): String = if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"${value.replace("\"", "\"\"")}\"" else value

    private fun parseCsvRecords(text: String): List<List<String>> {
        val records = mutableListOf<List<String>>()
        val row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var index = 0
        while (index < text.length) {
            val char = text[index]
            when {
                char == '"' && quoted && index + 1 < text.length && text[index + 1] == '"' -> {
                    field.append('"')
                    index++
                }
                char == '"' && (quoted || field.isEmpty()) -> quoted = !quoted
                char == ',' && !quoted -> {
                    row += field.toString()
                    field.setLength(0)
                }
                (char == '\n' || char == '\r') && !quoted -> {
                    row += field.toString()
                    field.setLength(0)
                    records += row.toList()
                    row.clear()
                    if (char == '\r' && index + 1 < text.length && text[index + 1] == '\n') index++
                }
                else -> field.append(char)
            }
            index++
        }
        require(!quoted) { "CSV 包含未闭合的引号字段" }
        if (field.isNotEmpty() || row.isNotEmpty() || (text.isNotEmpty() && text.last() == ',')) {
            row += field.toString()
            records += row.toList()
        }
        return records
    }

    private suspend fun executeFfmpegCancellable(
        command: String,
        onStatistics: (Long) -> Unit,
    ): FFmpegSession = suspendCancellableCoroutine { continuation ->
            val activeSession = AtomicReference<FFmpegSession?>(null)
            continuation.invokeOnCancellation {
                activeSession.get()?.let { session ->
                    runCatching { FFmpegKit.cancel(session.sessionId) }
                }
            }
            try {
                val session = FFmpegKit.executeAsync(
                    command,
                    { completed ->
                        if (continuation.isActive) continuation.resume(completed)
                    },
                    null,
                    { statistics ->
                        // FFmpegKit reports processed media time in milliseconds. This is
                        // intentionally displayed as media time, not converted to a percentage
                        // because some containers/codecs may report unreliable total duration.
                        runCatching { onStatistics(statistics.time.toLong().coerceAtLeast(0L)) }
                    },
                )
                activeSession.set(session)
                // Covers cancellation racing with executeAsync() returning the session handle.
                if (!continuation.isActive) {
                    runCatching { FFmpegKit.cancel(session.sessionId) }
                }
            } catch (error: Throwable) {
                if (continuation.isActive) continuation.resumeWithException(error)
            }
        }

    private class BoundedPdfTextStripper(
        private val maxChars: Int,
        private val isCancelled: () -> Boolean,
    ) : com.tom_roush.pdfbox.text.PDFTextStripper() {
        private var observedChars = 0
        private var emittedChars = 0

        override fun processTextPosition(text: TextPosition) {
            if (isCancelled()) throw CancellationException("PDF 文本提取已取消")
            // Guard while PDFBox is still collecting glyph positions for the current page.
            observedChars += (text.unicode?.length ?: 0).coerceAtLeast(1)
            if (observedChars > maxChars) {
                throw IOException("PDF 页面文字数量超过 ${maxChars} 字符上限，请拆分文档后重试")
            }
            super.processTextPosition(text)
        }

        override fun writeString(text: String) {
            emittedChars += text.length
            if (emittedChars > maxChars) {
                throw IOException("PDF 提取文本超过 ${maxChars} 字符上限，请拆分文档后重试")
            }
            super.writeString(text)
        }
    }

    private fun mimeFor(ext: String) = when (ext) {
        "mp4", "mkv", "mov", "webm", "3gp" -> "video/$ext"
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "wav" -> "audio/wav"
        "aac" -> "audio/aac"
        "flac" -> "audio/flac"
        "ogg" -> "audio/ogg"
        "gif" -> "image/gif"
        "tar" -> "application/x-tar"
        "pdf" -> "application/pdf"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "json" -> "application/json"
        "csv" -> "text/csv"
        else -> "text/plain"
    }
}


private class LimitedOutputStream(output: OutputStream, private val limitBytes: Long) : FilterOutputStream(output) {
    private var writtenBytes = 0L

    override fun write(value: Int) {
        check(writtenBytes + 1L <= limitBytes) { "导出结果超过 512 MB 安全上限，请减少 PDF 页数或降低分辨率" }
        out.write(value)
        writtenBytes++
    }

    override fun write(buffer: ByteArray, offset: Int, length: Int) {
        check(writtenBytes + length.toLong() <= limitBytes) { "导出结果超过 512 MB 安全上限，请减少 PDF 页数或降低分辨率" }
        out.write(buffer, offset, length)
        writtenBytes += length.toLong()
    }
}

private class CountingOutputStream(output: OutputStream) : FilterOutputStream(output) {
    var count: Long = 0L
        private set

    override fun write(value: Int) {
        out.write(value)
        count++
    }

    override fun write(buffer: ByteArray, offset: Int, length: Int) {
        out.write(buffer, offset, length)
        count += length.toLong()
    }
}
