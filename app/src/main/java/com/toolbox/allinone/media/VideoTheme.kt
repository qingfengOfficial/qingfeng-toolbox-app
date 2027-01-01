package com.toolbox.allinone.media

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.toolbox.allinone.ui.theme.LocalThemeDark

/**
 * 视频模块自有主题作用域。
 *
 * 视频中心、短剧页、云端影视源弹窗等入口必须共用同一套视频配色，不能因为
 * 从独立路由进入而退回全局主题；音乐、阅读、影厅各自维护自己的主题，互不串色。
 */
@Composable
internal fun VideoThemeScope(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = videoColorScheme(LocalThemeDark.current), content = content)
}
