package com.toolbox.allinone.media

import android.content.Context
import com.toolbox.allinone.domain.MediaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong

/**
 * 在线音乐唯一播放编排入口：负责取链、过期请求隔离、建立队列和启动预取。
 * UI 只负责展示/导航，避免发现页、收藏页、歌单页各自实现一套播放逻辑。
 */
class MusicPlaybackController(
    context: Context,
    private val media: MediaRepository,
) {
    private val appContext = context.applicationContext

    /**
     * 过期请求隔离令牌。
     * 【整改】必须跨实例共享：本类在发现页 / 云音乐 / 在线歌单页各自 `remember { MusicPlaybackController(...) }`
     * 一个实例，原先每个实例各持独立 AtomicLong —— 「发现页点 A → 切到歌单页点 B」时，
     * A 的慢回调只比对自己的 token，不知道 B 已经把播放换掉了，仍会 setQueue() 覆盖 B 的队列，
     * token 要防的竞态在跨页场景完全失效。改为 companion 共享同一序列后，
     * 任何页面发起新播放都会作废其它页面的在途请求。
     */
    private val requestToken: AtomicLong get() = SharedRequestToken

    data class StartResult(
        val url: String,
        val source: String,
        val quality: String,
    )

    suspend fun startSong(
        song: OnlineSong,
        list: List<OnlineSong>,
        preferredSource: String = MusicPlaybackPreferences.sourceName(appContext),
    ): StartResult? = withContext(Dispatchers.IO) {
        if (!MusicNetworkPolicy.canUseOnline(appContext)) return@withContext null
        // 先记住元信息：后续切平台/恢复取链时，网易云目录歌曲也能用歌名+歌手跨平台搜索。
        MusicApiClient.rememberOnlineSong(appContext, song)
        val token = requestToken.incrementAndGet()
        val qualityName = MusicPlaybackPreferences.qualityName(appContext)
        val br = MusicPlaybackPreferences.effectiveBr(appContext, qualityName)
        val cached = MusicUrlCache.get(appContext, song.id, br, preferredSource)
        val resolved = if (cached != null) {
            MusicApiClient.UrlResolution(cached.url, cached.source, cached.quality)
        } else {
            MusicApiClient.resolveUrlAnySource(song.id, br, preferredSource)
        } ?: return@withContext null

        // 用户快速连续点击歌曲时，旧请求即使晚返回，也不得覆盖新播放。
        if (requestToken.get() != token) return@withContext null

        MusicApiClient.rememberUrlSongId(appContext, resolved.url, song.id)
        val queue = listOf(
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
        )
        val requestedLabel = MusicPlaybackPreferences.qualityLabelForBr(br)
        val actualLabel = MusicPlaybackPreferences.qualityLabelForBr(MusicPlaybackPreferences.brFor(resolved.quality))
        val fallbackReason = if (qualityName != MusicPlaybackPreferences.AUTO && requestedLabel != actualLabel) {
            "请求 $requestedLabel，实际 $actualLabel：该音源未提供更高音质"
        } else ""
        val sameSongNote = if (song.platformTag.contains("咪咕") && !resolved.source.contains("咪咕")) {
            "咪咕目录 · 同曲匹配 · "
        } else ""
        val sourceLinkNote = sameSongNote +
            (if (cached != null) "缓存命中 · 上次解析结果" else "实时解析 · 已探测候选链接") +
            " · " + linkExpiryNote(resolved.url)
        val applied = withContext(Dispatchers.Main.immediate) {
            if (requestToken.get() != token) false
            else {
                media.setQueue(
                    queue, 0, resolved.source, resolved.quality,
                    requestedQuality = requestedLabel,
                    qualityFallbackReason = fallbackReason,
                    sourceLinkNote = sourceLinkNote,
                )
                media.play()
                true
            }
        }
        if (!applied) return@withContext null

        // 先注册原始在线列表，再启动后台补链。这样用户在“下一首”补链窗口内点击，
        // 不会因为 Media3 当前只有 1 项而变成无操作。
        MusicOnlineQueueCoordinator.register(list, song.id)
        MusicQueuePrefetcher.prefetchRemaining(
            context = appContext,
            media = media,
            songs = list,
            currentSongId = song.id,
        )
        StartResult(resolved.url, resolved.source, resolved.quality)
    }

    private fun linkExpiryNote(url: String): String {
        val uri = runCatching { android.net.Uri.parse(url) }.getOrNull() ?: return "音源未返回有效期"
        val raw = listOf("expires", "expire", "expiry", "deadline", "e")
            .mapNotNull { key -> uri.getQueryParameter(key)?.toLongOrNull() }
            .firstOrNull { it > 0L } ?: return "音源未返回有效期"
        val epochMs = if (raw > 1_000_000_000_000L) raw else raw * 1000L
        if (epochMs <= System.currentTimeMillis()) return "链接参数显示已过期"
        val format = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
        return "链接约 ${format.format(java.util.Date(epochMs))} 过期"
    }

    fun cancelPending() {
        requestToken.incrementAndGet()
    }

    private companion object {
        /** 跨实例共享的请求序列号（全工程只需一份） */
        val SharedRequestToken = AtomicLong(0L)
    }
}
