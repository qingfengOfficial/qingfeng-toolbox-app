package com.toolbox.allinone.media

import java.net.URI
import java.util.Locale

/**
 * R96：导入歌单（music_import_*）纯模型。
 *
 * 16 条中文文案与参考 1.1.5 的 `music_import_*` 语义一一对应；平台识别、链接/编号解析与
 * 跨平台 ID 提取均为纯 Kotlin/JVM 逻辑，不引用 Android API，便于静态核对与镜像测试。
 * 网络取数与持久化在 [MusicImportRepository] / [MusicImportStore] 中完成。
 */
object MusicImportText {
    const val ANOTHER = "导入其他歌单"
    const val AUTO = "自动识别"
    const val CONFIRM = "导入歌单"
    const val ERROR_KUGOU = "暂不支持此类溪语歌单链接，请使用歌单编号"
    const val ERROR_LINK = "未能识别该链接"
    const val ERROR_PLAYLIST = "歌单不存在或未公开"
    const val ERROR_SOURCE = "请选择歌单所在平台"
    const val INPUT = "分享链接或歌单编号"
    const val OPEN = "打开歌单"
    const val PASTE = "粘贴"
    const val PLATFORM = "平台"
    const val PROGRESS = "已获取 %1\$d / %2\$d 首"
    const val RESOLVE = "识别歌单"
    const val RESOLVING = "正在识别"
    const val TITLE = "导入歌单"
    const val UPDATE = "更新歌单"

    // 以下为清风自有文案（不属于参考 16 条）。
    const val DONE = "关闭"
    const val SAVED_TITLE = "已导入歌单"
    const val IMPORTED = "已导入「%1\$s」"
    const val UPDATED = "已更新「%1\$s」"
    const val REMOVE = "删除"
    const val REMOVED = "已删除导入歌单"
    const val NO_PLAYABLE = "未找到可播放音源"
    const val PLAY_FAILED = "播放失败，请稍后重试"
    const val PLAYING = "正在准备播放…"
    const val EMPTY_TRACKS = "歌单中没有可导入的歌曲"
    const val LOGIN_HINT = "其他平台需先登录并在平台账号页配置账号桥接"
}

enum class MusicImportPlatform(
    val id: String,
    val title: String,
    val hosts: List<String>,
    val numericId: Boolean,
) {
    NETEASE("netease", "网易云音乐", listOf("music.163.com", "y.music.163.com", "163cn.tv"), true),
    QQ("qq", "QQ 音乐", listOf("y.qq.com", "i.y.qq.com", "c6.y.qq.com", "c.y.qq.com"), true),
    KUWO("kuwo", "酷我音乐", listOf("kuwo.cn", "m.kuwo.cn"), true),
    KUGOU("kugou", "酷狗音乐", listOf("kugou.com", "m.kugou.com", "t1.kugou.com"), true),
    BILIBILI("bilibili", "哔哩哔哩音频", listOf("bilibili.com", "m.bilibili.com", "www.bilibili.com"), true),
    QISHUI("qishui", "汽水音乐", listOf("music.douyin.com", "qishui.douyin.com", "douyin.com"), false),
    ;

    companion object {
        fun fromId(id: String): MusicImportPlatform? = values().firstOrNull { it.id == id }
    }
}

data class MusicImportQuery(
    val platform: MusicImportPlatform,
    val playlistId: String,
    val rawInput: String,
)

sealed class MusicImportParseResult {
    data class Resolved(val query: MusicImportQuery) : MusicImportParseResult()
    data class Error(val message: String) : MusicImportParseResult()
}

object MusicImportRules {
    private val URL_REGEX = Regex("https?://[^\\s]+", RegexOption.IGNORE_CASE)
    private val TRAILING_PUNCT = charArrayOf('）', ')', ']', '】', '，', ',', '。', '.', '；', ';', '！', '!')

    fun platformOptions(): List<MusicImportPlatform> = MusicImportPlatform.values().toList()

    fun platformLabel(platform: MusicImportPlatform): String = platform.title

    fun progressText(got: Int, total: Int): String = MusicImportText.PROGRESS
        .replace("%1\$d", got.coerceAtLeast(0).toString())
        .replace("%2\$d", total.coerceAtLeast(0).toString())

    fun extractUrl(rawInput: String): String? =
        URL_REGEX.find(rawInput.trim())?.value?.trimEnd(*TRAILING_PUNCT)?.takeIf { it.isNotBlank() }

    fun hostOf(url: String): String? = runCatching {
        URI(url).host?.lowercase(Locale.ROOT)?.removePrefix("www.")
    }.getOrNull()?.takeIf { it.isNotBlank() }

    fun detectPlatform(rawInput: String): MusicImportPlatform? {
        val url = extractUrl(rawInput) ?: return null
        val host = hostOf(url) ?: return null
        return platformOptions().firstOrNull { platform ->
            platform.hosts.any { candidate ->
                val clean = candidate.removePrefix("www.")
                host == clean || host.endsWith(".$clean")
            }
        }
    }

    fun isValidId(platform: MusicImportPlatform, id: String): Boolean {
        val cleaned = id.trim()
        if (cleaned.isEmpty()) return false
        return if (platform.numericId) {
            Regex("\\d{1,20}").matches(cleaned)
        } else {
            Regex("[A-Za-z0-9_-]{1,64}").matches(cleaned)
        }
    }

    private fun queryParam(url: String, key: String): String? =
        Regex("[?&#]$key=([^&#\\s]+)").find(url)?.groupValues?.getOrNull(1)?.trim()

    private fun extractNetease(url: String): String? {
        if (!url.contains("playlist", ignoreCase = true)) return null
        val id = queryParam(url, "id") ?: Regex("/playlist/(\\d+)").find(url)?.groupValues?.getOrNull(1)
        return id?.takeIf { Regex("\\d+").matches(it) }
    }

    private fun extractQq(url: String): String? {
        val id = Regex("/playlist/(\\d+)").find(url)?.groupValues?.getOrNull(1)
            ?: queryParam(url, "id")
            ?: queryParam(url, "disstid")
        return id?.takeIf { Regex("\\d+").matches(it) }
    }

    private fun extractKuwo(url: String): String? {
        val id = Regex("/playlist_detail/(\\d+)").find(url)?.groupValues?.getOrNull(1)
            ?: Regex("/playlist/(\\d+)").find(url)?.groupValues?.getOrNull(1)
            ?: queryParam(url, "id")
        return id?.takeIf { Regex("\\d+").matches(it) }
    }

    private fun extractKugou(url: String): String? {
        val id = Regex("/special/single/(\\d+)").find(url)?.groupValues?.getOrNull(1)
            ?: Regex("/plist/list/(\\d+)").find(url)?.groupValues?.getOrNull(1)
            ?: Regex("/special/(\\d+)").find(url)?.groupValues?.getOrNull(1)
            ?: queryParam(url, "specialid")
        return id?.takeIf { Regex("\\d+").matches(it) }
    }

    private fun extractBilibili(url: String): String? {
        val id = Regex("/audio/am(\\d+)").find(url)?.groupValues?.getOrNull(1)
            ?: Regex("/(?:mycollection|playlist)/(\\d+)").find(url)?.groupValues?.getOrNull(1)
            ?: queryParam(url, "sid")
        return id?.takeIf { Regex("\\d+").matches(it) }
    }

    private fun extractQishui(url: String): String? {
        val id = Regex("/playlist/([A-Za-z0-9_-]+)").find(url)?.groupValues?.getOrNull(1)
            ?: queryParam(url, "playlist_id")
            ?: queryParam(url, "id")
        return id?.takeIf { Regex("[A-Za-z0-9_-]{1,64}").matches(it) }
    }

    fun extractPlaylistId(platform: MusicImportPlatform, url: String): String? = when (platform) {
        MusicImportPlatform.NETEASE -> extractNetease(url)
        MusicImportPlatform.QQ -> extractQq(url)
        MusicImportPlatform.KUWO -> extractKuwo(url)
        MusicImportPlatform.KUGOU -> extractKugou(url)
        MusicImportPlatform.BILIBILI -> extractBilibili(url)
        MusicImportPlatform.QISHUI -> extractQishui(url)
    }

    /**
     * 解析输入：支持完整分享文本中的链接、纯链接或歌单编号；selectedPlatform 为空表示自动识别。
     * 酷狗链接无法识别时返回专门的「暂不支持此类溪语歌单链接，请使用歌单编号」。
     */
    fun parse(rawInput: String, selectedPlatform: MusicImportPlatform? = null): MusicImportParseResult {
        val cleaned = rawInput.trim()
        if (cleaned.isEmpty()) {
            return MusicImportParseResult.Error(
                if (selectedPlatform == null) MusicImportText.ERROR_SOURCE else MusicImportText.ERROR_LINK
            )
        }
        val url = extractUrl(cleaned)
        if (url == null) {
            if (selectedPlatform == null) {
                return MusicImportParseResult.Error(MusicImportText.ERROR_SOURCE)
            }
            val id = cleaned.trim(*TRAILING_PUNCT).trim()
            if (!isValidId(selectedPlatform, id)) {
                return MusicImportParseResult.Error(
                    if (selectedPlatform == MusicImportPlatform.KUGOU) {
                        MusicImportText.ERROR_KUGOU
                    } else {
                        MusicImportText.ERROR_LINK
                    }
                )
            }
            return MusicImportParseResult.Resolved(
                MusicImportQuery(selectedPlatform, id, cleaned)
            )
        }

        val detected = detectPlatform(url)
            ?: return MusicImportParseResult.Error(
                if (selectedPlatform == null) MusicImportText.ERROR_SOURCE else MusicImportText.ERROR_LINK
            )
        val platform = selectedPlatform ?: detected
        if (selectedPlatform != null && selectedPlatform != detected) {
            return MusicImportParseResult.Error(MusicImportText.ERROR_LINK)
        }
        val id = extractPlaylistId(platform, url)
        if (id == null) {
            return MusicImportParseResult.Error(
                if (platform == MusicImportPlatform.KUGOU) {
                    MusicImportText.ERROR_KUGOU
                } else {
                    MusicImportText.ERROR_LINK
                }
            )
        }
        return MusicImportParseResult.Resolved(MusicImportQuery(platform, id, cleaned))
    }
}

data class MusicImportTrack(
    val platformId: String,
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val coverUrl: String = "",
)

data class MusicImportPlaylist(
    val platformId: String,
    val playlistId: String,
    val name: String,
    val coverUrl: String = "",
    val description: String = "",
    val tracks: List<MusicImportTrack> = emptyList(),
    val importedAt: Long = 0L,
    val updatedAt: Long = 0L,
) {
    val key: String get() = "$platformId:$playlistId"
    val trackCount: Int get() = tracks.size
    val platform: MusicImportPlatform? get() = MusicImportPlatform.fromId(platformId)
}