package com.toolbox.allinone.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.LocalThemeDark

/**
 * 音乐模块统一弹层菜单：跟随「音乐主题」而不是全局菜单样式。
 *
 * 暖纸使用实色纸卡 + 20dp 圆角，iOS/液态玻璃使用分组浮层卡 + 连续圆角，
 * 原生使用音乐中性容器色；不再落回 M3 默认紫色 surfaceContainerHigh 与全局圆角。
 */
@Composable
internal fun MusicDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = LocalThemeDark.current
    MaterialTheme(colorScheme = musicColorScheme(dark)) {
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            shape = musicDialogShape(),
            containerColor = musicMenuContainerColor(dark),
            tonalElevation = 0.dp,
            shadowElevation = if (MusicThemeState.isVoyage()) 4.dp else 10.dp,
        ) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                Column(
                    modifier = Modifier.widthIn(min = 172.dp).padding(vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    content = content,
                )
            }
        }
    }
}

@Composable
private fun musicMenuContainerColor(dark: Boolean): Color = when {
    MusicThemeState.isVoyage() -> MusicVoyage.card(dark)
    MusicThemeState.isIos() || MusicThemeState.style == "glass" ->
        if (dark) Color(0xFF2C2C2E) else Color.White
    else -> MaterialTheme.colorScheme.surfaceContainerHigh
}
