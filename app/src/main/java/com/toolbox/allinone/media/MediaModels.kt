package com.toolbox.allinone.media

import android.net.Uri
import androidx.compose.runtime.Immutable

/** 播放队列中的一首歌 */
@Immutable
data class QueueSong(
    val uri: String,
    val title: String,
    val artist: String = "",
    val durationMs: Long = 0L,
    val coverUrl: String = "",
    /** 专辑名随队列持久化，切歌/恢复后仍可在播放器信息区完整展示。 */
    val album: String = "",
    /** 建立队列时实际命中的音源；用于自动切歌时保持来源信息一致。 */
    val playbackSource: String = "",
    /** 建立队列时实际命中的音质。 */
    val playbackQuality: String = "",
    /** 在线歌曲的 MusicApiClient songId；用于队列恢复、音质/音源切换时稳定反查，不再只靠 URL 哈希。 */
    val onlineSongId: Long = 0L,
)

/** 本地音频的真实技术参数；在线流媒体无法读取时字段为 0/空。 */
@Immutable
data class AudioTechnicalInfo(
    val bitrateKbps: Int = 0,
    val sampleRateHz: Int = 0,
    val channels: Int = 0,
    val bitDepth: Int = 0,
    val codec: String = "",
    val fileSizeBytes: Long = 0L,
)

/** 常见音频标签；没有写入的字段保持空字符串，UI 显示“未写入”。 */
@Immutable
data class MusicTagInfo(
    val albumArtist: String = "",
    val year: String = "",
    val genre: String = "",
    val trackNumber: String = "",
    val composer: String = "",
)

/** 歌词来源/匹配方式，供播放页歌曲信息面板与歌词页展示。 */
@Immutable
data class LyricInfo(
    val source: String = "",
    val detail: String = "",
    val offsetMs: Int = 0,
)

enum class MusicPlaybackPhase {
    IDLE,
    PREPARING,
    BUFFERING,
    PLAYING,
    PAUSED,
    COMPLETED,
    ERROR,
}

/** Process-wide playback state shared by preview pages, mini player and full player. */
@Immutable
data class MediaPlaybackState(
    val uri: Uri? = null,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val coverUrl: String = "",
    val mimeType: String = "",
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1f,
    val errorMessage: String? = null,
    /** 当前播放地址实际命中的音源标签（取链结果写入，UI 唯一可信来源）。 */
    val playbackSource: String = "",
    /** 当前播放地址实际命中的音质标签（取链结果写入）。 */
    val playbackQuality: String = "",
    val phase: MusicPlaybackPhase = MusicPlaybackPhase.IDLE,
    val bufferedPositionMs: Long = 0L,
    val queue: List<QueueSong> = emptyList(),
    val queueIndex: Int = 0,
    /** 每次重新建立播放队列/媒体源都会变化，用于防止旧的在线补链任务串入新播放。 */
    val playbackGeneration: Long = 0L,
    /** 本地音频真实技术参数；在线流为空。 */
    val technicalInfo: AudioTechnicalInfo = AudioTechnicalInfo(),
    /** 常见音频标签；在线流通常为空。 */
    val tagInfo: MusicTagInfo = MusicTagInfo(),
    /** 用户请求的音质名称。 */
    val requestedQuality: String = "",
    /** 实际音质低于请求时的可读原因。 */
    val qualityFallbackReason: String = "",
    /** 取链方式/链接有效期的可读说明。 */
    val sourceLinkNote: String = "",
)
