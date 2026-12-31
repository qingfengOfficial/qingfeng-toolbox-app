package com.toolbox.allinone.filetools

import java.util.Locale

/** 文件浏览器视觉分类：用于图标底托与彩色类型角标。 */
enum class BrowserFileCategory {
    DIRECTORY, IMAGE, VIDEO, AUDIO, ARCHIVE, APK, DOCUMENT, CODE, FONT, OTHER
}

fun classifyBrowserFile(name: String?, isDir: Boolean): BrowserFileCategory {
    if (isDir) return BrowserFileCategory.DIRECTORY
    val ext = name.orEmpty().trim().lowercase(Locale.ROOT).substringAfterLast('.', "")
    return when (ext) {
        "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif", "svg" -> BrowserFileCategory.IMAGE
        "mp4", "mkv", "mov", "avi", "webm", "m4v", "3gp", "ts", "mpeg", "mpg" -> BrowserFileCategory.VIDEO
        "mp3", "m4a", "aac", "wav", "flac", "ogg", "opus", "mid", "midi" -> BrowserFileCategory.AUDIO
        "zip", "7z", "rar", "tar", "gz", "tgz", "bz2", "xz", "br" -> BrowserFileCategory.ARCHIVE
        "apk", "apks", "xapk", "aab", "obb" -> BrowserFileCategory.APK
        "kt", "kts", "java", "py", "js", "ts", "tsx", "jsx", "css", "scss", "json", "xml", "yaml", "yml", "toml", "gradle", "sh", "c", "cpp", "h", "hpp", "sql" -> BrowserFileCategory.CODE
        "pdf", "txt", "md", "markdown", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "csv", "html", "epub", "log" -> BrowserFileCategory.DOCUMENT
        "ttf", "otf", "woff", "woff2" -> BrowserFileCategory.FONT
        else -> BrowserFileCategory.OTHER
    }
}

data class BrowserBookmark(
    val uri: String,
    val name: String,
)

private const val MAX_BOOKMARKS = 50

fun encodeBrowserBookmarks(items: List<BrowserBookmark>): String =
    items.asSequence()
        .map { it.copy(name = it.name.replace('\t', ' ').replace('\n', ' ').trim().ifBlank { "未命名目录" }) }
        .filter { it.uri.isNotBlank() && !it.uri.contains('\n') && !it.uri.contains('\t') }
        .distinctBy { it.uri }
        .take(MAX_BOOKMARKS)
        .joinToString("\n") { "${it.uri}\t${it.name}" }

fun decodeBrowserBookmarks(raw: String?): List<BrowserBookmark> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw.lineSequence().mapNotNull { line ->
        val split = line.indexOf('\t')
        if (split <= 0) return@mapNotNull null
        val uri = line.substring(0, split).trim()
        val name = line.substring(split + 1).trim().ifBlank { "未命名目录" }
        if (uri.isBlank()) null else BrowserBookmark(uri, name)
    }.distinctBy { it.uri }.take(MAX_BOOKMARKS).toList()
}

val BrowserBottomInsetOptions: List<Int> = listOf(0, 8, 16, 24)

fun cycleBrowserBottomInset(current: Int): Int {
    val index = BrowserBottomInsetOptions.indexOf(current)
    if (index < 0) return BrowserBottomInsetOptions.first()
    return BrowserBottomInsetOptions[(index + 1) % BrowserBottomInsetOptions.size]
}

fun browserBottomInsetLabel(value: Int): String = if (value <= 0) "无留白" else "加宽 ${value}dp"
/** 本地存储文件夹快捷入口：根目录、内部存储与常见公共目录。 */
data class LocalFolderShortcut(
    val id: String,
    val title: String,
    val path: String,
    val badge: String,
    val kind: LocalFolderKind,
)

enum class LocalFolderKind { ROOT, STORAGE, DOWNLOAD, DOCUMENT, DCIM, PICTURE, MUSIC, VIDEO }

fun localStorageFolderShortcuts(rootPath: String): List<LocalFolderShortcut> {
    val root = rootPath.trimEnd('/')
    return listOf(
        LocalFolderShortcut("root", "根目录", "/", "根", LocalFolderKind.ROOT),
        LocalFolderShortcut("storage", "内部存储", root.ifBlank { "/storage/emulated/0" }, "本地", LocalFolderKind.STORAGE),
        LocalFolderShortcut("download", "Download", "$root/Download", "下", LocalFolderKind.DOWNLOAD),
        LocalFolderShortcut("documents", "Documents", "$root/Documents", "文", LocalFolderKind.DOCUMENT),
        LocalFolderShortcut("dcim", "DCIM", "$root/DCIM", "相", LocalFolderKind.DCIM),
        LocalFolderShortcut("pictures", "Pictures", "$root/Pictures", "图", LocalFolderKind.PICTURE),
        LocalFolderShortcut("music", "Music", "$root/Music", "音", LocalFolderKind.MUSIC),
        LocalFolderShortcut("movies", "Movies", "$root/Movies", "影", LocalFolderKind.VIDEO),
    )
}

fun storageUsedFraction(totalBytes: Long, availableBytes: Long): Float {
    if (totalBytes <= 0L) return 0f
    val used = (totalBytes - availableBytes).coerceIn(0L, totalBytes)
    return used.toFloat() / totalBytes.toFloat()
}

fun storageSummaryText(totalBytes: Long, availableBytes: Long): String {
    if (totalBytes <= 0L) return "无法读取存储容量"
    val used = (totalBytes - availableBytes).coerceAtLeast(0L)
    fun gb(v: Long): String = String.format(Locale.US, "%.1f GB", v.toDouble() / (1024 * 1024 * 1024))
    return "已用 ${gb(used)} / 共 ${gb(totalBytes)} · 可用 ${gb(availableBytes.coerceAtLeast(0L))}"
}
