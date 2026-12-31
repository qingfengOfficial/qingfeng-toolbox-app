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
    const val KUGOU = "酷狗"
    const val NETEASE = "网易云"
    const val MIGU = "咪咕"
    /** 播放页可选音源（与取链链路支持范围一致；自动=多平台择优，其余=严格按所选平台）。 */
    val SELECTABLE_SOURCES = listOf(AUTO, JS, QQ, KUWO, KUGOU, NETEASE, MIGU)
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

    /** 把偏好名称/取链码率标签/平台 level 统一成用户可读的音质名。 */
    fun qualityDisplayName(value: String): String = when (value.trim().lowercase()) {
        AUTO, "" -> "自动"
        "flac", "lossless", LOSSLESS -> "无损 FLAC"
        "320k", "exhigh", EXTREME -> "极高 320k"
        "192k", "higher", HIGH -> "高品 192k"
        "128k", "standard", STANDARD -> "标准 128k"
        "96k", "96", ULTRA_SAVER -> "极省 96k"
        else -> value
    }

    /** 是否发生降档（实际码率档低于用户所选）；用于明确提示“所选音质当前音源不提供”。 */
    fun isQualityDowngraded(requestedName: String, actualQuality: String): Boolean {
        val requested = brFor(requestedName)
        val actual = brFor(actualQuality)
        return actual < requested
    }

    /** 音源偏好的用户可读名称。取链结果里的具体平台仍用 MusicPlaybackResolver.platformLabel。 */
    fun sourceDisplayName(source: String): String = when (source) {
        AUTO -> "自动音源"
        JS -> "JS 音源"
        QQ -> "QQ 音乐"
        KUWO -> "酷我音乐"
        KUGOU -> "酷狗音乐"
        NETEASE -> "网易云音乐"
        MIGU -> "咪咕音乐"
        else -> source.ifBlank { "在线音源" }
    }
}
