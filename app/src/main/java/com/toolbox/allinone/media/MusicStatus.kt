package com.toolbox.allinone.media

/**
 * R98：状态栏歌词与播放状态（music_status_*）纯模型。
 *
 * 25 条中文文案与参考 1.1.5 的 `music_status_*` 语义一一对应；设置清洗、错误文案、
 * 歌词行选取、逐字前缀与状态栏文本拼接均为纯 Kotlin/JVM 逻辑，便于静态核对与镜像测试。
 * 系统通知发布、SuperLyric 探测与持久化在 [MusicStatusController] / [MusicStatusStore] 中完成。
 */
object MusicStatusText {
    const val ERROR = "播放失败"
    const val LX_OFF = "未选用音源"
    const val LYRICS = "状态栏歌词"
    const val LYRICS_ALBUM = "包含专辑名称"
    const val LYRICS_CASTING = "投放时显示"
    const val LYRICS_CONNECTED = "已连接，接口版本 %1\$d"
    const val LYRICS_CREDITS = "隐藏制作信息"
    const val LYRICS_ENABLE = "显示状态栏歌词"
    const val LYRICS_FOLLOW_OFFSET = "跟随歌词偏移"
    const val LYRICS_KARAOKE = "逐字歌词"
    const val LYRICS_MISSING = "未检测到 SuperLyric"
    const val LYRICS_OFFSET = "状态栏偏移"
    const val LYRICS_OUTDATED = "SuperLyric 版本过低，请更新到最新版本"
    const val LYRICS_RECHECK = "重新检测"
    const val LYRICS_RESET_CONFIRM = "恢复状态栏歌词的默认设置？"
    const val LYRICS_SECTION_CONTENT = "内容"
    const val LYRICS_SERVICE = "SuperLyric 服务"
    const val LYRICS_SHOWING = "正在显示"
    const val LYRICS_TITLE_FALLBACK = "无歌词时显示歌名"
    const val LYRICS_UNSUPPORTED = "需要 Android 8.0 及以上版本"
    const val NETWORK = "网络连接失败"
    const val NO_SOURCE = "暂无可用音源"
    const val PLUGIN = "插件不可用"
    const val YOUTUBE_REFUSED = "YouTube 拒绝播放"
    const val YOUTUBE_UNREACHABLE = "连不上 YouTube"

    // 清风自有操作文案（不属于参考 25 条）。
    const val RESET = "恢复默认"
    const val CLOSE = "关闭"
    const val CONFIRM = "确认"
    const val CANCEL = "取消"
    const val CHANNEL_NAME = "状态栏歌词"
    const val DP_SUFFIX = "dp"
}

enum class MusicStatusErrorKind {
    ERROR,
    NETWORK,
    NO_SOURCE,
    PLUGIN,
    LX_OFF,
    YOUTUBE_REFUSED,
    YOUTUBE_UNREACHABLE,
}

data class MusicStatusSettings(
    val enabled: Boolean = false,
    val includeAlbum: Boolean = false,
    val showWhenCasting: Boolean = false,
    val hideCredits: Boolean = false,
    val followOffset: Boolean = true,
    val karaoke: Boolean = false,
    val offsetDp: Int = 0,
    val titleFallback: Boolean = true,
)

object MusicStatusRules {
    const val MIN_OFFSET_DP = -40
    const val MAX_OFFSET_DP = 40
    const val STEP_DP = 4
    private val CREDIT_WORDS = listOf(
        "作词", "作曲", "编曲", "制作", "出品", "监制", "混音", "母带", "和声", "录音",
        "lyricist", "composer", "producer", "arranger", "mixing", "mastering", "op:", "sp:",
    )

    fun sanitize(settings: MusicStatusSettings): MusicStatusSettings = settings.copy(
        offsetDp = settings.offsetDp.coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP),
    )

    fun errorText(kind: MusicStatusErrorKind): String = when (kind) {
        MusicStatusErrorKind.ERROR -> MusicStatusText.ERROR
        MusicStatusErrorKind.NETWORK -> MusicStatusText.NETWORK
        MusicStatusErrorKind.NO_SOURCE -> MusicStatusText.NO_SOURCE
        MusicStatusErrorKind.PLUGIN -> MusicStatusText.PLUGIN
        MusicStatusErrorKind.LX_OFF -> MusicStatusText.LX_OFF
        MusicStatusErrorKind.YOUTUBE_REFUSED -> MusicStatusText.YOUTUBE_REFUSED
        MusicStatusErrorKind.YOUTUBE_UNREACHABLE -> MusicStatusText.YOUTUBE_UNREACHABLE
    }

    fun connectedText(version: Int): String =
        MusicStatusText.LYRICS_CONNECTED.replace("%1\$d", version.toString())

    fun isCreditLine(text: String): Boolean {
        val lower = text.lowercase()
        return CREDIT_WORDS.any { lower.contains(it) }
    }

    /** 当前应显示的歌词行下标；隐藏制作信息时跳过制作信息行，没有可显示行返回 -1。 */
    fun displayLineIndex(
        lines: List<LyricLine>,
        positionMs: Long,
        hideCredits: Boolean,
    ): Int {
        if (lines.isEmpty()) return -1
        val active = LyricParser.activeIndex(lines, positionMs)
        if (!hideCredits) return active
        if (active >= 0 && lines[active].text.isNotBlank() && !isCreditLine(lines[active].text)) return active
        for (index in active - 1 downTo 0) {
            if (lines[index].text.isNotBlank() && !isCreditLine(lines[index].text)) return index
        }
        return -1
    }

    /** 逐字歌词：按行内 word 时间取已唱前缀；无逐字时间时回退整行。 */
    fun displayLineText(line: LyricLine, positionMs: Long, karaoke: Boolean): String {
        if (!karaoke || line.words.isEmpty()) return line.text
        val prefix = buildString {
            line.words.forEach { word ->
                if (word.startMs <= positionMs) append(word.text)
            }
        }
        return prefix.ifBlank { line.text }
    }

    /** 状态栏歌词通知正文；返回 null 表示当前不应显示。 */
    fun statusBarText(
        settings: MusicStatusSettings,
        title: String,
        album: String,
        lines: List<LyricLine>,
        positionMs: Long,
        isCasting: Boolean = false,
        offsetMs: Int = 0,
    ): String? {
        if (!settings.enabled) return null
        if (isCasting && !settings.showWhenCasting) return null
        val safePosition = positionMs.coerceAtLeast(0L)
        val lookup = (safePosition - offsetMs).coerceAtLeast(0L)
        val index = displayLineIndex(lines, lookup, settings.hideCredits)
        if (index >= 0) {
            val text = displayLineText(lines[index], lookup, settings.karaoke).trim()
            if (text.isNotEmpty()) return text
        }
        if (!settings.titleFallback) return null
        return title.takeIf { it.isNotBlank() }
    }

    /** 状态栏歌词通知标题：可选包含专辑名。 */
    fun notificationTitle(settings: MusicStatusSettings, title: String, album: String): String {
        val base = title.ifBlank { "正在播放" }
        val cleanAlbum = album.trim()
        return if (settings.includeAlbum && cleanAlbum.isNotEmpty()) "$base · $cleanAlbum" else base
    }

    fun offsetLabel(offsetDp: Int): String = "${offsetDp.coerceIn(MIN_OFFSET_DP, MAX_OFFSET_DP)} ${MusicStatusText.DP_SUFFIX}"
}
