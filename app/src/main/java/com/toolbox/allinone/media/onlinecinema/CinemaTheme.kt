package com.toolbox.allinone.media.onlinecinema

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
 * 清风影厅自有主题作用域：深夜蓝影院配色 + 自己的形状/字阶/Qf 风格令牌。
 * 影厅页与独立播放器路由都必须进入，避免菜单、按钮、弹窗沿用全局主题的圆角与配色。
 */
@Composable
fun CinemaThemeScope(content: @Composable () -> Unit) {
    CinemaThemeScope(LocalThemeDark.current, content)
}

@Composable
fun CinemaThemeScope(dark: Boolean, content: @Composable () -> Unit) {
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
            colorScheme = cinemaColorScheme(dark),
            shapes = shapes,
            typography = typography,
        ) {
            MochiMaterialTheme(useMochiControls = true) { content() }
        }
    }
}
