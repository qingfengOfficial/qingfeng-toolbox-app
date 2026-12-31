package com.toolbox.allinone.media

import android.content.Context
import com.toolbox.allinone.domain.MediaRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 在线音乐补链任务与 Compose 页面生命周期解耦。
 * 页面跳转到播放器后，旧页面的 rememberCoroutineScope 会被取消；这里使用进程级任务，
 * 保证下一首仍能持续加入 Media3 真正的播放队列。
 */
object MusicQueuePrefetcher {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null

    @Synchronized
    fun prefetchRemaining(
        context: Context,
        media: MediaRepository,
        songs: List<OnlineSong>,
        currentSongId: Long,
    ) {
        // 新播放请求一律终止上一轮补链，避免旧列表与新列表交叉追加。
        activeJob?.cancel()
        activeJob = null
        MusicQueueFillStatus.reset()

        if (songs.isEmpty() || !MusicNetworkPolicy.canUseOnline(context)) return
        val currentIndex = songs.indexOfFirst { it.id == currentSongId }.takeIf { it >= 0 } ?: 0
        // 第一优先级永远是“下一首”：不要从列表头部开始补链，否则用户在中间歌曲点下一首时，
        // 前面的歌先被取链，真正的下一首反而还没有进入 Media3 队列。
        // 注：不使用 buildList{ none{ it.id… } }（Kotlin 1.9.20 嵌套 lambda 隐式参数推断不稳），
        // 改为显式类型列表 + 显式 any 判断。
        val ordered = mutableListOf<OnlineSong>()
        for (offset in 1..songs.size) {
            val song = songs[(currentIndex + offset) % songs.size]
            if (song.id != currentSongId && ordered.none { existing -> existing.id == song.id }) {
                ordered.add(song)
            }
        }
        if (ordered.isEmpty()) return
        val maxPrefetch = MusicNetworkPolicy.maxPrefetchSongs(context).coerceAtLeast(1)

        val expectedGeneration = media.state.value.playbackGeneration
        // 【整改】会话唯一性只看 playbackGeneration。原先还叠加 title/artist 相等判断，
        // 两者是冗余条件（generation 已经唯一标识一次播放），反而会在元数据被修正/换源重写时
        // 误判“不是同一播放”而提前中止补链，导致用户点下一首时队列还没补上。
        // 重名同歌手的曲目也因此需额外嬈幸才能过判断。
        fun stillSamePlayback(): Boolean = media.state.value.playbackGeneration == expectedGeneration
        // 第一批严格只解析“下一首”，避免下一首与下下首竞争同一个取链闸门。
        // 下一首进入队列后，后续歌曲再以小批量后台补链。
        val limited = ordered.take(maxPrefetch)
        val capacity = MusicQueueRules.appendCapacity(media.state.value.queue.size, MusicQueueLimitStore.load(context))
        if (capacity == 0) return
        val planned = if (capacity == null) limited else limited.take(capacity)
        if (planned.isEmpty()) return
        val batches = buildList {
            add(listOf(planned.first()))
            addAll(planned.drop(1).chunked(if (MusicNetworkPolicy.mode(context) == MusicNetworkPolicy.SAVER) 1 else 2))
        }
        val job = scope.launch {
            var attemptedAny = false
            var resolvedAny = false
            for ((batchIndex, batch) in batches.withIndex()) {
                attemptedAny = true
                val resolved = coroutineScope {
                    batch.map { song ->
                        async {
                            val qualityName = MusicPlaybackPreferences.qualityName(context)
                            val effectiveQuality = MusicPlaybackPreferences.effectiveQualityName(context, qualityName)
                            val br = MusicPlaybackPreferences.brFor(effectiveQuality)
                            val sourcePreference = MusicPlaybackPreferences.sourceName(context)
                            MusicApiClient.rememberOnlineSong(context, song)
                            val cached = MusicUrlCache.get(context, song.id, br, sourcePreference)
                            val resolved = if (cached != null) {
                                MusicApiClient.UrlResolution(cached.url, cached.source, cached.quality)
                            } else {
                                try {
                                    MusicApiClient.resolveUrlAnySource(song.id, br, sourcePreference)
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Throwable) {
                                    null
                                }
                            } ?: return@async null
                            currentCoroutineContext().ensureActive()
                            MusicApiClient.rememberUrlSongId(context, resolved.url, song.id)
                            QueueSong(
                                uri = resolved.url,
                                title = song.title,
                                artist = song.artist,
                                durationMs = song.durationMs,
                                coverUrl = song.coverUrl,
                                album = song.album,
                                playbackSource = resolved.source,
                                playbackQuality = resolved.quality,
                                onlineSongId = song.id,
                            )
                        }
                    }.awaitAll().filterNotNull()
                }

                if (resolved.isNotEmpty()) resolvedAny = true
                if (resolved.isNotEmpty()) {
                    withContext(Dispatchers.Main.immediate) {
                        val current = media.state.value
                        val samePlayback = stillSamePlayback()
                        if (samePlayback) {
                            val existingUris = current.queue.mapTo(hashSetOf()) { it.uri }
                            val uniqueAll = resolved.filter { it.uri !in existingUris }
                            val batchCapacity = MusicQueueRules.appendCapacity(
                                current.queue.size,
                                MusicQueueLimitStore.load(context),
                            )
                            val unique = if (batchCapacity == null) uniqueAll else uniqueAll.take(batchCapacity)
                            if (unique.isNotEmpty()) media.appendQueue(unique)
                        }
                    }
                }
                // 第一批就是下一首，不人为延迟；后续批次留出很短的节流空间。
                if (batchIndex > 0) delay(120L)

                val stillCurrent = withContext(Dispatchers.Main.immediate) { stillSamePlayback() }
                if (!stillCurrent) break
            }
            val stillCurrent = withContext(Dispatchers.Main.immediate) { stillSamePlayback() }
            if (stillCurrent) MusicQueueFillStatus.finish(attemptedAny, resolvedAny)
        }
        activeJob = job
    }
}
