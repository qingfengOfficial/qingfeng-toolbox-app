package com.toolbox.allinone.media

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * R95：收听提醒（music_reminder_*）纯模型。
 *
 * 18 条中文文案与参考 1.1.5 的 `music_reminder_*` 语义一一对应，仅依赖 Kotlin/JVM 标准库，
 * 不引用 Android API，便于静态核对与镜像测试。AlarmManager 调度、通知与界面分别在
 * [MusicReminderStore] / [MusicReminderReceiver] / [MusicReminderSheet] 中完成。
 */
object MusicReminderText {
    const val CANCEL = "取消提醒"
    const val CANCELLED = "已取消收听提醒"
    const val DAILY = "每天"
    const val DATE = "日期"
    const val LEAD = "提前通知"
    const val NEXT = "下次提醒 %1\$s %2\$s"
    const val ON_TIME = "准时"
    const val ONCE = "仅一次"
    const val PAST = "所选时间已过"
    const val PREVIEW = "将于 %1\$s %2\$s 提醒"
    const val REPEAT = "重复"
    const val REPEATING = "%1\$s，重复"
    const val SAVE = "保存提醒"
    const val SAVED = "已设置收听提醒"
    const val TIME = "时间"
    const val TITLE = "收听提醒"
    const val WEEKDAYS = "工作日"
    const val WEEKENDS = "周末"

    // 以下为清风自有文案（不属于参考 18 条）。
    const val LEAD_EARLY = "提前 %1\$d 分钟"
    const val NOTIFY_TEXT = "现在收听「%1\$s」"
    const val SAVE_FAILED = "保存提醒失败，请重试"
    const val LIST_EMPTY = "暂无收听提醒"
    const val CLOSE = "关闭"
    const val OPEN_PLAYLIST = "打开歌单"
    const val EXPIRED = "已过期"
}

/** 提醒重复方式；days 使用 1=周一..7=周日。 */
enum class MusicReminderRepeat(val days: List<Int>) {
    ONCE(emptyList()),
    DAILY(listOf(1, 2, 3, 4, 5, 6, 7)),
    WEEKDAYS(listOf(1, 2, 3, 4, 5)),
    WEEKENDS(listOf(6, 7)),
}

data class MusicReminder(
    val id: String,
    val playlistId: String = "",
    val title: String = "",
    val hour: Int = 8,
    val minute: Int = 0,
    val repeat: MusicReminderRepeat = MusicReminderRepeat.ONCE,
    /** 仅一次时使用的本地日期（LocalDate.toEpochDay）。 */
    val dateEpochDay: Long = 0L,
    /** 提前通知分钟数，0 表示准时。 */
    val leadMinutes: Int = 0,
    val enabled: Boolean = true,
    val createdAt: Long = 0L,
    /** 最近一次计算出的触发时间；0 表示尚未安排或已过期。 */
    val triggerAt: Long = 0L,
)

object MusicReminderRules {
    const val HOUR_MIN = 0
    const val HOUR_MAX = 23
    const val MINUTE_MIN = 0
    const val MINUTE_MAX = 59
    const val LEAD_MIN_MINUTES = 0
    const val LEAD_MAX_MINUTES = 60
    val LEAD_PRESETS: List<Int> = listOf(0, 5, 15, 30)
    val REPEAT_OPTIONS: List<MusicReminderRepeat> = listOf(
        MusicReminderRepeat.ONCE,
        MusicReminderRepeat.DAILY,
        MusicReminderRepeat.WEEKDAYS,
        MusicReminderRepeat.WEEKENDS,
    )

    fun idForPlaylist(playlistId: String): String {
        val cleaned = playlistId.trim().ifBlank { "default" }
        return "rem_$cleaned"
    }

    fun sanitizeLeadMinutes(minutes: Int): Int = minutes.coerceIn(LEAD_MIN_MINUTES, LEAD_MAX_MINUTES)

    fun sanitize(reminder: MusicReminder): MusicReminder = reminder.copy(
        title = reminder.title.trim().ifBlank { "歌单" },
        hour = reminder.hour.coerceIn(HOUR_MIN, HOUR_MAX),
        minute = reminder.minute.coerceIn(MINUTE_MIN, MINUTE_MAX),
        leadMinutes = sanitizeLeadMinutes(reminder.leadMinutes),
        playlistId = reminder.playlistId.trim(),
    )

    fun repeatLabel(repeat: MusicReminderRepeat): String = when (repeat) {
        MusicReminderRepeat.ONCE -> MusicReminderText.ONCE
        MusicReminderRepeat.DAILY -> MusicReminderText.DAILY
        MusicReminderRepeat.WEEKDAYS -> MusicReminderText.WEEKDAYS
        MusicReminderRepeat.WEEKENDS -> MusicReminderText.WEEKENDS
    }

    fun repeatOptions(): List<MusicReminderRepeat> = REPEAT_OPTIONS

    fun leadLabel(minutes: Int): String {
        val normalized = sanitizeLeadMinutes(minutes)
        return if (normalized == 0) {
            MusicReminderText.ON_TIME
        } else {
            MusicReminderText.LEAD_EARLY.replace("%1\$d", normalized.toString())
        }
    }

    fun timeText(hour: Int, minute: Int): String = String.format(
        Locale.ROOT,
        "%02d:%02d",
        hour.coerceIn(HOUR_MIN, HOUR_MAX),
        minute.coerceIn(MINUTE_MIN, MINUTE_MAX),
    )

    fun dateLabel(epochDay: Long): String =
        DateTimeFormatter.ofPattern("M月d日", Locale.CHINA)
            .format(LocalDate.ofEpochDay(epochDay))

    fun dateTimeLabel(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val local = Instant.ofEpochMilli(millis).atZone(zone)
        return "${local.monthValue}月${local.dayOfMonth}日"
    }

    fun clockLabel(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
            .format(Instant.ofEpochMilli(millis).atZone(zone))

    /**
     * 计算下一次触发时间（毫秒时间戳），已过期或无法安排返回 null。
     * 仅一次：指定日期的时刻减去提前分钟数；重复：从今天起最多 8 天内找到首个未来触发点。
     */
    fun nextTriggerMillis(
        reminder: MusicReminder,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long? {
        val normalized = sanitize(reminder)
        val leadMs = normalized.leadMinutes * 60_000L
        if (normalized.repeat == MusicReminderRepeat.ONCE) {
            if (normalized.dateEpochDay <= 0L) return null
            val event = LocalDate.ofEpochDay(normalized.dateEpochDay)
                .atTime(normalized.hour, normalized.minute)
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
            val trigger = event - leadMs
            return trigger.takeIf { it > nowMillis }
        }
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        for (offset in 0..8) {
            val date = today.plusDays(offset.toLong())
            if (date.dayOfWeek.value !in normalized.repeat.days) continue
            val event = date.atTime(normalized.hour, normalized.minute)
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
            val trigger = event - leadMs
            if (trigger > nowMillis) return trigger
        }
        return null
    }

    fun isPast(reminder: MusicReminder, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean =
        nextTriggerMillis(reminder, nowMillis, zone) == null

    fun previewText(
        reminder: MusicReminder,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        val trigger = nextTriggerMillis(reminder, nowMillis, zone) ?: return MusicReminderText.PAST
        val datePart = if (reminder.repeat == MusicReminderRepeat.ONCE) {
            dateTimeLabel(trigger, zone)
        } else {
            repeatLabel(reminder.repeat)
        }
        return MusicReminderText.PREVIEW
            .replace("%1\$s", datePart)
            .replace("%2\$s", clockLabel(trigger, zone))
    }

    fun nextText(
        reminder: MusicReminder,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        val trigger = nextTriggerMillis(reminder, nowMillis, zone) ?: return MusicReminderText.PAST
        val datePart = if (reminder.repeat == MusicReminderRepeat.ONCE) {
            dateTimeLabel(trigger, zone)
        } else {
            repeatLabel(reminder.repeat)
        }
        return MusicReminderText.NEXT
            .replace("%1\$s", datePart)
            .replace("%2\$s", clockLabel(trigger, zone))
    }

    fun repeatingText(repeat: MusicReminderRepeat): String =
        if (repeat == MusicReminderRepeat.ONCE) {
            ""
        } else {
            MusicReminderText.REPEATING.replace("%1\$s", repeatLabel(repeat))
        }

    fun notificationText(title: String): String =
        MusicReminderText.NOTIFY_TEXT.replace("%1\$s", title.trim().ifBlank { "歌单" })

    fun triggerAtText(
        reminder: MusicReminder,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        val trigger = nextTriggerMillis(reminder, nowMillis, zone) ?: return MusicReminderText.EXPIRED
        return "${dateTimeLabel(trigger, zone)} ${clockLabel(trigger, zone)}"
    }
}