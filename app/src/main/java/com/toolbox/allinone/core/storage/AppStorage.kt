package com.toolbox.allinone.core.storage

import android.content.Context
import android.os.Environment
import android.os.SystemClock
import java.io.File

/**
 * 清风工具箱统一存储布局（R141）。
 *
 * 根目录：公共 `Download/清风工具箱/`
 * 分类目录：
 *  - `music`  ：音乐音频、歌词等下载文件
 *  - `photos` ：二维码、放大镜、图片查看器、统计卡片等图片
 *  - `video`  ：单文件视频下载
 *  - `log`    ：崩溃快照、启动报告、应用日志、音乐日志
 *  - `files`  ：云盘下载、清风快传、云析下载与备份等通用文件
 *  - `update` ：用户手动放入的本地更新 APK
 *
 * 设计原则：
 *  1. 所有“用户可见”的落盘都从这里取路径，不再各自写死目录名；
 *  2. 实时运行日志（QfLog）优先写公共 log 目录，没有「所有文件访问」权限时自动退回
 *     应用私有 filesDir/logs，保证不因权限问题丢日志；崩溃/启动报告另走 MediaStore
 *     写公共 log 目录，不依赖权限；
 *  3. 媒体文件（图片/视频）如无需相册集合，统一使用 MediaStore.Downloads 写
 *     `Download/清风工具箱/<分类>`，避免 Android 对 Images/Audio 集合的 Primary directory 限制。
 */
object AppStorage {

    const val ROOT = "清风工具箱"
    const val MUSIC = "music"
    const val PHOTOS = "photos"
    const val VIDEO = "video"
    const val LOG = "log"
    const val FILES = "files"
    const val UPDATE = "update"

    /** 公共根目录相对路径：Download/清风工具箱。 */
    const val RELATIVE_ROOT = "Download/$ROOT"

    @Suppress("DEPRECATION")
    fun publicRoot(): File =
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), ROOT)

    fun publicDir(category: String): File = File(publicRoot(), category)

    /** MediaStore RELATIVE_PATH：Download/清风工具箱/<category>。 */
    fun relativePath(category: String): String = "$RELATIVE_ROOT/$category"

    fun relativeRoot(): String = RELATIVE_ROOT

    /** 音乐目录（默认 Download/清风工具箱/music；旧默认值「清风工具箱」会自动归一）。 */
    fun musicDir(folder: String? = null): File {
        val base = publicDir(MUSIC)
        val raw = folder?.trim().orEmpty()
        val name = raw
            .replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_")
            .trim('.', ' ')
        return if (name.isBlank() || name == ROOT || name == MUSIC) base else File(base, name)
    }

    /** 应用日志目录：公共 log 目录可写时写公共目录，否则退回私有目录。 */
    fun logDir(context: Context): File {
        val pub = publicDir(LOG)
        if (publicLogWritable(pub)) return pub
        return File(context.filesDir, "logs")
    }

    /** 日志读取/清理候选目录：公共 log + 私有 logs（兼容历史私有日志）。 */
    fun logDirs(context: Context): List<File> =
        listOf(publicDir(LOG), File(context.filesDir, "logs"))

    @Volatile private var lastProbeAt = 0L
    @Volatile private var lastProbeOk = false
    private val probeLock = Any()

    /**
     * 公共 log 目录是否可直写。用真实写探针而不是只看 canWrite()，
     * 以适配 Android 11+ 分区存储下「目录存在但写入抛 EACCES」的情况。
     */
    fun publicLogWritable(dir: File = publicDir(LOG)): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - lastProbeAt < PROBE_INTERVAL_MS) return lastProbeOk
        synchronized(probeLock) {
            if (now - lastProbeAt < PROBE_INTERVAL_MS) return lastProbeOk
            lastProbeOk = runCatching {
                if (!dir.isDirectory && !dir.mkdirs()) return@runCatching false
                val probe = File(dir, ".qf_write_probe")
                probe.writeText("")
                probe.delete()
                true
            }.getOrDefault(false)
            lastProbeAt = now
            return lastProbeOk
        }
    }

    private const val PROBE_INTERVAL_MS = 10_000L
}