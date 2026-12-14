package com.toolbox.allinone.media

import android.content.Context

/** 音乐播放偏好：音质、播放行为统一由这里读写，避免页面各自硬编码。 */
object MusicPlaybackPreferences {
    private const val PREFS = "music_playback_preferences"
    private const val QUALITY = "quality_name"
    private const val SOURCE = "source_name"
    private const val PLAY_MODE = "play_mode"
    private const val NETWORK_MODE = "network_mode"
    private const val SPEED = "playback_speed"
    const val AUTO = "自动"
    const val JS = "JS"
    const val QQ = "QQ"
    const val KUWO = "酷我"
    const val NETEASE = "网易云"
    const val ULTRA_SAVER = "极省"
    const val STANDARD = "标准"
    const val HIGH = "高品"
    const val EXTREME = "极高"
    const val LOSSLESS = "无损"

    fun networkMode(context: Context): String = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString(NETWORK_MODE, MusicNetworkPolicy.SMART) ?: MusicNetworkPolicy.SMART

    fun saveNetworkMode(context: Context, mode: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(NETWORK_MODE, mode).apply()
    }

    fun effectiveQualityName(context: Context, requested: String): String =
        MusicNetworkPolicy.effectiveQuality(context, requested)

    fun effectiveBr(context: Context, requested: String): Int =
        brFor(effectiveQualityName(context, requested))

    fun qualityName(context: Context): String = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString(QUALITY, AUTO) ?: AUTO
    fun saveQuality(context: Context, name: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(QUALITY, name).apply()
    }
    fun sourceName(context: Context): String = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString(SOURCE, AUTO) ?: AUTO
    fun saveSource(context: Context, name: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(SOURCE, name).apply()
    }


    fun playMode(context: Context): String = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString(PLAY_MODE, "sequence") ?: "sequence"

    /** 播放倍速记忆：切歌、重进 App 都沿用上次倍速，不再每次回到 1.0x。 */
    fun speed(context: Context): Float = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getFloat(SPEED, 1f).coerceIn(0.5f, 3f)

    fun saveSpeed(context: Context, speed: Float) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putFloat(SPEED, speed.coerceIn(0.5f, 3f)).apply()
    }

    fun savePlayMode(context: Context, mode: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(PLAY_MODE, mode).apply()
    }

    /**
     * 音质 → 码率。入参兼容两套词表（历史原因两种都出现在链路里）：
     *  - 质量名：标准 / 高品 / 极高 / 无损 / 自动
     *  - 质量标签（取链结果写入 playbackQuality）：128k / 192k / 320k / flac，以及网易云 level：standard / higher / exhigh / lossless
     * 只认前者会让 "320k" 落进 else 分支被降成 192k（播放失败恢复链曾因此降质）。
     */
    fun brFor(name: String): Int = when (name.trim().lowercase()) {
        HIGH, "192k", "higher" -> 192_000
        EXTREME, "320k", "exhigh" -> 320_000
        LOSSLESS, "flac", "lossless" -> 999_000
        STANDARD, "128k", "standard" -> 128_000
        // 【省流量】极省档：96k（有损最低听感档），比标准 128k 再省约 25%
        ULTRA_SAVER, "96k", "96" -> 96_000
        // 【省流量】默认音质 320k → 192k（高品）：流量省约 40%，听感差异极小；用户可在音质面板自行调回极高/无损
        else -> 192_000
    }

    fun qualityLabelForBr(br: Int): String = when {
        br >= 900_000 -> LOSSLESS
        br >= 320_000 -> EXTREME
        br >= 192_000 -> HIGH
        br >= 128_000 -> STANDARD
        else -> ULTRA_SAVER
    }
}
