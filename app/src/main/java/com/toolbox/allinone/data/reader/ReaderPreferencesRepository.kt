package com.toolbox.allinone.data.reader

import android.content.Context
import com.toolbox.allinone.domain.ReaderPreferencesGateway
import com.toolbox.allinone.reader.ReaderBookmark
import com.toolbox.allinone.reader.ReaderFontFamily
import com.toolbox.allinone.reader.ReaderPreferences
import com.toolbox.allinone.reader.ReaderPageTurnMode
import com.toolbox.allinone.reader.ReaderTheme
import com.toolbox.allinone.reader.ReaderTextAlignment
import org.json.JSONArray
import org.json.JSONObject

class ReaderPreferencesRepository(context: Context) : ReaderPreferencesGateway {
    private val prefs = context.applicationContext.getSharedPreferences("reader_preferences", Context.MODE_PRIVATE)
    private val defaults = context.applicationContext.getSharedPreferences("reader_default_preferences", Context.MODE_PRIVATE)

    override suspend fun load(uri: String): ReaderPreferences = ReaderPreferences(
        fontSizeSp = prefs.getFloat(key(uri, "font"), defaults.getFloat("font", 18f)),
        lineSpacing = prefs.getFloat(key(uri, "line"), defaults.getFloat("line", 1.6f)),
        theme = runCatching {
            ReaderTheme.valueOf(
                prefs.getString(key(uri, "theme"), defaults.getString("theme", ReaderTheme.PAPER.name))
                    ?: ReaderTheme.PAPER.name
            )
        }.getOrDefault(ReaderTheme.PAPER),
        keepScreenOn = prefs.getBoolean(key(uri, "keepOn"), defaults.getBoolean("keep_on", false)),
        volumeKeyTurn = prefs.getBoolean(key(uri, "volumeKeyTurn"), defaults.getBoolean("volume_key_turn", false)),
        fontUri = prefs.getString(key(uri, "fontUri"), defaults.getString("font_uri", null)),
        fontFamily = runCatching {
            ReaderFontFamily.valueOf(
                prefs.getString(key(uri, "fontFamily"), defaults.getString("font_family", ReaderFontFamily.SYSTEM.name))
                    ?: ReaderFontFamily.SYSTEM.name
            )
        }.getOrDefault(ReaderFontFamily.SYSTEM),
        horizontalMarginDp = prefs.getFloat(key(uri, "margin"), defaults.getFloat("margin", 22f)).coerceIn(8f, 42f),
        firstLineIndent = prefs.getBoolean(key(uri, "indent"), defaults.getBoolean("indent", true)),
        textAlignment = runCatching {
            ReaderTextAlignment.valueOf(prefs.getString(key(uri, "alignment"), defaults.getString("alignment", ReaderTextAlignment.JUSTIFY.name)) ?: ReaderTextAlignment.JUSTIFY.name)
        }.getOrDefault(ReaderTextAlignment.JUSTIFY),
        screenBrightness = prefs.getFloat(key(uri, "brightness"), defaults.getFloat("brightness", -1f)).let { if (it < 0f) -1f else it.coerceIn(0.15f, 1f) },
        speechRate = prefs.getFloat(key(uri, "speechRate"), defaults.getFloat("speech_rate", 1f)).coerceIn(0.7f, 1.6f),
        pageTurnMode = runCatching {
            ReaderPageTurnMode.valueOf(
                prefs.getString(key(uri, "pageTurnMode"), defaults.getString("page_turn_mode", ReaderPageTurnMode.TAP_ZONES.name))
                    ?: ReaderPageTurnMode.TAP_ZONES.name
            )
        }.getOrDefault(ReaderPageTurnMode.TAP_ZONES),
        assetTreeUri = prefs.getString(key(uri, "assetTreeUri"), null),
        paragraphSpacing = prefs.getFloat(key(uri, "para"), defaults.getFloat("para", 0.45f)).coerceIn(0f, 1.2f),
        letterSpacing = prefs.getFloat(key(uri, "letter"), defaults.getFloat("letter", 0.02f)).coerceIn(0f, 0.2f),
        showPageFurniture = prefs.getBoolean(key(uri, "furniture"), defaults.getBoolean("furniture", true)),
        autoTurnSeconds = prefs.getInt(key(uri, "autoTurnSeconds"), defaults.getInt("auto_turn_seconds", 0))
            .let { if (it in setOf(5, 10, 15, 30)) it else 0 },
    )

    override suspend fun save(uri: String, preferences: ReaderPreferences) {
        prefs.edit()
            .putFloat(key(uri, "font"), preferences.fontSizeSp.coerceIn(12f, 32f))
            .putFloat(key(uri, "line"), preferences.lineSpacing.coerceIn(1f, 2.4f))
            .putString(key(uri, "theme"), preferences.theme.name)
            .putBoolean(key(uri, "keepOn"), preferences.keepScreenOn)
            .putBoolean(key(uri, "volumeKeyTurn"), preferences.volumeKeyTurn)
            .putString(key(uri, "fontUri"), preferences.fontUri)
            .putString(key(uri, "fontFamily"), preferences.fontFamily.name)
            .putFloat(key(uri, "margin"), preferences.horizontalMarginDp.coerceIn(8f, 42f))
            .putBoolean(key(uri, "indent"), preferences.firstLineIndent)
            .putString(key(uri, "alignment"), preferences.textAlignment.name)
            .putFloat(key(uri, "brightness"), if (preferences.screenBrightness < 0f) -1f else preferences.screenBrightness.coerceIn(0.15f, 1f))
            .putFloat(key(uri, "speechRate"), preferences.speechRate.coerceIn(0.7f, 1.6f))
            .putString(key(uri, "pageTurnMode"), preferences.pageTurnMode.name)
            .putString(key(uri, "assetTreeUri"), preferences.assetTreeUri)
            .putFloat(key(uri, "para"), preferences.paragraphSpacing.coerceIn(0f, 1.2f))
            .putFloat(key(uri, "letter"), preferences.letterSpacing.coerceIn(0f, 0.2f))
            .putBoolean(key(uri, "furniture"), preferences.showPageFurniture)
            .putInt(key(uri, "autoTurnSeconds"), preferences.normalizedAutoTurnSeconds)
            .apply()
    }

    override suspend fun toggleBookmark(
        uri: String,
        position: Int,
        label: String,
        chapterIndex: Int,
        charOffset: Int,
    ): Boolean {
        val current = bookmarks(uri).toMutableList()
        val index = current.indexOfFirst { it.chapterIndex == chapterIndex && it.charOffset == charOffset }
        val added = index < 0
        if (added) current.add(ReaderBookmark(position, label, charOffset, chapterIndex)) else current.removeAt(index)
        saveBookmarks(uri, current)
        return added
    }

    override suspend fun bookmarks(uri: String): List<ReaderBookmark> {
        val raw = prefs.getString(key(uri, "bookmarks"), "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val legacyPosition = item.optInt("position")
                    add(
                        ReaderBookmark(
                            position = legacyPosition,
                            label = item.optString("label"),
                            charOffset = item.optInt("charOffset", -1).let { if (it < 0) -1 else it },
                            chapterIndex = item.optInt("chapterIndex", 0).coerceAtLeast(0),
                        )
                    )
                }
            }.sortedBy { it.position }
        }.getOrDefault(emptyList())
    }

    private fun saveBookmarks(uri: String, values: List<ReaderBookmark>) {
        val array = JSONArray()
        values.take(100).forEach { bookmark ->
            array.put(JSONObject().apply {
                put("position", bookmark.position)
                put("label", bookmark.label)
                put("charOffset", bookmark.charOffset)
                put("chapterIndex", bookmark.chapterIndex.coerceAtLeast(0))
            })
        }
        prefs.edit().putString(key(uri, "bookmarks"), array.toString()).apply()
    }

    private fun key(uri: String, field: String): String = "${uri.hashCode()}_$field"
}
