package com.toolbox.allinone.media

/**
 * 音乐列表/播放页的音质角标统一口径。
 *
 * 之前各入口各写一套：网易云 /cloudsearch 把 320k 标成 SQ，排行榜和歌单又完全不标；
 * LX 的 QQ/酷狗结果只带平台标，音质标永远为空。这里统一成一套规则，拿不到码率就不显示，
 * 不再用“自动音质”冒充实际命中音质。
 */
fun musicQualityTagForBr(br: Int): String = when {
    br >= 1_000_000 -> "母带"
    br >= 900_000 -> "SQ"
    br >= 192_000 -> "HQ"
    else -> ""
}

/** LX 搜索/榜单的 qualityTypes → 角标；flac24bit 优先于 flac，320k 为 HQ，128k 不标。 */
fun musicQualityTagForVariants(variants: List<LxMusicResolver.LxQualityVariant>): String = when {
    variants.any { it.type.equals("master", ignoreCase = true) } -> "母带"
    variants.any { it.type.startsWith("atmos", ignoreCase = true) } -> "全景声"
    variants.any { it.type.equals("flac24bit", ignoreCase = true) || it.type.equals("hires", ignoreCase = true) } -> "Hi-Res"
    variants.any { it.type.equals("flac", ignoreCase = true) } -> "SQ"
    variants.any { it.type.equals("320k", ignoreCase = true) } -> "HQ"
    else -> ""
}
