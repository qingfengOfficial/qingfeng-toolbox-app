package com.toolbox.allinone.core.log

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** 把日志、崩溃、logcat、环境信息打成单个 zip，便于一次性外发排查。 */
object LogExporter {

    fun buildBundle(context: Context): File {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val out = File(context.cacheDir, "qingfeng-logs-$stamp.zip")
        ZipOutputStream(out.outputStream().buffered()).use { zip ->
            zip.putText("environment.txt", QfLog.environmentReport(context))

            QfLog.listFiles(context).forEach { file ->
                runCatching {
                    zip.putNextEntry(ZipEntry("files/${file.name}"))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }

            zip.putText("runtime/app-buffer.txt", buildString {
                QfLog.snapshot(limit = 4000).forEach { appendLine(it.toFileLine().trimEnd()) }
            })

            zip.putText("runtime/logcat.txt", LogcatBridge.dump(3000))

            zip.putText("runtime/threads.txt", buildString {
                Thread.getAllStackTraces().forEach { (t, frames) ->
                    appendLine("\"${t.name}\" state=${t.state} id=${t.id}")
                    frames.take(30).forEach { appendLine("    at $it") }
                    appendLine()
                }
            })

            val diag = runCatching { LogGuard.captureDiagnostics(context) }.getOrNull()
            if (diag != null) {
                zip.putNextEntry(ZipEntry("runtime/${diag.name}"))
                diag.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        QfLog.i("LogExport", "导出包 ${out.name} ${out.length() / 1024}KB")
        return out
    }

    private fun ZipOutputStream.putText(name: String, text: String) {
        putNextEntry(ZipEntry(name))
        write(text.toByteArray())
        closeEntry()
    }
}