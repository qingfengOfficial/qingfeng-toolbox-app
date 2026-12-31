package com.toolbox.allinone.reader

enum class ReaderTheme { SYSTEM, PAPER, SEPIA, GREEN, NIGHT, OLED }
enum class ReaderTextAlignment { JUSTIFY, LEFT }

/**
 * TAP_ZONES / HORIZONTAL_SWIPE / IOS_CURL / COVER / SLIDE 使用固定分页；
 * VERTICAL_SCROLL 保留连续布局。
 *
 * COVER、SLIDE 对照 Legado `CoverPageDelegate` / `SlidePageDelegate` 的位移关系实现，
 * 见 [com.toolbox.allinone.reader.ReaderPageTurnSurface]。
 */
enum class ReaderPageTurnMode { TAP_ZONES, HORIZONTAL_SWIPE, IOS_CURL, COVER, SLIDE, VERTICAL_SCROLL }

/** 底栏进度条口径：本章内进度 / 全书进度。 */
enum class ReaderProgressScope { CHAPTER, BOOK }

/**
 * 内置字体族。SYSTEM 沿用系统无衬线体，SERIF/SANS/MONO 取 Android 自带字族，
 * 与 Legado 的「字体-选择字体文件」互补：没有字体文件时也能一键换阅读气质。
 */
enum class ReaderFontFamily { SYSTEM, SERIF, SANS, MONO }

/**
 * 一键排版方案。参考墨读/Readest 的「紧凑—标准—舒适—宽松」四档：
 * 把字号、行距、段距、页边距打包成一组，省去逐项拖滑块。
 */
enum class ReaderLayoutPreset(
    val label: String,
    val fontSizeSp: Float,
    val lineSpacing: Float,
    val paragraphSpacing: Float,
    val horizontalMarginDp: Float,
) {
    COMPACT("紧凑", 15f, 1.35f, 0.25f, 16f),
    STANDARD("标准", 17f, 1.55f, 0.45f, 22f),
    AIRY("舒适", 18f, 1.8f, 0.55f, 24f),
    LOOSE("宽松", 19f, 2.05f, 0.7f, 26f),
    ;

    fun applyTo(preferences: ReaderPreferences): ReaderPreferences = preferences.copy(
        fontSizeSp = fontSizeSp,
        lineSpacing = lineSpacing,
        paragraphSpacing = paragraphSpacing,
        horizontalMarginDp = horizontalMarginDp,
    )

    fun matches(preferences: ReaderPreferences): Boolean =
        kotlin.math.abs(preferences.fontSizeSp - fontSizeSp) < 0.01f &&
            kotlin.math.abs(preferences.lineSpacing - lineSpacing) < 0.01f &&
            kotlin.math.abs(preferences.paragraphSpacing - paragraphSpacing) < 0.01f &&
            kotlin.math.abs(preferences.horizontalMarginDp - horizontalMarginDp) < 0.01f
}

/** 内置字族到 Android Typeface 的映射；SYSTEM 返回 null 表示沿用默认字体。 */
fun ReaderFontFamily.toTypeface(): android.graphics.Typeface? = when (this) {
    ReaderFontFamily.SYSTEM -> null
    ReaderFontFamily.SERIF -> android.graphics.Typeface.SERIF
    ReaderFontFamily.SANS -> android.graphics.Typeface.SANS_SERIF
    ReaderFontFamily.MONO -> android.graphics.Typeface.MONOSPACE
}

data class ReaderPreferences(
    val fontSizeSp: Float = 17f,
    val lineSpacing: Float = 1.55f,
    val theme: ReaderTheme = ReaderTheme.SYSTEM,
    val keepScreenOn: Boolean = false,
    /** 阅读页可用音量键翻页（上=上一页，下=下一页）；默认关闭，避免影响系统音量。 */
    val volumeKeyTurn: Boolean = false,
    /** Optional SAF font URI; per-book preferences can override the device default. */
    val fontUri: String? = null,
    /** 内置字体族；fontUri 非空时以导入的字体文件为准。 */
    val fontFamily: ReaderFontFamily = ReaderFontFamily.SYSTEM,
    /** Horizontal body inset in dp; kept per book so long-form reading remains comfortable. */
    val horizontalMarginDp: Float = 22f,
    /** First-line indentation for each paragraph. */
    val firstLineIndent: Boolean = true,
    val textAlignment: ReaderTextAlignment = ReaderTextAlignment.JUSTIFY,
    /** -1 means use system brightness; otherwise 0.15..1.0. */
    val screenBrightness: Float = -1f,
    /** System TTS rate multiplier, independent from the audio/video player speed. */
    val speechRate: Float = 1f,
    /** TAP_ZONES keeps the familiar left/right tap navigation as the default. */
    val pageTurnMode: ReaderPageTurnMode = ReaderPageTurnMode.TAP_ZONES,
    /** Optional user-granted SAF folder for sibling images referenced by a local HTML/XHTML book. */
    val assetTreeUri: String? = null,
    /** 段落之间的额外留白，按行高倍数计（0 表示段间不空，1.2 约等于空出一行）。 */
    val paragraphSpacing: Float = 0.45f,
    /** 字间距，按字号倍数计（em）；0.02 约等于正文微松，0 为字体默认。 */
    val letterSpacing: Float = 0.02f,
    /** 页眉页脚：章节名、页码、本章进度、时间与电量。 */
    val showPageFurniture: Boolean = true,
    /** R62：自动翻页间隔秒数；0 = 关闭，允许 5/10/15/30。 */
    val autoTurnSeconds: Int = 0,
) {
    val normalizedAutoTurnSeconds: Int
        get() = if (autoTurnSeconds in setOf(5, 10, 15, 30)) autoTurnSeconds else 0
}

data class ReaderBookmark(
    /** Legacy pixel position retained for the document previewer. */
    val position: Int,
    val label: String,
    /** Character anchor used by the novel reader so layout changes do not invalidate bookmarks. */
    val charOffset: Int = -1,
    /** Remote-source chapter index; zero for single-document files. */
    val chapterIndex: Int = 0,
)
