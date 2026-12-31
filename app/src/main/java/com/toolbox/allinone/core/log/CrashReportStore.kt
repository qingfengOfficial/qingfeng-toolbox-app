/*
 * 闪退报告待展示存储（R124）。
 *
 * 目标：进程崩溃后，用户下次打开应用能看到「上次闪退的报告」，并能一键复制 / 保存。
 * 崩溃发生时是来不及弹窗的，所以策略是「崩溃时落盘 → 下次启动时弹出」。
 *
 * 落点：filesDir/crash_pending/<标题>-<时间戳>.txt（应用私有、不会被系统清理到读不到）
 * 文件格式（前 3 行是头，正文随后）：
 *     #QF-CRASH-REPORT v1
 *     #title 启动崩溃
 *     #time 1766xxxxxxxx
 *     正文...
 *
 * 注意：ContentProvider 阶段（如 WorkManager/Room 初始化）的崩溃发生在
 * Application.onCreate 之前，任何 Java 层兜底都装不上，这种情况本模块拿不到记录，
 * 只能靠系统崩溃弹窗 / 用户导出 logcat。
 */
package com.toolbox.allinone.core.log

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CrashReportStore {

    private const val DIR = "crash_pending"
    private const val HEADER = "#QF-CRASH-REPORT v1"
    private const val MAX_KEEP = 5
    private const val MAX_BODY = 400_000
    private const val PREFS = "crash_report_state"
    private const val KEY_SEEN = "seen_report_names"

    data class Report(
        val file: File,
        val title: String,
        val timeMs: Long,
        val text: String,
    ) {
        val timeLabel: String
            get() = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(Date(timeMs))
    }

    private fun dir(context: Context): File = File(context.filesDir, DIR).apply { runCatching { mkdirs() } }

    /** 崩溃时调用：把报告落盘，等下次启动展示。失败必须静默，不能再抛。 */
    fun save(context: Context, title: String, body: String): Boolean = runCatching {
        val now = System.currentTimeMillis()
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(now))
        val safeTitle = title.replace(Regex("[\\\\/:*?\"<>|\\s]"), "_").take(24)
        val payload = buildString {
            appendLine(HEADER)
            appendLine("#title $safeTitle")
            appendLine("#time $now")
            append(body.take(MAX_BODY))
        }
        File(dir(context), "$safeTitle-$stamp.txt").writeText(payload)
        prune(context)
        true
    }.getOrDefault(false)

    /**
     * 取最近一条**未确认已读**的待查看报告。
     * 用户点过「知道了」或关闭弹窗后，报告文件仍保留在私有目录供日志/诊断查看，但会记入已读集合，
     * 切主题触发 Activity 重建或重启应用时不会反复弹旧报告；新崩溃生成的新文件仍会正常弹出。
     */
    fun latest(context: Context): Report? = runCatching {
        val seen = seenNames(context)
        val files = dir(context).listFiles { f -> f.isFile && f.name.endsWith(".txt") }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
        files.firstOrNull { it.name !in seen }?.let { read(it) }
    }.getOrNull()

    /** 把所有当前待展示报告标记为已读：弹窗关闭、「知道了」都调用它，避免重建后重复弹出。 */
    fun acknowledgeAll(context: Context) {
        runCatching {
            val names = dir(context).listFiles { f -> f.isFile && f.name.endsWith(".txt") }
                ?.map { it.name }.orEmpty()
            if (names.isEmpty()) return
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val merged = seenNames(context) + names
            prefs.edit().putStringSet(KEY_SEEN, merged.toMutableSet()).apply()
        }
    }

    fun delete(context: Context, report: Report) {
        runCatching {
            report.file.delete()
            val seen = seenNames(context).toMutableSet()
            seen.remove(report.file.name)
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putStringSet(KEY_SEEN, seen).apply()
        }
    }

    private fun seenNames(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_SEEN, emptySet()).orEmpty()

    /** 复制到系统剪贴板，返回是否成功。 */
    fun copyToClipboard(context: Context, report: Report): Boolean = runCatching {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        manager.setPrimaryClip(ClipData.newPlainText("清风工具箱-${report.title}", report.text))
        true
    }.getOrDefault(false)

    /** 另存一份到公共下载目录（免权限，文件管理器可见）。 */
    fun saveToDownloads(context: Context, report: Report): Boolean =
        CrashExport.toDownloads(
            context,
            "${report.title}-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(report.timeMs))}.txt",
            report.text,
        )

    private fun read(file: File): Report? {
        val raw = runCatching { file.readText() }.getOrNull() ?: return null
        if (!raw.startsWith(HEADER)) return null
        val lines = raw.lines()
        val title = lines.firstOrNull { it.startsWith("#title ") }?.removePrefix("#title ")?.trim()
            .orEmpty().ifBlank { "崩溃报告" }
        val time = lines.firstOrNull { it.startsWith("#time ") }?.removePrefix("#time ")?.trim()
            ?.toLongOrNull() ?: file.lastModified()
        val bodyStart = lines.indexOfFirst { it.startsWith("#time ") }.let { if (it < 0) 0 else it + 1 }
        return Report(file, title, time, lines.drop(bodyStart).joinToString("\n"))
    }

    /** 只保留最近 MAX_KEEP 条，避免崩溃反复时把私有目录撑大。 */
    private fun prune(context: Context) {
        val files = dir(context).listFiles { f -> f.isFile }?.sortedByDescending { it.lastModified() }
            ?: return
        files.drop(MAX_KEEP).forEach { runCatching { it.delete() } }
    }
}
