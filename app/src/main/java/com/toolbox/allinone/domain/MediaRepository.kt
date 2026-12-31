package com.toolbox.allinone.domain

import androidx.media3.common.Player
import com.toolbox.allinone.media.MediaPlaybackState
import com.toolbox.allinone.media.QueueSong
import kotlinx.coroutines.flow.StateFlow

interface MediaRepository {
    val state: StateFlow<MediaPlaybackState>
    val player: Player
    fun setMedia(uriString: String, title: String, mimeType: String, artist: String = "", album: String = "")
    fun setQueue(
        queue: List<QueueSong>,
        startIndex: Int,
        /** 取链实际命中的音源/音质标签；非空时写入播放状态供 UI 直接展示 */
        playbackSource: String? = null,
        playbackQuality: String? = null,
        requestedQuality: String? = null,
        qualityFallbackReason: String? = null,
        sourceLinkNote: String? = null,
    )
    /** 向当前队列末尾追加歌曲（不打断当前播放，用于"先单曲进播放器、后台补全队列"） */
    fun appendQueue(items: List<QueueSong>)
    fun play()
    fun pause()
    fun toggle()
    fun seekTo(positionMs: Long)
    fun setSpeed(speed: Float)
    fun replaceCurrentMediaSource(
        uriString: String,
        mimeType: String = "audio/mpeg",
        positionMs: Long = 0L,
        /** 取链实际命中的音源/音质标签；非空时写入播放状态供 UI 直接展示 */
        playbackSource: String? = null,
        playbackQuality: String? = null,
    )
    /** 本地歌曲联网补元数据：封面 + 音源/音质标签（匹配到在线资源后写入，不替换播放地址） */
    fun updateCurrentMeta(
        coverUrl: String = "",
        playbackSource: String = "",
        playbackQuality: String = "",
    )
    /**
     * 本地音乐展示信息编辑：写入本机覆盖层，不修改音频文件。
     * 空白字段表示沿用原值；封面参数传 content:// 或 file:// URI。
     */
    fun updateCurrentIdentity(
        title: String = "",
        artist: String = "",
        album: String = "",
        coverUrl: String = "",
        albumArtist: String = "",
        year: String = "",
        genre: String = "",
        trackNumber: String = "",
        composer: String = "",
    )
    fun stop()
    /**
     * 在线播放失败后手动重新取链。
     * 【整改】错误恢复全局只留一处实现（仓库层），UI 的「重新获取播放地址」按钮只发意图，
     * 不再自己另起一套取链 + replaceCurrentMediaSource，否则会与自动恢复并发互相覆盖。
     */
    fun retryOnlineResolve() {}
    fun skipToNext()
    fun skipToPrevious()
    fun seekToQueueIndex(index: Int)
    fun reorderQueue(fromIndex: Int, toIndex: Int)
    fun removeQueueAt(index: Int)
    /** 清除音频磁盘缓存（省流量功能），返回释放的字节数；默认实现无操作（兼容非音乐播放器）。 */
    fun clearMusicCache(): Long = 0L
    /** 音频磁盘缓存当前占用字节；默认实现返回 0。 */
    fun musicCacheSizeBytes(): Long = 0L
    /** 重新读取边听边缓存开关与上限并立即裁剪；默认实现仅返回当前占用。 */
    fun refreshMusicCachePolicy(): Long = musicCacheSizeBytes()
    /** 重新读取播放方式 / 打断与恢复设置并立即应用；默认实现无操作。 */
    fun refreshMusicFocusPolicy() {}
    /** 耳机拔出/蓝牙断开（ACTION_AUDIO_BECOMING_NOISY）；默认保持旧行为暂停，音乐仓库按设置决定。 */
    fun onAudioBecomingNoisy() { pause() }
}

/** 只读播放会话投影：供听歌报告汇总，不暴露 Room 实体。 */
data class MediaPlaybackSession(
    val uri: String,
    val fileName: String,
    val durationMs: Long,
    val startedAt: Long,
    val endedAt: Long,
    val completed: Boolean,
)

interface PreviewUsageGateway {
    suspend fun recordPlayback(uri: String, fileName: String, durationMs: Long, completed: Boolean)
    suspend fun recordReading(uri: String, fileName: String, durationMs: Long, completed: Boolean)
    /** 查询 [start, end] 内的 media 类型播放会话（按 startedAt 升序）。 */
    suspend fun mediaSessions(start: Long, end: Long): List<MediaPlaybackSession> = emptyList()
    /** 清除全部本机 media 播放会话；未实现或失败返回 false。 */
    suspend fun clearMediaSessions(): Boolean = false
}

interface ReaderPreferencesGateway {
    suspend fun load(uri: String): com.toolbox.allinone.reader.ReaderPreferences
    suspend fun save(uri: String, preferences: com.toolbox.allinone.reader.ReaderPreferences)
    suspend fun toggleBookmark(
        uri: String,
        position: Int,
        label: String,
        chapterIndex: Int = 0,
        charOffset: Int = position,
    ): Boolean
    suspend fun bookmarks(uri: String): List<com.toolbox.allinone.reader.ReaderBookmark>
}
