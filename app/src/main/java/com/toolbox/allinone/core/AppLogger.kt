package com.toolbox.allinone.core

import android.content.Context
import android.os.Build
import com.toolbox.allinone.BuildConfig
import com.toolbox.allinone.core.log.LogcatBridge
import com.toolbox.allinone.core.log.LogGuard
import com.toolbox.allinone.core.log.QfLog
import java.io.File

/**
 * 历史日志门面：保留原有调用点（各模块大量使用 `AppLogger.i/w/e`），
 * 内部统一转发到 [QfLog]，保证「日志控制台」能看到全应用打点，
 * 不再维护第二套文件格式与第二套缓冲。
 */
object AppLogger {

    fun i(context: Context, tag: String, message: String) = QfLog.i(tag, message)

    fun w(context: Context, tag: String, message: String, error: Throwable? = null) =
        QfLog.w(tag, message, error)

    fun e(context: Context, tag: String, message: String, error: Throwable? = null) =
        QfLog.e(tag, message, error)

    fun writeCrash(context: Context, threadName: String, error: Throwable) =
        LogGuard.writeCrashSnapshot(context, threadName, error)

    fun list(context: Context): List<File> = QfLog.listFiles(context)

    fun read(file: File): String = runCatching { file.readText() }.getOrDefault("无法读取日志")

    fun clear(context: Context): Boolean = QfLog.clearAll()

    fun header(): String = buildString {
        appendLine("清风工具箱 诊断日志")
        appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) / ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("logcat 捕获: ${if (LogcatBridge.isRunning) "运行中" else "不可用"}")
        append("日志缓冲: ${QfLog.size()} 条")
    }
}