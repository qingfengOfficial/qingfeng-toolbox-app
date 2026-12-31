@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.toolbox.allinone.data.media

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.toolbox.allinone.domain.MediaRepository
import com.toolbox.allinone.domain.PreviewUsageGateway
import com.toolbox.allinone.media.MediaPlaybackState
import com.toolbox.allinone.media.MediaSessionNotifier
import com.toolbox.allinone.media.QueueSong
import com.toolbox.allinone.media.MusicPlaybackPhase
import com.toolbox.allinone.media.MusicPlaybackPreferences
import com.toolbox.allinone.media.MusicSleepTimer
import com.toolbox.allinone.media.MusicQueueFillStatus
import com.toolbox.allinone.media.MusicQueueLimitStore
import com.toolbox.allinone.media.MusicQueueRules
import com.toolbox.allinone.media.MusicLog
import com.toolbox.allinone.media.DynamicMusicCacheEvictor
import com.toolbox.allinone.media.MusicCacheRuntime
import com.toolbox.allinone.media.MusicCacheRules
import com.toolbox.allinone.media.MusicCacheStore
import com.toolbox.allinone.media.MusicFocusCallbacks
import com.toolbox.allinone.media.MusicFocusController
import com.toolbox.allinone.media.MusicFocusRules
import com.toolbox.allinone.media.MusicFocusRuntime
import com.toolbox.allinone.media.MusicFocusStore
import com.toolbox.allinone.media.MusicStatusLyricRuntime
import com.toolbox.allinone.media.MusicStatusNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max

class MediaPlaybackRepository(
    context: Context,
    private val usage: PreviewUsageGateway,
) : MediaRepository {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // 队列持久化：SharedPreferences（org.json 序列化）
    private val prefs = appContext.getSharedPreferences("media_queue", Context.MODE_PRIVATE)
    private val savedQueueKey = "queue_json"
    private val savedQueuePositionKey = "queue_position_ms"
    private var lastQueuePositionSavedAtElapsedMs = 0L

    // 【省流量】音频磁盘缓存：SimpleCache + CacheDataSource，同一首歌二次播放直接从本地缓存读，不再重复下载。
    // R93：默认仍为开启 + 512MB（读取 qf_music_cache）；上限改由动态驱逐器实时读取，无需重建 SimpleCache。
    init {
        MusicCacheRuntime.update(MusicCacheStore.load(appContext))
        MusicFocusRuntime.update(MusicFocusStore.load(appContext))
    }
    private val musicEvictor = DynamicMusicCacheEvictor { currentCacheBytes ->
        val configured = MusicCacheRuntime.limitBytes
        if (configured > 0L) {
            configured
        } else {
            MusicCacheRules.effectiveLimitBytes(
                configuredLimitBytes = configured,
                currentCacheBytes = currentCacheBytes,
                usableSpaceBytes = runCatching { appContext.cacheDir.usableSpace }.getOrDefault(0L),
            )
        }
    }
    @Volatile
    private var musicCache = SimpleCache(
        File(appContext.cacheDir, "music_cache"),
        musicEvictor,
    )
    private val musicCacheUpstreamFactory = DefaultDataSource.Factory(
        appContext,
        DefaultHttpDataSource.Factory().setUserAgent("QFMusic/2.0"),
    )
    private val musicCacheDataSourceFactory = CacheDataSource.Factory()
        .setCache(musicCache)
        .setUpstreamDataSourceFactory(musicCacheUpstreamFactory)
    // R93：「边听边缓存」关闭时不走缓存读写，下次创建数据源即生效，不释放/不重建缓存实例。
    private val cacheDataSourceFactory = DataSource.Factory {
        if (MusicCacheRuntime.enabled) {
            musicCacheDataSourceFactory.createDataSource()
        } else {
            musicCacheUpstreamFactory.createDataSource()
        }
    }

    private val exoPlayer = ExoPlayer.Builder(appContext)
        .setMediaSourceFactory(DefaultMediaSourceFactory(appContext).setDataSourceFactory(cacheDataSourceFactory))
        .build().apply {
            // R94：音频焦点改由 MusicFocusController 按「播放方式 / 打断与恢复」设置统一管理，
            // 这里只保留媒体属性，关闭 ExoPlayer 内置焦点处理（第二参数 false），避免两套焦点逻辑互相抢占。
            val attrs = androidx.media3.common.AudioAttributes.Builder()
                .setUsage(androidx.media3.common.C.USAGE_MEDIA)
                .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MUSIC)
                .build()
            setAudioAttributes(attrs, false)
        }
    private val focusCallbacks = object : MusicFocusCallbacks {
        override fun onFocusPause() {
            pauseForFocus()
        }

        override fun onFocusResume() {
            resumeForFocus()
        }

        override fun onFocusDuck(scale: Float) {
            applyFocusDuck(scale)
        }
    }
    private val focusController = MusicFocusController(appContext, focusCallbacks)
    private val notifier = MediaSessionNotifier(appContext)
    // 音效均衡器（移植自 MeloX-Android）：只在用户开启时才创建系统 Equalizer，随 ExoPlayer 音频会话重新挂载。
    private val equalizer = com.toolbox.allinone.media.MusicEqualizerController(appContext)
    private val _state = MutableStateFlow(MediaPlaybackState())
    override val state: StateFlow<MediaPlaybackState> = _state.asStateFlow()
    override val player: androidx.media3.common.Player get() = exoPlayer

    init {
        com.toolbox.allinone.media.MusicEqualizerHub.controller = equalizer
        equalizer.attach(exoPlayer.audioSessionId)
    }

    private var sessionStartedAtElapsedMs = 0L
    private var sessionAccumulatedMs = 0L
    private var activeSession = false
    /** 通知栏节流签名：仅标题/歌手/播停状态变化才刷新通知（位置每 500ms 更新，不刷通知栏） */
    private var lastNotifySignature: String? = null
    private var lastStatusLyricUri: String? = null
    private var playbackGenerationCounter = 0L
    /** 在线直链真实播放失败后的自动换源次数，按 songId 限制，避免坏源形成无限重试。 */
    private val onlineRecoveryAttempts = ConcurrentHashMap<Long, Int>()
    /** 单曲恢复请求序列：旧歌曲/旧播放会话的慢请求不能替换新曲目。 */
    private val recoverySequence = AtomicLong(0L)
    private var recoveryJob: Job? = null
    private var recoveryTarget: RecoveryTarget? = null
    /** 网络失败时保留用户原本的播放意图；网络重新 VALIDATED 后只自动恢复一次。 */
    @Volatile private var awaitingValidatedNetwork = false
    @Volatile private var resumeAfterNetworkRecovery = false
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private data class RecoveryTarget(val uri: String, val generation: Long, val queueIndex: Int)

    /** 单曲最多自动恢复 2 次；额外允许 1 次显式手动恢复，仍有硬上限。 */
    private companion object {
        const val MAX_ONLINE_RECOVERY = 2
        const val MAX_MANUAL_RECOVERY = 1
        const val QUEUE_POSITION_SAVE_INTERVAL_MS = 5_000L
    }

    init {
        registerNetworkRecoveryCallback()
        exoPlayer.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                equalizer.attach(audioSessionId)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                focusController.setPlaying(isPlaying)
                // 【整改】真正出声时把进程提到前台保活，避免锁屏/切后台被系统回收、音乐放着就断。
                // 暂停不撤前台（用户期待通知栏还在），只有 stop() 才彻底退出。
                if (isPlaying) com.toolbox.allinone.media.MusicPlaybackService.start(appContext)
                val now = SystemClock.elapsedRealtime()
                if (isPlaying && !activeSession) {
                    sessionStartedAtElapsedMs = now
                    activeSession = true
                } else if (!isPlaying && activeSession) {
                    sessionAccumulatedMs += (now - sessionStartedAtElapsedMs).coerceAtLeast(0L)
                    activeSession = false
                    sessionStartedAtElapsedMs = 0L
                }
                publish()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    commitSession(completed = true)
                    focusController.onPlaybackEnded()
                }
                publish()
            }

            override fun onPlayerError(error: PlaybackException) {
                val failedState = _state.value
                _state.value = failedState.copy(
                    isPlaying = false,
                    phase = MusicPlaybackPhase.ERROR,
                    errorMessage = error.message ?: "媒体无法播放",
                )

                // 在线 CDN/签名地址在“解析成功”后仍可能真实播放失败。
                // 【整改】错误恢复只在本层做一处：原先 MediaPlayerScreen 里还有个 LaunchedEffect
                // 也会自动取链，两者并发各自 replaceCurrentMediaSource 互相覆盖，且各有独立计数器，
                // 同一坏链实际最多重试 4 次（注释却写 2 次）。现已删除 UI 层那套，只保留这里。
                attemptOnlineRecovery(failedState)
            }

            override fun onPositionDiscontinuity(reason: Int) {
                // Seek/skip discontinuities are important resume points; save immediately.
                persistQueuePositionIfDue(force = true)
                publish()
            }
            override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                // 队列切歌时同步 state（uri/title 跟随当前曲目）
                val idx = exoPlayer.currentMediaItemIndex
                val queue = _state.value.queue
                if (queue.isNotEmpty() && idx in queue.indices) {
                    val song = queue[idx]
                    if (_state.value.uri?.toString() != song.uri) {
                        // 网络等待期间切到另一首歌时，旧曲目的自动续播意图必须失效。
                        awaitingValidatedNetwork = false
                        resumeAfterNetworkRecovery = false
                    }
                    val transitionedSongId = runCatching {
                        com.toolbox.allinone.media.MusicApiClient.songIdForUrl(appContext, song.uri)
                    }.getOrNull()
                    if (transitionedSongId != null) onlineRecoveryAttempts.remove(transitionedSongId)
                    _state.value = _state.value.copy(
                        uri = Uri.parse(song.uri),
                        title = song.title,
                        artist = song.artist,
                        album = song.album,
                        coverUrl = song.coverUrl,
                        queueIndex = idx,
                        // 不从上一首继承空标签，否则本地/未标注曲目会错误显示前一首的音源/音质。
                        playbackSource = song.playbackSource,
                        playbackQuality = song.playbackQuality,
                        technicalInfo = com.toolbox.allinone.media.AudioTechnicalInfo(),
                        tagInfo = com.toolbox.allinone.media.MusicMetadataOverrides.mergeTagInfo(
                            appContext, song.uri, com.toolbox.allinone.media.MusicTagInfo()
                        ),
                        requestedQuality = transitionRequestedQuality(song.uri),
                        qualityFallbackReason = transitionFallbackReason(song.uri, song.playbackQuality),
                        sourceLinkNote = if (song.uri.startsWith("content://") || song.uri.startsWith("file://")) {
                            "本地文件，无网络链接"
                        } else {
                            "队列预取 · 后台补链"
                        },
                        phase = if (exoPlayer.isPlaying) MusicPlaybackPhase.PLAYING else MusicPlaybackPhase.PREPARING,
                        errorMessage = null,
                    )
                    // 用户在取链恢复期间切到了其它队列项时，立刻终止旧恢复任务。
                    recoveryTarget?.let { target ->
                        if (target.uri != song.uri || target.queueIndex != idx ||
                            target.generation != _state.value.playbackGeneration
                        ) invalidatePendingOnlineRecovery()
                    }
                    // Snapshot the new current index as part of the queue, matching
                    // MeloX PlaybackPersistence's queue/current-position recovery model.
                    saveQueue(_state.value.queue, idx, exoPlayer.currentPosition.coerceAtLeast(0L))
                    refreshAudioDetails(Uri.parse(song.uri))
                    // 播放历史：切歌即记录（去重，最近优先）
                    // 【ANR 防护】PlayHistory.record 是 JSON 读改写 prefs 的磁盘 I/O，
                    // 原先直接在主线程的 Player.Listener 回调里跑（每次切歌都跑）。
                    scope.launch(Dispatchers.IO) {
                        runCatching {
                            com.toolbox.allinone.media.PlayHistory.record(
                                appContext, Uri.parse(song.uri), song.title, song.artist
                            )
                        }
                    }
                }
                publish()
            }
        })
        scope.launch {
            while (isActive) {
                publish()
                persistQueuePositionIfDue()
                delay(500)
            }
        }
        // 启动时恢复上次会话的播放队列（不自动播放）
        syncPlayerModeFromPreferences()
        restoreSavedQueue()
    }

    override fun setMedia(uriString: String, title: String, mimeType: String, artist: String, album: String) {
        invalidatePendingOnlineRecovery()
        com.toolbox.allinone.media.MusicOnlineQueueCoordinator.clear()
        val uri = Uri.parse(uriString)
        // 【重试入口】原先 uri 相同一律早退，导致 ERROR 状态下点同一首歌无法重新起播；
        // 仅在正常播放中且已有媒体项时才把“同曲重设”当空操作。
        if (_state.value.uri == uri && exoPlayer.currentMediaItem != null &&
            _state.value.errorMessage == null && _state.value.phase != MusicPlaybackPhase.ERROR
        ) return
        commitSession(completed = false)
        activeSession = false
        sessionStartedAtElapsedMs = 0L
        sessionAccumulatedMs = 0L
        val generation = nextPlaybackGeneration()
        // A standalone item replaces the prior queue; do not restore an unrelated stale queue later.
        clearSavedQueue()
        val applied = com.toolbox.allinone.media.MusicMetadataOverrides.applyTo(
            appContext, uriString, title, artist, album, "", com.toolbox.allinone.media.MusicTagInfo()
        )
        _state.value = MediaPlaybackState(
            uri = uri,
            title = applied.title,
            artist = applied.artist,
            album = applied.album,
            coverUrl = applied.coverUrl,
            tagInfo = applied.tagInfo,
            mimeType = mimeType,
            phase = MusicPlaybackPhase.PREPARING,
            playbackGeneration = generation,
        )
        // 播放历史：单曲播放即记录（JSON prefs 磁盘读改写，不能在调用线程/主线程跑）
        scope.launch(Dispatchers.IO) {
            runCatching {
                com.toolbox.allinone.media.PlayHistory.record(appContext, uri, applied.title, applied.artist, applied.album)
            }
        }
        exoPlayer.setMediaItem(MediaItem.fromUri(uri))
        // 音乐倍速记忆：音频沿用上次倍速；视频/其它媒体固定 1x，避免用户看视频被音乐倍速影响。
        exoPlayer.setPlaybackParameters(
            PlaybackParameters(if (mimeType.startsWith("audio")) MusicPlaybackPreferences.speed(appContext) else 1f)
        )
        exoPlayer.prepare()
        refreshAudioDetails(uri)
    }

    override fun setQueue(
        queue: List<QueueSong>,
        startIndex: Int,
        playbackSource: String?,
        playbackQuality: String?,
        requestedQuality: String?,
        qualityFallbackReason: String?,
        sourceLinkNote: String?,
    ) {
        if (queue.isEmpty()) return
        invalidatePendingOnlineRecovery()
        com.toolbox.allinone.media.MusicOnlineQueueCoordinator.clear()
        MusicQueueFillStatus.reset()
        val limited = MusicQueueRules.limitQueue(queue, startIndex, MusicQueueLimitStore.load(appContext))
        val effectiveQueue = limited.queue.map { com.toolbox.allinone.media.MusicMetadataOverrides.applyTo(appContext, it) }
        val items = effectiveQueue.map { MediaItem.fromUri(it.uri) }
        commitSession(completed = false)
        activeSession = false
        sessionStartedAtElapsedMs = 0L
        sessionAccumulatedMs = 0L
        val start = limited.startIndex.coerceIn(0, effectiveQueue.size - 1)
        val first = effectiveQueue[start]
        val generation = nextPlaybackGeneration()
        _state.value = MediaPlaybackState(
            uri = Uri.parse(first.uri),
            title = first.title,
            artist = first.artist,
            album = first.album,
            coverUrl = first.coverUrl,
            mimeType = "audio/*",
            queue = effectiveQueue,
            queueIndex = start,
            tagInfo = com.toolbox.allinone.media.MusicMetadataOverrides.mergeTagInfo(
                appContext, first.uri, com.toolbox.allinone.media.MusicTagInfo()
            ),
            playbackSource = playbackSource ?: "",
            playbackQuality = playbackQuality ?: first.playbackQuality,
            requestedQuality = requestedQuality.orEmpty().ifBlank { transitionRequestedQuality(first.uri) },
            qualityFallbackReason = qualityFallbackReason.orEmpty().ifBlank {
                transitionFallbackReason(first.uri, playbackQuality ?: first.playbackQuality)
            },
            sourceLinkNote = sourceLinkNote ?: if (first.uri.startsWith("content://") || first.uri.startsWith("file://")) "本地文件，无网络链接" else "",
            phase = MusicPlaybackPhase.PREPARING,
            playbackGeneration = generation,
        )
        // 播放历史：建立队列即记录当前曲目（同 setMedia：磁盘 I/O 走 IO 线程）
        scope.launch(Dispatchers.IO) {
            runCatching {
                com.toolbox.allinone.media.PlayHistory.record(
                    appContext, Uri.parse(first.uri), first.title, first.artist
                )
            }
        }
        exoPlayer.setMediaItems(items, start, 0L)
        exoPlayer.setPlaybackParameters(PlaybackParameters(MusicPlaybackPreferences.speed(appContext)))
        exoPlayer.prepare()
        saveQueue(effectiveQueue, start, 0L)
        refreshAudioDetails(Uri.parse(first.uri))
    }

    override fun appendQueue(items: List<QueueSong>) {
        if (items.isEmpty()) return
        val current = _state.value
        val capacity = MusicQueueRules.appendCapacity(current.queue.size, MusicQueueLimitStore.load(appContext))
        if (capacity == 0) return
        val existingUris = current.queue.asSequence().map { it.uri }.toHashSet()
        val additions = items
            .map { com.toolbox.allinone.media.MusicMetadataOverrides.applyTo(appContext, it) }
            .filter { existingUris.add(it.uri) }
            .let { list -> if (capacity == null) list else list.take(capacity) }
        if (additions.isEmpty()) return
        val newQueue = current.queue.toMutableList().apply { addAll(additions) }
        exoPlayer.addMediaItems(additions.map { MediaItem.fromUri(it.uri) })
        _state.value = current.copy(queue = newQueue)
        saveQueue(newQueue, current.queueIndex)
        publish()
    }

    override fun skipToNext() {
        syncPlayerModeFromPreferences()
        // 通知栏/耳机实体按键等入口也必须经过在线队列协调器；不能只在 Compose 按钮上修复。
        if (com.toolbox.allinone.media.MusicOnlineQueueCoordinator.requestNext(appContext, this)) {
            return
        }
        when {
            exoPlayer.shuffleModeEnabled && exoPlayer.mediaItemCount > 1 -> exoPlayer.seekToNextMediaItem()
            exoPlayer.hasNextMediaItem() -> exoPlayer.seekToNextMediaItem()
            exoPlayer.repeatMode == Player.REPEAT_MODE_ALL && exoPlayer.mediaItemCount > 0 -> exoPlayer.seekTo(0, 0L)
            exoPlayer.repeatMode == Player.REPEAT_MODE_ONE && exoPlayer.mediaItemCount > 0 -> exoPlayer.seekTo(exoPlayer.currentMediaItemIndex, 0L)
        }
        publish()
    }

    override fun skipToPrevious() {
        syncPlayerModeFromPreferences()
        if (exoPlayer.shuffleModeEnabled && exoPlayer.mediaItemCount > 1 && exoPlayer.hasPreviousMediaItem()) {
            exoPlayer.seekToPreviousMediaItem()
        } else if (exoPlayer.hasPreviousMediaItem()) {
            exoPlayer.seekToPreviousMediaItem()
        } else {
            exoPlayer.seekTo(0, 0L)
        }
        publish()
    }

    override fun seekToQueueIndex(index: Int) {
        val queue = _state.value.queue
        if (queue.isEmpty() || index !in queue.indices) return
        exoPlayer.seekTo(index, 0L)
        // 状态同步交给 onMediaItemTransition（已有逻辑按 queueIndex 更新 uri/title）
        publish()
    }
    override fun reorderQueue(fromIndex: Int, toIndex: Int) {
        val queue = _state.value.queue
        if (queue.isEmpty() || fromIndex !in queue.indices || toIndex !in queue.indices || fromIndex == toIndex) return
        val mutable = queue.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
        val current = _state.value
        val newIndex = when {
            current.queueIndex == fromIndex -> toIndex
            fromIndex < current.queueIndex && toIndex >= current.queueIndex -> current.queueIndex - 1
            fromIndex > current.queueIndex && toIndex <= current.queueIndex -> current.queueIndex + 1
            else -> current.queueIndex
        }
        _state.value = current.copy(queue = mutable, queueIndex = newIndex)
        exoPlayer.moveMediaItem(fromIndex, toIndex)
        saveQueue(mutable, newIndex)
        publish()
    }

    override fun removeQueueAt(index: Int) {
        val queue = _state.value.queue
        if (index !in queue.indices) return
        if (queue.size == 1) {
            stop()
            return
        }
        val currentIndex = exoPlayer.currentMediaItemIndex.coerceIn(0, queue.lastIndex)
        exoPlayer.removeMediaItem(index)
        val newQueue = queue.toMutableList().apply { removeAt(index) }
        val newIndex = when {
            index < currentIndex -> currentIndex - 1
            index == currentIndex -> currentIndex.coerceAtMost(newQueue.lastIndex)
            else -> currentIndex
        }
        _state.value = _state.value.copy(
            queue = newQueue,
            queueIndex = newIndex,
            errorMessage = null,
        )
        saveQueue(newQueue, newIndex)
        publish()
    }

    override fun play() {
        awaitingValidatedNetwork = false
        resumeAfterNetworkRecovery = false
        syncPlayerModeFromPreferences()
        if (!focusController.onUserPlay()) {
            MusicLog.w("player", "音频焦点未获批准，暂不开始播放")
            publish()
            return
        }
        _state.value = _state.value.copy(phase = MusicPlaybackPhase.PREPARING, errorMessage = null)
        exoPlayer.play()
        publish()
    }

    override fun pause() {
        awaitingValidatedNetwork = false
        resumeAfterNetworkRecovery = false
        focusController.onUserPause()
        exoPlayer.pause()
        persistQueuePositionIfDue(force = true)
        _state.value = _state.value.copy(phase = MusicPlaybackPhase.PAUSED)
        publish()
        commitSession(completed = false)
    }

    override fun toggle() {
        if (exoPlayer.isPlaying) pause() else play()
    }

    override fun seekTo(positionMs: Long) {
        exoPlayer.seekTo(positionMs.coerceIn(0L, max(0L, exoPlayer.duration)))
        persistQueuePositionIfDue(force = true)
        publish()
    }

    override fun setSpeed(speed: Float) {
        val value = speed.coerceIn(0.5f, 3f)
        exoPlayer.setPlaybackParameters(PlaybackParameters(value))
        publish()
    }

    override fun replaceCurrentMediaSource(
        uriString: String,
        mimeType: String,
        positionMs: Long,
        playbackSource: String?,
        playbackQuality: String?,
    ) {
        val uri = Uri.parse(uriString)
        val current = _state.value
        val index = exoPlayer.currentMediaItemIndex
        val nextSource = playbackSource ?: current.playbackSource
        val nextQuality = playbackQuality ?: current.playbackQuality
        if (current.uri == uri) {
            // 【切换音质显示不切换】音源未提供更高档位/目标 URL 与当前相同时，也必须更新“实际音源/实际音质/请求音质”。
            // 旧实现直接 return，导致播放页顶部音源音质胶囊和“音源与音质”弹层的“当前实际播放”一直停在旧档；
            // 这里不替换 ExoPlayer 媒体源（避免同地址重载断音），只同步状态、队列与回退提示。
            val updatedQueue = if (current.queue.isNotEmpty() && index in current.queue.indices) {
                current.queue.toMutableList().apply {
                    this[index] = this[index].copy(
                        playbackSource = nextSource,
                        playbackQuality = nextQuality,
                    )
                }
            } else current.queue
            _state.value = current.copy(
                queue = updatedQueue,
                playbackSource = nextSource,
                playbackQuality = nextQuality,
                errorMessage = if (current.phase == MusicPlaybackPhase.ERROR) null else current.errorMessage,
                requestedQuality = transitionRequestedQuality(uriString),
                qualityFallbackReason = transitionFallbackReason(uriString, nextQuality),
            )
            if (updatedQueue !== current.queue) saveQueue(updatedQueue, index)
            publish()
            return
        }
        if (current.queue.isNotEmpty() && index in current.queue.indices) {
            val updatedQueue = current.queue.toMutableList().apply {
                this[index] = this[index].copy(
                    uri = uriString,
                    playbackSource = playbackSource ?: this[index].playbackSource,
                    playbackQuality = playbackQuality ?: this[index].playbackQuality,
                )
            }
            exoPlayer.replaceMediaItem(index, MediaItem.fromUri(uri))
            val safePosition = positionMs.coerceAtLeast(0L)
            exoPlayer.seekTo(index, safePosition)
            _state.value = current.copy(
                uri = uri,
                mimeType = mimeType,
                queue = updatedQueue,
                errorMessage = null,
                playbackSource = playbackSource ?: current.playbackSource,
                playbackQuality = playbackQuality ?: current.playbackQuality,
                requestedQuality = transitionRequestedQuality(uriString),
                qualityFallbackReason = transitionFallbackReason(uriString, playbackQuality ?: current.playbackQuality),
                sourceLinkNote = if (uriString.startsWith("content://") || uriString.startsWith("file://")) "本地文件，无网络链接" else "实时取链 · 播放恢复",
            )
            saveQueue(updatedQueue, index)
        } else {
            exoPlayer.setMediaItem(MediaItem.fromUri(uri))
            exoPlayer.prepare()
            exoPlayer.seekTo(positionMs.coerceAtLeast(0L))
            _state.value = current.copy(
                uri = uri,
                mimeType = mimeType,
                errorMessage = null,
                playbackSource = playbackSource ?: current.playbackSource,
                playbackQuality = playbackQuality ?: current.playbackQuality,
                requestedQuality = transitionRequestedQuality(uriString),
                qualityFallbackReason = transitionFallbackReason(uriString, playbackQuality ?: current.playbackQuality),
                sourceLinkNote = if (uriString.startsWith("content://") || uriString.startsWith("file://")) "本地文件，无网络链接" else "实时取链 · 播放恢复",
            )
        }
        publish()
    }

    override fun updateCurrentMeta(
        coverUrl: String,
        playbackSource: String,
        playbackQuality: String,
    ) {
        val cur = _state.value
        if (cur.uri == null) return
        _state.value = cur.copy(
            coverUrl = coverUrl.ifBlank { cur.coverUrl },
            playbackSource = playbackSource.ifBlank { cur.playbackSource },
            playbackQuality = playbackQuality.ifBlank { cur.playbackQuality },
        )
        // 同步写回队列里当前曲目，切歌后回来也保持
        val qi = cur.queueIndex
        if (qi in cur.queue.indices) {
            val q = cur.queue[qi]
            val updated = cur.queue.toMutableList().apply {
                this[qi] = q.copy(
                    coverUrl = coverUrl.ifBlank { q.coverUrl },
                    playbackSource = playbackSource.ifBlank { q.playbackSource },
                    playbackQuality = playbackQuality.ifBlank { q.playbackQuality },
                )
            }
            _state.value = _state.value.copy(queue = updated)
        }
    }

    override fun updateCurrentIdentity(
        title: String,
        artist: String,
        album: String,
        coverUrl: String,
        albumArtist: String,
        year: String,
        genre: String,
        trackNumber: String,
        composer: String,
    ) {
        val cur = _state.value
        val uri = cur.uri ?: return
        val safeTitle = title.ifBlank { cur.title }
        val safeArtist = artist.ifBlank { cur.artist }
        val safeAlbum = album.ifBlank { cur.album }
        val safeCover = coverUrl.ifBlank { cur.coverUrl }
        val safeTags = cur.tagInfo.copy(
            albumArtist = albumArtist.ifBlank { cur.tagInfo.albumArtist },
            year = year.ifBlank { cur.tagInfo.year },
            genre = genre.ifBlank { cur.tagInfo.genre },
            trackNumber = trackNumber.ifBlank { cur.tagInfo.trackNumber },
            composer = composer.ifBlank { cur.tagInfo.composer },
        )
        _state.value = cur.copy(
            title = safeTitle,
            artist = safeArtist,
            album = safeAlbum,
            coverUrl = safeCover,
            tagInfo = safeTags,
        )
        if (cur.queueIndex in cur.queue.indices) {
            val updatedQueue = cur.queue.toMutableList().apply {
                val old = this[cur.queueIndex]
                this[cur.queueIndex] = old.copy(
                    title = safeTitle,
                    artist = safeArtist,
                    album = safeAlbum,
                    coverUrl = safeCover,
                )
            }
            _state.value = _state.value.copy(queue = updatedQueue)
        }
        if (com.toolbox.allinone.media.MusicMetadataOverrides.supports(uri.toString())) {
            val existingEdit = com.toolbox.allinone.media.MusicMetadataOverrides.load(appContext, uri)
            val edit = com.toolbox.allinone.media.MusicMetadataOverrides.Edit(
                title = safeTitle,
                artist = safeArtist,
                album = safeAlbum,
                coverUri = coverUrl.ifBlank { existingEdit?.coverUri.orEmpty() },
                albumArtist = safeTags.albumArtist,
                year = safeTags.year,
                genre = safeTags.genre,
                trackNumber = safeTags.trackNumber,
                composer = safeTags.composer,
            )
            com.toolbox.allinone.media.MusicMetadataOverrides.save(appContext, uri, edit)
        }
        publish()
    }

    private fun transitionRequestedQuality(uri: String): String =
        if (uri.startsWith("content://") || uri.startsWith("file://")) "" else {
            val name = MusicPlaybackPreferences.qualityName(appContext)
            if (name == MusicPlaybackPreferences.AUTO) "自动" else {
                val effective = MusicPlaybackPreferences.effectiveQualityName(appContext, name)
                MusicPlaybackPreferences.qualityLabelForBr(MusicPlaybackPreferences.brFor(effective))
            }
        }

    private fun transitionFallbackReason(uri: String, actualQuality: String): String {
        if (uri.startsWith("content://") || uri.startsWith("file://") || actualQuality.isBlank()) return ""
        val requested = MusicPlaybackPreferences.qualityName(appContext)
        if (requested == MusicPlaybackPreferences.AUTO) return ""
        val effective = MusicPlaybackPreferences.effectiveQualityName(appContext, requested)
        val requestedLabel = MusicPlaybackPreferences.qualityLabelForBr(MusicPlaybackPreferences.brFor(effective))
        val actualLabel = MusicPlaybackPreferences.qualityLabelForBr(MusicPlaybackPreferences.brFor(actualQuality))
        return if (requestedLabel == actualLabel) "" else "请求 $requestedLabel，实际 $actualLabel：该音源未提供更高音质"
    }

    private fun refreshAudioDetails(uri: Uri) {
        if (!com.toolbox.allinone.media.AudioTechnicalInfoReader.canRead(appContext, uri)) return
        scope.launch(Dispatchers.IO) {
            val info = runCatching {
                com.toolbox.allinone.media.AudioTechnicalInfoReader.read(appContext, uri)
            }.getOrDefault(com.toolbox.allinone.media.AudioTechnicalInfo())
            val tags = com.toolbox.allinone.media.MusicMetadataOverrides.mergeTagInfo(
                appContext,
                uri.toString(),
                runCatching {
                    com.toolbox.allinone.media.AudioTechnicalInfoReader.readTags(appContext, uri)
                }.getOrDefault(com.toolbox.allinone.media.MusicTagInfo())
            )
            if (_state.value.uri == uri) {
                _state.value = _state.value.copy(technicalInfo = info, tagInfo = tags)
            }
        }
    }

    override fun stop() {
        awaitingValidatedNetwork = false
        resumeAfterNetworkRecovery = false
        // 用户关闭播放/清空队列时，睡眠定时不应留到下一次播放才触发。
        MusicSleepTimer.cancel(this)
        invalidatePendingOnlineRecovery()
        com.toolbox.allinone.media.MusicOnlineQueueCoordinator.clear()
        commitSession(completed = false)
        focusController.onUserStop()
        exoPlayer.pause()
        exoPlayer.clearMediaItems()
        sessionAccumulatedMs = 0L
        sessionStartedAtElapsedMs = 0L
        activeSession = false
        _state.value = MediaPlaybackState()
        clearSavedQueue()
        com.toolbox.allinone.media.MusicPlaybackService.stop(appContext)
        notifier.cancel()
    }

    fun player(): ExoPlayer = exoPlayer

    /** 注册系统默认网络回调：只有系统报告 INTERNET + VALIDATED 才触发在线续播。 */
    private fun registerNetworkRecoveryCallback() {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                MusicLog.d("network", "默认网络可用，等待系统验证")
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                val validated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                val wifiAllowed = com.toolbox.allinone.media.MusicNetworkPolicy.mode(appContext) !=
                    com.toolbox.allinone.media.MusicNetworkPolicy.WIFI_ONLY ||
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                if (!validated || !wifiAllowed || !awaitingValidatedNetwork || !resumeAfterNetworkRecovery) return
                scope.launch {
                    if (!awaitingValidatedNetwork || !resumeAfterNetworkRecovery) return@launch
                    val current = _state.value
                    val uri = current.uri?.toString().orEmpty()
                    if (!uri.startsWith("http://") && !uri.startsWith("https://")) {
                        awaitingValidatedNetwork = false
                        resumeAfterNetworkRecovery = false
                        return@launch
                    }
                    awaitingValidatedNetwork = false
                    MusicLog.i("network", "网络验证恢复，开始续播取链 generation=${current.playbackGeneration} queueIndex=${current.queueIndex}")
                    attemptOnlineRecovery(current)
                }
            }

            override fun onLost(network: Network) {
                MusicLog.w("network", "默认网络丢失")
            }
        }
        try {
            cm.registerDefaultNetworkCallback(callback)
            networkCallback = callback
        } catch (error: Exception) {
            MusicLog.w("network", "注册网络恢复监听失败 type=${error.javaClass.simpleName}")
        }
    }

    private fun unregisterNetworkRecoveryCallback() {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val callback = networkCallback ?: return
        networkCallback = null
        runCatching { cm?.unregisterNetworkCallback(callback) }
    }

    /**
     * 在线播放失败自动恢复（全工程唯一入口）。
     * - 只处理 http/https 在线地址，本地文件不进恢复。
     * - 同一 songId 自动恢复最多 [MAX_ONLINE_RECOVERY] 次，避免坏源无限循环。
     * - 跟随用户选定的音源；若失败源正是用户所选，退回 AUTO 交给健康排序挑别的。
     * - UI 的「重新获取播放地址」按钮请调 [retryOnlineResolve]，共用同一计数器与实现。
     */
    private fun attemptOnlineRecovery(failedState: MediaPlaybackState, force: Boolean = false) {
        val failedUri = failedState.uri?.toString().orEmpty()
        if (!failedUri.startsWith("http://") && !failedUri.startsWith("https://")) return

        // WIFI_ONLY 与离线状态必须在恢复入口再次校验，不能绕过用户网络策略。
        if (!com.toolbox.allinone.media.MusicNetworkPolicy.canUseOnline(appContext)) {
            val wifiOnly = com.toolbox.allinone.media.MusicNetworkPolicy.mode(appContext) ==
                com.toolbox.allinone.media.MusicNetworkPolicy.WIFI_ONLY
            val reason = if (wifiOnly) "当前网络策略仅允许 Wi-Fi 播放" else "网络尚未验证可用，恢复联网后将自动重试"
            awaitingValidatedNetwork = true
            resumeAfterNetworkRecovery = resumeAfterNetworkRecovery || exoPlayer.playWhenReady || failedState.isPlaying
            MusicLog.w("play", "在线恢复等待网络 songId=${com.toolbox.allinone.media.MusicApiClient.songIdForUrl(appContext, failedUri) ?: -1} wifiOnly=$wifiOnly resume=$resumeAfterNetworkRecovery")
            _state.value = _state.value.copy(errorMessage = reason, phase = MusicPlaybackPhase.ERROR)
            return
        }
        awaitingValidatedNetwork = false
        resumeAfterNetworkRecovery = false

        val songId = runCatching {
            com.toolbox.allinone.media.MusicApiClient.songIdForUrl(appContext, failedUri)
        }.getOrNull() ?: return
        val current = _state.value
        val queueIndex = current.queueIndex
        val target = RecoveryTarget(failedUri, failedState.playbackGeneration, queueIndex)
        // 重复错误回调/连续点击重试不能同时启动多条恢复链。
        if (recoveryJob?.isActive == true && recoveryTarget == target) return
        if (current.uri?.toString() != failedUri || current.playbackGeneration != target.generation) return

        val attempts = onlineRecoveryAttempts[songId] ?: 0
        val allowedAttempts = if (force) MAX_ONLINE_RECOVERY + MAX_MANUAL_RECOVERY else MAX_ONLINE_RECOVERY
        if (attempts >= allowedAttempts) return
        onlineRecoveryAttempts[songId] = attempts + 1

        val failedSource = failedState.playbackSource.ifBlank { "在线音源" }
        // 真实播放失败意味着“解析成功但 CDN 地址已失效”。必须删除短 TTL 缓存，避免假重试。
        com.toolbox.allinone.media.MusicSourceHealthManager.recordFailure(appContext, failedSource, "media3_playback_error")
        com.toolbox.allinone.media.MusicUrlCache.removeForSong(appContext, songId)
        current.title.takeIf { it.isNotBlank() }?.let { title ->
            com.toolbox.allinone.media.MusicApiClient.rememberCatalogSongMeta(
                appContext, songId, title, current.artist, current.album, current.durationMs, current.coverUrl,
            )
        }
        val quality = com.toolbox.allinone.media.MusicPlaybackPreferences.brFor(
            failedState.playbackQuality.ifBlank { "320k" }
        )
        val preferred = com.toolbox.allinone.media.MusicPlaybackPreferences.sourceName(appContext)
        val sameAsPreferred = com.toolbox.allinone.media.MusicPlaybackResolver.platformLabel(preferred)
            .equals(com.toolbox.allinone.media.MusicPlaybackResolver.platformLabel(failedSource), ignoreCase = true)
        val source = if (sameAsPreferred) {
            com.toolbox.allinone.media.MusicPlaybackPreferences.AUTO
        } else preferred

        // 取消旧任务后用 Lazy 启动，先完成 recoveryTarget/recoveryJob 登记，避免立即执行的竞态。
        val requestId = recoverySequence.incrementAndGet()
        recoveryJob?.cancel()
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val resolved = try {
                    com.toolbox.allinone.media.MusicApiClient.resolveUrlAnySource(songId, quality, source)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Throwable) {
                    MusicLog.e("play", "在线恢复取链失败 songId=$songId: ${error.javaClass.simpleName}")
                    null
                }
                currentCoroutineContext().ensureActive()
                if (recoverySequence.get() != requestId) return@launch

                val latest = _state.value
                // 关键防护：用户已切歌/换队列/移除当前曲目时，旧 URL 绝不能替换新曲目。
                if (latest.uri?.toString() != failedUri ||
                    latest.playbackGeneration != target.generation ||
                    latest.queueIndex != target.queueIndex
                ) return@launch

                val freshUrl = resolved?.url
                if (!freshUrl.isNullOrBlank() && freshUrl != failedUri) {
                    replaceCurrentMediaSource(
                        uriString = freshUrl,
                        mimeType = guessAudioMimeType(freshUrl),
                        positionMs = latest.positionMs.coerceAtLeast(0L),
                        playbackSource = resolved.source,
                        playbackQuality = resolved.quality,
                    )
                    if (focusController.onUserPlay()) {
                        exoPlayer.play()
                    } else {
                        MusicLog.w("play", "在线恢复成功但音频焦点未获批准，等待焦点恢复")
                    }
                    MusicLog.i("play", "在线恢复成功 songId=$songId source=${resolved.source}")
                } else {
                    MusicLog.w("play", "在线恢复未获得新地址 songId=$songId")
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                MusicLog.e("play", "在线恢复异常 songId=$songId: ${error.javaClass.simpleName}")
            } finally {
                if (recoverySequence.get() == requestId) {
                    recoveryJob = null
                    recoveryTarget = null
                }
            }
        }
        recoveryTarget = target
        recoveryJob = job
        job.start()
    }

    /** 令所有在途恢复结果失效，并释放其网络任务。 */
    private fun invalidatePendingOnlineRecovery() {
        awaitingValidatedNetwork = false
        resumeAfterNetworkRecovery = false
        recoverySequence.incrementAndGet()
        recoveryJob?.cancel()
        recoveryJob = null
        recoveryTarget = null
    }

    /** UI 手动「重新获取播放地址」入口：与自动恢复共用计数器与实现，不再另起一套。 */
    override fun retryOnlineResolve() {
        // 显式重试表达了用户的播放意图；若仍离线，等系统网络 VALIDATED 后自动恢复。
        resumeAfterNetworkRecovery = true
        awaitingValidatedNetwork = !com.toolbox.allinone.media.MusicNetworkPolicy.canUseOnline(appContext)
        attemptOnlineRecovery(_state.value, force = true)
    }

    /** 与 MediaPlayerScreen 的同名逻辑保持一致（按扩展名推断，无法判断时退 audio/mpeg）。 */
    private fun guessAudioMimeType(url: String): String {
        val path = runCatching { Uri.parse(url).path.orEmpty().lowercase(java.util.Locale.US) }.getOrDefault("")
        return when {
            path.endsWith(".flac") -> "audio/flac"
            path.endsWith(".m4a") || path.endsWith(".mp4") || path.endsWith(".aac") -> "audio/mp4"
            path.endsWith(".ogg") || path.endsWith(".oga") -> "audio/ogg"
            path.endsWith(".opus") -> "audio/opus"
            path.endsWith(".webm") -> "audio/webm"
            else -> "audio/mpeg"
        }
    }

    fun release() {
        awaitingValidatedNetwork = false
        resumeAfterNetworkRecovery = false
        unregisterNetworkRecoveryCallback()
        invalidatePendingOnlineRecovery()
        commitSession(completed = false)
        com.toolbox.allinone.media.MusicEqualizerHub.controller = null
        focusController.onUserStop()
        equalizer.release()
        exoPlayer.release()
        musicCache.release()
        scope.cancel()
    }

    /** 清除音乐音频磁盘缓存（含大小统计），供设置页「清除音乐缓存」使用。 */
    override fun clearMusicCache(): Long {
        // 【崩溃风险修复】原先 release() 旧 SimpleCache + 删目录 + 重建实例：
        // 播放中执行会让 CacheDataSource 读端抛异常/读到半截数据，setCache 换实例也非线程安全。
        // 现改为按 key 逐个 removeResource：LRU 淘汰本就会在播放中删缓存文件（ExoPlayer 自动回源），
        // 不释放实例、不换 Factory，播放中清理也安全；且不触碰已下载音乐文件。
        var freed = 0L
        runCatching {
            val before = musicCache.cacheSpace
            musicCache.keys.toList().forEach { key ->
                runCatching { musicCache.removeResource(key) }
            }
            freed = (before - musicCache.cacheSpace).coerceAtLeast(0L)
        }
        return freed
    }

    /** 当前音频磁盘缓存占用（字节），0 表示无缓存。 */
    override fun musicCacheSizeBytes(): Long =
        runCatching { musicCache.cacheSpace }.getOrDefault(0L).coerceAtLeast(0L)

    /**
     * R93：设置面板保存后重新读取开关/上限；固定上限时按 key 逐个移除超出部分（与 LRU 淘汰一样在播放中安全），
     * 无上限则保持现有缓存，后续写入由动态驱逐器按「保留系统可用空间」约束。
     */
    override fun refreshMusicCachePolicy(): Long {
        val config = MusicCacheStore.load(appContext)
        MusicCacheRuntime.update(config)
        trimMusicCacheToLimit(config.limitBytes)
        return musicCacheSizeBytes()
    }

    /**
     * R94：设置面板保存后重新读取「播放方式 / 打断与恢复」；正在出声时按新播放方式重算焦点请求，
     * 修改设置本身不会自动恢复已被打断暂停的播放。
     */
    override fun refreshMusicFocusPolicy() {
        val config = MusicFocusStore.load(appContext)
        MusicFocusRuntime.update(config)
        focusController.refresh()
    }

    /** R94：耳机拔出/蓝牙断开由「耳机断开时暂停」设置决定，不再无条件暂停。 */
    override fun onAudioBecomingNoisy() {
        val config = MusicFocusRuntime.config
        if (MusicFocusRules.shouldPauseOnNoisy(config)) {
            MusicLog.i("player", "耳机断开，按设置暂停播放")
            pause()
        } else {
            MusicLog.i("player", "耳机断开，已关闭断开暂停，保持播放")
        }
    }

    /** R94：焦点打断导致的临时暂停（不清空队列、不改用户播放意图；重算焦点时由焦点控制器调用）。 */
    private fun pauseForFocus() {
        exoPlayer.pause()
        persistQueuePositionIfDue(force = true)
        _state.value = _state.value.copy(phase = MusicPlaybackPhase.PAUSED)
        publish()
        commitSession(completed = false)
    }

    /** R94：焦点恢复/其他应用停止后的自动继续；队列为空或已自然播完时不重启。 */
    private fun resumeForFocus() {
        if (exoPlayer.mediaItemCount == 0) return
        if (exoPlayer.playbackState == Player.STATE_ENDED) return
        syncPlayerModeFromPreferences()
        _state.value = _state.value.copy(phase = MusicPlaybackPhase.PREPARING, errorMessage = null)
        exoPlayer.play()
        publish()
    }

    /** R94：按焦点控制器给出的比例降低/恢复播放器音量；睡眠渐弱进行中由睡眠定时器独占音量。 */
    private fun applyFocusDuck(scale: Float) {
        if (MusicSleepTimer.status.value.active) {
            MusicLog.i("player", "睡眠渐弱进行中，暂不应用焦点降低音量")
            return
        }
        runCatching { exoPlayer.volume = scale.coerceIn(0f, 1f) }
    }

    private fun trimMusicCacheToLimit(limitBytes: Long) {
        if (limitBytes <= 0L) return
        runCatching {
            val keys = musicCache.keys.toList()
            var index = 0
            while (musicCache.cacheSpace > limitBytes && index < keys.size) {
                runCatching { musicCache.removeResource(keys[index]) }
                index += 1
            }
        }
    }

    private fun publish() {
        val current = _state.value
        if (current.uri == null) return
        val phase = when {
            current.errorMessage != null -> MusicPlaybackPhase.ERROR
            exoPlayer.playbackState == Player.STATE_BUFFERING -> MusicPlaybackPhase.BUFFERING
            exoPlayer.playbackState == Player.STATE_ENDED -> MusicPlaybackPhase.COMPLETED
            exoPlayer.playbackState == Player.STATE_READY && exoPlayer.isPlaying -> MusicPlaybackPhase.PLAYING
            exoPlayer.playbackState == Player.STATE_READY -> MusicPlaybackPhase.PAUSED
            exoPlayer.playbackState == Player.STATE_IDLE -> MusicPlaybackPhase.IDLE
            else -> MusicPlaybackPhase.PREPARING
        }
        // 读取最新值（先比较再写，避免无意义发布）
        val playing = exoPlayer.isPlaying
        val positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
        val durationMs = exoPlayer.duration.takeIf { it != androidx.media3.common.C.TIME_UNSET }?.coerceAtLeast(0L) ?: 0L
        val bufferedPositionMs = exoPlayer.bufferedPosition.coerceAtLeast(0L)
        val speed = exoPlayer.playbackParameters.speed
        // R98：状态栏歌词通知（独立常驻通知；每 500ms tick 更新，签名不变时由通知器自身跳过）
        val statusUri = current.uri.toString()
        if (statusUri != lastStatusLyricUri) {
            lastStatusLyricUri = statusUri
            scope.launch {
                MusicStatusLyricRuntime.loadForTrack(appContext, statusUri, current.title, current.artist)
            }
        }
        MusicStatusNotifier.update(
            appContext,
            uri = statusUri,
            title = current.title,
            artist = current.artist,
            album = current.album,
            playing = playing,
            positionMs = positionMs,
        )
        // 【性能】值未变化时跳过 StateFlow 发布：暂停/静止时不再每 500ms 发新对象，
        // 避免播放器页/歌词页/迷你条全部无意义重组（positionMs 变化才是进度更新的唯一驱动）
        if (playing == current.isPlaying &&
            positionMs == current.positionMs &&
            durationMs == current.durationMs &&
            bufferedPositionMs == current.bufferedPositionMs &&
            speed == current.speed &&
            phase == current.phase
        ) {
            return
        }
        _state.value = current.copy(
            isPlaying = playing,
            positionMs = positionMs,
            durationMs = durationMs,
            bufferedPositionMs = bufferedPositionMs,
            speed = speed,
            phase = phase,
        )
        // 通知栏同步（节流：仅标题/歌手/播停变化时刷新，位置更新不刷通知）
        val signature = "${current.title}|${current.artist}|$playing"
        if (signature != lastNotifySignature) {
            lastNotifySignature = signature
            notifier.update(exoPlayer, current.title, current.artist, playing)
        }
        // 【系统媒体中心 playbackState 同步】封面/元数据在 postNotification 异步设，
        // 播放状态+进度必须这里实时同步（500ms tick 驱动），否则系统媒体中心状态/进度是死的。
        com.toolbox.allinone.media.MusicPlaybackService.syncPlaybackState(playing, positionMs, durationMs)
    }

    private fun commitSession(completed: Boolean) {
        val current = _state.value
        val uri = current.uri ?: return
        val now = SystemClock.elapsedRealtime()
        val activeDelta = if (activeSession) (now - sessionStartedAtElapsedMs).coerceAtLeast(0L) else 0L
        val durationMs = sessionAccumulatedMs + activeDelta
        activeSession = false
        sessionStartedAtElapsedMs = 0L
        sessionAccumulatedMs = 0L
        if (durationMs <= 1000L) return
        val title = current.title
        scope.launch(Dispatchers.IO) {
            usage.recordPlayback(uri.toString(), title, durationMs, completed)
        }
    }

    private fun nextPlaybackGeneration(): Long {
        playbackGenerationCounter += 1L
        return playbackGenerationCounter
    }

    private fun syncPlayerModeFromPreferences() {
        when (MusicPlaybackPreferences.playMode(appContext)) {
            "single" -> {
                exoPlayer.repeatMode = Player.REPEAT_MODE_ONE
                exoPlayer.shuffleModeEnabled = false
            }
            "shuffle" -> {
                exoPlayer.repeatMode = Player.REPEAT_MODE_ALL
                exoPlayer.shuffleModeEnabled = true
            }
            else -> {
                exoPlayer.repeatMode = Player.REPEAT_MODE_ALL
                exoPlayer.shuffleModeEnabled = false
            }
        }
    }

    // ===== 队列持久化 =====

    private fun saveQueue(
        queue: List<QueueSong>,
        index: Int,
        positionMs: Long = exoPlayer.currentPosition.coerceAtLeast(0L),
    ) {
        val arr = org.json.JSONArray()
        queue.forEach { s ->
            arr.put(
                org.json.JSONObject().apply {
                    put("uri", s.uri)
                    put("title", s.title)
                    put("artist", s.artist)
                    put("album", s.album)
                    put("durationMs", s.durationMs)
                    put("coverUrl", s.coverUrl)
                    put("playbackSource", s.playbackSource)
                    put("playbackQuality", s.playbackQuality)
                    if (s.onlineSongId > 0L) put("onlineSongId", s.onlineSongId)
                }
            )
        }
        prefs.edit()
            .putString(savedQueueKey, arr.toString())
            .putInt("queue_index", index)
            .putLong(savedQueuePositionKey, positionMs.coerceAtLeast(0L))
            .apply()
        lastQueuePositionSavedAtElapsedMs = SystemClock.elapsedRealtime()
    }

    /** Persist only the small moving part periodically; avoid serializing the full queue every 500 ms. */
    private fun persistQueuePositionIfDue(force: Boolean = false) {
        val queue = _state.value.queue
        if (queue.isEmpty() || exoPlayer.mediaItemCount == 0) return
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastQueuePositionSavedAtElapsedMs < QUEUE_POSITION_SAVE_INTERVAL_MS) return
        val index = exoPlayer.currentMediaItemIndex
        if (index !in queue.indices) return
        prefs.edit()
            .putLong(savedQueuePositionKey, exoPlayer.currentPosition.coerceAtLeast(0L))
            .putInt("queue_index", index)
            .apply()
        lastQueuePositionSavedAtElapsedMs = now
    }

    private fun clearSavedQueue() {
        prefs.edit()
            .remove(savedQueueKey)
            .remove("queue_index")
            .remove(savedQueuePositionKey)
            .apply()
        lastQueuePositionSavedAtElapsedMs = 0L
    }

    private fun restoreSavedQueue() {
        val raw = prefs.getString(savedQueueKey, null) ?: return
        runCatching {
            val arr = org.json.JSONArray(raw)
            val rawQueue = (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val uri = o.optString("uri") ?: return@mapNotNull null
                QueueSong(
                    uri = uri,
                    title = o.optString("title", "未命名"),
                    artist = o.optString("artist", ""),
                    album = o.optString("album", ""),
                    durationMs = o.optLong("durationMs", 0L),
                    coverUrl = o.optString("coverUrl", ""),
                    playbackSource = o.optString("playbackSource", ""),
                    playbackQuality = o.optString("playbackQuality", ""),
                    onlineSongId = o.optLong("onlineSongId", 0L),
                )
            }
            val queue = rawQueue.map { com.toolbox.allinone.media.MusicMetadataOverrides.applyTo(appContext, it) }
            if (queue.isEmpty()) return
            val index = prefs.getInt("queue_index", 0).coerceIn(0, queue.size - 1)
            val items = queue.map { MediaItem.fromUri(it.uri) }
            val first = queue[index]
            val persistedPosition = prefs.getLong(savedQueuePositionKey, 0L).coerceAtLeast(0L)
            val restoredPosition = if (first.durationMs > 0L) {
                persistedPosition.coerceAtMost((first.durationMs - 1_000L).coerceAtLeast(0L))
            } else persistedPosition
            val generation = nextPlaybackGeneration()
            _state.value = MediaPlaybackState(
                uri = Uri.parse(first.uri),
                title = first.title,
                artist = first.artist,
                album = first.album,
                coverUrl = first.coverUrl,
                mimeType = "audio/*",
                queue = queue,
                queueIndex = index,
                tagInfo = com.toolbox.allinone.media.MusicMetadataOverrides.mergeTagInfo(
                    appContext, first.uri, com.toolbox.allinone.media.MusicTagInfo()
                ),
                playbackSource = first.playbackSource,
                playbackQuality = first.playbackQuality,
                phase = MusicPlaybackPhase.PAUSED,
                playbackGeneration = generation,
            )
            exoPlayer.setMediaItems(items, index, restoredPosition)
            exoPlayer.setPlaybackParameters(PlaybackParameters(MusicPlaybackPreferences.speed(appContext)))
            // 【省流量】仅 Wi-Fi / 省流策略下，恢复的在线曲目不要立即 prepare：
            // Media3 prepare 会马上对当前 URL 开始拉数据，“仅 Wi-Fi 阻止在线播放”会在启动恢复时被绕过。
            // 本地曲目不受限；不 prepare 只是延后缓冲，用户点播放时自然加载。
            val firstIsOnline = first.uri.startsWith("http://") || first.uri.startsWith("https://")
            if (!firstIsOnline || com.toolbox.allinone.media.MusicNetworkPolicy.canUseOnline(appContext)) {
                exoPlayer.prepare()
            }
            // 恢复队列但不自动播放，避免 App 启动就出声
            exoPlayer.pause()
        }
    }
}
