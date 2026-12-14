package com.toolbox.allinone.media

import com.toolbox.allinone.domain.MediaRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 全局睡眠定时器。
 *
 * 之前的定时关闭状态放在 MediaPlayerScreen 内部，用户返回列表/进后台后 Composable 销毁，
 * 计时协程随之取消，等于定时器只对“停在播放页”有效。这里改成进程级单例：
 * - 与页面生命周期解耦，退出播放页仍然计时；
 * - 最后 20 秒把 ExoPlayer 音量渐弱到 0，再暂停，避免半夜突然静音；
 * - 取消/到点都把播放器音量恢复为 1，不影响下一次播放。
 */
object MusicSleepTimer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null

    private val _activeMinutes = MutableStateFlow(0)
    /** 0 表示未开启；大于 0 表示当前定时总分钟数。 */
    val activeMinutes: StateFlow<Int> = _activeMinutes.asStateFlow()

    @Synchronized
    fun start(media: MediaRepository, minutes: Int) {
        stopInternal(media)
        val safeMinutes = minutes.coerceIn(1, 240)
        _activeMinutes.value = safeMinutes
        media.player.volume = 1f
        job = scope.launch {
            val totalMs = safeMinutes * 60_000L
            // 最后 20 秒渐弱；短定时（<1 分钟不支持）也不会出现负值。
            val fadeMs = minOf(20_000L, (totalMs / 4).coerceAtLeast(4_000L))
            delay((totalMs - fadeMs).coerceAtLeast(0L))

            val steps = (fadeMs / 500L).toInt().coerceAtLeast(1)
            repeat(steps) { index ->
                media.player.volume = (1f - (index + 1f) / steps).coerceIn(0f, 1f)
                delay(fadeMs / steps)
            }
            media.pause()
            media.player.volume = 1f
            _activeMinutes.value = 0
            job = null
        }
    }

    @Synchronized
    fun cancel(media: MediaRepository?) {
        stopInternal(media)
    }

    private fun stopInternal(media: MediaRepository?) {
        job?.cancel()
        job = null
        media?.player?.volume = 1f
        _activeMinutes.value = 0
    }
}
