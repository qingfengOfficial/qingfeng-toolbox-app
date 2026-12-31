package com.toolbox.allinone.media

import com.toolbox.allinone.core.storage.AppStorage
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import com.toolbox.allinone.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.util.concurrent.CancellationException
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
// 【D】高品质下载内嵌封面+歌词（jaudiotagger Android fork）
import org.jaudiotagger.audio.AudioFile
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.jaudiotagger.tag.TagOptionSingleton
import org.jaudiotagger.tag.images.Artwork
import org.jaudiotagger.tag.images.ArtworkFactory

/**
 * 在线歌曲下载器：流式下载到系统音乐库，避免把整首歌曲一次性读入内存。
 * Android 10+ 使用 MediaStore + IS_PENDING；旧版本写入应用专属音乐目录。
 */
object MusicDownloader {
    /** 下载完成通知渠道（独立于播放通知，避免混用被折叠） */
    private const val CHANNEL_ID = "music_download"
    fun interface Progress {
        fun onProgress(progress: Float)
}

    enum class Status { QUEUED, DOWNLOADING, COMPLETED, FAILED }

    data class Task(
        val key: String,
        val title: String,
        val artist: String,
        val quality: String,
        val progress: Float = 0f,
        val status: Status = Status.QUEUED,
        val uri: Uri? = null,
        val error: String? = null,
        val sourceUrl: String = "",
        val album: String = "",
        val coverUrl: String = "",
        val targetDirUri: String? = null,
    )

    private val downloading = ConcurrentHashMap.newKeySet<String>()
    private val cancelled = ConcurrentHashMap.newKeySet<String>()
    private val _tasks = MutableStateFlow<List<Task>>(emptyList())
    val tasks: StateFlow<List<Task>> = _tasks.asStateFlow()

    fun isDownloading(key: String): Boolean = downloading.contains(key)

    /** Record failures that happen before a byte-transfer task can be started (for example, URL resolution). */
    fun recordFailure(
        key: String,
        title: String,
        artist: String,
        quality: String,
        error: String,
        album: String = "",
        coverUrl: String = "",
        targetDirUri: String? = null,
    ) {
        if (downloading.contains(key)) return
        cancelled.remove(key)
        upsert(
            Task(
                key = key,
                title = title,
                artist = artist,
                quality = quality,
                progress = 0f,
                status = Status.FAILED,
                error = error.take(240),
                album = album,
                coverUrl = coverUrl,
                targetDirUri = targetDirUri,
            )
        )
    }

    fun clearFinished() {
        _tasks.update { list -> list.filter { it.status != Status.COMPLETED && it.status != Status.FAILED } }
    }

    private fun upsert(task: Task) {
        _tasks.update { current ->
            val mutable = current.toMutableList()
            val index = mutable.indexOfFirst { it.key == task.key }
            if (index >= 0) mutable[index] = task else mutable.add(0, task)
            // A playlist batch can contain 50 tracks; keep enough recent tasks so its progress is not truncated mid-batch.
            mutable.take(120)
        }
    }

    private fun update(key: String, transform: (Task) -> Task) {
        _tasks.update { current ->
            val index = current.indexOfFirst { it.key == key }
            if (index < 0) return@update current
            current.toMutableList().apply { this[index] = transform(this[index]) }
        }
    }

    suspend fun download(
        context: Context,
        url: String,
        title: String,
        artist: String,
        key: String,
        progress: Progress? = null,
        folder: String = AppStorage.MUSIC,
        requestedQuality: String = "320k",
    ): Uri? = withContext(Dispatchers.IO) {
        if (!downloading.add(key)) return@withContext null
        cancelled.remove(key)
        upsert(Task(key = key, title = title, artist = artist, quality = requestedQuality, status = Status.QUEUED, sourceUrl = url))
        var conn: HttpURLConnection? = null
        try {
            update(key) { it.copy(status = Status.DOWNLOADING, error = null) }
            val safeTitle = sanitize(title, "歌曲")
            val safeArtist = sanitize(artist, "未知歌手")
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
                setRequestProperty("Referer", "https://music.163.com/")
                instanceFollowRedirects = true
            }
            val responseCode = conn.responseCode
            if (responseCode !in 200..299) {
                update(key) { it.copy(status = Status.FAILED, error = "HTTP $responseCode") }
                return@withContext null
            }

            val total = conn.contentLengthLong
            val mimeType = normalizeMime(conn.contentType)
            val extension = extensionFor(mimeType, requestedQuality)
            val input = conn.inputStream
            val wrappedProgress = Progress { value ->
                if (cancelled.contains(key)) throw CancellationException("用户取消下载")
                progress?.onProgress(value)
                if (value >= 0f) update(key) { it.copy(progress = value, status = Status.DOWNLOADING) }
            }
            // File 直写 Download/清风工具箱/music（需所有文件访问权限）；统一存储布局见 AppStorage。
            // 原 MediaStore.Audio.Media 写 Download 目录被系统拒绝（Primary directory Download not allowed），
            // 用户拍板：直接申请全部文件访问权限，File 直写，不再依赖 MediaStore 集合限制。
            val uri = writeFileDirect(
                context = context,
                source = { input },
                total = total,
                title = safeTitle,
                folder = folder,
                extension = extension,
                progress = wrappedProgress,
                shouldCancel = { cancelled.contains(key) },
            )
            input.close()
            if (cancelled.contains(key)) {
                update(key) { it.copy(status = Status.FAILED, error = "已取消") }
                null
            } else if (uri != null) {
                update(key) { it.copy(progress = 1f, status = Status.COMPLETED, uri = uri, error = null) }
                notifyDownloadResult(context, key, safeTitle, true, null)
                uri
            } else {
                update(key) { it.copy(status = Status.FAILED, error = "无法保存文件（请检查存储空间或权限）") }
                notifyDownloadResult(context, key, safeTitle, false, "无法保存文件（请检查存储空间或权限）")
                null
            }
        } catch (t: CancellationException) {
            update(key) { it.copy(status = Status.FAILED, error = "已取消") }
            // 协程取消必须重抛：不吞掉会破坏协程取消语义（页面退出/父协程取消时后台继续跑）
            throw t
        } catch (t: Throwable) {
            progress?.onProgress(-1f)
            update(key) { it.copy(status = Status.FAILED, error = t.message ?: t::class.java.simpleName) }
            MusicLog.e("download", "下载失败 key=$key err=${t.message ?: t::class.java.simpleName}")
            null
        } finally {
            cancelled.remove(key)
            runCatching { conn?.disconnect() }
            downloading.remove(key)
        }
    }

    fun cancel(key: String) {
        if (downloading.contains(key)) cancelled.add(key)
    }

    /**
     * 下载到 SAF 授权目录（用户用系统文件管理器选的文件夹）。
     * dirUri 是 OpenDocumentTree 拿到的目录 Uri（已 takePersistableUriPermission）。
     * 通过 DocumentFile 创建子文件写入，Android 5+ 通用，不依赖 MediaStore。
     */
    suspend fun downloadToDir(
        context: Context,
        url: String,
        title: String,
        artist: String,
        key: String,
        dirUri: Uri,
        progress: Progress? = null,
        requestedQuality: String = "320k",
    ): Uri? = withContext(Dispatchers.IO) {
        if (!downloading.add(key)) return@withContext null
        cancelled.remove(key)
        upsert(Task(key = key, title = title, artist = artist, quality = requestedQuality, status = Status.QUEUED, sourceUrl = url, targetDirUri = dirUri.toString()))
        var conn: HttpURLConnection? = null
        try {
            update(key) { it.copy(status = Status.DOWNLOADING, error = null) }
            val safeTitle = sanitize(title, "歌曲")
            val safeArtist = sanitize(artist, "未知歌手")
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
                setRequestProperty("Referer", "https://music.163.com/")
                instanceFollowRedirects = true
            }
            val responseCode = conn.responseCode
            if (responseCode !in 200..299) {
                update(key) { it.copy(status = Status.FAILED, error = "HTTP $responseCode") }
                return@withContext null
            }

            val total = conn.contentLengthLong
            val mimeType = normalizeMime(conn.contentType)
            val extension = extensionFor(mimeType, requestedQuality)
            val input = conn.inputStream
            val wrappedProgress = Progress { value ->
                if (cancelled.contains(key)) throw CancellationException("用户取消下载")
                progress?.onProgress(value)
                if (value >= 0f) update(key) { it.copy(progress = value, status = Status.DOWNLOADING) }
            }
            // SAF 目录写入：DocumentFile 创建文件，openOutputStream 写流
            val dir = DocumentFile.fromTreeUri(context, dirUri)
            val uri = if (dir != null && dir.canWrite()) {
                writeViaSafDir(
                    context = context,
                    input = input,
                    total = total,
                    title = safeTitle,
                    extension = extension,
                    mimeType = mimeType,
                    dir = dir,
                    progress = wrappedProgress,
                    shouldCancel = { cancelled.contains(key) },
                )
            } else {
                null
            }
            input.close()
            if (cancelled.contains(key)) {
                update(key) { it.copy(status = Status.FAILED, error = "已取消") }
                null
            } else if (uri != null) {
                update(key) { it.copy(progress = 1f, status = Status.COMPLETED, uri = uri, error = null) }
                notifyDownloadResult(context, key, safeTitle, true, null)
                uri
            } else {
                update(key) { it.copy(status = Status.FAILED, error = "无法保存文件（请检查存储空间或权限）") }
                notifyDownloadResult(context, key, safeTitle, false, "无法保存文件（请检查存储空间或权限）")
                null
            }
        } catch (t: CancellationException) {
            update(key) { it.copy(status = Status.FAILED, error = "已取消") }
            // 协程取消必须重抛：不吞掉会破坏协程取消语义（页面退出/父协程取消时后台继续跑）
            throw t
        } catch (t: Throwable) {
            progress?.onProgress(-1f)
            update(key) { it.copy(status = Status.FAILED, error = t.message ?: t::class.java.simpleName) }
            MusicLog.e("download", "下载失败 key=$key err=${t.message ?: t::class.java.simpleName}")
            null
        } finally {
            cancelled.remove(key)
            runCatching { conn?.disconnect() }
            downloading.remove(key)
        }
    }

    /**
     * 高品质下载（320k/flac）到 SAF 授权目录：自动内嵌封面 + 歌词（jaudiotagger）。
     * 流程：下载音频流 → 写入 App 私有缓存临时文件 → jaudiotagger 写 USLT 歌词 + APIC 封面
     *       → 复制到 SAF 目录 → 删除临时文件。
     * 与 downloadToDir 的区别：不直接流式写 SAF，因为标签库需要可写的文件路径。
     */
    suspend fun downloadHighQualityToDir(
        context: Context,
        url: String,
        title: String,
        artist: String,
        album: String,
        coverUrl: String,
        lyricContent: String?,
        key: String,
        dirUri: Uri? = null,
        folder: String? = null,
        progress: Progress? = null,
        requestedQuality: String = "320k",
    ): Uri? = withContext(Dispatchers.IO) {
        if (!downloading.add(key)) return@withContext null
        cancelled.remove(key)
        upsert(Task(key = key, title = title, artist = artist, quality = requestedQuality, status = Status.QUEUED, sourceUrl = url, album = album, coverUrl = coverUrl, targetDirUri = dirUri?.toString()))
        var conn: HttpURLConnection? = null
        var tmpFile: File? = null
        try {
            update(key) { it.copy(status = Status.DOWNLOADING, error = null) }
            val safeTitle = sanitize(title, "歌曲")
            val safeArtist = sanitize(artist, "未知歌手")
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
                setRequestProperty("Referer", "https://music.163.com/")
                instanceFollowRedirects = true
            }
            val responseCode = conn.responseCode
            if (responseCode !in 200..299) {
                update(key) { it.copy(status = Status.FAILED, error = "HTTP $responseCode") }
                return@withContext null
            }

            val total = conn.contentLengthLong
            val mimeType = normalizeMime(conn.contentType)
            val extension = extensionFor(mimeType, requestedQuality)
            val input = conn.inputStream
            val wrappedProgress = Progress { value ->
                if (cancelled.contains(key)) throw CancellationException("用户取消下载")
                progress?.onProgress(value)
                if (value >= 0f) update(key) { it.copy(progress = value, status = Status.DOWNLOADING) }
            }

            // 1) 下载到 App 私有缓存临时文件（标签库需要可写文件路径）
            tmpFile = File(context.cacheDir, "music_dl_${System.currentTimeMillis()}.$extension")
            FileOutputStream(tmpFile).use { out ->
                copyWithProgress(input, out, total, wrappedProgress, { cancelled.contains(key) })
            }
            input.close()
            if (cancelled.contains(key)) {
                update(key) { it.copy(status = Status.FAILED, error = "已取消") }
                return@withContext null
            }

            // 2) jaudiotagger 内嵌封面 + 歌词（失败不阻塞下载，降级为普通文件）
            runCatching {
                // 必须设为 Android 模式：否则 ArtworkFactory.getNew() 返回 StandardArtwork（awt），写封面必崩
                TagOptionSingleton.getInstance().setAndroid(true)
                val audioFile: AudioFile = AudioFileIO.read(tmpFile)
                val tag = audioFile.getTagOrCreateAndSetDefault()
                // 标题/艺术家仅在源文件无该字段时补齐（不覆盖源文件已有正确信息）
                if (title.isNotBlank() && tag.getFields(FieldKey.TITLE).isEmpty()) {
                    tag.setField(FieldKey.TITLE, title)
                }
                if (artist.isNotBlank() && tag.getFields(FieldKey.ARTIST).isEmpty()) {
                    tag.setField(FieldKey.ARTIST, artist)
                }
                if (album.isNotBlank() && tag.getFields(FieldKey.ALBUM).isEmpty()) {
                    tag.setField(FieldKey.ALBUM, album)
                }
                // 歌词：USLT 帧（isAndroid 模式下走字节/文本路径）
                if (!lyricContent.isNullOrBlank()) {
                    tag.setField(FieldKey.LYRICS, lyricContent)
                }
                // 封面：APIC 帧（Artwork.setBinaryData 纯字节路径，不碰 BufferedImage/getImage）
                if (coverUrl.isNotBlank()) {
                    val coverBytes = runCatching {
                        val c = (URL(coverUrl).openConnection() as HttpURLConnection).apply {
                            connectTimeout = 8_000
                            readTimeout = 15_000
                            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
                            setRequestProperty("Referer", "https://music.163.com/")
                            instanceFollowRedirects = true
                        }
                        try {
                            c.inputStream.use { it.readBytes() }
                        } finally {
                            runCatching { c.disconnect() }
                        }
                    }.getOrNull()
                    if (coverBytes != null && coverBytes.isNotEmpty()) {
                        val artwork: Artwork = ArtworkFactory.getNew()
                        artwork.setBinaryData(coverBytes)
                        artwork.setMimeType(guessImageMime(coverBytes))
                        artwork.setPictureType(3) // 3 = front cover
                        tag.setField(artwork)
                    }
                }
                audioFile.commit()
            }.getOrElse { e ->
                MusicLog.e("download", "内嵌标签失败（降级为普通文件）key=$key err=${e.message}")
            }

            // 3) 把已内嵌的临时文件写入目标位置：dirUri 非空走 SAF 目录；否则 File 直写公共目录（folder）
            val uri = if (dirUri != null) {
                val dir = DocumentFile.fromTreeUri(context, dirUri)
                if (dir != null && dir.canWrite()) {
                    writeViaSafDir(
                        context = context,
                        input = FileInputStream(tmpFile),
                        total = tmpFile.length(),
                        title = safeTitle,
                        extension = extension,
                        mimeType = mimeType,
                        dir = dir,
                        progress = wrappedProgress,
                        shouldCancel = { cancelled.contains(key) },
                    )
                } else {
                    null
                }
            } else {
                writeFileDirect(
                    context = context,
                    source = { FileInputStream(tmpFile) },
                    total = tmpFile.length(),
                    title = safeTitle,
                    folder = folder ?: AppStorage.MUSIC,
                    extension = extension,
                    progress = wrappedProgress,
                    shouldCancel = { cancelled.contains(key) },
                )
            }
            if (cancelled.contains(key)) {
                update(key) { it.copy(status = Status.FAILED, error = "已取消") }
                null
            } else if (uri != null) {
                update(key) { it.copy(progress = 1f, status = Status.COMPLETED, uri = uri, error = null) }
                notifyDownloadResult(context, key, safeTitle, true, null)
                uri
            } else {
                update(key) { it.copy(status = Status.FAILED, error = "无法保存文件（请检查存储空间或权限）") }
                notifyDownloadResult(context, key, safeTitle, false, "无法保存文件（请检查存储空间或权限）")
                null
            }
        } catch (t: CancellationException) {
            update(key) { it.copy(status = Status.FAILED, error = "已取消") }
            throw t
        } catch (t: Throwable) {
            progress?.onProgress(-1f)
            update(key) { it.copy(status = Status.FAILED, error = t.message ?: t::class.java.simpleName) }
            MusicLog.e("download", "高品质下载失败 key=$key err=${t.message ?: t::class.java.simpleName}")
            null
        } finally {
            cancelled.remove(key)
            runCatching { conn?.disconnect() }
            // 清理临时文件（内嵌后的中间产物）
            runCatching { tmpFile?.delete() }
            downloading.remove(key)
        }
    }

    /** 根据图片魔数判断 MIME（JPEG/PNG，其他默认 image/jpeg） */
    private fun guessImageMime(bytes: ByteArray): String = when {
        bytes.size >= 8 && bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() -> "image/png"
        bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() -> "image/jpeg"
        else -> "image/jpeg"
    }

    /** SAF 目录内创建文件并写入（DocumentFile 方式，Android 5+ 通用） */
    private fun writeViaSafDir(
        context: Context,
        input: java.io.InputStream,
        total: Long,
        title: String,
        extension: String,
        mimeType: String?,
        dir: DocumentFile,
        progress: Progress?,
        shouldCancel: () -> Boolean,
    ): Uri? {
        // 同名文件存在时追加序号，避免覆盖
        val fileName = "$title.$extension"
        val target = dir.findFile(fileName)?.let { existing ->
            if (existing.canWrite()) {
                existing
            } else {
                val dot = fileName.lastIndexOf('.')
                val base = if (dot > 0) fileName.substring(0, dot) else fileName
                val ext = if (dot > 0) fileName.substring(dot) else ""
                var i = 1
                var candidate = dir.findFile("$base ($i)$ext")
                while (candidate != null && candidate.exists()) {
                    i++
                    candidate = dir.findFile("$base ($i)$ext")
                }
                dir.createFile(mimeType ?: mimeForExtension(extension), "$base ($i)$ext") ?: return null
            }
        } ?: dir.createFile(mimeType ?: mimeForExtension(extension), fileName) ?: return null

        return runCatching {
            context.contentResolver.openOutputStream(target.uri)?.use { output ->
                copyWithProgress(input, output, total, progress, shouldCancel)
            } ?: return@runCatching null
            target.uri
        }.getOrElse { null }
    }

    suspend fun retry(context: Context, key: String): Uri? {
        val task = _tasks.value.firstOrNull { it.key == key } ?: return null
        // Failures before URL resolution have no reusable URL and are reissued from the source screen.
        val songId = task.key.removePrefix("song_").substringBeforeLast('_').toLongOrNull()
        val refreshedUrl = if (songId != null) {
            try {
                MusicApiClient.songUrlAny(songId, MusicPlaybackPreferences.brFor(task.quality))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                null
            }
        } else null
        val url = refreshedUrl?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
            ?: task.sourceUrl.takeIf { it.startsWith("https://") || it.startsWith("http://") }
            ?: return null
        val directory = task.targetDirUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
        if (directory != null) {
            if (task.quality != "128k") {
                val lyricPayload = if (songId != null) {
                    try {
                        MusicApiClient.lyricDetailedAny(songId)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Throwable) {
                        null
                    }
                } else null
                val lyrics = lyricPayload?.let { if (it.yrc.isNotBlank()) it.yrc else it.lrc }.orEmpty()
                return downloadHighQualityToDir(
                    context = context,
                    url = url,
                    title = task.title,
                    artist = task.artist,
                    album = task.album,
                    coverUrl = task.coverUrl,
                    lyricContent = lyrics.ifBlank { null },
                    key = key,
                    dirUri = directory,
                    requestedQuality = task.quality,
                )
            }
            return downloadToDir(
                context = context,
                url = url,
                title = task.title,
                artist = task.artist,
                key = key,
                dirUri = directory,
                requestedQuality = task.quality,
            )
        }
        if (task.quality != "128k") {
            val lyricPayload = if (songId != null) {
                try {
                    MusicApiClient.lyricDetailedAny(songId)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Throwable) {
                    null
                }
            } else null
            val lyrics = lyricPayload?.let { if (it.yrc.isNotBlank()) it.yrc else it.lrc }.orEmpty()
            return downloadHighQualityToDir(
                context = context,
                url = url,
                title = task.title,
                artist = task.artist,
                album = task.album,
                coverUrl = task.coverUrl,
                lyricContent = lyrics.ifBlank { null },
                key = key,
                dirUri = null,
                folder = AppStorage.MUSIC,
                requestedQuality = task.quality,
            )
        }
        return download(
            context = context,
            url = url,
            title = task.title,
            artist = task.artist,
            key = key,
            requestedQuality = task.quality,
        )
    }

    /**
     * 下载歌词（.lrc）到 SAF 授权目录，与音频文件同目录、同名（歌名.lrc）。
     * @param lrcContent LRC 文本内容
     * @return 写入后的 Uri；失败返回 null
     */
    suspend fun downloadLyricToDir(
        context: Context,
        dirUri: Uri,
        title: String,
        lrcContent: String,
    ): Uri? = withContext(Dispatchers.IO) {
        if (lrcContent.isBlank()) return@withContext null
        val dir = DocumentFile.fromTreeUri(context, dirUri) ?: return@withContext null
        if (!dir.canWrite()) return@withContext null
        runCatching {
            val safeTitle = sanitize(title, "歌曲")
            val fileName = "$safeTitle.lrc"
            // 同名已存在：追加序号（与音频下载的 writeViaSafDir 逻辑一致，不覆盖）
            val target = dir.findFile(fileName)?.let { existing ->
                if (existing.canWrite()) existing
                else {
                    var i = 1
                    var candidate = dir.findFile("$safeTitle ($i).lrc")
                    while (candidate != null && candidate.exists()) { i++; candidate = dir.findFile("$safeTitle ($i).lrc") }
                    dir.createFile("audio/x-lrc", "$safeTitle ($i).lrc") ?: return@runCatching null
                }
            } ?: dir.createFile("audio/x-lrc", fileName) ?: return@runCatching null
            context.contentResolver.openOutputStream(target.uri)?.use { output ->
                output.write(lrcContent.toByteArray(Charsets.UTF_8))
            } ?: return@runCatching null
            target.uri
        }.getOrElse { null }
    }

    private fun sanitize(value: String, fallback: String): String =
        value.replace(Regex("[/\\\\:*?\"<>|]"), "_").trim().ifBlank { fallback }

    /**
     * 公共目录直写能力检查（按 Android 版本区分）：
     * - Android 11+：MANAGE_EXTERNAL_STORAGE / isExternalStorageManager；
     * - Android 10：旧版共享存储 READ/WRITE_EXTERNAL_STORAGE（配合 Manifest requestLegacyExternalStorage）；
     * 无权限时写入链路自动改走 MediaStore.Downloads，不再直接失败。
     */
    fun hasAllFilesAccess(context: Context): Boolean =
        com.toolbox.allinone.core.permission.PermissionCenter.allFilesAccessAllowed(context)

    /** 跳转系统「所有文件访问权限」设置页（Android 11+ 才需要；失败时退回通用全部文件设置页）。 */
    fun openAllFilesSettings(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
            )
        }.onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
        }
    }

    /** 下载目录：/storage/emulated/0/Download/清风工具箱/music[/子目录]（File 直写，需所有文件访问权限）。 */
    private fun downloadDir(folder: String): File = AppStorage.musicDir(folder)

    /** 写入公共目录 Download/清风工具箱/music（音频/歌词通用）。
     *  1) 有所有文件访问权限：File 直写（旧链路，保持毫秒级路径）；
     *  2) Android 10+ 无该权限：MediaStore.Downloads 写同一个可见目录，不需要 SAF 选目录，也不弹权限；
     *  3) Android 9 及以下且无写权限：返回 null。 */
    private fun writeFileDirect(
        context: Context,
        source: () -> java.io.InputStream,
        total: Long,
        title: String,
        folder: String,
        extension: String,
        progress: Progress?,
        shouldCancel: () -> Boolean,
    ): Uri? {
        if (hasAllFilesAccess(context)) {
            val safeTitle = sanitize(title, "歌曲")
            val dir = downloadDir(folder)
            if (dir.exists() || dir.mkdirs()) {
                val file = File(dir, "$safeTitle.$extension")
                if (file.exists()) file.delete()
                val direct = try {
                    java.io.FileOutputStream(file).use { out ->
                        copyWithProgress(source(), out, total, progress, shouldCancel)
                    }
                    Uri.fromFile(file)
                } catch (t: Throwable) {
                    runCatching { file.delete() }
                    null
                }
                if (direct != null) return direct
            }
            // 直写失败（Android 10 旧版目录权限异常/厂商限制）时继续尝试 MediaStore 兜底。
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return writeViaMediaStore(
                context = context,
                source = source,
                total = total,
                title = title,
                folder = folder,
                extension = extension,
                progress = progress,
                shouldCancel = shouldCancel,
            )
        }
        return null
    }

    /** Android 10+ 无「所有文件访问」权限时，用 MediaStore.Downloads 写 Download/清风工具箱/music。 */
    private fun writeViaMediaStore(
        context: Context,
        source: () -> java.io.InputStream,
        total: Long,
        title: String,
        folder: String,
        extension: String,
        progress: Progress?,
        shouldCancel: () -> Boolean,
    ): Uri? {
        val safeTitle = sanitize(title, "歌曲")
        val relativePath = runCatching {
            val targetDir = downloadDir(folder)
            val extra = targetDir.relativeTo(AppStorage.publicRoot()).path
                .replace(File.separatorChar, '/')
                .trim('/')
                .takeIf { it.isNotBlank() && it != AppStorage.MUSIC }
            if (extra.isNullOrBlank()) AppStorage.relativePath(AppStorage.MUSIC)
            else AppStorage.relativePath(AppStorage.MUSIC) + "/" + extra
        }.getOrDefault(AppStorage.relativePath(AppStorage.MUSIC))
        val mime = if (extension == "lrc") "text/plain" else mimeForExtension(extension)
        val resolver = context.contentResolver
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, "$safeTitle.$extension")
            put(MediaStore.Downloads.MIME_TYPE, mime)
            put(MediaStore.Downloads.RELATIVE_PATH, "$relativePath/")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val item = runCatching { resolver.insert(collection, values) }.getOrNull() ?: return null
        return try {
            val written = resolver.openOutputStream(item)?.use { out ->
                copyWithProgress(source(), out, total, progress, shouldCancel)
                true
            } ?: false
            if (!written) {
                runCatching { resolver.delete(item, null, null) }
                return null
            }
            val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
            runCatching { resolver.update(item, done, null, null) }
            item
        } catch (t: Throwable) {
            runCatching { resolver.delete(item, null, null) }
            null
        }
    }

    /** 下载完成/失败通知（Android 13+ 需 POST_NOTIFICATIONS；未授权时静默跳过，不重复弹引导） */
    private fun notifyDownloadResult(context: Context, key: String, title: String, success: Boolean, detail: String?) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        runCatching {
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "音乐下载", NotificationManager.IMPORTANCE_DEFAULT))
            }
            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notify_music)
                .setContentTitle(if (success) "下载完成" else "下载失败")
                .setContentText(title)
                .setAutoCancel(true)
            if (detail != null) builder.setStyle(NotificationCompat.BigTextStyle().bigText("$title\n$detail"))
            nm.notify(key.hashCode(), builder.build())
        }
    }

    private fun normalizeMime(contentType: String?): String? = contentType
        ?.substringBefore(';')
        ?.trim()
        ?.lowercase()
        ?.takeIf { it.startsWith("audio/") }

    private fun extensionFor(mimeType: String?, requestedQuality: String): String = when (mimeType) {
        "audio/flac", "audio/x-flac" -> "flac"
        "audio/mp4", "audio/x-m4a" -> "m4a"
        "audio/ogg", "application/ogg" -> "ogg"
        "audio/webm" -> "webm"
        else -> "mp3"
    }



    /** 下载歌词（.lrc）到 File 直写公共目录（Download/清风工具箱/music），
     *  与音频同目录。需所有文件访问权限（MANAGE_EXTERNAL_STORAGE）。 */
    suspend fun downloadLyricFile(
        context: Context,
        title: String,
        folder: String,
        lrcContent: String,
    ): Uri? = withContext(Dispatchers.IO) {
        if (lrcContent.isBlank()) return@withContext null
        writeFileDirect(
            context = context,
            source = { lrcContent.toByteArray(Charsets.UTF_8).inputStream() },
            total = lrcContent.toByteArray(Charsets.UTF_8).size.toLong(),
            title = title,
            folder = folder,
            extension = "lrc",
            progress = null,
            shouldCancel = { false },
        )
    }

    /** 流式复制（带进度与取消检查），供 MediaStore/SAF 写入复用 */
    private fun copyWithProgress(
        input: java.io.InputStream,
        output: java.io.OutputStream,
        total: Long,
        progress: Progress?,
        shouldCancel: () -> Boolean,
    ) {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var copied = 0L
        var lastProgress = -1f
        while (true) {
            if (shouldCancel()) throw CancellationException("用户取消下载")
            val count = input.read(buffer)
            if (count < 0) break
            if (count == 0) continue
            output.write(buffer, 0, count)
            copied += count
            if (total > 0L) {
                val value = (copied.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
                if (value - lastProgress >= 0.02f || value >= 1f) {
                    lastProgress = value
                    progress?.onProgress(value)
                }
            }
        }
        if (copied <= 0L) error("empty audio stream")
        progress?.onProgress(1f)
    }

    private fun mimeForExtension(extension: String): String = when (extension) {
        "flac" -> "audio/flac"
        "m4a" -> "audio/mp4"
        "ogg" -> "audio/ogg"
        "webm" -> "audio/webm"
        "lrc" -> "text/plain"
        else -> "audio/mpeg"
    }
}
