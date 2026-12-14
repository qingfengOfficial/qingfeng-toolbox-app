package com.toolbox.allinone.media

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CancellationException

/** Playlist/song downloads share one guarded path so single and batch downloads use identical URL/metadata rules. */
object MusicPlaylistDownload {
    enum class Status { COMPLETED, FAILED, ALREADY_RUNNING }

    data class Outcome(
        val status: Status,
        val detail: String = "",
    )

    suspend fun download(
        context: Context,
        song: OnlineSong,
        quality: String,
        directoryUri: Uri,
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
                targetDirUri = directoryUri.toString(),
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
                targetDirUri = directoryUri.toString(),
            )
            return Outcome(Status.FAILED, reason)
        }

        return try {
            val uri = if (quality == "128k") {
                MusicDownloader.downloadToDir(
                    context = context,
                    url = url,
                    title = song.title,
                    artist = song.artist,
                    key = key,
                    dirUri = directoryUri,
                    requestedQuality = quality,
                )
            } else {
                val lyricPayload = try {
                    MusicApiClient.lyricDetailedAny(song.id)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Throwable) {
                    MusicLog.i("download", "歌单歌词不可用 id=${song.id}: ${error.message}")
                    null
                }
                val lyrics = lyricPayload?.let { payload ->
                    if (payload.yrc.isNotBlank()) payload.yrc else payload.lrc
                }.orEmpty()
                MusicDownloader.downloadHighQualityToDir(
                    context = context,
                    url = url,
                    title = song.title,
                    artist = song.artist,
                    album = song.album,
                    coverUrl = song.coverUrl,
                    lyricContent = lyrics.ifBlank { null },
                    key = key,
                    dirUri = directoryUri,
                    requestedQuality = quality,
                )
            }
            if (uri != null) {
                Outcome(Status.COMPLETED, if (quality != "128k") "已保存（封面/歌词按可用情况嵌入）" else "已保存")
            } else if (MusicDownloader.isDownloading(key)) {
                Outcome(Status.ALREADY_RUNNING, "已在下载队列中")
            } else {
                Outcome(Status.FAILED, "下载或保存失败，请检查音源和文件夹授权")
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
                    targetDirUri = directoryUri.toString(),
                )
            }
            Outcome(Status.FAILED, error.message ?: "下载失败")
        }
    }

    private fun isHttpUrl(value: String): Boolean = runCatching {
        val uri = Uri.parse(value)
        (uri.scheme.equals("https", ignoreCase = true) || uri.scheme.equals("http", ignoreCase = true)) &&
            !uri.host.isNullOrBlank()
    }.getOrDefault(false)
}
