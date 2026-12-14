package com.toolbox.allinone.media
import android.content.Context
import com.toolbox.allinone.domain.MediaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
/** 音乐模块只读诊断快照：把播放器、缓存、取链健康状态集中到一个可视化入口。 */
object MusicDiagnostics {
    data class Snapshot(
        val phase: MusicPlaybackPhase,
        val title: String,
        val source: String,
        val quality: String,
        val queueSize: Int,
        val queueIndex: Int,
        val urlCacheEntries: Int,
        val lyricCacheEntries: Int,
        val tempCacheMb: Long,
        val networkType: MusicNetworkPolicy.Type,
        val validatedInternet: Boolean,
        val sourceHealth: List<MusicSourceHealthManager.Stats>,
    )
    /** suspend：缓存目录递归统计是 IO 操作，禁止在组合/主线程同步执行（否则大缓存目录 ANR）。 */
    suspend fun snapshot(context: Context, media: MediaRepository): Snapshot = withContext(Dispatchers.IO) {
        val root = context.cacheDir
        fun sizeOf(file: java.io.File): Long {
            if (file.isFile) return file.length()
            var total = 0L
            file.listFiles().orEmpty().forEach { total += sizeOf(it) }
            return total
        }
        val bytes = sizeOf(root)
        val state = media.state.value
        Snapshot(
            phase = state.phase,
            title = state.title,
            source = state.playbackSource,
            quality = state.playbackQuality,
            queueSize = state.queue.size,
            queueIndex = state.queueIndex,
            urlCacheEntries = MusicUrlCache.size(context),
            lyricCacheEntries = MusicLyricsCache.size(),
            tempCacheMb = bytes / 1_048_576L,
            networkType = MusicNetworkPolicy.type(context),
            validatedInternet = MusicNetworkPolicy.hasValidatedInternet(context),
            sourceHealth = MusicSourceHealthManager.summary(context).take(5),
        )
    }
}
