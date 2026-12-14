package com.toolbox.allinone.media

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

/**
 * 音乐请求去重层：同一首歌/音质/音源在短时间内只允许一个真实取链任务。
 * 页面、MiniPlayer、预取器同时请求时共享同一个 Deferred，避免重复访问第三方源。
 */
object MusicRequestCoordinator {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlight = ConcurrentHashMap<String, Deferred<MusicApiClient.UrlResolution?>>()

    /**
     * 去重任务自身硬上限：调用方被外层总闸取消后，残留 block 不会无限期占坑/偷跑流量，
     * 到点自动取消。取链正常耗时远低于此值，只作为失控兜底。
     */
    private const val REQUEST_TTL_MS = 30_000L

    suspend fun resolveUrl(
        songId: Long,
        br: Int,
        source: String,
        requestMode: String = "normal",
        block: suspend () -> MusicApiClient.UrlResolution?,
    ): MusicApiClient.UrlResolution? {
        val normalizedSource = source.trim().ifBlank { MusicPlaybackPreferences.AUTO }
        val normalizedMode = requestMode.trim().ifBlank { "normal" }
        // 强制切源/刷新不能 join 普通缓存请求，否则 bypassCache 会被旧结果悄悄绕过。
        val key = "$songId|$br|$normalizedSource|$normalizedMode"
        val existing = inFlight[key]
        if (existing != null) {
            MusicLog.d("play", "requestCoordinator join song=$songId br=$br source=$normalizedSource mode=$normalizedMode active=${inFlight.size}")
            return awaitQuietly(existing)
        }

        // 先以 LAZY 方式创建并放入 map，再挂完成回调并启动，避免“任务瞬间完成早于 put”
        // 留下永久完成项。共享任务的生命周期独立于任意一个页面等待者：页面取消只取消 await，
        // 不应把仍在运行的 Deferred 从 map 移除，否则下一个页面会重复发起相同请求。
        val created = scope.async(start = CoroutineStart.LAZY) {
            withTimeoutOrNull(REQUEST_TTL_MS) { block() }
        }
        val previous = inFlight.putIfAbsent(key, created)
        if (previous != null) {
            // 竞态：别的调用方先注册了同键任务，取消自己这份，复用它的结果。
            created.cancel()
            return awaitQuietly(previous)
        }
        MusicLog.d("play", "requestCoordinator start song=$songId br=$br source=$normalizedSource mode=$normalizedMode active=${inFlight.size}")
        created.invokeOnCompletion {
            // 按 key + Deferred 实例原子移除，避免旧任务结束时删掉同 key 的新任务。
            inFlight.remove(key, created)
        }
        created.start()
        return awaitQuietly(created)
    }

    /**
     * 等待共享任务：block 自身异常吞掉返回 null（交给上层走回退链），
     * 但取消必须向上传播——用 runCatching 一把梭会吞 CancellationException，破坏结构化并发。
     */
    private suspend fun awaitQuietly(deferred: Deferred<MusicApiClient.UrlResolution?>): MusicApiClient.UrlResolution? =
        try {
            deferred.await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            null
        }

    fun clear() {
        inFlight.values.forEach { it.cancel() }
        inFlight.clear()
    }
}
