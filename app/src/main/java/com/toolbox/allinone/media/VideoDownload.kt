package com.toolbox.allinone.media

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.webkit.MimeTypeMap
import org.json.JSONObject

/**
 * DownloadManager hand-off for progressive video files.
 *
 * HLS/DASH manifests are routed to VideoOfflineDownloads (Media3 DownloadService) instead;
 * this file only accepts single-file progressive media. Request headers are supplied by
 * headersForVideo(), which already restricts credentials to the configured source/server origin.
 */
internal data class VideoDownloadReceipt(
    val downloadId: Long,
    val fileName: String,
    val relativePath: String,
)

private val progressiveVideoExtensions = setOf(
    "mp4", "m4v", "mkv", "mov", "webm", "avi", "ts", "3gp", "mpeg", "mpg",
)

internal val manifestExtensions = setOf("m3u8", "m3u", "mpd", "ism", "isml")
private val restrictedDownloadHeaders = setOf(
    "host", "content-length", "connection", "transfer-encoding", "range",
)

/** Enqueue an HTTP(S) progressive video download in Android's system DownloadManager. */
internal fun enqueueVideoDownload(
    context: Context,
    entry: VideoEntry,
    headersJson: String,
): VideoDownloadReceipt {
    require(!entry.local) { "本地媒体无需再次下载。" }
    val rawUrl = entry.url.trim()
    require(rawUrl.length in 1..8192) { "视频地址为空或长度超出限制。" }
    require(isHttpUrl(rawUrl)) { "仅支持符合清风网络安全规则的 HTTP/HTTPS 视频直链。" }

    val uri = Uri.parse(rawUrl)
    require(uri.encodedAuthority.orEmpty().contains('@').not()) { "视频地址不能包含用户名或密码。" }
    val pathSegment = uri.lastPathSegment.orEmpty()
    val extension = pathSegment.substringAfterLast('.', "").lowercase()
    require(extension !in manifestExtensions) { "HLS/DASH 清单请使用离线缓存下载。" }
    require(extension in progressiveVideoExtensions) {
        "无法确认这是受支持的单文件视频直链；请使用 MP4、MKV、MOV、WebM、AVI 或 TS 文件地址。"
    }

    val fileName = buildVideoDownloadFileName(entry.title, pathSegment, extension)
    val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/清风工具箱/video/$fileName"
    val request = DownloadManager.Request(uri)
    request.setTitle(entry.title.trim().ifBlank { fileName }.take(120))
    request.setDescription("清风影厅 · 保存到 Download/清风工具箱/video")
    request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
    request.setAllowedOverMetered(true)
    request.setAllowedOverRoaming(false)
    request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "清风工具箱/video/$fileName")

    val mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
    if (!mimeType.isNullOrBlank()) request.setMimeType(mimeType)
    parseDownloadHeaders(headersJson).forEach { (name, value) -> request.addRequestHeader(name, value) }

    val manager = context.applicationContext.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
        ?: error("系统下载服务不可用。")
    val downloadId = manager.enqueue(request)
    return VideoDownloadReceipt(downloadId, fileName, relativePath)
}

internal fun parseDownloadHeaders(raw: String): List<Pair<String, String>> {
    if (raw.isBlank() || raw == "{}") return emptyList()
    require(raw.length <= 8192) { "视频请求头配置超过 8 KiB 限制。" }
    val json = runCatching { JSONObject(raw) }.getOrElse { error("视频请求头配置不是有效 JSON。") }
    require(json.length() <= 32) { "视频请求头数量超过 32 项限制。" }
    val result = ArrayList<Pair<String, String>>(json.length())
    val keys = json.keys()
    while (keys.hasNext()) {
        val name = keys.next().trim()
        val value = json.optString(name, "")
        require(name.matches(Regex("[A-Za-z0-9-]{1,80}"))) { "视频请求头名称无效。" }
        require(name.lowercase() !in restrictedDownloadHeaders) { "视频请求头包含系统保留字段：$name" }
        require(value.length <= 4096 && value.none { it == '\r' || it == '\n' || it == '\u0000' }) {
            "视频请求头「$name」的值超出限制或包含非法换行字符。"
        }
        if (value.isNotBlank()) result += name to value
    }
    return result
}

internal fun buildVideoDownloadFileName(title: String, pathSegment: String, extension: String): String {
    val sourceName = pathSegment.substringBeforeLast('.', "").ifBlank { title }
    val safeBase = sourceName
        .replace(Regex("[\\u0000-\\u001F\\u007F\\\\/:*?\"<>|]"), "_")
        .trim().trim('.', ' ')
        .take(72)
        .ifBlank { "清风视频" }
    return "${safeBase}_${System.currentTimeMillis()}.$extension"
}

/** True when the URL points at a segmented streaming manifest rather than a single file. */
internal fun isManifestVideoUrl(url: String): Boolean {
    val extension = Uri.parse(url.trim()).lastPathSegment.orEmpty()
        .substringAfterLast('.', "")
        .lowercase()
    return extension in manifestExtensions
}
