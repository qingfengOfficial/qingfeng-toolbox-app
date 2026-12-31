package com.toolbox.allinone.media

import android.content.Context
import android.net.Uri
import com.toolbox.allinone.core.storage.AppStorage
import kotlinx.coroutines.CancellationException

/** Playlist/song downloads share one guarded path so single and batch downloads use identical URL/metadata rules. */
object MusicPlaylistDownload {
    enum class Status { COMPLETED, FAILED, ALREADY_RUNNING }

    data class Outcome(
        val status: Status,
        val detail: String = "",
    )

    /**
     * 下载在线歌曲。
     *
     * 默认保存到公共 `Download/清风工具箱/music`（不再要求用户用系统文件管理器选目录）；
     * `directoryUri` 仅保留给旧版 SAF 入口兼容，正常 UI 全部传 null。
     * `alsoLyric=true` 时额外保存同名 `.lrc`；320k/flac 自身仍会尝试把封面/歌词内嵌进音频文件。
     */
    suspend fun download(
        context: Context,
        song: OnlineSong,
        quality: String,
        directoryUri: Uri? = null,
        alsoLyric: Boolean = false,
    ): Outcome {
        val key = "song_${song.id}_$quality"
        if (MusicDownloader.isDownloading(key)) {
            return Outcome(Status.ALREADY_RUNNING, "已在下载队列中")
        }

        val bitrate = MusicPlaybackPreferences.brFor(quality)
        val url = try {
            MusicApiClient.songUrlAny(song.id, bitrate)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            MusicLog.e("download", "歌单歌曲取链失败 id=${song.id}: ${error.message}")
            MusicDownloader.recordFailure(
                key = key,
                title = song.title,
                artist = song.artist,
                quality = quality,
                error = error.message ?: "音源解析异常",
                album = song.album,
                coverUrl = song.coverUrl,
                targetDirUri = directoryUri?.toString(),
            )
            return Outcome(Status.FAILED, error.message ?: "音源解析异常")
        }
        if (url.isNullOrBlank() || !isHttpUrl(url)) {
            val reason = "无法获取有效的 HTTP/HTTPS 音源地址"
            MusicDownloader.recordFailure(
                key = key,
                title = song.title,
                artist = song.artist,
                quality = quality,
                error = reason,
                album = song.album,
                coverUrl = song.coverUrl,
                targetDirUri = directoryUri?.toString(),
            )
            return Outcome(Status.FAILED, reason)
        }

        return try {
            val lyrics = fetchLyrics(song.id)
            val uri = when {
                directoryUri != null && quality == "128k" -> MusicDownloader.downloadToDir(
                    context = context,
                    url = url,
                    title = song.title,
                    artist = song.artist,
                    key = key,
                    dirUri = directoryUri,
                    requestedQuality = quality,
                )
                directoryUri != null -> MusicDownloader.downloadHighQualityToDir(
                    context = context,
                    url = url,
                    title = song.title,
                    artist = song.artist,
                    album = song.album,
                    coverUrl = song.coverUrl,
                    lyricContent = lyrics,
                    key = key,
                    dirUri = directoryUri,
                    requestedQuality = quality,
                )
                quality == "128k" -> MusicDownloader.download(
                    context = context,
                    url = url,
                    title = song.title,
                    artist = song.artist,
                    key = key,
                    folder = AppStorage.MUSIC,
                    requestedQuality = quality,
                )
                else -> MusicDownloader.downloadHighQualityToDir(
                    context = context,
                    url = url,
                    title = song.title,
                    artist = song.artist,
                    album = song.album,
                    coverUrl = song.coverUrl,
                    lyricContent = lyrics,
                    key = key,
                    dirUri = null,
                    folder = AppStorage.MUSIC,
                    requestedQuality = quality,
                )
            }
            if (uri != null) {
                var lyricOutcome: String? = null
                if (alsoLyric) {
                    lyricOutcome = if (lyrics.isNullOrBlank()) {
                        "歌词获取失败"
                    } else {
                        val savedLrc = runCatching {
                            MusicDownloader.downloadLyricFile(
                                context = context,
                                title = song.title,
                                folder = AppStorage.MUSIC,
                                lrcContent = lyrics,
                            )
                        }.getOrNull()
                        if (savedLrc != null) "含歌词 .lrc" else "歌词保存失败"
                    }
                }
                val highDetail = when {
                    quality != "128k" && lyricOutcome != null -> "已保存到清风工具箱/music（封面/歌词已嵌入 · $lyricOutcome）"
                    quality != "128k" -> "已保存到清风工具箱/music（封面/歌词按可用情况嵌入）"
                    lyricOutcome != null -> "已保存到清风工具箱/music（$lyricOutcome）"
                    else -> "已保存到清风工具箱/music"
                }
                Outcome(Status.COMPLETED, highDetail)
            } else if (MusicDownloader.isDownloading(key)) {
                Outcome(Status.ALREADY_RUNNING, "已在下载队列中")
            } else {
                Outcome(Status.FAILED, "下载或保存失败，请检查音源与存储空间")
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            MusicLog.e("download", "歌单下载失败 id=${song.id}: ${error.message}")
            if (!MusicDownloader.isDownloading(key)) {
                MusicDownloader.recordFailure(
                    key = key,
                    title = song.title,
                    artist = song.artist,
                    quality = quality,
                    error = error.message ?: "下载失败",
                    album = song.album,
                    coverUrl = song.coverUrl,
                    targetDirUri = directoryUri?.toString(),
                )
            }
            Outcome(Status.FAILED, error.message ?: "下载失败")
        }
    }

    private suspend fun fetchLyrics(songId: Long): String? {
        val payload = try {
            MusicApiClient.lyricDetailedAny(songId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            MusicLog.i("download", "歌单歌词不可用 id=$songId: ${error.message}")
            null
        }
        return payload?.let { if (it.yrc.isNotBlank()) it.yrc else it.lrc }?.takeIf { it.isNotBlank() }
    }

    private fun isHttpUrl(value: String): Boolean = runCatching {
        val uri = Uri.parse(value)
        (uri.scheme.equals("https", ignoreCase = true) || uri.scheme.equals("http", ignoreCase = true)) &&
            !uri.host.isNullOrBlank()
    }.getOrDefault(false)
}
