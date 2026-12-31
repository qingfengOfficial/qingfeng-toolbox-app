package com.toolbox.allinone.media

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

/**
 * R103 歌词样式（music_lyrics_*）。
 *
 * 自有 Kotlin 实现：字号/字重/行高/字距/颜色/景深模糊/边缘淡出/发光/简洁歌词页与自定义字体。
 * 纯本地 SharedPreferences 持久化，不联网、不接入参考在线接口。
 */
enum class MusicLyricsWeight { REGULAR, MEDIUM, BOLD, BLACK }

enum class MusicLyricsColorSource { WHITE, ARTWORK, CUSTOM }

enum class MusicLyricsFont { SYSTEM, MONO, SERIF, CUSTOM }

data class MusicLyricsStyle(
    val fontSize: Int = 20,
    val weight: MusicLyricsWeight = MusicLyricsWeight.BOLD,
    val lineHeightPercent: Int = 140,
    val letterSpacing: Float = 0f,
    val anchor: Int = 2,
    val blurEnabled: Boolean = true,
    val blurStrength: Int = 12,
    val glowEnabled: Boolean = true,
    val fadeEnabled: Boolean = true,
    val colorSource: MusicLyricsColorSource = MusicLyricsColorSource.WHITE,
    val customColorArgb: Int = 0xFFFFD166.toInt(),
    /** 逐字播放时已唱部分的颜色（卡拉 OK 扫光颜色）。 */
    val karaokeColorArgb: Int = 0xFF4FC3F7.toInt(),
    val font: MusicLyricsFont = MusicLyricsFont.SYSTEM,
    val customFontPath: String = "",
    val customFontName: String = "",
    val simplePage: Boolean = false,
    val showTranslation: Boolean = true,
    val showRomanization: Boolean = false,
    val translationSize: Int = 13,
    val phoneticSize: Int = 11,
    val accompanimentSize: Int = 13,
    val scrollDurationMs: Int = 240,
    val matchCrossPlatform: Boolean = false,
)

/** 样式统一钳制入口，避免调用方漏掉边界检查。 */
fun MusicLyricsStyle.sanitized(): MusicLyricsStyle = MusicLyricsRules.sanitize(this)

object MusicLyricsRules {
    const val PREFS = "qf_music_lyrics_style"
    const val KEY = "style_json"
    const val MIN_FONT_SIZE = 14
    const val MAX_FONT_SIZE = 40
    const val MIN_LINE_HEIGHT = 100
    const val MAX_LINE_HEIGHT = 200
    const val MIN_LETTER_SPACING = -1f
    const val MAX_LETTER_SPACING = 4f
    const val MIN_ANCHOR = 0
    const val MAX_ANCHOR = 4
    const val MIN_BLUR = 0
    const val MAX_BLUR = 24
    const val MIN_TRANSLATION_SIZE = 10
    const val MAX_TRANSLATION_SIZE = 24
    const val MIN_PHONETIC_SIZE = 9
    const val MAX_PHONETIC_SIZE = 20
    const val MIN_ACCOMPANIMENT_SIZE = 9
    const val MAX_ACCOMPANIMENT_SIZE = 24
    const val MIN_SCROLL_DURATION = 0
    const val MAX_SCROLL_DURATION = 600
    const val ANCHOR_PREVIEW_LINES = 5

    /** 自选文字颜色的 6 个本地预设（ARGB）。 */
    val CUSTOM_COLORS: List<Int> = listOf(
        0xFFFFD166.toInt(),
        0xFFFF8A65.toInt(),
        0xFFEF5350.toInt(),
        0xFF66BB6A.toInt(),
        0xFF4FC3F7.toInt(),
        0xFFBA68C8.toInt(),
    )

    /** 逐字播放颜色的预设（明亮、深色播放页上可读）。 */
    val KARAOKE_COLORS: List<Int> = listOf(
        0xFFFFD166.toInt(),
        0xFF4FC3F7.toInt(),
        0xFFFF8A65.toInt(),
        0xFFFF6F91.toInt(),
        0xFF7EE787.toInt(),
        0xFFBA68C8.toInt(),
    )

    fun defaultStyle(): MusicLyricsStyle = MusicLyricsStyle().sanitized()

    fun sanitize(style: MusicLyricsStyle): MusicLyricsStyle {
        val hasCustomFont = style.customFontPath.isNotBlank()
        return style.copy(
            fontSize = style.fontSize.coerceIn(MIN_FONT_SIZE, MAX_FONT_SIZE),
            lineHeightPercent = style.lineHeightPercent.coerceIn(MIN_LINE_HEIGHT, MAX_LINE_HEIGHT),
            letterSpacing = style.letterSpacing.coerceIn(MIN_LETTER_SPACING, MAX_LETTER_SPACING),
            anchor = style.anchor.coerceIn(MIN_ANCHOR, MAX_ANCHOR),
            blurStrength = style.blurStrength.coerceIn(MIN_BLUR, MAX_BLUR),
            customColorArgb = style.customColorArgb.takeIf { it in CUSTOM_COLORS } ?: CUSTOM_COLORS.first(),
            karaokeColorArgb = style.karaokeColorArgb.takeIf { it in KARAOKE_COLORS } ?: KARAOKE_COLORS[1],
            font = if (style.font == MusicLyricsFont.CUSTOM && !hasCustomFont) MusicLyricsFont.SYSTEM else style.font,
            customFontPath = if (style.font == MusicLyricsFont.CUSTOM) style.customFontPath else "",
            customFontName = if (style.font == MusicLyricsFont.CUSTOM) style.customFontName.trim().take(60) else "",
            translationSize = style.translationSize.coerceIn(MIN_TRANSLATION_SIZE, MAX_TRANSLATION_SIZE),
            phoneticSize = style.phoneticSize.coerceIn(MIN_PHONETIC_SIZE, MAX_PHONETIC_SIZE),
            accompanimentSize = style.accompanimentSize.coerceIn(MIN_ACCOMPANIMENT_SIZE, MAX_ACCOMPANIMENT_SIZE),
            scrollDurationMs = style.scrollDurationMs.coerceIn(MIN_SCROLL_DURATION, MAX_SCROLL_DURATION),
        )
    }

    fun weightLabel(weight: MusicLyricsWeight): String = when (weight) {
        MusicLyricsWeight.REGULAR -> MusicLyricsText.WEIGHT_REGULAR
        MusicLyricsWeight.MEDIUM -> MusicLyricsText.WEIGHT_MEDIUM
        MusicLyricsWeight.BOLD -> MusicLyricsText.WEIGHT_BOLD
        MusicLyricsWeight.BLACK -> MusicLyricsText.WEIGHT_BLACK
    }

    fun fontLabel(style: MusicLyricsStyle): String = when (style.font) {
        MusicLyricsFont.SYSTEM -> MusicLyricsText.FONT_DEFAULT
        MusicLyricsFont.MONO -> MusicLyricsText.FONT_MONO
        MusicLyricsFont.SERIF -> MusicLyricsText.FONT_SERIF
        MusicLyricsFont.CUSTOM -> style.customFontName.ifBlank { MusicLyricsText.FONT_DEFAULT }
    }

    fun colorSourceLabel(source: MusicLyricsColorSource): String = when (source) {
        MusicLyricsColorSource.WHITE -> MusicLyricsText.COLOR_WHITE
        MusicLyricsColorSource.ARTWORK -> MusicLyricsText.COLOR_ARTWORK
        MusicLyricsColorSource.CUSTOM -> MusicLyricsText.COLOR_CUSTOM
    }

    fun styleSummary(style: MusicLyricsStyle): String = String.format(
        Locale.ROOT,
        MusicLyricsText.STYLE_SUMMARY,
        style.fontSize.coerceIn(MIN_FONT_SIZE, MAX_FONT_SIZE),
        weightLabel(style.weight),
    )

    fun activeFontSize(style: MusicLyricsStyle): Int = style.fontSize.coerceIn(MIN_FONT_SIZE, MAX_FONT_SIZE)

    fun inactiveFontSize(style: MusicLyricsStyle): Int =
        (activeFontSize(style) * 0.78f).roundToInt().coerceAtLeast(12)

    fun lineHeightSp(style: MusicLyricsStyle, fontSize: Int): Int =
        (fontSize * style.lineHeightPercent.coerceIn(MIN_LINE_HEIGHT, MAX_LINE_HEIGHT) / 100f)
            .roundToInt().coerceAtLeast(fontSize)

    fun scrollDurationText(style: MusicLyricsStyle): String =
        "${style.scrollDurationMs.coerceIn(MIN_SCROLL_DURATION, MAX_SCROLL_DURATION)} ms"

    fun anchorText(style: MusicLyricsStyle): String =
        "${style.anchor.coerceIn(MIN_ANCHOR, MAX_ANCHOR) + 1} / ${MAX_ANCHOR + 1}"

    fun formatFontDeleteConfirm(name: String): String = String.format(
        Locale.ROOT,
        MusicLyricsText.FONT_DELETE_CONFIRM,
        name.trim().ifBlank { MusicLyricsText.FONT_DEFAULT },
    )

    fun offsetButtonText(style: MusicLyricsStyle): String = MusicLyricsText.OFFSET_TRACK

    fun clampCustomColor(argb: Int): Int = argb.takeIf { it in CUSTOM_COLORS } ?: CUSTOM_COLORS.first()
}

object MusicLyricsStore {
    fun load(context: Context): MusicLyricsStyle {
        val raw = context.getSharedPreferences(MusicLyricsRules.PREFS, Context.MODE_PRIVATE)
            .getString(MusicLyricsRules.KEY, null)
        return decode(raw).sanitized()
    }

    fun save(context: Context, style: MusicLyricsStyle): MusicLyricsStyle {
        val safe = style.sanitized()
        context.getSharedPreferences(MusicLyricsRules.PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(MusicLyricsRules.KEY, encode(safe))
            .apply()
        return safe
    }

    fun reset(context: Context): MusicLyricsStyle = save(context, MusicLyricsRules.defaultStyle())

    internal fun encode(style: MusicLyricsStyle): String = JSONObject().apply {
        put("fontSize", style.fontSize)
        put("weight", style.weight.name)
        put("lineHeightPercent", style.lineHeightPercent)
        put("letterSpacing", style.letterSpacing.toDouble())
        put("anchor", style.anchor)
        put("blurEnabled", style.blurEnabled)
        put("blurStrength", style.blurStrength)
        put("glowEnabled", style.glowEnabled)
        put("fadeEnabled", style.fadeEnabled)
        put("colorSource", style.colorSource.name)
        put("customColorArgb", style.customColorArgb)
        put("karaokeColorArgb", style.karaokeColorArgb)
        put("font", style.font.name)
        put("customFontPath", style.customFontPath)
        put("customFontName", style.customFontName)
        put("simplePage", style.simplePage)
        put("showTranslation", style.showTranslation)
        put("showRomanization", style.showRomanization)
        put("translationSize", style.translationSize)
        put("phoneticSize", style.phoneticSize)
        put("accompanimentSize", style.accompanimentSize)
        put("scrollDurationMs", style.scrollDurationMs)
        put("matchCrossPlatform", style.matchCrossPlatform)
    }.toString()

    internal fun decode(raw: String?): MusicLyricsStyle {
        if (raw.isNullOrBlank()) return MusicLyricsStyle()
        return runCatching {
            val json = JSONObject(raw)
            MusicLyricsStyle(
                fontSize = json.optInt("fontSize", 20),
                weight = runCatching { MusicLyricsWeight.valueOf(json.optString("weight", "BOLD")) }
                    .getOrDefault(MusicLyricsWeight.BOLD),
                lineHeightPercent = json.optInt("lineHeightPercent", 140),
                letterSpacing = json.optDouble("letterSpacing", 0.0).toFloat(),
                anchor = json.optInt("anchor", 2),
                blurEnabled = json.optBoolean("blurEnabled", true),
                blurStrength = json.optInt("blurStrength", 12),
                glowEnabled = json.optBoolean("glowEnabled", true),
                fadeEnabled = json.optBoolean("fadeEnabled", true),
                colorSource = runCatching { MusicLyricsColorSource.valueOf(json.optString("colorSource", "WHITE")) }
                    .getOrDefault(MusicLyricsColorSource.WHITE),
                customColorArgb = json.optInt("customColorArgb", 0xFFFFD166.toInt()),
                karaokeColorArgb = json.optInt("karaokeColorArgb", 0xFF4FC3F7.toInt()),
                font = runCatching { MusicLyricsFont.valueOf(json.optString("font", "SYSTEM")) }
                    .getOrDefault(MusicLyricsFont.SYSTEM),
                customFontPath = json.optString("customFontPath", ""),
                customFontName = json.optString("customFontName", ""),
                simplePage = json.optBoolean("simplePage", false),
                showTranslation = json.optBoolean("showTranslation", true),
                showRomanization = json.optBoolean("showRomanization", false),
                translationSize = json.optInt("translationSize", 13),
                phoneticSize = json.optInt("phoneticSize", 11),
                accompanimentSize = json.optInt("accompanimentSize", 13),
                scrollDurationMs = json.optInt("scrollDurationMs", 240),
                matchCrossPlatform = json.optBoolean("matchCrossPlatform", false),
            )
        }.getOrDefault(MusicLyricsStyle())
    }
}

data class LyricsFontImportResult(
    val ok: Boolean,
    val path: String = "",
    val name: String = "",
    val message: String = MusicLyricsText.FONT_INVALID,
)

/** 自定义歌词字体：复制到应用私有目录并用 Typeface 校验，不新增存储权限。 */
object MusicLyricsFontStore {
    const val DIR_NAME = "lyrics-fonts"
    const val MAX_FONT_BYTES = 8L * 1024L * 1024L

    fun directory(context: Context): File = File(context.filesDir, DIR_NAME).apply { mkdirs() }

    suspend fun importFont(context: Context, uri: Uri): LyricsFontImportResult = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = DocumentFile.fromSingleUri(context, uri)?.name
                ?: uri.lastPathSegment?.substringAfterLast('/')
                ?: "字体"
            val cleanName = displayName.substringBeforeLast('.').trim().ifBlank { "字体" }.take(40)
            val target = File(directory(context), "lyrics-font-${System.currentTimeMillis()}.font")
            val temp = File(directory(context), "${target.name}.tmp")
            var total = 0L
            try {
                val input = context.contentResolver.openInputStream(uri)
                    ?: error("cannot open font")
                input.use { source ->
                    temp.outputStream().use { output ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val count = source.read(buffer)
                            if (count < 0) break
                            total += count
                            require(total <= MAX_FONT_BYTES) { "font too large" }
                            output.write(buffer, 0, count)
                        }
                    }
                }
                require(total > 0L) { "empty font" }
                Typeface.createFromFile(temp)
                if (target.exists()) target.delete()
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }
                LyricsFontImportResult(ok = true, path = target.absolutePath, name = cleanName, message = MusicLyricsText.FONT_IMPORTED)
            } catch (_: Throwable) {
                temp.delete()
                target.delete()
                LyricsFontImportResult(ok = false, message = MusicLyricsText.FONT_INVALID)
            }
        }.getOrElse { LyricsFontImportResult(ok = false, message = MusicLyricsText.FONT_INVALID) }
    }

    fun deleteFont(path: String) {
        if (path.isBlank()) return
        runCatching { File(path).takeIf { it.isFile }?.delete() }
    }

    fun resolveTypeface(style: MusicLyricsStyle): Typeface? = when (style.font) {
        MusicLyricsFont.MONO -> Typeface.MONOSPACE
        MusicLyricsFont.SERIF -> Typeface.SERIF
        MusicLyricsFont.CUSTOM -> File(style.customFontPath).takeIf { it.isFile }?.let { file ->
            runCatching { Typeface.createFromFile(file) }.getOrNull()
        }
        MusicLyricsFont.SYSTEM -> null
    }
}