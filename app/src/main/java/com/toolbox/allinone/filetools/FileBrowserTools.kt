package com.toolbox.allinone.filetools

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * MT 管理器进阶功能工具集：zip 压缩/解压 + 文件属性读取。
 * 全部基于 java.util.zip + DocumentFile，纯本地实现，不依赖第三方库。
 */
object FileBrowserTools {

    /** 文件属性信息 */
    data class FileProperty(
        val name: String,
        val type: String,          // 类型：文件/文件夹/压缩包/图片/音频/视频/文档/其他
        val size: Long,
        val sizeText: String,
        val modifiedText: String,
        val canRead: Boolean,
        val canWrite: Boolean,
        val hidden: Boolean
    )

    /**
     * 递归计算目录大小。SAF Provider 可能返回非常大的目录或异常循环引用，
     * 因此统计过程设置条目/深度/字节预算，并在每层检查协程取消。
     */
    suspend fun calculateSize(file: DocumentFile): Long = withContext(Dispatchers.IO) {
        require(file.exists() && file.canRead()) { "无法读取所选文件或目录" }
        var total = 0L
        var visitedEntries = 0
        val visitedDirectories = mutableSetOf<String>()

        suspend fun walk(current: DocumentFile, depth: Int) {
            currentCoroutineContext().ensureActive()
            require(depth <= MAX_PROPERTY_DEPTH) { "目录层级超过 $MAX_PROPERTY_DEPTH 层，已停止统计" }
            visitedEntries++
            require(visitedEntries <= MAX_PROPERTY_ENTRIES) { "目录条目超过 $MAX_PROPERTY_ENTRIES 个，已停止统计" }
            if (current.isDirectory) {
                val identity = current.uri.normalizeScheme().toString()
                require(visitedDirectories.add(identity)) { "检测到重复目录引用，已停止统计以避免循环" }
                current.listFiles().forEach { child -> walk(child, depth + 1) }
            } else {
                val size = current.length()
                if (size > 0L) {
                    require(size <= MAX_PROPERTY_BYTES - total) { "目录总大小超过 2 GB 统计上限" }
                    total += size
                }
            }
        }

        walk(file, 0)
        total
    }

    private const val MAX_PROPERTY_ENTRIES = 10_000
    private const val MAX_PROPERTY_DEPTH = 128
    private const val MAX_PROPERTY_BYTES = 2L * 1024L * 1024L * 1024L

    /** 读取文件属性（含目录递归大小） */
    suspend fun readProperty(context: Context, file: DocumentFile): FileProperty = withContext(Dispatchers.IO) {
        val totalSize = if (file.isDirectory) calculateSize(file) else file.length()
        val type = when {
            file.isDirectory -> "文件夹"
            file.name?.endsWith(".zip") == true || file.name?.endsWith(".7z") == true || file.name?.endsWith(".rar") == true -> "压缩包"
            file.name?.endsWith(".jpg") == true || file.name?.endsWith(".png") == true || file.name?.endsWith(".gif") == true || file.name?.endsWith(".webp") == true || file.name?.endsWith(".bmp") == true -> "图片"
            file.name?.endsWith(".mp3") == true || file.name?.endsWith(".wav") == true || file.name?.endsWith(".flac") == true || file.name?.endsWith(".aac") == true || file.name?.endsWith(".ogg") == true -> "音频"
            file.name?.endsWith(".mp4") == true || file.name?.endsWith(".mkv") == true || file.name?.endsWith(".avi") == true || file.name?.endsWith(".mov") == true -> "视频"
            file.name?.endsWith(".txt") == true || file.name?.endsWith(".pdf") == true || file.name?.endsWith(".doc") == true || file.name?.endsWith(".docx") == true || file.name?.endsWith(".md") == true -> "文档"
            else -> "文件"
        }
        FileProperty(
            name = file.name ?: "未命名",
            type = type,
            size = totalSize,
            sizeText = formatSize(totalSize),
            modifiedText = formatDate(file.lastModified()),
            canRead = file.canRead(),
            canWrite = file.canWrite(),
            hidden = file.name?.startsWith(".") == true
        )
    }

    /** 把多个文件/文件夹压缩为 zip；统一清理名称并检查源流，避免生成静默缺文件的压缩包。 */
    suspend fun compressToZip(
        context: Context,
        sources: List<DocumentFile>,
        targetUri: Uri
    ): Boolean = withContext(Dispatchers.IO) {
        var tempZip: File? = null
        try {
            require(sources.isNotEmpty()) { "请先选择要压缩的文件" }
            tempZip = File.createTempFile("qf-compress-", ".zip", context.cacheDir)
            ZipOutputStream(tempZip.outputStream().buffered()).use { zip ->
                val buffer = ByteArray(64 * 1024)
                val usedRootNames = mutableSetOf<String>()
                val visitedDirectories = mutableSetOf<String>()
                var visitedEntries = 0
                var totalSourceBytes = 0L

                fun safeSegment(raw: String): String {
                    val clean = raw.replace('\\', '_').replace('/', '_')
                        .filterNot { it == '\u0000' || it.code < 0x20 }
                        .trim().trim('.')
                    return clean.takeIf { it.isNotBlank() && it != ".." } ?: "未命名"
                }

                fun uniqueRootName(wanted: String): String {
                    val safe = safeSegment(wanted)
                    if (usedRootNames.add(safe)) return safe
                    val dot = safe.lastIndexOf('.')
                    val base = if (dot > 0) safe.substring(0, dot) else safe
                    val ext = if (dot > 0) safe.substring(dot) else ""
                    var index = 1
                    while (!usedRootNames.add("$base ($index)$ext")) index++
                    return "$base ($index)$ext"
                }

                suspend fun addEntry(file: DocumentFile, entryPath: String, depth: Int) {
                    currentCoroutineContext().ensureActive()
                    require(depth <= MAX_COMPRESS_DEPTH) { "目录层级超过 $MAX_COMPRESS_DEPTH 层，已停止压缩" }
                    visitedEntries++
                    require(visitedEntries <= MAX_COMPRESS_ENTRIES) { "压缩内容超过 $MAX_COMPRESS_ENTRIES 个条目上限" }
                    require(file.exists() && file.canRead()) { "无法读取 ${file.name ?: "文件"}" }
                    val safePath = entryPath.split('/').joinToString("/") { safeSegment(it) }
                    if (file.isDirectory) {
                        val identity = file.uri.normalizeScheme().toString()
                        require(visitedDirectories.add(identity)) { "检测到重复目录引用，已停止压缩" }
                        zip.putNextEntry(ZipEntry("$safePath/"))
                        zip.closeEntry()
                        file.listFiles().forEach { child ->
                            currentCoroutineContext().ensureActive()
                            val childName = safeSegment(child.name ?: "未命名")
                            addEntry(child, "$safePath/$childName", depth + 1)
                        }
                    } else {
                        val reportedSize = file.length()
                        require(reportedSize < 0L || reportedSize <= MAX_COMPRESS_BYTES - totalSourceBytes) {
                            "待压缩文件总大小超过 2 GB 上限"
                        }
                        zip.putNextEntry(ZipEntry(safePath))
                        val input = context.contentResolver.openInputStream(file.uri)
                            ?: error("无法读取 ${file.name ?: "文件"}")
                        input.use { stream ->
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = stream.read(buffer)
                                if (read < 0) break
                                if (read > 0) {
                                    require(read.toLong() <= MAX_COMPRESS_BYTES - totalSourceBytes) {
                                        "实际读取的压缩源数据超过 2 GB 上限"
                                    }
                                    totalSourceBytes += read.toLong()
                                    zip.write(buffer, 0, read)
                                }
                            }
                        }
                        zip.closeEntry()
                    }
                }

                sources.forEach { source ->
                    currentCoroutineContext().ensureActive()
                    addEntry(source, uniqueRootName(source.name ?: "文件"), depth = 0)
                }
            }

            // Write to the SAF destination only after the archive is complete, so a source
            // read failure or coroutine cancellation cannot leave a half-written ZIP behind.
            val output = context.contentResolver.openOutputStream(targetUri)
                ?: error("无法创建 ZIP 输出流")
            output.use { destination -> tempZip.inputStream().buffered().use { it.copyTo(destination, 64 * 1024) } }
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        } finally {
            tempZip?.delete()
        }
    }

    /** 解压 ZIP：拒绝绝对路径和目录穿越，并限制条目数量/总解压大小以防 ZIP bomb。 */
    suspend fun decompressZip(
        context: Context,
        zipUri: Uri,
        targetDir: DocumentFile
    ): Boolean = withContext(Dispatchers.IO) {
        val created = mutableListOf<DocumentFile>()
        try {
            val input = context.contentResolver.openInputStream(zipUri)
                ?: error("无法读取 ZIP 文件")
            input.use { raw ->
                ZipInputStream(raw).use { zis ->
                    val buffer = ByteArray(64 * 1024)
                    var totalBytes = 0L
                    var entries = 0
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val entry = zis.nextEntry ?: break
                        entries++
                        require(entries <= MAX_ZIP_ENTRIES) { "压缩包包含过多文件，已停止解压" }
                        val safePath = safeZipEntryPath(entry.name)
                            ?: error("压缩包包含不安全路径，已停止解压")
                        if (entry.isDirectory) {
                            findOrCreateDir(targetDir, safePath, created)
                                ?: error("无法创建目录：$safePath")
                        } else {
                            val outFile = createUniqueFile(targetDir, safePath, created)
                                ?: error("无法创建文件：$safePath")
                            val output = context.contentResolver.openOutputStream(outFile.uri)
                                ?: error("无法写入文件：$safePath")
                            output.use { out ->
                                var read = zis.read(buffer)
                                var fileBytes = 0L
                                while (read >= 0) {
                                    if (read > 0) {
                                        fileBytes += read.toLong()
                                        totalBytes += read.toLong()
                                        require(fileBytes <= MAX_ZIP_ENTRY_BYTES) { "单个文件解压后过大：$safePath" }
                                        require(totalBytes <= MAX_ZIP_TOTAL_BYTES) { "压缩包解压总量超过安全上限" }
                                        out.write(buffer, 0, read)
                                    }
                                    read = zis.read(buffer)
                                }
                            }
                        }
                        zis.closeEntry()
                    }
                }
            }
            true
        } catch (cancelled: CancellationException) {
            created.asReversed().forEach { runCatching { it.delete() } }
            throw cancelled
        } catch (_: Exception) {
            created.asReversed().forEach { runCatching { it.delete() } }
            false
        }
    }

    private const val MAX_COMPRESS_ENTRIES = 10_000
    private const val MAX_COMPRESS_DEPTH = 128
    private const val MAX_COMPRESS_BYTES = 2L * 1024L * 1024L * 1024L

    private const val MAX_ZIP_ENTRIES = 10_000
    private const val MAX_ZIP_ENTRY_BYTES = 512L * 1024L * 1024L
    private const val MAX_ZIP_TOTAL_BYTES = 2L * 1024L * 1024L * 1024L

    /** Returns a normalized relative archive path, or null when it is absolute/traversal. */
    private fun safeZipEntryPath(raw: String): String? {
        if (raw.isBlank() || raw.indexOf('\u0000') >= 0) return null
        val normalized = raw.replace('\\', '/')
        if (normalized.startsWith('/') || Regex("^[A-Za-z]:").containsMatchIn(normalized)) return null
        val segments = normalized.split('/')
        if (segments.any { it == ".." }) return null
        val clean = segments.filter { it.isNotBlank() && it != "." }
        if (clean.isEmpty()) return null
        return clean.joinToString("/") { segment ->
            segment.filterNot { it.code < 0x20 || it == '\u0000' }.take(180).ifBlank { "未命名" }
        }
    }

    /** Create existing folder levels and remember only folders created by this extraction. */
    private fun findOrCreateDir(root: DocumentFile, path: String, created: MutableList<DocumentFile>): DocumentFile? {
        var current = root
        path.split('/').filter { it.isNotBlank() }.forEach { segment ->
            val existing = current.findFile(segment)
            current = existing?.takeIf { it.isDirectory }
                ?: existing?.let { null }
                ?: current.createDirectory(segment)?.also { created += it }
                ?: return null
        }
        return current
    }

    /** Extract files never overwrite existing files; collisions receive a numbered suffix. */
    private fun createUniqueFile(root: DocumentFile, path: String, created: MutableList<DocumentFile>): DocumentFile? {
        val segments = path.split('/').filter { it.isNotBlank() }
        if (segments.isEmpty()) return null
        val parent = if (segments.size == 1) root else findOrCreateDir(root, segments.dropLast(1).joinToString("/"), created) ?: return null
        val wanted = segments.last()
        val dot = wanted.lastIndexOf('.')
        val base = if (dot > 0) wanted.substring(0, dot) else wanted
        val extension = if (dot > 0) wanted.substring(dot) else ""
        for (index in 0..999) {
            val candidate = if (index == 0) wanted else "$base ($index)$extension"
            if (parent.findFile(candidate)?.exists() == true) continue
            return parent.createFile("application/octet-stream", candidate)?.also { created += it }
        }
        return null
    }

    /** 格式化文件大小 */
    fun formatSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format(Locale.getDefault(), "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format(Locale.getDefault(), "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.getDefault(), "%.2f GB", gb)
    }

    /** 格式化修改时间 */
    fun formatDate(millis: Long): String {
        if (millis <= 0) return "未知"
        return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(millis))
    }
}
