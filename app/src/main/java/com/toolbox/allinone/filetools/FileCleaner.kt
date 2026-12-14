package com.toolbox.allinone.filetools

import android.content.Context
import android.os.Build
import android.os.Environment
import java.io.File
import java.security.MessageDigest
import java.util.Locale


enum class JunkCategory(val title: String, val safeDefault: Boolean) {
    CACHE("应用缓存", true),
    TEMP("临时文件", true),
    THUMBNAIL("缩略图缓存", true),
    DOWNLOAD_CACHE("下载残留", true),
    LOG("日志与崩溃记录", false),
    AD_CACHE("广告/网页缓存", false),
    INSTALLER("安装包与更新残留", false),
    OLD_APK("旧 APK", false),
    OLD_FILE("长期未使用文件", false),
    DUPLICATE("疑似重复文件", false),
    EMPTY_DIR("空目录", false),
    LARGE("大文件", false)
}

data class JunkItem(
    val file: File,
    val category: JunkCategory,
    val size: Long,
    val reason: String
)

data class ScanSummary(
    val items: List<JunkItem>,
    val durationMs: Long,
    val scannedBytes: Long
) {
    val reclaimableBytes: Long get() = items.sumOf { it.size }
    val safeItems: List<JunkItem> get() = items.filter { it.category.safeDefault }
    val safeBytes: Long get() = safeItems.sumOf { it.size }
    fun bytesFor(category: JunkCategory): Long = items.filter { it.category == category }.sumOf { it.size }
    fun countFor(category: JunkCategory): Int = items.count { it.category == category }
}


object FileCleanerScanner {
    private const val LARGE_FILE_BYTES = 50L * 1024L * 1024L
    private const val OLD_FILE_DAYS = 180L
    private const val OLD_FILE_MS = OLD_FILE_DAYS * 24L * 60L * 60L * 1000L
    private const val DUPLICATE_MIN_BYTES = 1L * 1024L * 1024L
    private const val DUPLICATE_FULL_HASH_LIMIT = 256L * 1024L * 1024L
    private const val MAX_ITEMS = 8000
    private const val MAX_DEPTH = 10

    fun scan(context: Context): ScanSummary {
        val started = System.currentTimeMillis()
        val result = LinkedHashMap<String, JunkItem>()
        var scannedBytes = 0L

        fun add(file: File, category: JunkCategory, reason: String) {
            if (!file.exists() || !file.canRead()) return
            val path = runCatching { file.canonicalPath }.getOrNull() ?: file.absolutePath
            if (path.contains("/Android/data/") || path.contains("/Android/obb/") || path.contains("/Android/media/")) return
            val size = if (file.isFile) file.length() else directorySize(file)
            if (size <= 0L && !file.isDirectory) return
            if (result.size < MAX_ITEMS) result[path] = JunkItem(file, category, size, reason)
        }

        context.cacheDir?.let { add(it, JunkCategory.CACHE, "应用缓存目录") }
        context.codeCacheDir?.let { add(it, JunkCategory.CACHE, "编译缓存") }
        context.externalCacheDirs?.forEach { add(it, JunkCategory.CACHE, "外部应用缓存") }

        val duplicateCandidates = mutableListOf<File>()
        val now = System.currentTimeMillis()
        val roots = publicRoots(context)
        roots.forEach { root ->
            scanTree(root, 0) { file ->
                scannedBytes += if (file.isFile) file.length() else 0L
                val lower = file.name.lowercase(Locale.ROOT)
                val parent = file.parentFile?.name?.lowercase(Locale.ROOT).orEmpty()
                val grandParent = file.parentFile?.parentFile?.name?.lowercase(Locale.ROOT).orEmpty()
                if (file.isFile) {
                when {
                    parent.contains("thumbnails") || lower.endsWith(".thumb") || lower.endsWith(".thumbnail") ->
                        add(file, JunkCategory.THUMBNAIL, "缩略图缓存")
                    parent in setOf("cache", "cache2", "code cache", "code_cache", "temp", "tmp") && file.length() >= 1024 ->
                        add(file, JunkCategory.CACHE, "缓存目录中的文件")
                    isBrowserCachePath(file, parent, grandParent) && file.length() >= 1024 ->
                        add(file, JunkCategory.AD_CACHE, "浏览器/网页缓存，仅提示")
                    isAdCachePath(file) && file.length() >= 1024 ->
                        add(file, JunkCategory.AD_CACHE, "广告缓存/追踪临时数据，仅提示")
                    lower.endsWith(".apk") && lower.substringBeforeLast('.', lower).let { it.contains("install") || it.contains("update") || it.contains("patch") } ->
                        add(file, JunkCategory.INSTALLER, "疑似更新/安装残留，仅提示")
                    lower.endsWith(".apk") && file.length() >= 20L * 1024L * 1024L ->
                        add(file, JunkCategory.OLD_APK, "APK 大于 20 MB，仅提示")
                    isDownloadTempFile(lower) && file.length() >= 1024 ->
                        add(file, JunkCategory.DOWNLOAD_CACHE, "未完成/中断下载残留")
                    isLogFile(lower) && file.length() >= 4 * 1024 ->
                        add(file, JunkCategory.LOG, "日志/崩溃/调试输出，仅提示")
                    isTempFile(lower) && file.length() >= 1024 ->
                        add(file, JunkCategory.TEMP, "临时/备份文件")
                    file.length() >= LARGE_FILE_BYTES ->
                        add(file, JunkCategory.LARGE, "大于 50 MB，仅提示")
                }
                if (file.length() >= DUPLICATE_MIN_BYTES && isDuplicateFriendlyFile(file) && now - file.lastModified() > 1_000L) {
                    duplicateCandidates += file
                }
                if (now - file.lastModified() >= OLD_FILE_MS && isArchiveOrMediaFile(file)) {
                    add(file, JunkCategory.OLD_FILE, "超过 ${OLD_FILE_DAYS} 天未修改，仅提示")
                }
                }
            }
            findEmptyDirs(root, 0, add = ::add)
        }

        // 重复文件采用两阶段扫描：先按大小分桶，只有出现相同大小的文件才计算内容签名。
        // 这样在大型相册/音乐库上不会为每个文件都计算 SHA-256。
        duplicateCandidates
            .groupBy { it.length() }
            .filterValues { it.size > 1 }
            .values
            .forEach { sameSizeGroup ->
                sameSizeGroup
                    .groupBy { runCatching { contentFingerprint(it) }.getOrNull() }
                    .filterKeys { !it.isNullOrBlank() }
                    .values
                    .filter { it.size > 1 }
                    .forEach { group ->
                        val ordered = group.sortedByDescending { it.lastModified() }
                        ordered.drop(1).forEach { duplicate ->
                            add(duplicate, JunkCategory.DUPLICATE, "与 ${ordered.first().name} 内容签名一致，仅提示")
                        }
                    }
            }

        val items = result.values.sortedWith(
            compareByDescending<JunkItem> { it.category.safeDefault }
                .thenByDescending { it.size }
                .thenBy { it.file.name.lowercase(Locale.ROOT) }
        )
        return ScanSummary(items, System.currentTimeMillis() - started, scannedBytes)
    }

    fun delete(items: List<JunkItem>, forceReviewItems: Boolean = false): Pair<Int, Long> {
        var count = 0
        var bytes = 0L
        items.forEach { item ->
            if (!forceReviewItems && !item.category.safeDefault) return@forEach
            if (!item.file.exists()) return@forEach
            val size = item.file.length().takeIf { it > 0L } ?: item.size
            val ok = runCatching {
                if (item.file.isDirectory) item.file.deleteRecursively() else item.file.delete()
            }.getOrDefault(false)
            if (ok) {
                count++
                bytes += size
            }
        }
        return count to bytes
    }

    private fun publicRoots(context: Context): List<File> {
        val root = Environment.getExternalStorageDirectory()
        val names = listOf(Environment.DIRECTORY_DOWNLOADS, Environment.DIRECTORY_DOCUMENTS, Environment.DIRECTORY_DCIM, Environment.DIRECTORY_PICTURES, Environment.DIRECTORY_MOVIES, Environment.DIRECTORY_MUSIC)
        return names.mapNotNull { name -> File(root, name).takeIf { it.exists() && it.canRead() } } + listOfNotNull(File(root, "QQBrowser").takeIf { it.exists() }, File(root, "Download").takeIf { it.exists() })
    }

    private fun scanTree(root: File, depth: Int, visitor: (File) -> Unit) {
        if (depth > MAX_DEPTH || !root.exists() || !root.canRead()) return
        val children = runCatching { root.listFiles() }.getOrNull() ?: return
        children.forEach { file ->
            if (file.name == ".thumbnails" || file.name == ".nomedia") return@forEach
            visitor(file)
            if (file.isDirectory) scanTree(file, depth + 1, visitor)
        }
    }

    private fun findEmptyDirs(root: File, depth: Int, add: (File, JunkCategory, String) -> Unit) {
        if (depth > MAX_DEPTH || !root.exists() || !root.canRead()) return
        val children = runCatching { root.listFiles() }.getOrNull() ?: return
        children.filter { it.isDirectory }.forEach { dir ->
            findEmptyDirs(dir, depth + 1, add)
            if (runCatching { dir.listFiles()?.isEmpty() == true }.getOrDefault(false)) {
                add(dir, JunkCategory.EMPTY_DIR, "空目录")
            }
        }
    }

    private fun directorySize(dir: File): Long {
        var total = 0L
        scanTree(dir, 0) { if (it.isFile) total += it.length() }
        return total
    }

    private fun isLogFile(name: String) = name.endsWith(".log") || name.endsWith(".trace") || name.endsWith(".dump") || name.endsWith(".dmp") || name.contains("crash") || name.contains("tombstone")
    private fun isTempFile(name: String) = name.endsWith(".tmp") || name.endsWith(".temp") || name.endsWith(".bak") || name.endsWith(".cache")
    private fun isDownloadTempFile(name: String) = name.endsWith(".crdownload") || name.endsWith(".part") || name.endsWith(".download") || name.endsWith(".downloading") || name.endsWith(".filepart") || name.endsWith(".partial")


    private fun isAdCachePath(file: File): Boolean {
        val path = runCatching { file.canonicalPath.lowercase(Locale.ROOT) }.getOrDefault(file.absolutePath.lowercase(Locale.ROOT))
        val markers = listOf("/adcache/", "/ads/", "/advert/", "/advertising/", "/webviewcache/", "/code_cache/")
        return markers.any { path.contains(it) }
    }

    private fun isArchiveOrMediaFile(file: File): Boolean = file.extension.lowercase(Locale.ROOT) in setOf(
        "zip", "rar", "7z", "tar", "gz", "apk", "mp4", "mkv", "mov", "avi", "m4v",
        "mp3", "flac", "m4a", "wav", "aac", "jpg", "jpeg", "png", "webp", "heic",
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx"
    )

    private fun isDuplicateFriendlyFile(file: File): Boolean = file.extension.lowercase(Locale.ROOT) in setOf(
        "jpg", "jpeg", "png", "webp", "heic", "gif", "mp4", "mkv", "mov", "avi", "mp3",
        "flac", "m4a", "wav", "aac", "zip", "rar", "7z", "pdf", "apk", "doc", "docx"
    )

    private fun contentFingerprint(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            if (file.length() <= DUPLICATE_FULL_HASH_LIMIT) {
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            } else {
                // 超大文件只采样头/尾，标记为“疑似重复”，避免深度扫描拖垮设备。
                var remaining = 2L * 1024L * 1024L
                while (remaining > 0) {
                    val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                    remaining -= read
                }
                if (file.length() > 2L * 1024L * 1024L) {
                    input.skip((file.length() - 2L * 1024L * 1024L).coerceAtLeast(0L))
                    var tail = 2L * 1024L * 1024L
                    while (tail > 0) {
                        val read = input.read(buffer, 0, minOf(buffer.size.toLong(), tail).toInt())
                        if (read <= 0) break
                        digest.update(buffer, 0, read)
                        tail -= read
                    }
                }
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun isBrowserCachePath(file: File, parent: String, grandParent: String): Boolean {
        val path = runCatching { file.canonicalPath.lowercase(Locale.ROOT) }.getOrDefault(file.absolutePath.lowercase(Locale.ROOT))
        val browserRoot = listOf("qqbrowser", "ucbrowser", "uc_browser", "chrome", "browser")
            .any { path.contains("/$it/") }
        if (!browserRoot) return false
        return parent in setOf("cache", "cache2", "code cache", "code_cache", "temp", "tmp", "webviewcache") ||
            grandParent in setOf("cache", "cache2", "code cache", "code_cache", "temp", "tmp", "webviewcache")
    }
}
