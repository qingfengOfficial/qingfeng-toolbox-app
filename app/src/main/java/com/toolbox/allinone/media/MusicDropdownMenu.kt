package com.toolbox.allinone.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.QfPopupDefaults

/**
 * 音乐模块统一弹层菜单：沿用全局弹窗圆角（iOS / 液态玻璃为连续 28dp 圆角，其余 24dp），
 * 避免三点「更多」菜单落回 Material 默认方形样式，与播放页/弹层视觉割裂。
 */
@Composable
internal fun MusicDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        shape = QfPopupDefaults.dialogShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
        shadowElevation = 12.dp,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp).widthIn(min = 172.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            content = content,
        )
    }
}
