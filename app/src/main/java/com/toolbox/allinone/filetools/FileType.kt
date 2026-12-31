package com.toolbox.allinone.filetools

import android.content.ContentResolver
import android.net.Uri
import android.webkit.MimeTypeMap

/** File kinds used by the parser/converter router. */
enum class FileKind {
    TEXT, JSON, CSV, XML, HTML, MARKDOWN, IMAGE, PDF, AUDIO, VIDEO,
    ZIP, GZIP, OFFICE, FONT, APK, ARCHIVE, BINARY, UNKNOWN
}

data class FileDescriptor(
    val uri: Uri,
    val name: String,
    val mimeType: String,
    val size: Long,
    val kind: FileKind,
    val extension: String
)

object FileTypeDetector {
    private val textExt = setOf(
        "txt", "log", "ini", "cfg", "conf", "properties", "yaml", "yml", "toml",
        "kt", "kts", "java", "xml", "xhtml", "html", "htm", "css", "js", "ts",
        "c", "h", "cpp", "hpp", "cc", "json", "csv", "tsv", "md", "markdown",
        "sql", "sh", "bat", "py", "rs", "go", "swift", "gradle", "pro"
    )
    private val officeExt = setOf("docx", "xlsx", "pptx", "doc", "xls", "ppt", "odt", "ods", "odp", "rtf")
    private val archiveExt = setOf("zip", "jar", "cbz", "epub", "tar", "tgz", "tar.gz", "tbz2", "tar.bz2", "txz", "tar.xz", "bz2", "xz", "gz", "br", "tar.br", "7z", "rar", "cab", "iso")

    fun detect(resolver: ContentResolver, uri: Uri, displayName: String? = null): FileDescriptor {
        val name = displayName ?: queryName(resolver, uri) ?: (uri.lastPathSegment ?: "未命名文件")
        val ext = name.substringAfterLast('.', "").lowercase()
        val mime = resolver.getType(uri).orEmpty()
        val kind = when {
            ext == "json" -> FileKind.JSON
            ext in setOf("csv", "tsv") -> FileKind.CSV
            ext in setOf("xml", "xhtml") -> FileKind.XML
            ext in setOf("html", "htm") -> FileKind.HTML
            ext in setOf("md", "markdown") -> FileKind.MARKDOWN
            ext in textExt -> FileKind.TEXT
            ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif") || mime.startsWith("image/") -> FileKind.IMAGE
            ext == "pdf" || mime == "application/pdf" -> FileKind.PDF
            ext in setOf("mp3", "wav", "m4a", "aac", "flac", "ogg", "oga", "opus", "aiff", "aif", "mid", "midi") || mime.startsWith("audio/") -> FileKind.AUDIO
            ext in setOf("mp4", "mkv", "webm", "mov", "avi", "3gp", "m4v", "ts", "m2ts", "mts", "flv") || mime.startsWith("video/") -> FileKind.VIDEO
            ext == "zip" || mime == "application/zip" -> FileKind.ZIP
            ext == "gz" || mime == "application/gzip" -> FileKind.GZIP
            ext in officeExt || mime in setOf(
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                "application/msword", "application/vnd.ms-excel", "application/vnd.ms-powerpoint"
            ) -> FileKind.OFFICE
            ext == "apk" || mime == "application/vnd.android.package-archive" -> FileKind.APK
            ext in archiveExt -> FileKind.ARCHIVE
            ext in setOf("ttf", "otf", "woff", "woff2", "eot") -> FileKind.FONT
            mime.startsWith("text/") -> FileKind.TEXT
            else -> FileKind.UNKNOWN
        }
        return FileDescriptor(uri, name, mime, querySize(resolver, uri), kind, ext)
    }

    private fun queryName(resolver: ContentResolver, uri: Uri): String? = runCatching {
        resolver.query(uri, arrayOf("_display_name"), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun querySize(resolver: ContentResolver, uri: Uri): Long = runCatching {
        resolver.query(uri, arrayOf("_size"), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getLong(0) else -1L
        } ?: -1L
    }.getOrDefault(-1L)
}
