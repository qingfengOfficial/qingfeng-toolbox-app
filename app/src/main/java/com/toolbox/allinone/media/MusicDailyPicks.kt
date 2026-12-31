package com.toolbox.allinone.media

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * R86 音乐每日推荐（本地口味画像）。
 *
 * 参考 参考版 的 music_daily_* 文案语义，用清风自己的本地数据（播放历史、收藏、本地曲库）
 * 生成今日推荐；不联网、不接入 MusicFree 插件、不做音频声学识别。
 */
object MusicDailyText {
    const val TITLE = "每日推荐"
    const val DEFAULT_HEADLINE = "今日推荐"
    const val DEFAULT_SUBTITLE = "依据收听偏好挑选"
    const val ENABLED = "每日推荐"
    const val ENABLED_DESC = "在首页显示"
    const val COUNT = "每日数量"
    const val EXPLORE = "探索比例"
    const val LEARNING = "学习轮次"
    const val TASTE = "口味画像"
    const val TASTE_EMPTY = "收听记录不足"
    const val TASTE_ARTISTS = "常听歌手"
    const val TASTE_STYLES = "偏好风格"
    const val TASTE_LISTENS = "收听次数"
    const val TASTE_HOURS = "收听时长"
    const val TASTE_TIME = "收听时段"
    const val TASTE_FINISH = "完播率"
    const val TASTE_FINISH_UNKNOWN = "暂未记录"
    const val BLOCKED_ARTISTS = "不推荐的歌手"
    const val BLOCKED_NONE = "暂无"
    const val CLEAR = "清除听歌记录与学习结果"
    const val CLEAR_ACTION = "清除"
    const val CLEAR_CONFIRM = "清除后将重新学习收听偏好。"
    const val CLEARED = "已清除听歌记录"
    const val DISLIKE_TRACK = "不想听这首"
    const val DISLIKE_ARTIST = "不再推荐该歌手"
    const val DISLIKED = "已更新推荐偏好"
    const val REFRESH = "换一批"
    const val PLAY = "播放每日推荐"
    const val EMPTY = "暂无推荐"
    const val SETTINGS = "推荐设置"
    const val STYLES = "风格偏好"
    const val STYLES_DESC = "点按一次喜欢，再点按不推荐"
    const val STYLE_LIKED = "喜欢"
    const val STYLE_BLOCKED = "不推荐"
    const val PLATFORMS = "推荐来源"
    const val PLUGIN_OFF = "已停用的插件"
    const val AUDIO = "风格识别"
    const val AUDIO_ESTIMATE_NOTE = "按本地曲目标题、歌手、专辑关键词估算风格，不做音频声学识别。"
    const val AUDIO_RUN = "立即识别"
    const val AUDIO_RUNNING = "正在识别"
    const val AUDIO_DONE = "识别完成"
    const val AUDIO_FAILED = "识别失败"
    const val AUDIO_NONE = "没有可识别的新歌曲"
    const val AUDIO_LAST_TEMPLATE = "上次识别 %s"
    const val REASON_ARTIST_TEMPLATE = "常听歌手 %s"
    const val REASON_EXPLORE_TEMPLATE = "探索 %s"
    const val REASON_EXPLORE_PLAIN = "探索新歌手"
    const val REASON_FRESH = "新歌推荐"
    const val REASON_HOT = "热门推荐"
    const val REASON_REDISCOVER = "重温收藏"
    const val REASON_SCENE_TEMPLATE = "适合%s"
    const val REASON_SIMILAR_TEMPLATE = "与《%s》相似"
    const val REASON_STYLE_TEMPLATE = "偏好风格 %s"
    const val DISLIKE_STYLE_TEMPLATE = "不再推荐%s"
    const val SCENES = "场景"
    const val DATA = "数据"
}

val DAILY_STYLES: List<String> = listOf("流行", "摇滚", "民谣", "电子", "说唱", "轻音乐", "古风", "ACG", "爵士", "古典", "R&B")
val DAILY_LANGUAGES: List<String> = listOf("华语", "粤语", "日语", "英语", "韩语", "纯音乐")
val DAILY_COUNTS: List<Int> = listOf(10, 20, 30)
val DAILY_EXPLORE_OPTIONS: List<Int> = listOf(0, 20, 40)

/** 每日推荐本地偏好（SharedPreferences JSON，不联网）。 */
data class DailyPreferences(
    val enabled: Boolean = true,
    val count: Int = 20,
    val explorePercent: Int = 20,
    val likedStyles: Set<String> = emptySet(),
    val blockedStyles: Set<String> = emptySet(),
    val likedArtists: Set<String> = emptySet(),
    val likedLanguages: Set<String> = emptySet(),
    val blockedArtists: Set<String> = emptySet(),
    val blockedTracks: Set<String> = emptySet(),
    val refreshSalt: Int = 0,
    val lastDay: String = "",
    val lastKeys: Set<String> = emptySet(),
    val lastRecognizedAt: Long = 0L,
    val lastRecognizedCount: Int = 0,
)

fun DailyPreferences.sanitized(): DailyPreferences {
    val rawBlocked = blockedStyles.filter { it in DAILY_STYLES }.toSet()
    return copy(
        count = if (count in DAILY_COUNTS) count else 20,
        explorePercent = if (explorePercent in DAILY_EXPLORE_OPTIONS) explorePercent else 20,
        likedStyles = likedStyles.filter { it in DAILY_STYLES && it !in rawBlocked }.toSet(),
        blockedStyles = rawBlocked,
        likedArtists = likedArtists.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(30).toSet(),
        likedLanguages = likedLanguages.filter { it in DAILY_LANGUAGES }.toSet(),
        blockedArtists = blockedArtists.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(100).toSet(),
        blockedTracks = blockedTracks.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(200).toSet(),
        refreshSalt = refreshSalt.coerceAtLeast(0),
        lastKeys = lastKeys.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(80).toSet(),
        lastRecognizedAt = lastRecognizedAt.coerceAtLeast(0L),
        lastRecognizedCount = lastRecognizedCount.coerceAtLeast(0),
    )
}

private fun jsonArrayOfStrings(values: Collection<String>): JSONArray {
    val array = JSONArray()
    values.forEach { array.put(it) }
    return array
}

private fun JSONObject.optStringSet(key: String): Set<String> {
    val array = optJSONArray(key) ?: return emptySet()
    val result = linkedSetOf<String>()
    for (i in 0 until array.length()) {
        val value = array.optString(i).trim()
        if (value.isNotEmpty()) result += value
    }
    return result
}

/** 每日推荐偏好读写；损坏 JSON 回退默认值。 */
object MusicDailyStore {
    const val PREFS = "music_daily_picks_v1"
    const val KEY = "prefs_json"

    fun load(context: Context): DailyPreferences {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        return decode(raw)
    }

    fun save(context: Context, prefs: DailyPreferences): Boolean {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, encode(prefs.sanitized()))
            .commit()
    }

    /** 清除听歌记录与学习结果时调用：保留“在首页显示”开关，其余重置默认。 */
    fun reset(context: Context, keepEnabled: Boolean = true): DailyPreferences {
        val current = load(context)
        val fresh = DailyPreferences(enabled = if (keepEnabled) current.enabled else true).sanitized()
        save(context, fresh)
        return fresh
    }

    internal fun encode(prefs: DailyPreferences): String {
        val safe = prefs.sanitized()
        return JSONObject().apply {
            put("enabled", safe.enabled)
            put("count", safe.count)
            put("explorePercent", safe.explorePercent)
            put("likedStyles", jsonArrayOfStrings(safe.likedStyles))
            put("blockedStyles", jsonArrayOfStrings(safe.blockedStyles))
            put("likedArtists", jsonArrayOfStrings(safe.likedArtists))
            put("likedLanguages", jsonArrayOfStrings(safe.likedLanguages))
            put("blockedArtists", jsonArrayOfStrings(safe.blockedArtists))
            put("blockedTracks", jsonArrayOfStrings(safe.blockedTracks))
            put("refreshSalt", safe.refreshSalt)
            put("lastDay", safe.lastDay)
            put("lastKeys", jsonArrayOfStrings(safe.lastKeys))
            put("lastRecognizedAt", safe.lastRecognizedAt)
            put("lastRecognizedCount", safe.lastRecognizedCount)
        }.toString()
    }

    internal fun decode(raw: String?): DailyPreferences {
        if (raw.isNullOrBlank()) return DailyPreferences()
        return runCatching {
            val json = JSONObject(raw)
            DailyPreferences(
                enabled = json.optBoolean("enabled", true),
                count = json.optInt("count", 20),
                explorePercent = json.optInt("explorePercent", 20),
                likedStyles = json.optStringSet("likedStyles"),
                blockedStyles = json.optStringSet("blockedStyles"),
                likedArtists = json.optStringSet("likedArtists"),
                likedLanguages = json.optStringSet("likedLanguages"),
                blockedArtists = json.optStringSet("blockedArtists"),
                blockedTracks = json.optStringSet("blockedTracks"),
                refreshSalt = json.optInt("refreshSalt", 0),
                lastDay = json.optString("lastDay", ""),
                lastKeys = json.optStringSet("lastKeys"),
                lastRecognizedAt = json.optLong("lastRecognizedAt", 0L),
                lastRecognizedCount = json.optInt("lastRecognizedCount", 0),
            ).sanitized()
        }.getOrDefault(DailyPreferences())
    }
}

enum class DailySource { LOCAL, FAVORITE, HISTORY }

/** 推荐候选：由本地曲库、在线收藏与最近播放合并而来。 */
data class DailyCandidate(
    val key: String,
    val uri: String = "",
    val title: String,
    val artist: String = "",
    val album: String = "",
    val durationMs: Long = 0L,
    val source: DailySource = DailySource.LOCAL,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val dateAddedMs: Long = 0L,
    val isFavorite: Boolean = false,
    val style: String? = null,
    val onlineSong: OnlineSong? = null,
)

/** 一条今日推荐歌曲与理由。 */
data class DailyPick(
    val key: String,
    val uri: String = "",
    val onlineSong: OnlineSong? = null,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val reason: String,
    val style: String? = null,
    val source: DailySource = DailySource.LOCAL,
    val explore: Boolean = false,
)

/** 本地口味画像（由播放历史、收藏、偏好得到）。 */
data class DailyTaste(
    val headline: String,
    val subtitle: String,
    val topArtists: List<String>,
    val topStyles: List<String>,
    val totalPlays: Int,
    val estimatedHours: Float,
    val activePeriod: String,
    val scene: String,
    val learnedDays: Int,
    val historyCount: Int,
    val favoriteCount: Int,
    val libraryCount: Int,
    val recentTitle: String,
    val recentArtist: String,
    val hasListening: Boolean,
)

internal fun normalizeDailyName(value: String): String = value.trim().lowercase(Locale.ROOT)

internal fun normDailyTrack(title: String, artist: String): String =
    normalizeDailyName(title) + "|" + normalizeDailyName(artist)

fun dailyDayKey(timeMs: Long = System.currentTimeMillis()): String =
    SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(Date(timeMs))

fun formatDailyHours(hours: Float): String = String.format(Locale.US, "%.1f", hours.coerceAtLeast(0f))

fun formatDailyHoursValue(hours: Float): String = "${formatDailyHours(hours)} 小时"

fun formatDailyReasonArtist(artist: String): String = String.format(Locale.ROOT, MusicDailyText.REASON_ARTIST_TEMPLATE, artist)

fun formatDailyReasonExplore(name: String): String = String.format(Locale.ROOT, MusicDailyText.REASON_EXPLORE_TEMPLATE, name)

fun formatDailyReasonStyle(style: String): String = String.format(Locale.ROOT, MusicDailyText.REASON_STYLE_TEMPLATE, style)

fun formatDailyReasonScene(scene: String): String = String.format(Locale.ROOT, MusicDailyText.REASON_SCENE_TEMPLATE, scene)

fun formatDailyReasonSimilar(title: String): String = String.format(Locale.ROOT, MusicDailyText.REASON_SIMILAR_TEMPLATE, title)

fun formatDailyDislikeStyle(style: String): String = String.format(Locale.ROOT, MusicDailyText.DISLIKE_STYLE_TEMPLATE, style)

fun formatDailyLastRecognized(timeMs: Long): String {
    if (timeMs <= 0L) return "暂无记录"
    val label = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(timeMs))
    return String.format(Locale.ROOT, MusicDailyText.AUDIO_LAST_TEMPLATE, label)
}

/** 小时 → 收听时段：清晨 5–10 / 午后 11–16 / 夜晚 17–22 / 深夜 23–4。 */
fun dailyPeriodForHour(hour: Int): String {
    val h = ((hour % 24) + 24) % 24
    return when (h) {
        in 5..10 -> "清晨"
        in 11..16 -> "午后"
        in 17..22 -> "夜晚"
        else -> "深夜"
    }
}

private val DAILY_STYLE_KEYWORDS: List<Pair<String, List<String>>> = listOf(
    "说唱" to listOf("说唱", "嘻哈", "rap", "hip hop", "hip-hop"),
    "电子" to listOf("电子", "edm", "techno", "house", "synth", "electronic"),
    "摇滚" to listOf("摇滚", "rock"),
    "民谣" to listOf("民谣", "folk"),
    "古风" to listOf("古风", "国风", "古筝", "二胡", "琵琶"),
    "ACG" to listOf("动漫", "二次元", "acg", "anime", "初音"),
    "爵士" to listOf("爵士", "jazz"),
    "古典" to listOf("古典", "classical", "交响", "协奏", "奏鸣"),
    "轻音乐" to listOf("轻音乐", "纯音乐", "钢琴", "piano", "lofi", "lo-fi", "ambient"),
    "R&B" to listOf("r&b", "节奏布鲁斯", "soul"),
    "流行" to listOf("流行", "pop"),
)

/** 透明规则：按标题/歌手/专辑关键词估算风格，匹配不到返回 null（不是音频识别）。 */
fun inferDailyStyle(title: String, artist: String = "", album: String = ""): String? {
    val text = "$title $artist $album".lowercase(Locale.ROOT)
    for ((style, keywords) in DAILY_STYLE_KEYWORDS) {
        if (keywords.any { text.contains(it) }) return style
    }
    return null
}

/** 透明规则：按文字特征估算语种（R104 偏好加权用，不是语言识别，结果可能不准确）。 */
fun inferDailyLanguage(title: String, artist: String = "", album: String = ""): String? {
    val text = "$title $artist $album"
    if (text.isBlank()) return null
    val lower = text.lowercase(Locale.ROOT)
    if (listOf("纯音乐", "纯音乐", "伴奏", "轻音乐", "钢琴曲", "instrumental", "lofi", "lo-fi", "ambient").any { lower.contains(it) }) {
        return "纯音乐"
    }
    if (text.any { it in '\u3040'..'\u30ff' }) return "日语"
    if (text.any { it in '\uac00'..'\ud7af' }) return "韩语"
    if (text.any { it in '\u4e00'..'\u9fff' }) {
        return if (lower.contains("粤语") || lower.contains("广东话") || text.contains("粤")) "粤语" else "华语"
    }
    if (text.any { it.isLetter() && it.code < 128 }) return "英语"
    return null
}

/** 合并本地曲库、收藏与播放历史；同一歌名+歌手只保留一条并合并播放次数/收藏标记。 */
fun buildDailyCandidates(
    library: List<LibrarySong>,
    favorites: List<OnlineSong>,
    history: List<PlayHistory.HistoryItem>,
): List<DailyCandidate> {
    val result = mutableListOf<DailyCandidate>()
    val indexBySong = mutableMapOf<String, Int>()

    fun addCandidate(candidate: DailyCandidate) {
        val songKey = normDailyTrack(candidate.title, candidate.artist)
        val existingIndex = if (songKey == "|") null else indexBySong[songKey]
        if (existingIndex == null) {
            result += candidate
            if (songKey != "|") indexBySong[songKey] = result.lastIndex
            return
        }
        val old = result[existingIndex]
        val mergedUri = when {
            old.uri.isNotBlank() -> old.uri
            old.onlineSong == null -> candidate.uri
            else -> ""
        }
        val mergedOnline = old.onlineSong ?: candidate.onlineSong
        result[existingIndex] = old.copy(
            uri = mergedUri,
            onlineSong = mergedOnline,
            playCount = maxOf(old.playCount, candidate.playCount),
            lastPlayedAt = maxOf(old.lastPlayedAt, candidate.lastPlayedAt),
            dateAddedMs = maxOf(old.dateAddedMs, candidate.dateAddedMs),
            isFavorite = old.isFavorite || candidate.isFavorite,
            style = old.style ?: candidate.style,
        )
    }

    library.forEach { song ->
        val title = song.title.ifBlank { "未命名" }
        val artist = song.artist.ifBlank { "未知歌手" }
        addCandidate(
            DailyCandidate(
                key = "local:${song.uri}",
                uri = song.uri.toString(),
                title = title,
                artist = artist,
                album = song.album,
                durationMs = song.durationMs,
                source = DailySource.LOCAL,
                dateAddedMs = song.dateAddedMs,
                style = inferDailyStyle(song.title, song.artist, song.album),
            )
        )
    }
    favorites.forEach { song ->
        val title = song.title.ifBlank { "未命名" }
        val artist = song.artist.ifBlank { "未知歌手" }
        addCandidate(
            DailyCandidate(
                key = "online:${song.id}",
                uri = "",
                title = title,
                artist = artist,
                album = song.album,
                durationMs = song.durationMs,
                source = DailySource.FAVORITE,
                isFavorite = true,
                style = inferDailyStyle(song.title, song.artist, song.album),
                onlineSong = song,
            )
        )
    }
    history.forEach { item ->
        val uri = item.uri.trim()
        val playable = uri.startsWith("http://") || uri.startsWith("https://") ||
            uri.startsWith("content://") || uri.startsWith("file://")
        if (!playable) return@forEach
        val title = item.title.ifBlank { "未命名" }
        val artist = item.artist.ifBlank { "未知歌手" }
        addCandidate(
            DailyCandidate(
                key = "history:$uri",
                uri = uri,
                title = title,
                artist = artist,
                album = item.album,
                durationMs = item.durationMs,
                source = DailySource.HISTORY,
                playCount = item.playCount.coerceAtLeast(1),
                lastPlayedAt = item.playedAt,
                style = inferDailyStyle(item.title, item.artist, item.album),
            )
        )
    }
    return result
}

/** 汇总本地口味画像：常听歌手/偏好风格/收听时段/估算时长，不把估算值伪装成精确统计。 */
fun buildDailyTaste(
    history: List<PlayHistory.HistoryItem>,
    library: List<LibrarySong>,
    favorites: List<OnlineSong>,
    prefs: DailyPreferences,
): DailyTaste {
    val safe = prefs.sanitized()
    val blockedArtistNorms = safe.blockedArtists.map { normalizeDailyName(it) }.toSet()
    val artistCounts = linkedMapOf<String, Int>()
    val artistDisplay = linkedMapOf<String, String>()
    val styleCounts = linkedMapOf<String, Int>()
    val periodCounts = linkedMapOf<String, Int>()

    fun addArtist(name: String, weight: Int) {
        val display = name.trim()
        if (display.isBlank() || display == "未知歌手" || display == "未知艺术家") return
        val norm = normalizeDailyName(display)
        if (norm in blockedArtistNorms) return
        artistDisplay.putIfAbsent(norm, display)
        artistCounts[norm] = (artistCounts[norm] ?: 0) + weight
    }

    fun addStyle(style: String?, weight: Int) {
        if (style.isNullOrBlank() || style in safe.blockedStyles) return
        styleCounts[style] = (styleCounts[style] ?: 0) + weight
    }

    history.forEach { item ->
        val weight = item.playCount.coerceAtLeast(1)
        addArtist(item.artist, weight)
        addStyle(inferDailyStyle(item.title, item.artist, item.album), weight)
        if (item.playedAt > 0L) {
            val hour = SimpleDateFormat("H", Locale.ROOT).format(Date(item.playedAt)).toIntOrNull() ?: 12
            val period = dailyPeriodForHour(hour)
            periodCounts[period] = (periodCounts[period] ?: 0) + weight
        }
    }
    favorites.forEach { song ->
        addArtist(song.artist, 1)
        addStyle(inferDailyStyle(song.title, song.artist, song.album), 1)
    }
    safe.likedStyles.forEach { addStyle(it, 2) }

    val topArtists = artistCounts.entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { artistDisplay[it.key].orEmpty() })
        .mapNotNull { artistDisplay[it.key] }
        .take(5)
    val topStyles = styleCounts.entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .map { it.key }
        .take(5)
    val periodOrder = listOf("清晨", "午后", "夜晚", "深夜")
    val activePeriod = periodCounts.entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { periodOrder.indexOf(it.key) })
        .firstOrNull()?.key ?: "暂无"
    val scene = if (activePeriod == "暂无") "日常" else activePeriod
    val totalPlays = history.sumOf { it.playCount.coerceAtLeast(1) }
    val estimatedMs = history.sumOf { it.playCount.coerceAtLeast(1).toLong() * it.durationMs.coerceAtLeast(0L) }
    val estimatedHours = estimatedMs / 3_600_000f
    val learnedDays = if (history.isEmpty()) 0 else {
        val dayFormat = SimpleDateFormat("yyyyMMdd", Locale.ROOT)
        history.map { dayFormat.format(Date(it.playedAt)) }.distinct().size
    }
    val recent = history.maxByOrNull { it.playedAt }
    val headline = when {
        topArtists.size >= 2 -> "${topArtists[0]}与${topArtists[1]}"
        topArtists.size == 1 -> "${topArtists[0]}精选"
        topStyles.isNotEmpty() -> "${topStyles[0]}精选"
        else -> MusicDailyText.DEFAULT_HEADLINE
    }
    val subtitle = if (topArtists.isNotEmpty()) formatDailyReasonArtist(topArtists[0]) else MusicDailyText.DEFAULT_SUBTITLE
    return DailyTaste(
        headline = headline,
        subtitle = subtitle,
        topArtists = topArtists,
        topStyles = topStyles,
        totalPlays = totalPlays,
        estimatedHours = estimatedHours,
        activePeriod = activePeriod,
        scene = scene,
        learnedDays = learnedDays,
        historyCount = history.size,
        favoriteCount = favorites.size,
        libraryCount = library.size,
        recentTitle = recent?.title.orEmpty(),
        recentArtist = recent?.artist.orEmpty(),
        hasListening = history.isNotEmpty(),
    )
}

private data class ScoredDailyCandidate(
    val candidate: DailyCandidate,
    val score: Int,
    val reason: String,
    val explore: Boolean,
)

/** FNV 风格稳定哈希（31 乘加，31 位截断），保证同日同偏好同排序。 */
fun stableDailyHash(input: String): Long {
    var hash = 0L
    for (ch in input) {
        hash = (hash * 31L + ch.code) and 0x7FFFFFFFL
    }
    return hash
}

/** 生成每日推荐：确定性排序、探索/主推荐分桶、过滤不推荐项；avoidKeys 优先避开上一批。 */
fun generateDailyPicks(
    candidates: List<DailyCandidate>,
    history: List<PlayHistory.HistoryItem>,
    prefs: DailyPreferences,
    dayKey: String,
    avoidKeys: Set<String> = emptySet(),
    nowMs: Long = System.currentTimeMillis(),
): List<DailyPick> {
    val safe = prefs.sanitized()
    val blockedArtists = safe.blockedArtists.map { normalizeDailyName(it) }.toSet()
    val blockedStyles = safe.blockedStyles
    val blockedTracks = safe.blockedTracks
    val likedStyles = safe.likedStyles
    val likedArtistNorms = safe.likedArtists.map { normalizeDailyName(it) }.toSet()
    val likedLanguages = safe.likedLanguages

    val artistPlayCounts = mutableMapOf<String, Int>()
    history.forEach { item ->
        val norm = normalizeDailyName(item.artist)
        if (norm.isNotBlank() && norm != "未知歌手" && norm != "未知艺术家") {
            artistPlayCounts[norm] = (artistPlayCounts[norm] ?: 0) + item.playCount.coerceAtLeast(1)
        }
    }
    val topArtistNorms = artistPlayCounts.entries
        .filter { it.value >= 2 }
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .take(5)
        .map { it.key }
        .toSet()
    val listenedSongs = history.map { normDailyTrack(it.title, it.artist) }.toSet()
    val recentSeed = history.maxByOrNull { it.playedAt }
    val activeScene = buildDailyTaste(history, emptyList(), emptyList(), safe).scene
    val freshCutoff = nowMs - 30L * 86_400_000L

    val eligible = candidates.filter { candidate ->
        val hasPlayableSource = candidate.uri.isNotBlank() || candidate.onlineSong != null
        if (!hasPlayableSource || candidate.title.isBlank()) return@filter false
        val artistNorm = normalizeDailyName(candidate.artist)
        if (artistNorm in blockedArtists) return@filter false
        if (candidate.key in blockedTracks) return@filter false
        val style = candidate.style
        if (style != null && style in blockedStyles) return@filter false
        true
    }

    val scored = eligible.map { candidate ->
        val artistNorm = normalizeDailyName(candidate.artist)
        val songNorm = normDailyTrack(candidate.title, candidate.artist)
        val listened = songNorm in listenedSongs || candidate.playCount > 0
        val explore = !listened && artistNorm !in topArtistNorms
        val fresh = candidate.dateAddedMs > 0L && candidate.dateAddedMs >= freshCutoff
        val artistPlays = artistPlayCounts[artistNorm] ?: 0
        val style = candidate.style
        val likedStyle = style != null && style in likedStyles
        val likedArtist = artistNorm in likedArtistNorms
        val inferredLanguage = inferDailyLanguage(candidate.title, candidate.artist, candidate.album)
        val likedLanguage = inferredLanguage != null && inferredLanguage in likedLanguages
        val reason: String
        val score: Int
        if (explore) {
            score = 100 +
                (if (likedArtist) 55 else 0) +
                (if (likedStyle) 45 else 0) +
                (if (likedLanguage) 25 else 0) +
                (if (fresh) 25 else 0) +
                (if (candidate.isFavorite) 5 else 0)
            reason = when {
                likedStyle -> formatDailyReasonExplore(style.orEmpty())
                fresh -> MusicDailyText.REASON_FRESH
                !style.isNullOrBlank() -> formatDailyReasonExplore(style.orEmpty())
                else -> MusicDailyText.REASON_EXPLORE_PLAIN
            }
        } else {
            var computed = 50
            if (artistNorm in topArtistNorms) computed += 120 + minOf(artistPlays, 10) * 12
            if (likedArtist) computed += 100
            if (likedLanguage) computed += 35
            if (candidate.isFavorite) computed += 80
            if (likedStyle) computed += 65
            if (candidate.playCount > 0) computed += 25 + minOf(candidate.playCount, 10) * 5
            if (recentSeed != null && artistNorm == normalizeDailyName(recentSeed.artist)) computed += 35
            if (fresh) computed += 15
            if (candidate.source == DailySource.HISTORY) computed += 5
            score = computed
            reason = when {
                artistNorm in topArtistNorms -> formatDailyReasonArtist(candidate.artist)
                likedArtist -> formatDailyReasonArtist(candidate.artist)
                candidate.isFavorite -> MusicDailyText.REASON_REDISCOVER
                likedStyle -> formatDailyReasonStyle(style.orEmpty())
                candidate.playCount >= 3 -> MusicDailyText.REASON_HOT
                fresh -> MusicDailyText.REASON_FRESH
                recentSeed != null && recentSeed.title.isNotBlank() &&
                    artistNorm == normalizeDailyName(recentSeed.artist) -> formatDailyReasonSimilar(recentSeed.title)
                activeScene != "日常" -> formatDailyReasonScene(activeScene)
                else -> MusicDailyText.REASON_REDISCOVER
            }
        }
        ScoredDailyCandidate(candidate, score, reason, explore)
    }

    fun orderPool(pool: List<ScoredDailyCandidate>): List<ScoredDailyCandidate> {
        fun sort(values: List<ScoredDailyCandidate>) = values.sortedWith(
            compareByDescending<ScoredDailyCandidate> { it.score }
                .thenBy { stableDailyHash("$dayKey|${safe.refreshSalt}|${it.candidate.key}") }
                .thenBy { it.candidate.key }
        )
        val fresh = pool.filter { it.candidate.key !in avoidKeys }
        val avoided = pool.filter { it.candidate.key in avoidKeys }
        return sort(fresh) + sort(avoided)
    }

    val orderedExplore = orderPool(scored.filter { it.explore })
    val orderedMain = orderPool(scored.filter { !it.explore })
    val target = safe.count
    val exploreTarget = (target * safe.explorePercent) / 100
    val picked = mutableListOf<ScoredDailyCandidate>()
    val mainTarget = (target - exploreTarget).coerceAtLeast(0)
    picked += orderedMain.take(mainTarget)
    picked += orderedExplore.take(exploreTarget)
    if (picked.size < target) {
        val used = picked.map { it.candidate.key }.toMutableSet()
        val rest = (orderedMain.drop(mainTarget) + orderedExplore.drop(exploreTarget))
            .filter { it.candidate.key !in used }
            .sortedWith(
                compareByDescending<ScoredDailyCandidate> { it.score }
                    .thenBy { stableDailyHash("$dayKey|${safe.refreshSalt}|${it.candidate.key}") }
                    .thenBy { it.candidate.key }
            )
        picked += rest.take(target - picked.size)
    }
    return picked.distinctBy { it.candidate.key }.map { item ->
        val candidate = item.candidate
        DailyPick(
            key = candidate.key,
            uri = candidate.uri,
            onlineSong = candidate.onlineSong,
            title = candidate.title,
            artist = candidate.artist,
            album = candidate.album,
            durationMs = candidate.durationMs,
            reason = item.reason,
            style = candidate.style,
            source = candidate.source,
            explore = item.explore,
        )
    }
}