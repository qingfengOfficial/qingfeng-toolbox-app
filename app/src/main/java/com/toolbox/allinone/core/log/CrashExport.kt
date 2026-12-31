/*
 * 启动诊断导出：把崩溃快照 / 启动报告写到「Download/清风工具箱/log/」下。
 *
 * 为什么需要：应用闪退时 LogGuard 只写进 filesDir（应用私有目录），手机上的
 * 文件管理器（Android 11+ 限制 Android/data）拿不到，用户无法把日志发出来。
 * 这里用 MediaStore 免权限写公共下载目录（minSdk 29 起可用），崩溃后可直接
 * 在系统「文件管理 → 下载 → 清风工具箱 → log」里找到并发出来。
 */
package com.toolbox.allinone.core.log

import android.content.ContentValues
import android.content.Context
import android.provider.MediaStore
import com.toolbox.allinone.core.storage.AppStorage

object CrashExport {

    private const val FOLDER = "${AppStorage.RELATIVE_ROOT}/${AppStorage.LOG}"

    /** 写一份文本到下载目录；失败静默（不能因为导出日志再把进程搞挂）。 */
    fun toDownloads(context: Context, fileName: String, body: String): Boolean = runCatching {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                FOLDER
            )
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: return@runCatching false
        resolver.openOutputStream(uri)?.use { out ->
            out.write(body.toByteArray(Charsets.UTF_8))
            out.flush()
        }
        true
    }.getOrDefault(false)
}
