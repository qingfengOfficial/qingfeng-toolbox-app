package com.toolbox.allinone.media

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * R104 推荐偏好与首次偏好引导（music_taste_* + music_onboarding_*）。
 *
 * 自有 Kotlin/SharedPreferences 实现：喜欢的歌手、语种偏好与首次引导完成标记；
 * 仅保存在本机，不联网、不接入参考在线接口。语种加权使用文字特征估算，非语言识别。
 */
data class MusicTasteSettings(
    val likedArtists: Set<String> = emptySet(),
    val likedLanguages: Set<String> = emptySet(),
    val onboardingDone: Boolean = false,
    val updatedAt: Long = 0L,
)

fun MusicTasteSettings.sanitized(): MusicTasteSettings = copy(
    likedArtists = likedArtists.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(30).toSet(),
    likedLanguages = likedLanguages.filter { it in DAILY_LANGUAGES }.toSet(),
    updatedAt = updatedAt.coerceAtLeast(0L),
)

object MusicTasteRules {
    const val PREFS = "qf_music_taste"
    const val KEY = "taste_json"
    const val MIN_ARTISTS = 1
    const val MAX_CANDIDATES = 24

    val LANGUAGES: List<String> = DAILY_LANGUAGES

    fun formatHint(): String = String.format(Locale.ROOT, MusicOnboardingText.HINT, MIN_ARTISTS)

    fun formatSelected(count: Int): String = String.format(Locale.ROOT, MusicOnboardingText.SELECTED, count)

    /** 从最近播放、本机曲库和收藏中汇总歌手候选（按热度排序，去重，最多 24 位）。 */
    fun candidateArtists(
        history: List<PlayHistory.HistoryItem>,
        library: List<LibrarySong>,
        favorites: List<OnlineSong>,
        limit: Int = MAX_CANDIDATES,
    ): List<String> {
        val weights = linkedMapOf<String, Int>()
        val displayNames = linkedMapOf<String, String>()
        fun add(rawName: String, weight: Int) {
            val name = rawName.trim()
            if (name.isBlank() || name == "未知歌手" || name == "未知艺术家") return
            val key = normalizeDailyName(name)
            displayNames.putIfAbsent(key, name)
            weights[key] = (weights[key] ?: 0) + weight
        }
        history.forEach { add(it.artist, it.playCount.coerceAtLeast(1)) }
        favorites.forEach { add(it.artist, 2) }
        library.forEach { add(it.artist, 1) }
        return weights.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { displayNames[it.key].orEmpty() })
            .mapNotNull { displayNames[it.key] }
            .distinct()
            .take(limit.coerceIn(1, MAX_CANDIDATES))
    }

    fun selectedArtistsSummary(settings: MusicTasteSettings): String =
        settings.likedArtists.joinToString(" / ").ifBlank { MusicTasteText.ARTISTS_EMPTY }

    fun selectedLanguagesSummary(settings: MusicTasteSettings): String =
        settings.likedLanguages.joinToString(" / ").ifBlank { "未选择" }

    fun mergeIntoDaily(prefs: DailyPreferences, taste: MusicTasteSettings): DailyPreferences {
        val safeTaste = taste.sanitized()
        val blockedNorm = prefs.blockedArtists.map { normalizeDailyName(it) }.toSet()
        val keptArtists = safeTaste.likedArtists.filter { normalizeDailyName(it) !in blockedNorm }.toSet()
        return prefs.copy(
            likedArtists = keptArtists,
            likedLanguages = safeTaste.likedLanguages,
        ).sanitized()
    }
}

object MusicTasteStore {
    fun load(context: Context): MusicTasteSettings {
        val raw = context.getSharedPreferences(MusicTasteRules.PREFS, Context.MODE_PRIVATE)
            .getString(MusicTasteRules.KEY, null)
        return decode(raw).sanitized()
    }

    fun save(context: Context, settings: MusicTasteSettings): Boolean {
        return context.getSharedPreferences(MusicTasteRules.PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(MusicTasteRules.KEY, encode(settings.sanitized()))
            .commit()
    }

    fun markOnboardingDone(context: Context, settings: MusicTasteSettings): MusicTasteSettings {
        val next = settings.copy(onboardingDone = true, updatedAt = System.currentTimeMillis()).sanitized()
        save(context, next)
        return next
    }

    internal fun encode(settings: MusicTasteSettings): String {
        val safe = settings.sanitized()
        return JSONObject().apply {
            put("likedArtists", JSONArray().apply { safe.likedArtists.forEach { put(it) } })
            put("likedLanguages", JSONArray().apply { safe.likedLanguages.forEach { put(it) } })
            put("onboardingDone", safe.onboardingDone)
            put("updatedAt", safe.updatedAt)
        }.toString()
    }

    internal fun decode(raw: String?): MusicTasteSettings {
        if (raw.isNullOrBlank()) return MusicTasteSettings()
        return runCatching {
            val json = JSONObject(raw)
            fun readSet(key: String): Set<String> {
                val array = json.optJSONArray(key) ?: return emptySet()
                val result = linkedSetOf<String>()
                for (i in 0 until array.length()) {
                    val value = array.optString(i).trim()
                    if (value.isNotEmpty()) result += value
                }
                return result
            }
            MusicTasteSettings(
                likedArtists = readSet("likedArtists"),
                likedLanguages = readSet("likedLanguages"),
                onboardingDone = json.optBoolean("onboardingDone", false),
                updatedAt = json.optLong("updatedAt", 0L),
            ).sanitized()
        }.getOrDefault(MusicTasteSettings())
    }
}