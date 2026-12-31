package com.toolbox.allinone.media

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.toolbox.allinone.ui.theme.QfDropdownMenu

/**
 * 音乐模块统一弹层菜单：委托全局 [QfDropdownMenu]，
 * 沿用全局弹窗圆角（iOS / 液态玻璃为连续 28dp 圆角，其余 24dp），
 * 与播放页/弹层及其它模块的菜单保持同一视觉语言。
 */
@Composable
internal fun MusicDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    QfDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        content = content,
    )
}
