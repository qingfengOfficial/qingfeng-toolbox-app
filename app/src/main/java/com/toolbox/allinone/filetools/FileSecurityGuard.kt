package com.toolbox.allinone.filetools

import android.content.ContentResolver
import android.net.Uri
import java.io.IOException

/** Defensive checks for local preview. MIME and extension are treated as hints, not proof. */
object FileSecurityGuard {
    private const val MAX_GENERIC_PREVIEW_BYTES = 512L * 1024L * 1024L
    private const val MAX_TEXT_PREVIEW_BYTES = 16L * 1024L * 1024L
    private const val MAX_ARCHIVE_PREVIEW_BYTES = 128L * 1024L * 1024L

    fun validateSize(file: FileDescriptor) {
        val size = file.size
        if (size < 0L) return
        val max = when (file.kind) {
            FileKind.TEXT, FileKind.JSON, FileKind.CSV, FileKind.XML, FileKind.HTML, FileKind.MARKDOWN, FileKind.BINARY -> MAX_TEXT_PREVIEW_BYTES
            FileKind.ZIP, FileKind.GZIP, FileKind.ARCHIVE, FileKind.OFFICE -> MAX_ARCHIVE_PREVIEW_BYTES
            else -> MAX_GENERIC_PREVIEW_BYTES
        }
        if (size > max) throw IOException("文件过大，当前预览上限为 ${formatLimit(max)}")
    }

    fun validateHeader(resolver: ContentResolver, file: FileDescriptor) {
        val bytes = resolver.openInputStream(file.uri)?.use { input ->
            val buffer = ByteArray(16)
            val count = input.read(buffer)
            if (count <= 0) ByteArray(0) else buffer.copyOf(count)
        } ?: throw IOException("无法读取文件头")

        fun startsWith(vararg values: Int): Boolean = bytes.size >= values.size && values.indices.all { bytes[it].toInt() and 0xFF == values[it] }

        when (file.kind) {
            FileKind.PDF -> if (!String(bytes, Charsets.US_ASCII).startsWith("%PDF-")) throw IOException("文件内容不是有效 PDF")
            FileKind.ZIP -> if (!startsWith(0x50, 0x4B)) throw IOException("文件内容不是有效 ZIP")
            FileKind.ARCHIVE -> if (file.extension.equals("cbz", true) && !startsWith(0x50, 0x4B)) {
                throw IOException("文件内容不是有效 CBZ/ZIP")
            }
            FileKind.OFFICE -> if (file.extension.lowercase() in setOf("docx", "xlsx", "pptx", "odt", "ods", "odp") && !startsWith(0x50, 0x4B)) {
                throw IOException("文件内容不是有效 Office 容器")
            }
            FileKind.GZIP -> if (!startsWith(0x1F, 0x8B)) throw IOException("文件内容不是有效 GZIP")
            else -> Unit
        }
    }

    fun ensureReadable(resolver: ContentResolver, uri: Uri) {
        resolver.openInputStream(uri)?.use { return }
        throw IOException("文件访问权限已失效，或文件已被删除")
    }

    private fun formatLimit(bytes: Long): String = if (bytes >= 1024L * 1024L) "${bytes / (1024L * 1024L)} MB" else "${bytes / 1024L} KB"
}
