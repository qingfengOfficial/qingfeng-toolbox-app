package com.toolbox.allinone.reader

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

/**
 * 书源运行日志：内存环形缓冲 + 应用私有目录文件落盘。
 * 供「阅读设置 → 运行日志」页面读取；搜索/目录/正文/导入等链路统一插桩。
 * 线程安全：写入方来自 Dispatchers.IO / JS 引擎线程 / 主线程，统一走同步方法。
 */
object ReaderLog {

    /** 环形缓冲上限（条）。超出后丢弃最旧。 */
    const val MAX_ENTRIES = 400

    /** 单条最大长度（字符），防刷屏拖垮内存。 */
    const val MAX_LINE_LENGTH = 4000

    private const val PREFS = "reader_log_prefs"
    private const val KEY_ENABLED = "enabled"
    private const val LOG_DIR = "reader-log"
    private const val LOG_FILE = "reader.log"
    private const val MAX_FILE_BYTES = 512L * 1024L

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

        val dateTimeText: String
            get() = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.ROOT).format(Date(timeMillis))

        fun lineText(): String = "$dateTimeText ${level.tag}/$tag: $message"
    }

    private val buffer = CopyOnWriteArrayList<Entry>()
    private val listeners = CopyOnWriteArrayList<(Entry) -> Unit>()
    private val fileLock = Any()

    @Volatile
    private var enabled: Boolean = true

    @Volatile
    private var appContext: Context? = null

    /** 应用启动时调用：恢复开关并把上次会话的持久化日志回填到内存环形缓冲。 */
    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        enabled = runCatching {
            app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, true)
        }.getOrDefault(true)
        loadPersisted(app)
    }

    /** 是否启用日志收集（默认开，可在阅读设置中关闭）。 */
    fun setEnabled(value: Boolean) {
        enabled = value
        appContext?.let { app ->
            runCatching {
                app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLED, value).apply()
            }
        }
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
        persist(entry)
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

    /** 级别 + 关键词（匹配标签 tag 或消息正文，忽略大小写）。 */
    fun entries(level: Level?, query: String): List<Entry> {
        val q = query.trim()
        if (q.isBlank()) return entries(level)
        return entries().filter { e ->
            (level == null || e.level == level) &&
                (e.tag.contains(q, ignoreCase = true) || e.message.contains(q, ignoreCase = true))
        }
    }

    fun counts(): Map<Level, Int> = Level.values().associateWith { level -> buffer.count { it.level == level } }

    fun summary(): String {
        val c = counts()
        return "${buffer.size} 条 · 错误 ${c[Level.ERROR] ?: 0} · 警告 ${c[Level.WARN] ?: 0}"
    }

    fun clear() {
        buffer.clear()
        synchronized(fileLock) {
            runCatching { appContext?.let { logFile(it).takeIf { file -> file.exists() }?.delete() } }
        }
    }

    /** 注册新条目监听（用于 UI 实时刷新）。返回注销函数。 */
    fun subscribe(listener: (Entry) -> Unit): () -> Unit {
        listeners.add(listener)
        return { listeners.remove(listener) }
    }

    /** 导出为纯文本（新→旧）。 */
    fun exportText(): String = buildString {
        entries().forEach { e -> append(e.lineText()).append('\n') }
    }

    private fun logFile(context: Context): File = File(File(context.filesDir, LOG_DIR), LOG_FILE)

    private fun encodeLine(entry: Entry): String =
        "${entry.timeMillis}\t${entry.level.name}\t${entry.tag}\t${entry.message.replace("\r", "").replace("\n", "\\n")}"

    private fun decodeLine(line: String): Entry? {
        val parts = line.split('\t', limit = 4)
        if (parts.size < 4) return null
        val millis = parts[0].toLongOrNull() ?: return null
        val level = runCatching { Level.valueOf(parts[1]) }.getOrNull() ?: return null
        return Entry(millis, level, parts[2], parts[3].replace("\\n", "\n"))
    }

    private fun loadPersisted(context: Context) {
        synchronized(fileLock) {
            runCatching {
                val file = logFile(context)
                if (!file.isFile || file.length() <= 0L) return
                val lines = file.readLines(Charsets.UTF_8).takeLast(MAX_ENTRIES)
                val restored = lines.mapNotNull(::decodeLine).sortedBy { it.timeMillis }
                restored.forEach { entry -> buffer.add(entry) }
                while (buffer.size > MAX_ENTRIES) buffer.removeAt(0)
            }
        }
    }

    private fun persist(entry: Entry) {
        val context = appContext ?: return
        synchronized(fileLock) {
            runCatching {
                val file = logFile(context)
                file.parentFile?.let { if (!it.exists()) it.mkdirs() }
                if (file.isFile && file.length() > MAX_FILE_BYTES) {
                    val tail = file.readLines(Charsets.UTF_8).takeLast(MAX_ENTRIES / 2)
                    file.writeText(tail.joinToString("\n") + if (tail.isEmpty()) "" else "\n", Charsets.UTF_8)
                }
                file.appendText(encodeLine(entry) + "\n", Charsets.UTF_8)
            }
        }
    }
}
