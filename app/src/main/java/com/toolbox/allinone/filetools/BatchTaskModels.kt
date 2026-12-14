package com.toolbox.allinone.filetools

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class BatchOperation(val title: String, val description: String) {
    RENAME("批量重命名", "按文件序号统一命名"),
    CONVERT_WEBP("转为 WebP", "图片压缩为现代格式"),
    COMPRESS("逐文件 ZIP", "每个当前结果单独打包"),
    WATERMARK("图片加水印", "在当前图片底部添加清风标记"),
    EXTRACT_TEXT("提取文本", "文本/PDF/Office 输出 TXT");

    fun encode(): String = name

    companion object {
        fun decode(value: String): BatchOperation = runCatching { valueOf(value) }.getOrDefault(RENAME)
    }
}

data class BatchArtifact(val uri: Uri, val name: String)

suspend fun executeBatchOperation(
    context: Context,
    artifact: BatchArtifact,
    operation: BatchOperation,
    outputTree: DocumentFile,
    index: Int
): BatchArtifact = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    when (operation) {
        BatchOperation.RENAME -> {
            val source = DocumentFile.fromSingleUri(context, artifact.uri)
            if (source == null || !source.exists()) error("源文件不可用：${artifact.name}")
            val ext = artifact.name.substringAfterLast('.', "")
            val base = "清风_${(index + 1).toString().padStart(2, '0')}"
            val newName = if (ext.isBlank()) base else "$base.$ext"
            check(source.renameTo(newName)) { "重命名失败：${artifact.name}" }
            BatchArtifact(artifact.uri, newName)
        }
        BatchOperation.CONVERT_WEBP -> {
            val descriptor = FileTypeDetector.detect(resolver, artifact.uri, artifact.name)
            check(descriptor.kind == FileKind.IMAGE) { "只有图片支持 WebP：${artifact.name}" }
            val base = artifact.name.substringBeforeLast('.', artifact.name).ifBlank { "image" }
            val target = outputTree.createFile("image/webp", "$base.webp") ?: error("无法创建 WebP 输出")
            try {
                resolver.openOutputStream(target.uri)?.use { out -> FileConverter.convert(resolver, descriptor, "webp", out, context.cacheDir) } ?: error("无法写入 WebP")
                BatchArtifact(target.uri, target.name.orEmpty())
            } catch (failure: Throwable) {
                target.delete()
                throw failure
            }
        }
        BatchOperation.COMPRESS -> {
            val safeName = safeBatchFileName(artifact.name)
            val target = outputTree.createFile("application/zip", "$safeName.zip") ?: error("无法创建 ZIP 输出")
            resolver.openOutputStream(target.uri)?.use { out ->
                ZipOutputStream(out).use { zip ->
                    zip.putNextEntry(ZipEntry(safeName))
                    resolver.openInputStream(artifact.uri)?.use { input -> input.copyTo(zip, 64 * 1024) } ?: error("无法读取源文件")
                    zip.closeEntry()
                }
            } ?: error("无法写入 ZIP")
            BatchArtifact(target.uri, target.name.orEmpty())
        }
        BatchOperation.WATERMARK -> {
            val descriptor = FileTypeDetector.detect(resolver, artifact.uri, artifact.name)
            check(descriptor.kind == FileKind.IMAGE) { "只有图片支持水印：${artifact.name}" }
            val bitmap = resolver.openInputStream(artifact.uri)?.use { BitmapFactory.decodeStream(it) } ?: error("无法读取图片")
            val mutable = bitmap.copy(Bitmap.Config.ARGB_8888, true)
            bitmap.recycle()
            val canvas = Canvas(mutable)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = (mutable.width * 0.045f).coerceIn(28f, 78f)
                typeface = Typeface.DEFAULT_BOLD
                setShadowLayer(8f, 0f, 2f, Color.BLACK)
            }
            val padding = mutable.width * 0.035f
            canvas.drawText("清风工具箱", padding, mutable.height - padding, paint)
            val target = outputTree.createFile("image/png", "${artifact.name.substringBeforeLast('.', artifact.name)}_qf.png") ?: error("无法创建水印输出")
            resolver.openOutputStream(target.uri)?.use { out -> check(mutable.compress(Bitmap.CompressFormat.PNG, 100, out)) { "图片导出失败" } } ?: error("无法写入水印文件")
            mutable.recycle()
            BatchArtifact(target.uri, target.name.orEmpty())
        }
        BatchOperation.EXTRACT_TEXT -> {
            val descriptor = FileTypeDetector.detect(resolver, artifact.uri, artifact.name)
            val text = when (val result = FileParser.parse(resolver, descriptor)) {
                is ParseResult.Text -> result.text
                is ParseResult.Office -> result.textPreview
                else -> if (descriptor.kind == FileKind.PDF) {
                    resolver.openInputStream(artifact.uri)?.use { input -> com.tom_roush.pdfbox.pdmodel.PDDocument.load(input).use { doc -> com.tom_roush.pdfbox.text.PDFTextStripper().getText(doc) } } ?: ""
                } else ""
            }.trim()
            check(text.isNotBlank()) { "未提取到文字：${artifact.name}" }
            val target = outputTree.createFile("text/plain", "${artifact.name.substringBeforeLast('.', artifact.name)}.txt") ?: error("无法创建 TXT 输出")
            resolver.openOutputStream(target.uri)?.use { it.write(text.take(2_000_000).toByteArray(StandardCharsets.UTF_8)) } ?: error("无法写入 TXT")
            BatchArtifact(target.uri, target.name.orEmpty())
        }
    }
}

fun safeBatchFileName(name: String): String = name.replace(Regex("[\\\\/:*?\"<>|\\n\\r]"), "_").take(120).ifBlank { "file" }
