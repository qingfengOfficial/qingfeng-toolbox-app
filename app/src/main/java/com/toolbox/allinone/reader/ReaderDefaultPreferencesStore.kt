package com.toolbox.allinone.reader

import android.content.Context

/** User-wide defaults used for books that do not yet have per-book overrides. */
class ReaderDefaultPreferencesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("reader_default_preferences", Context.MODE_PRIVATE)

    fun load(): ReaderPreferences = ReaderPreferences(
        fontSizeSp = prefs.getFloat("font", 18f),
        lineSpacing = prefs.getFloat("line", 1.6f),
        theme = runCatching { ReaderTheme.valueOf(prefs.getString("theme", ReaderTheme.PAPER.name) ?: ReaderTheme.PAPER.name) }.getOrDefault(ReaderTheme.PAPER),
        keepScreenOn = prefs.getBoolean("keep_on", false),
        volumeKeyTurn = prefs.getBoolean("volume_key_turn", false),
        fontUri = prefs.getString("font_uri", null),
        fontFamily = runCatching { ReaderFontFamily.valueOf(prefs.getString("font_family", ReaderFontFamily.SYSTEM.name) ?: ReaderFontFamily.SYSTEM.name) }.getOrDefault(ReaderFontFamily.SYSTEM),
        horizontalMarginDp = prefs.getFloat("margin", 22f).coerceIn(8f, 42f),
        firstLineIndent = prefs.getBoolean("indent", true),
        textAlignment = runCatching { ReaderTextAlignment.valueOf(prefs.getString("alignment", ReaderTextAlignment.JUSTIFY.name) ?: ReaderTextAlignment.JUSTIFY.name) }
            .getOrDefault(ReaderTextAlignment.JUSTIFY),
        screenBrightness = prefs.getFloat("brightness", -1f).let { if (it < 0f) -1f else it.coerceIn(0.15f, 1f) },
        speechRate = prefs.getFloat("speech_rate", 1f).coerceIn(0.7f, 1.6f),
        pageTurnMode = runCatching { ReaderPageTurnMode.valueOf(prefs.getString("page_turn_mode", ReaderPageTurnMode.TAP_ZONES.name) ?: ReaderPageTurnMode.TAP_ZONES.name) }.getOrDefault(ReaderPageTurnMode.TAP_ZONES),
        assetTreeUri = prefs.getString("asset_tree_uri", null),
        paragraphSpacing = prefs.getFloat("para", 0.45f).coerceIn(0f, 1.2f),
        letterSpacing = prefs.getFloat("letter", 0.02f).coerceIn(0f, 0.2f),
        showPageFurniture = prefs.getBoolean("furniture", true),
        autoTurnSeconds = prefs.getInt("auto_turn_seconds", 0).let { if (it in setOf(5, 10, 15, 30)) it else 0 },
    )

    fun save(value: ReaderPreferences) {
        prefs.edit()
            .putFloat("font", value.fontSizeSp.coerceIn(12f, 32f))
            .putFloat("line", value.lineSpacing.coerceIn(1f, 2.4f))
            .putString("theme", value.theme.name)
            .putBoolean("keep_on", value.keepScreenOn)
            .putBoolean("volume_key_turn", value.volumeKeyTurn)
            .putString("font_uri", value.fontUri)
            .putString("font_family", value.fontFamily.name)
            .putFloat("margin", value.horizontalMarginDp.coerceIn(8f, 42f))
            .putBoolean("indent", value.firstLineIndent)
            .putString("alignment", value.textAlignment.name)
            .putFloat("brightness", if (value.screenBrightness < 0f) -1f else value.screenBrightness.coerceIn(0.15f, 1f))
            .putFloat("speech_rate", value.speechRate.coerceIn(0.7f, 1.6f))
            .putString("page_turn_mode", value.pageTurnMode.name)
            .putString("asset_tree_uri", value.assetTreeUri)
            .putFloat("para", value.paragraphSpacing.coerceIn(0f, 1.2f))
            .putFloat("letter", value.letterSpacing.coerceIn(0f, 0.2f))
            .putBoolean("furniture", value.showPageFurniture)
            .putInt("auto_turn_seconds", value.normalizedAutoTurnSeconds)
            .apply()
    }
}
