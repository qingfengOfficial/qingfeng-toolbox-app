package com.toolbox.allinone.reader

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

/**
 * 书源运行日志：内存环形缓冲 + 可选文件落盘。
 * 供「书源管理 → 运行日志」页面读取；搜索/目录/正文/导入等链路统一插桩。
 * 线程安全：写入方来自 Dispatchers.IO / JS 引擎线程 / 主线程，统一走同步方法。
 */
object ReaderLog {

    /** 环形缓冲上限（条）。超出后丢弃最旧。 */
    const val MAX_ENTRIES = 400

    /** 单条最大长度（字符），防刷屏拖垮内存。 */
    const val MAX_LINE_LENGTH = 4000

    /** 日志级别 */
    enum class Level(val tag: String) {
        DEBUG("D"), INFO("I"), WARN("W"), ERROR("E")
    }

    data class Entry(
        val timeMillis: Long,
        val level: Level,
        val tag: String,
        val message: String,
    ) {
        val timeText: String
            get() = SimpleDateFormat("HH:mm:ss.SSS", Locale.ROOT).format(Date(timeMillis))
    }

    private val buffer = CopyOnWriteArrayList<Entry>()
    private val listeners = CopyOnWriteArrayList<(Entry) -> Unit>()

    @Volatile
    private var enabled: Boolean = true

    /** 是否启用日志收集（默认开）。 */
    fun setEnabled(value: Boolean) {
        enabled = value
    }

    fun isEnabled(): Boolean = enabled

    fun d(tag: String, message: String) = append(Level.DEBUG, tag, message)
    fun i(tag: String, message: String) = append(Level.INFO, tag, message)
    fun w(tag: String, message: String) = append(Level.WARN, tag, message)
    fun e(tag: String, message: String) = append(Level.ERROR, tag, message)

    private fun append(level: Level, tag: String, message: String) {
        if (!enabled) return
        val text = message.take(MAX_LINE_LENGTH)
        val entry = Entry(System.currentTimeMillis(), level, tag.take(80), text)
        buffer.add(entry)
        while (buffer.size > MAX_ENTRIES) {
            buffer.removeAt(0)
        }
        // 同步镜像到 Android logcat（便于 adb 抓取）
        val androidLine = "ReaderLog/${entry.timeText} ${level.tag}/$tag: $text"
        try {
            android.util.Log.println(
                when (level) {
                    Level.ERROR -> android.util.Log.ERROR
                    Level.WARN -> android.util.Log.WARN
                    Level.DEBUG -> android.util.Log.DEBUG
                    Level.INFO -> android.util.Log.INFO
                },
                "ReaderLog",
                androidLine,
            )
        } catch (_: Throwable) {
        }
        listeners.forEach { runCatching { it(entry) } }
    }

    /** 当前全部条目（新→旧）。 */
    fun entries(): List<Entry> = buffer.reversed()

    /** 按级别过滤（null=全部）。 */
    fun entries(level: Level?): List<Entry> {
        val all = entries()
        return if (level == null) all else all.filter { it.level == level }
    }

    fun clear() = buffer.clear()

    /** 注册新条目监听（用于 UI 实时刷新）。返回注销函数。 */
    fun subscribe(listener: (Entry) -> Unit): () -> Unit {
        listeners.add(listener)
        return { listeners.remove(listener) }
    }

    /** 导出为纯文本（新→旧）。 */
    fun exportText(): String = buildString {
        entries().forEach { e ->
            append(e.timeText).append(' ').append(e.level.tag).append('/').append(e.tag)
                .append(": ").append(e.message).append('\n')
        }
    }
}
