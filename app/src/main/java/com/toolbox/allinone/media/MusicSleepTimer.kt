package com.toolbox.allinone.media

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.toolbox.allinone.R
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

/** 本机睡眠定时偏好：时长、渐弱时长、结束前提醒；损坏/越界值统一经 [MusicSleep.sanitize] 收敛。 */
object MusicSleepStore {
    private const val PREFS = "qf_music_sleep_v1"
    private const val KEY_DURATION = "duration_minutes"
    private const val KEY_FADE = "fade_seconds"
    private const val KEY_WARN = "warn_minutes"

    fun load(context: Context): MusicSleepConfig {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val defaults = MusicSleepConfig()
        return MusicSleep.sanitize(
            prefs.getInt(KEY_DURATION, defaults.durationMinutes),
            prefs.getInt(KEY_FADE, defaults.fadeSeconds),
            prefs.getInt(KEY_WARN, defaults.warnMinutes),
        )
    }

    fun save(context: Context, config: MusicSleepConfig): MusicSleepConfig {
        val safe = config.sanitized()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_DURATION, safe.durationMinutes)
            .putInt(KEY_FADE, safe.fadeSeconds)
            .putInt(KEY_WARN, safe.warnMinutes)
            .apply()
        return safe
    }
}

/**
 * 全局睡眠定时器（R89 增强）。
 *
 * - 进程级单例：离开播放页/进后台仍计时；暂停/清空队列时由 MediaPlaybackRepository 调用 [cancel]。
 * - 可配置时长、渐弱时长（0 表示不渐弱）、结束前提醒（0 表示不提醒）。
 * - 渐弱从结束前 `fadeSeconds` 秒开始按剩余时间线性降低音量，到点 pause 并恢复音量 1f。
 * - 结束前提醒走本机 StateFlow（播放页即时提示）与既有媒体通知渠道的普通通知（仅在已授予通知权限时）。
 * - 延长/再次开始会重置已提醒标记并移出旧提醒；不新增权限、Service 或依赖。
 */
object MusicSleepTimer {
    private const val WARNING_NOTIFICATION_ID = 1002
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null

    /** 当前结束时间（epoch ms），由 runTimer 动态读取，以便延长时立即生效。 */
    @Volatile
    private var endAtMs: Long = 0L

    /** 最近一次启动时的 applicationContext，用于无需 context 的 cancel 时撤回提醒通知。 */
    @Volatile
    private var appContext: Context? = null

    private val _activeMinutes = MutableStateFlow(0)
    /** 当前定时总分钟数（含延长），0 表示未开启；由播放页底部「定时」按钮显示。 */
    val activeMinutes: StateFlow<Int> = _activeMinutes.asStateFlow()

    private val _status = MutableStateFlow(MusicSleepStatus())
    /** 当前定时状态（是否开启、配置、结束时间、总分钟数、是否已提醒）。 */
    val status: StateFlow<MusicSleepStatus> = _status.asStateFlow()

    private val _warningMinutes = MutableStateFlow<Int?>(null)
    /** 最近一次触发的“结束前提醒”分钟数；非空时播放页给出即时提示，开始/取消/完成时清空。 */
    val warningMinutes: StateFlow<Int?> = _warningMinutes.asStateFlow()

    /** 兼容旧调用：默认 20 秒渐弱、不提醒，无通知上下文。 */
    @Synchronized
    fun start(media: MediaRepository, minutes: Int) {
        start(null, media, MusicSleepConfig(durationMinutes = minutes, fadeSeconds = 20, warnMinutes = 0))
    }

    @Synchronized
    fun start(context: Context?, media: MediaRepository, config: MusicSleepConfig) {
        val safe = config.sanitized()
        stopInternal(media, context)
        val now = System.currentTimeMillis()
        val endAt = MusicSleep.endAtMs(now, safe.durationMinutes)
        endAtMs = endAt
        appContext = context?.applicationContext
        _status.value = MusicSleepStatus(
            active = true,
            config = safe,
            endAtMs = endAt,
            totalMinutes = safe.durationMinutes,
            warned = false,
        )
        _activeMinutes.value = safe.durationMinutes
        media.player.volume = 1f
        job = scope.launch { runTimer(media, context?.applicationContext, safe) }
    }

    /** 「重新定时」：以配置的完整时长从现在重新开始，重置结束时间/总分钟数/已提醒标记。 */
    @Synchronized
    fun restart(context: Context?, media: MediaRepository, config: MusicSleepConfig) {
        start(context, media, config)
    }

    /**
     * 「延长 N 分钟」：仅在定时进行中生效；结束时间与总时长同步后移，重置已提醒标记。
     * @return 是否成功延长（未开启或达到总时长上限时返回 false）。
     */
    @Synchronized
    fun extend(media: MediaRepository?, minutes: Int): Boolean {
        val current = _status.value
        if (!current.active) return false
        val oldEnd = endAtMs
        val (newEnd, newTotal) = MusicSleep.extended(oldEnd, current.totalMinutes, minutes)
        if (newEnd == oldEnd) return false
        endAtMs = newEnd
        _status.value = current.copy(endAtMs = newEnd, totalMinutes = newTotal, warned = false)
        _activeMinutes.value = newTotal
        _warningMinutes.value = null
        cancelWarning(appContext)
        return true
    }

    @Synchronized
    fun cancel(media: MediaRepository?) {
        stopInternal(media)
    }

    private fun stopInternal(media: MediaRepository?, context: Context? = null) {
        job?.cancel()
        job = null
        runCatching { media?.player?.volume = 1f }
        val previous = _status.value
        val notifyContext = context?.applicationContext ?: appContext
        cancelWarning(notifyContext)
        _activeMinutes.value = 0
        _warningMinutes.value = null
        _status.value = MusicSleepStatus(active = false, config = previous.config)
        endAtMs = 0L
        appContext = context?.applicationContext
    }

    private suspend fun runTimer(media: MediaRepository, context: Context?, config: MusicSleepConfig) {
        val fadeMs = MusicSleep.effectiveFadeMs(config.fadeSeconds, config.durationMinutes)
        while (true) {
            val now = System.currentTimeMillis()
            val remaining = MusicSleep.remainingMs(endAtMs, now)
            if (remaining <= 0L) break

            val current = _status.value
            if (MusicSleep.shouldWarn(remaining, config.warnMinutes, current.warned)) {
                _status.value = current.copy(warned = true)
                _warningMinutes.value = config.warnMinutes
                postWarning(context, config.warnMinutes)
            }

            if (fadeMs > 0L) {
                val fadeStartAt = endAtMs - fadeMs
                val volume = if (now < fadeStartAt) 1f else MusicSleep.fadeVolume(remaining, fadeMs)
                runCatching { media.player.volume = volume }
            } else {
                runCatching { media.player.volume = 1f }
            }
            delay(MusicSleep.tickDelayMs(remaining, fadeMs))
        }
        runCatching { media.pause() }
        runCatching { media.player.volume = 1f }
        cancelWarning(context)
        _activeMinutes.value = 0
        _warningMinutes.value = null
        _status.value = MusicSleepStatus(active = false, config = config)
        endAtMs = 0L
        appContext = null
        job = null
    }

    private fun postWarning(context: Context?, minutes: Int) {
        val ctx = context?.applicationContext ?: return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        runCatching {
            MusicPlaybackService.ensureChannel(ctx)
            val manager = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (manager != null) {
                val launchIntent = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
                val contentIntent = launchIntent?.let {
                    PendingIntent.getActivity(
                        ctx,
                        WARNING_NOTIFICATION_ID,
                        it,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                }
                val builder = NotificationCompat.Builder(ctx, MusicSleepText.WARN_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_notify_music)
                    .setContentTitle(MusicSleepText.WARN_NOTIFICATION_TITLE)
                    .setContentText(MusicSleepText.warning(minutes))
                    .setAutoCancel(true)
                    .setOnlyAlertOnce(true)
                if (contentIntent != null) builder.setContentIntent(contentIntent)
                manager.notify(WARNING_NOTIFICATION_ID, builder.build())
            }
        }
    }

    private fun cancelWarning(context: Context?) {
        val ctx = context?.applicationContext ?: return
        runCatching {
            val manager = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.cancel(WARNING_NOTIFICATION_ID)
        }
    }
}