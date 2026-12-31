package com.toolbox.allinone.media

import android.content.Context
import androidx.media3.common.Player
import com.toolbox.allinone.domain.MediaRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong

/**
 * 在线音乐队列协调器：
 * 1. 播放成功后注册原始在线列表，Media3 尚无下一项时现场补链。
 * 2. 连续点击下一首时只保留最新请求，并在任务取消时停止后续取链/追加。
 * 3. 当前在线歌曲 ID 始终以实际播放 URI 或成功取链候选为准，不能使用失败候选的 ID。
 * 4. 本地音乐/文件预览不参与该协调器。
 */
object MusicOnlineQueueCoordinator {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val nextMutex = Mutex()
    private val requestSequence = AtomicLong(0L)

    @Volatile
    private var activeJob: Job? = null

    @Volatile
    private var registeredSongs: List<OnlineSong> = emptyList()

    @Volatile
    private var registeredCurrentId: Long = 0L

    private data class ResolvedCandidate(
        val song: OnlineSong,
        val queueSong: QueueSong,
    )

    @Synchronized
    fun register(songs: List<OnlineSong>, currentSongId: Long) {
        cancelActiveLocked()
        registeredSongs = songs.distinctBy { it.id }
        registeredCurrentId = currentSongId
    }

    @Synchronized
    fun clear() {
        cancelActiveLocked()
        registeredSongs = emptyList()
        registeredCurrentId = 0L
    }

    /** Caller holds this object's monitor. The returned token invalidates all older jobs. */
    private fun cancelActiveLocked(): Long {
        val token = requestSequence.incrementAndGet()
        activeJob?.cancel()
        activeJob = null
        return token
    }

    /**
     * 返回 true 表示本次点击已由在线队列逻辑接管。
     * 返回 false 才由调用方执行普通 Media3 skipToNext。
     */
    @Synchronized
    fun requestNext(context: Context, media: MediaRepository): Boolean {
        val songs = registeredSongs
        if (songs.isEmpty() || !MusicNetworkPolicy.canUseOnline(context)) return false

        val player = media.player
        if (player.repeatMode == Player.REPEAT_MODE_ONE) {
            cancelActiveLocked()
            if (player.mediaItemCount > 0) {
                player.seekTo(player.currentMediaItemIndex, 0L)
                media.play()
            }
            return true
        }

        // 已有下一项时交给 Media3；同时取消可能仍在收尾的补链任务。
        if (player.hasNextMediaItem()) {
            cancelActiveLocked()
            player.seekToNextMediaItem()
            media.play()
            return true
        }

        val state = media.state.value
        val currentUri = state.uri?.toString().orEmpty()
        val mappedCurrentId = currentUri.takeIf { it.isNotBlank() }?.let { url ->
            runCatching { MusicApiClient.songIdForUrl(context, url) }.getOrNull()
        }?.takeIf { resolvedId -> songs.any { it.id == resolvedId } }
        val currentSongId = mappedCurrentId ?: registeredCurrentId
        val currentIndex = songs.indexOfFirst { it.id == currentSongId }
        val candidateSongs = when {
            currentIndex < 0 -> songs.take(1)
            player.shuffleModeEnabled -> songs
                .filter { it.id != currentSongId }
                .shuffled()
                .take(2)
            else -> listOf(songs[(currentIndex + 1) % songs.size])
        }
        if (candidateSongs.isEmpty()) return true

        val generation = state.playbackGeneration
        val preferredSource = MusicPlaybackPreferences.sourceName(context)
        val qualityName = MusicPlaybackPreferences.qualityName(context)
        val br = MusicPlaybackPreferences.effectiveBr(context, qualityName)
        val token = cancelActiveLocked()

        // Lazy start ensures activeJob is installed before the coroutine can run and race a newer click.
        val job = scope.launch(start = CoroutineStart.LAZY) {
            nextMutex.withLock {
                currentCoroutineContext().ensureActive()
                if (requestSequence.get() != token) return@withLock

                val resolved = candidateSongs.map { song ->
                    async {
                        currentCoroutineContext().ensureActive()
                        MusicApiClient.rememberOnlineSong(context, song)
                        val cached = MusicUrlCache.get(context, song.id, br, preferredSource)
                        val url = if (cached != null) {
                            MusicApiClient.UrlResolution(cached.url, cached.source, cached.quality)
                        } else {
                            try {
                                MusicApiClient.resolveUrlAnySource(song.id, br, preferredSource)
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Throwable) {
                                null
                            }
                        }
                        currentCoroutineContext().ensureActive()
                        url?.let {
                            MusicApiClient.rememberUrlSongId(context, it.url, song.id)
                            ResolvedCandidate(
                                song = song,
                                queueSong = QueueSong(
                                    uri = it.url,
                                    title = song.title,
                                    artist = song.artist,
                                    durationMs = song.durationMs,
                                    coverUrl = song.coverUrl,
                                    album = song.album,
                                    playbackSource = it.source,
                                    playbackQuality = it.quality,
                                    onlineSongId = song.id,
                                ),
                            )
                        }
                    }
                }.awaitAll().filterNotNull()

                currentCoroutineContext().ensureActive()
                if (requestSequence.get() != token || resolved.isEmpty()) return@withLock

                withMain {
                    if (requestSequence.get() != token) return@withMain
                    val latest = media.state.value
                    if (latest.playbackGeneration != generation || latest.uri?.toString() != currentUri) return@withMain

                    val existingUris = latest.queue.mapTo(hashSetOf()) { it.uri }
                    val additions = resolved.filter { it.queueSong.uri !in existingUris }
                    if (additions.isNotEmpty()) {
                        media.appendQueue(additions.map { it.queueSong })
                    }

                    // appendQueue 与 seek 都在主线程执行。若首个候选失败，resolved.first() 已经是
                    // 第一个成功候选；按 Media3 最终 currentMediaItem 再核对一次，避免 ID 错位。
                    if (media.player.hasNextMediaItem()) {
                        media.player.seekToNextMediaItem()
                        media.play()
                        val actualUri = media.player.currentMediaItem
                            ?.localConfiguration
                            ?.uri
                            ?.toString()
                        val actualCandidate = resolved.firstOrNull { it.queueSong.uri == actualUri }
                        registeredCurrentId = actualCandidate?.song?.id
                            ?: resolved.first().song.id
                    }
                }
            }
        }
        activeJob = job
        job.start()
        return true
    }

    private suspend fun withMain(block: () -> Unit) {
        withContext(Dispatchers.Main.immediate) { block() }
    }
}
