package com.toolbox.allinone.media

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * R89 睡眠定时增强：1.1.5 music_sleep_* 文案、配置边界与纯时间/音量计算。
 *
 * 本文件只包含纯 Kotlin 模型与计算，不引用 Android API、不联网，便于静态镜像核对。
 * 实际计时协程与通知由 [MusicSleepTimer] 负责，偏好持久化由 [MusicSleepStore] 负责。
 */
object MusicSleepText {
    const val CANCEL = "取消定时"
    const val DURATION = "时长"
    const val ENDS_AT = "%1\$s 停止播放"
    const val EXTEND = "延长 %1\$d 分钟"
    const val FADE = "渐弱停止"
    const val FADE_DESC = "结束前逐渐降低音量"
    const val FADE_LENGTH = "渐弱时长"
    const val RESTART = "重新定时"
    const val START = "开始定时"
    const val TITLE = "睡眠定时"
    const val WARN = "结束前提醒"
    const val WARN_OFF = "不提醒"
    const val WARN_OFF_SHORT = "关"

    /** 清风自有补充文案（不属于 1.1.5 的 music_sleep_* 键）。 */
    const val WARN_MESSAGE = "睡眠定时将在 %1\$d 分钟后结束播放"
    const val MORE = "渐弱与提醒设置"
    const val MINUTE_SUFFIX = "分钟"
    const val SECOND_SUFFIX = "秒"
    const val WARN_CHANNEL_ID = "media_playback"
    const val WARN_CHANNEL_NAME = "音乐播放"
    const val WARN_NOTIFICATION_TITLE = "睡眠定时"

    fun endsAt(clock: String): String = String.format(Locale.ROOT, ENDS_AT, clock)
    fun extend(minutes: Int): String = String.format(Locale.ROOT, EXTEND, minutes)
    fun warning(minutes: Int): String = String.format(Locale.ROOT, WARN_MESSAGE, minutes)
}

/** 睡眠定时配置；由 [sanitized] 统一收敛非法/越界输入。 */
data class MusicSleepConfig(
    val durationMinutes: Int = 30,
    val fadeSeconds: Int = 20,
    val warnMinutes: Int = 1,
) {
    fun sanitized(): MusicSleepConfig = MusicSleep.sanitize(durationMinutes, fadeSeconds, warnMinutes)
}

/** 定时器运行状态快照；UI 与测试只读此结构。 */
data class MusicSleepStatus(
    val active: Boolean = false,
    val config: MusicSleepConfig = MusicSleepConfig(),
    val endAtMs: Long = 0L,
    val totalMinutes: Int = config.durationMinutes,
    val warned: Boolean = false,
)

object MusicSleep {
    const val MIN_DURATION_MINUTES = 1
    const val MAX_DURATION_MINUTES = 240
    const val MAX_TOTAL_MINUTES = 1_440
    const val MAX_FADE_SECONDS = 120
    const val MAX_WARN_MINUTES = 60

    val DURATION_OPTIONS = listOf(10, 20, 30, 45, 60, 90)
    val FADE_OPTIONS = listOf(0, 10, 20, 30, 60)
    val WARN_OPTIONS = listOf(0, 1, 3, 5)
    val EXTEND_OPTIONS = listOf(5, 10, 20, 30)

    private val CLOCK_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun sanitize(durationMinutes: Int, fadeSeconds: Int, warnMinutes: Int): MusicSleepConfig {
        val safeDuration = durationMinutes.coerceIn(MIN_DURATION_MINUTES, MAX_DURATION_MINUTES)
        val safeFade = fadeSeconds.coerceIn(0, MAX_FADE_SECONDS).coerceAtMost(safeDuration * 60)
        val safeWarn = warnMinutes.coerceIn(0, MAX_WARN_MINUTES).coerceAtMost(safeDuration)
        return MusicSleepConfig(safeDuration, safeFade, safeWarn)
    }

    fun endAtMs(startAtMs: Long, durationMinutes: Int): Long =
        startAtMs + durationMinutes.coerceIn(MIN_DURATION_MINUTES, MAX_DURATION_MINUTES) * 60_000L

    fun remainingMs(endAtMs: Long, nowMs: Long): Long = (endAtMs - nowMs).coerceAtLeast(0L)

    /** 返回 (新的结束时间, 新的总分钟数)；总时长封顶 [MAX_TOTAL_MINUTES]，非正分钟与已达上限时不变。 */
    fun extended(endAtMs: Long, totalMinutes: Int, minutes: Int): Pair<Long, Int> {
        val oldTotal = totalMinutes.coerceIn(MIN_DURATION_MINUTES, MAX_TOTAL_MINUTES)
        if (minutes <= 0) return endAtMs to oldTotal
        val added = minutes.coerceAtMost(MAX_DURATION_MINUTES).coerceAtMost(MAX_TOTAL_MINUTES - oldTotal)
        return (endAtMs + added * 60_000L) to (oldTotal + added)
    }

    fun effectiveFadeMs(fadeSeconds: Int, durationMinutes: Int): Long {
        val totalMs = durationMinutes.coerceIn(MIN_DURATION_MINUTES, MAX_DURATION_MINUTES) * 60_000L
        val fadeMs = fadeSeconds.coerceIn(0, MAX_FADE_SECONDS) * 1_000L
        return minOf(fadeMs, totalMs)
    }

    fun shouldWarn(remainingMs: Long, warnMinutes: Int, alreadyWarned: Boolean): Boolean =
        !alreadyWarned && warnMinutes > 0 && remainingMs > 0L && remainingMs <= warnMinutes * 60_000L

    /** 渐弱阶段按剩余时间/渐弱时长计算线性音量；未开启渐弱保持 1f。 */
    fun fadeVolume(remainingMs: Long, fadeMs: Long): Float {
        if (fadeMs <= 0L) return 1f
        return (remainingMs.coerceAtLeast(0L).toFloat() / fadeMs.toFloat()).coerceIn(0f, 1f)
    }

    /** 进入渐弱窗口后 100ms 采样一次音量；倒计时阶段最多 1s 醒来一次。 */
    fun tickDelayMs(remainingMs: Long, fadeMs: Long): Long {
        val fadeWindow = fadeMs > 0L && remainingMs <= fadeMs
        val cap = if (fadeWindow) 100L else 1_000L
        return minOf(remainingMs, cap).coerceAtLeast(1L)
    }

    fun formatClock(endAtMs: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        CLOCK_FORMAT.format(Instant.ofEpochMilli(endAtMs).atZone(zone))

    fun endAtLabel(endAtMs: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        MusicSleepText.endsAt(formatClock(endAtMs, zone))

    fun durationLabel(minutes: Int): String = "${minutes} ${MusicSleepText.MINUTE_SUFFIX}"

    fun fadeLabel(seconds: Int): String =
        if (seconds <= 0) MusicSleepText.WARN_OFF_SHORT else "$seconds ${MusicSleepText.SECOND_SUFFIX}"

    fun warnLabel(minutes: Int): String =
        if (minutes <= 0) MusicSleepText.WARN_OFF else "$minutes ${MusicSleepText.MINUTE_SUFFIX}"

    fun warnLabelShort(minutes: Int): String =
        if (minutes <= 0) MusicSleepText.WARN_OFF_SHORT else "$minutes ${MusicSleepText.MINUTE_SUFFIX}"
}