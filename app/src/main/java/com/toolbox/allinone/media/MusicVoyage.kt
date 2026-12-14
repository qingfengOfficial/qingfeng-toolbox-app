package com.toolbox.allinone.media

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import com.toolbox.allinone.ui.theme.QfVoyagePalette

/**
 * Voyage 风格音乐视觉令牌。
 *
 * 设计依据来自 Voyage 1.0.17 的米纸底 + 陶土红品牌色（见 reports/reference/voyage_icon.png）：
 * - 浅色：米纸 / 暖白卡片 / 深墨文字 / 陶土红强调；
 * - 深色：深咖啡底 / 焦糖卡片 / 米白文字 / 更亮的陶土红；
 * - 强调色不跟随用户自定义主题，切到 Voyage 样式时音乐模块固定使用这一套暖色。
 *
 * 这里只放静态颜色与画刷，不放可组合内容；页面级组件见 MusicVoyageUi.kt。
 */
object MusicVoyage {

    /** 品牌陶土红。 */
    val Clay = QfVoyagePalette.Clay
    val ClayLight = QfVoyagePalette.ClayLight
    val ClayDeep = QfVoyagePalette.ClayDeep
    val Amber = QfVoyagePalette.Amber

    /** 浅色纸面。 */
    val Paper = QfVoyagePalette.Paper
    val PaperRaised = QfVoyagePalette.PaperRaised
    val PaperCard = QfVoyagePalette.PaperCard
    val PaperLine = QfVoyagePalette.PaperLine
    val Ink = QfVoyagePalette.Ink
    val InkMuted = QfVoyagePalette.InkMuted

    /** 深色咖啡底。 */
    val Espresso = QfVoyagePalette.Espresso
    val EspressoRaised = QfVoyagePalette.EspressoRaised
    val EspressoCard = QfVoyagePalette.EspressoCard
    val EspressoLine = QfVoyagePalette.EspressoLine
    val Cream = QfVoyagePalette.Cream
    val CreamMuted = QfVoyagePalette.CreamMuted

    fun paper(isDark: Boolean): Color = if (isDark) Espresso else Paper
    fun raised(isDark: Boolean): Color = if (isDark) EspressoRaised else PaperRaised
    fun card(isDark: Boolean): Color = if (isDark) EspressoCard else PaperCard
    fun line(isDark: Boolean): Color = if (isDark) EspressoLine else PaperLine
    fun ink(isDark: Boolean): Color = if (isDark) Cream else Ink
    fun muted(isDark: Boolean): Color = if (isDark) CreamMuted else InkMuted
    fun accent(isDark: Boolean): Color = if (isDark) ClayLight else Clay

    /** 顶部/底部悬浮件底色：近实色纸面，不再用高透明玻璃，避免在米纸上泛灰。 */
    fun panelBrush(isDark: Boolean): Brush = Brush.verticalGradient(
        listOf(
            raised(isDark),
            card(isDark),
        )
    )

    /** 主推荐卡：陶土红到焦糖的编辑感渐变。 */
    fun heroBrush(isDark: Boolean): Brush = Brush.linearGradient(
        listOf(
            if (isDark) Color(0xFF6E3224) else ClayDeep,
            if (isDark) Color(0xFF3A2118) else Clay,
            if (isDark) Color(0xFF231711) else Color(0xFFD77A54),
        )
    )

    /** 页面底色：米纸轻微纵向渐层，不是纯色块。 */
    fun pageBrush(isDark: Boolean): Brush = Brush.verticalGradient(
        listOf(
            if (isDark) Color(0xFF181310) else Color(0xFFF7F1E6),
            paper(isDark),
            if (isDark) Color(0xFF100D0B) else Color(0xFFEDE3D3),
        )
    )

    /** 播放页顶部情绪光：封面色与陶土红混合。 */
    fun playerBrush(cover: Color, isDark: Boolean): Brush = Brush.verticalGradient(
        0f to cover.copy(alpha = if (isDark) 0.40f else 0.34f),
        0.34f to if (isDark) Color(0xFF211813) else Color(0xFF3A2419),
        1f to if (isDark) Color(0xFF0D0A08) else Color(0xFF140E0B),
    )

    /** 编辑感标题字体；中文在系统衬线族上会落到 Noto Serif CJK。 */
    val DisplayFamily: FontFamily = FontFamily.Serif
}
