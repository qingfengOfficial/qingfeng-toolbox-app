package com.toolbox.allinone.media

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import com.toolbox.allinone.core.storage.AppStorage
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong

/**
 * 音乐模块运行日志收集器。
 * 内存环形缓冲 + 私有文件 + Download/清风工具箱/log 持久化。
 * 所有输出统一脱敏；支持跨 resolver/runtime/JS bridge 的 Trace ID 关联。
 */
object MusicLog {
    private const val TAG = "QFMUSIC"
    private const val MAX_MEMORY = 400
    private const val MAX_FILE_BYTES = 512 * 1024L
    private const val LOG_SUBDIR = AppStorage.LOG
    private const val FILE_NAME = "music_log.txt"

    data class Entry(val time: String, val level: String, val tag: String, val msg: String)

    data class Trace internal constructor(
        val id: String,
        val songId: Long,
        val sourcePreference: String,
        val requestedQuality: Int,
        private val startedAt: Long,
    ) {
        fun event(stage: String, outcome: String = "info", detail: String = "") {
            MusicLog.trace(id, stage, outcome, "song=$songId pref=$sourcePreference br=$requestedQuality elapsed=${SystemClock.elapsedRealtime() - startedAt}ms $detail")
        }
    }

    private val buffer = CopyOnWriteArrayList<Entry>()
    private val traceSequence = AtomicLong(0L)
    private val publicBytes = AtomicLong(0L)
    private val writeExecutor = java.util.concurrent.ThreadPoolExecutor(
        1, 1, 0L, java.util.concurrent.TimeUnit.MILLISECONDS,
        java.util.concurrent.ArrayBlockingQueue(1_024),
        { r -> Thread(r, "music-log-io").apply { isDaemon = true } },
        java.util.concurrent.ThreadPoolExecutor.DiscardOldestPolicy(),
    )

    @Volatile private var appContext: Context? = null
    @Volatile private var privateFile: File? = null
    @Volatile private var publicUri: Uri? = null
    private val publicPath: String
        get() = "${AppStorage.publicRoot().absolutePath}/$LOG_SUBDIR/$FILE_NAME"

    fun init(context: Context) {
        if (appContext != null) return
        synchronized(this) {
            if (appContext != null) return
            appContext = context.applicationContext
            runCatching {
                val dir = File(context.filesDir, "logs")
                if (!dir.exists()) dir.mkdirs()
                privateFile = File(dir, FILE_NAME)
            }
            runCatching { publicUri = findOrCreatePublicFile(context) }
        }
    }

    fun newTrace(songId: Long, sourcePreference: String, requestedQuality: Int): Trace {
        val seq = traceSequence.incrementAndGet().toString(36)
        val id = "m${SystemClock.elapsedRealtime().toString(36)}-${seq}"
        return Trace(id, songId, sourcePreference, requestedQuality, SystemClock.elapsedRealtime())
    }

    fun trace(traceId: String?, stage: String, outcome: String = "info", detail: String = "") {
        if (traceId.isNullOrBlank()) return
        d("trace", "trace=$traceId stage=$stage outcome=$outcome $detail")
    }

    private fun findOrCreatePublicFile(context: Context): Uri? {
        val projection = arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.SIZE)
        val selection = "${MediaStore.Downloads.DISPLAY_NAME} = ? AND ${MediaStore.Downloads.RELATIVE_PATH} LIKE ?"
        val relativePrefix = AppStorage.relativePath(LOG_SUBDIR)
        context.contentResolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI, projection, selection, arrayOf(FILE_NAME, "$relativePrefix%"), null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID))
                val sizeColumn = cursor.getColumnIndex(MediaStore.Downloads.SIZE)
                publicBytes.set(if (sizeColumn >= 0) cursor.getLong(sizeColumn).coerceAtLeast(0L) else 0L)
                return Uri.withAppendedPath(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id.toString())
            }
        }
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, FILE_NAME)
            put(MediaStore.Downloads.MIME_TYPE, "text/plain")
            put(MediaStore.Downloads.RELATIVE_PATH, AppStorage.relativePath(LOG_SUBDIR))
        }
        publicBytes.set(0L)
        return context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
    }

    private fun fmt(): String = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.getDefault()).format(Date())

    fun d(tag: String, msg: String) = log("D", tag, msg)
    fun i(tag: String, msg: String) = log("I", tag, msg)
    fun w(tag: String, msg: String) = log("W", tag, msg)
    fun e(tag: String, msg: String) = log("E", tag, msg)

    private fun log(level: String, tag: String, msg: String) {
        val safeMsg = MusicLogSanitizer.sanitize(msg).take(4_000)
        val now = fmt()
        when (level) {
            "E" -> Log.e(TAG, "[$tag] $safeMsg")
            "W" -> Log.w(TAG, "[$tag] $safeMsg")
            "I" -> Log.i(TAG, "[$tag] $safeMsg")
            else -> Log.d(TAG, "[$tag] $safeMsg")
        }
        buffer.add(Entry(now, level, tag, safeMsg))
        while (buffer.size > MAX_MEMORY) buffer.removeAt(0)

        val line = "$now $level [$tag] $safeMsg\n"
        val bytes = line.toByteArray(Charsets.UTF_8)
        val pub = publicUri
        val priv = privateFile
        writeExecutor.execute {
            if (pub != null) runCatching {
                val ctx = appContext ?: return@runCatching
                if (publicBytes.get() + bytes.size > MAX_FILE_BYTES) {
                    ctx.contentResolver.openOutputStream(pub, "wt")?.use { }
                    publicBytes.set(0L)
                }
                // MediaStore supports append mode. Avoid read-entire-file + rewrite on every log line.
                ctx.contentResolver.openOutputStream(pub, "wa")?.use { it.write(bytes) }
                publicBytes.addAndGet(bytes.size.toLong())
            }
            if (priv != null) runCatching {
                if (priv.length() + bytes.size > MAX_FILE_BYTES) {
                    val backup = File(priv.parentFile, "$FILE_NAME.1")
                    backup.delete()
                    if (priv.exists()) priv.renameTo(backup)
                }
                priv.appendBytes(bytes)
            }
        }
    }


    fun all(): List<Entry> = buffer.reversed()

    fun fileEntries(): List<Entry> = runCatching {
        val current = privateFile ?: return@runCatching emptyList()
        val rotated = File(current.parentFile, "$FILE_NAME.1")
        listOf(rotated, current).filter { it.isFile }.flatMap { file ->
            file.readLines().mapNotNull { line ->
                val m = Regex("""^(\d{2}-\d{2} \d{2}:\d{2}:\d{2}\.\d{3}) ([DEIWE]) \[(.*?)\] (.*)$""").find(line)
                if (m != null) Entry(m.groupValues[1], m.groupValues[2], m.groupValues[3], m.groupValues[4]) else null
            }
        }.asReversed()
    }.getOrDefault(emptyList())

    fun fileSizeBytes(): Long = runCatching {
        val current = privateFile ?: return@runCatching 0L
        current.length() + File(current.parentFile, "$FILE_NAME.1").length()
    }.getOrDefault(0L)
    fun filePath(): String = publicPath

    fun merged(): List<Entry> {
        val seen = HashSet<String>()
        return (all() + fileEntries()).filter { seen.add(it.time + "|" + it.msg) }
    }

    fun errorCount(): Int = merged().count { it.level == "E" }
    fun clear() {
        buffer.clear()
        // Serialize deletion behind all already-queued writes. Otherwise a pending write can recreate
        // the just-cleared file and make old entries reappear when the user reopens diagnostics.
        val ctx = appContext
        val pub = publicUri
        val priv = privateFile
        writeExecutor.execute {
            runCatching {
                priv?.delete()
                if (priv != null) File(priv.parentFile, "$FILE_NAME.1").delete()
            }
            if (ctx != null && pub != null) runCatching {
                ctx.contentResolver.openOutputStream(pub, "wt")?.use { }
            }
            publicBytes.set(0L)
        }
    }
    fun fileText(): String = runCatching { privateFile?.readText().orEmpty() }.getOrDefault("")
    fun hasFile(): Boolean = privateFile?.exists() == true
}
