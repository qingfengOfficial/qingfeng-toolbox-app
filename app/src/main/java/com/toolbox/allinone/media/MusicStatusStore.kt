package com.toolbox.allinone.media

import android.content.Context

/** R98：状态栏歌词设置持久化（qf_music_status，本机 SharedPreferences）。 */
object MusicStatusStore {
    private const val PREFS = "qf_music_status"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_ALBUM = "include_album"
    private const val KEY_CASTING = "show_when_casting"
    private const val KEY_CREDITS = "hide_credits"
    private const val KEY_FOLLOW_OFFSET = "follow_offset"
    private const val KEY_KARAOKE = "karaoke"
    private const val KEY_OFFSET_DP = "offset_dp"
    private const val KEY_TITLE_FALLBACK = "title_fallback"
    val DEFAULTS = MusicStatusSettings()

    fun load(context: Context): MusicStatusSettings {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return MusicStatusRules.sanitize(
            MusicStatusSettings(
                enabled = prefs.getBoolean(KEY_ENABLED, DEFAULTS.enabled),
                includeAlbum = prefs.getBoolean(KEY_ALBUM, DEFAULTS.includeAlbum),
                showWhenCasting = prefs.getBoolean(KEY_CASTING, DEFAULTS.showWhenCasting),
                hideCredits = prefs.getBoolean(KEY_CREDITS, DEFAULTS.hideCredits),
                followOffset = prefs.getBoolean(KEY_FOLLOW_OFFSET, DEFAULTS.followOffset),
                karaoke = prefs.getBoolean(KEY_KARAOKE, DEFAULTS.karaoke),
                offsetDp = prefs.getInt(KEY_OFFSET_DP, DEFAULTS.offsetDp),
                titleFallback = prefs.getBoolean(KEY_TITLE_FALLBACK, DEFAULTS.titleFallback),
            )
        )
    }

    fun save(context: Context, settings: MusicStatusSettings): MusicStatusSettings {
        val safe = MusicStatusRules.sanitize(settings)
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, safe.enabled)
            .putBoolean(KEY_ALBUM, safe.includeAlbum)
            .putBoolean(KEY_CASTING, safe.showWhenCasting)
            .putBoolean(KEY_CREDITS, safe.hideCredits)
            .putBoolean(KEY_FOLLOW_OFFSET, safe.followOffset)
            .putBoolean(KEY_KARAOKE, safe.karaoke)
            .putInt(KEY_OFFSET_DP, safe.offsetDp)
            .putBoolean(KEY_TITLE_FALLBACK, safe.titleFallback)
            .apply()
        return safe
    }

    fun reset(context: Context): MusicStatusSettings = save(context, DEFAULTS)
}
