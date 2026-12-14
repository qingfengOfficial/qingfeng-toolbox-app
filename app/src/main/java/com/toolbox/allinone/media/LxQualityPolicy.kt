package com.toolbox.allinone.media

/**
 * LX 音源质量协商。
 * 行为设计参考 LX Music Mobile v1.9.2 的质量等级与能力协商方式；本文件为 Kotlin 独立实现。
 */
object LxQualityPolicy {
    /** 从高到低排列，未知质量不会被错误映射成无损。 */
    val qualityOrder: List<String> = listOf(
        "master", "atmos_plus", "atmos", "flac24bit", "flac", "wav", "ape", "320k", "192k", "128k",
    )

    fun normalize(value: String?): String? {
        val text = value?.trim()?.lowercase(java.util.Locale.ROOT).orEmpty()
        if (text.isBlank()) return null
        // LX 上游兼容旧音质元数据：flac32bit 也归一为 flac24bit。
        // 去分隔符只用于别名识别，未知标签仍不猜测，避免把未知格式误标成无损。
        val compact = text.replace(Regex("[\\s_-]+"), "")
        return when (compact) {
            "master", "臻品母带", "母带", "masters" -> "master"
            "atmos", "全景声", "杜比全景声" -> "atmos"
            "atmosplus", "atmos_plus", "全景声plus", "全景声+" -> "atmos_plus"
            "lossless", "无损", "flaclossless" -> "flac"
            "hires", "24bit", "flac24", "flac24bit", "flac32", "flac32bit" -> "flac24bit"
            "320", "320kbps", "mp3320" -> "320k"
            "192", "192kbps", "mp3192" -> "192k"
            "128", "128kbps", "mp3128" -> "128k"
            else -> compact.takeIf { it in qualityOrder }
        }
    }

    /**
     * 选择不高于用户请求档位的首个受支持质量；若源只提供更高档位，则选该源最低可用档，
     * 避免把“只有一个可用档”误判成无音源。空能力列表表示脚本未声明能力，沿用请求值。
     */
    fun select(requested: String, supported: List<String>): String {
        val requestedQuality = normalize(requested) ?: "128k"
        val available = supported.mapNotNull(::normalize).distinct()
        if (available.isEmpty()) return requestedQuality

        val targetIndex = qualityOrder.indexOf(requestedQuality).let { if (it < 0) qualityOrder.lastIndex else it }
        val supportedAtOrBelow = qualityOrder.drop(targetIndex).firstOrNull { it in available }
        if (supportedAtOrBelow != null) return supportedAtOrBelow
        return available.maxByOrNull { qualityOrder.indexOf(it).let { index -> if (index < 0) Int.MAX_VALUE else index } }
            ?: requestedQuality
    }

    fun isSupported(requested: String, supported: List<String>): Boolean {
        val normalized = normalize(requested) ?: return false
        return supported.mapNotNull(::normalize).contains(normalized)
    }
}
