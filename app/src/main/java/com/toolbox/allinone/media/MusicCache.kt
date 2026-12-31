package com.toolbox.allinone.media

import java.util.Locale
import kotlin.math.roundToInt

/**
 * R93：参考应用 1.1.5 `music_cache_*`（13 条）的缓存设置文案与纯规则。
 * 纯 Kotlin（仅 java.util.Locale / kotlin.math），无 Android import、无网络、无参考品牌。
 */
object MusicCacheText {
    // 参考应用 1.1.5 music_cache_*（9 条静态 + 4 条模板，共 13 条）
    const val CLEAR = "清除缓存"
    const val CLEARED = "缓存已清除"
    const val CONFIRM = "确定"
    const val CUSTOM = "自定义"
    const val EMPTY = "暂无缓存"
    const val LIMIT = "缓存上限"
    const val TOGGLE = "边听边缓存"
    const val TOGGLE_DESC = "缓存已播放的歌曲、歌词与封面"
    const val UNLIMITED = "无上限"

    fun range(min: String, max: String): String =
        String.format(Locale.ROOT, "可设 %1\$s 至 %2\$s", min, max)

    fun reserve(size: String): String =
        String.format(Locale.ROOT, "不设上限时仍为系统保留 %1\$s 可用空间", size)

    fun tooLarge(max: String): String =
        String.format(Locale.ROOT, "不能大于 %1\$s", max)

    fun tooSmall(min: String): String =
        String.format(Locale.ROOT, "不能小于 %1\$s", min)

    // 清风补充的自有文案（不冒充参考应用原字符串）
    const val TITLE = "缓存设置"
    const val CURRENT = "当前占用"
    const val CUSTOM_TITLE = "自定义缓存上限"
    const val CUSTOM_HINT = "上限（MB）"
    const val CUSTOM_APPLY = "应用"
    const val CANCEL = "取消"
    const val CLEAR_CONFIRM_TITLE = "清除音乐缓存？"
    const val CLEAR_CONFIRM_TEXT = "将移除已缓存的音频数据，不影响收藏、歌单与已下载文件。"
    const val DISABLED_HINT = "已关闭：播放时不写入音频缓存"
    const val INVALID_INPUT = "请输入整数（MB）"
    const val LIMIT_SAVED = "上限已保存"
}

/** 本机缓存配置：默认保持旧行为（开启，512 MB）。 */
data class MusicCacheConfig(
    val enabled: Boolean = true,
    val limitBytes: Long = MusicCacheRules.DEFAULT_BYTES,
)

enum class MusicCacheLimitError { OK, EMPTY, INVALID, TOO_SMALL, TOO_LARGE }

data class MusicCacheLimitCheck(
    val bytes: Long?,
    val error: MusicCacheLimitError?,
)

/** 缓存上限与流量规则（全部纯函数，便于静态镜像核对）。 */
object MusicCacheRules {
    const val MB = 1024L * 1024L
    const val MIN_BYTES = 64L * MB
    const val MAX_BYTES = 2L * 1024L * MB
    const val DEFAULT_BYTES = 512L * MB
    const val RESERVE_BYTES = 512L * MB

    /** 0 以下统一表示无固定上限（仍由系统保留空间约束）。 */
    const val UNLIMITED_BYTES = -1L

    val PRESETS_BYTES: List<Long> = listOf(128L * MB, 256L * MB, 512L * MB, 1024L * MB)

    /** 脏数据回落默认值；无上限哨兵值保持。 */
    fun normalizeLimitBytes(raw: Long): Long = when {
        raw <= 0L -> UNLIMITED_BYTES
        raw in MIN_BYTES..MAX_BYTES -> raw
        else -> DEFAULT_BYTES
    }

    fun isUnlimited(limitBytes: Long): Boolean = limitBytes <= 0L

    fun limitForDisplay(limitBytes: Long): String =
        if (isUnlimited(limitBytes)) MusicCacheText.UNLIMITED else formatBytes(limitBytes)

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return formatUnit(kb, "KB")
        val mb = kb / 1024.0
        if (mb < 1024.0) return formatUnit(mb, "MB")
        return formatUnit(mb / 1024.0, "GB")
    }

    private fun formatUnit(value: Double, unit: String): String {
        val rounded = (value * 10.0).roundToInt() / 10.0
        val text = if (rounded == rounded.toLong().toDouble()) {
            rounded.toLong().toString()
        } else {
            String.format(Locale.ROOT, "%.1f", rounded)
        }
        return "$text $unit"
    }

    /** 只接受正整数 MB；字符串过宽时返回 null，避免乘法溢出。 */
    fun parseMegabytes(text: String): Long? {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.any { !it.isDigit() }) return null
        val mb = trimmed.toLongOrNull() ?: return null
        if (mb <= 0L || mb > 1_048_576L) return null
        return mb * MB
    }

    fun validateMegabytes(text: String): MusicCacheLimitCheck {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            return MusicCacheLimitCheck(null, MusicCacheLimitError.EMPTY)
        }
        val bytes = parseMegabytes(trimmed)
            ?: return MusicCacheLimitCheck(null, MusicCacheLimitError.INVALID)
        return when {
            bytes < MIN_BYTES -> MusicCacheLimitCheck(null, MusicCacheLimitError.TOO_SMALL)
            bytes > MAX_BYTES -> MusicCacheLimitCheck(null, MusicCacheLimitError.TOO_LARGE)
            else -> MusicCacheLimitCheck(bytes, MusicCacheLimitError.OK)
        }
    }

    fun errorMessage(error: MusicCacheLimitError?): String? = when (error) {
        MusicCacheLimitError.TOO_SMALL -> MusicCacheText.tooSmall(formatBytes(MIN_BYTES))
        MusicCacheLimitError.TOO_LARGE -> MusicCacheText.tooLarge(formatBytes(MAX_BYTES))
        MusicCacheLimitError.EMPTY, MusicCacheLimitError.INVALID -> MusicCacheText.INVALID_INPUT
        else -> null
    }

    fun rangeText(): String = MusicCacheText.range(formatBytes(MIN_BYTES), formatBytes(MAX_BYTES))

    fun reserveText(): String = MusicCacheText.reserve(formatBytes(RESERVE_BYTES))

    /**
     * 驱逐器使用的实际上限：固定上限直接返回；无上限时按「当前缓存 + 可用空间 - 系统保留」计算，
     * 驱逐过程中两者之和恒定，因此最终仍会为系统保留 RESERVE_BYTES 可用空间。
     */
    fun effectiveLimitBytes(
        configuredLimitBytes: Long,
        currentCacheBytes: Long,
        usableSpaceBytes: Long,
    ): Long {
        if (configuredLimitBytes > 0L) return configuredLimitBytes
        return (currentCacheBytes + usableSpaceBytes - RESERVE_BYTES).coerceAtLeast(0L)
    }
}

/**
 * 运行时策略快照：由仓库初始化/设置面板保存时更新，驱逐器与数据源开关无锁读取。
 */
object MusicCacheRuntime {
    @Volatile
    var enabled: Boolean = true

    @Volatile
    var limitBytes: Long = MusicCacheRules.DEFAULT_BYTES

    fun update(config: MusicCacheConfig) {
        enabled = config.enabled
        limitBytes = MusicCacheRules.normalizeLimitBytes(config.limitBytes)
    }

    fun snapshot(): MusicCacheConfig = MusicCacheConfig(enabled = enabled, limitBytes = limitBytes)
}