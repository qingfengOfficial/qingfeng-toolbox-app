package com.toolbox.allinone.media

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.LocalQfPopupCorner
import com.toolbox.allinone.ui.theme.LocalQfShapeScale
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.ui.theme.LocalThemeFontFamilyChoice
import com.toolbox.allinone.ui.theme.LocalThemeStyle
import com.toolbox.allinone.ui.theme.QfShapeScale
import com.toolbox.allinone.ui.theme.ThemeStyle
import com.toolbox.allinone.ui.theme.qfShapesForStyle
import com.toolbox.allinone.ui.theme.qfThemeTypography
import ui.feice.mochi.material3.MochiMaterialTheme

/**
 * 视频模块自有主题作用域。
 *
 * 视频中心、短剧页、云端影视源弹窗等入口必须共用同一套视频配色，不能因为
 * 从独立路由进入而退回全局主题；音乐、阅读、影厅各自维护自己的主题，互不串色。
 * 同时覆盖形状、字阶与 Qf 风格令牌，避免全局暖纸衬线 / iOS 连续圆角渗入视频页面。
 */
@Composable
internal fun VideoThemeScope(content: @Composable () -> Unit) {
    VideoThemeScope(LocalThemeDark.current, content)
}

@Composable
internal fun VideoThemeScope(dark: Boolean, content: @Composable () -> Unit) {
    val style = ThemeStyle.NATIVE
    val scale = remember {
        QfShapeScale(extraSmall = 8.dp, small = 12.dp, medium = 16.dp, large = 20.dp, extraLarge = 24.dp)
    }
    val shapes = remember { qfShapesForStyle(style, scale) }
    val fontChoice = LocalThemeFontFamilyChoice.current
    val typography = remember(fontChoice) { qfThemeTypography(style, fontChoice) }
    CompositionLocalProvider(
        LocalThemeStyle provides style,
        LocalQfShapeScale provides scale,
        LocalQfPopupCorner provides 24.dp,
    ) {
        MaterialTheme(
            colorScheme = videoColorScheme(dark),
            shapes = shapes,
            typography = typography,
        ) {
            MochiMaterialTheme(useMochiControls = true) { content() }
        }
    }
}
