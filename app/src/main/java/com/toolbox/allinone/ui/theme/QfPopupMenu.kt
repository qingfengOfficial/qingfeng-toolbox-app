package com.toolbox.allinone.ui.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 全局统一弹出菜单。
 *
 * M3 原生 DropdownMenu 使用默认小圆角容器，和 AlertDialog / ModalBottomSheet 的
 * QfPopupDefaults 圆角割裂（在 iOS / 液态玻璃主题下尤其像「方形」）。所有页面的
 * 下拉菜单 / 三点「更多」菜单都走这里，统一容器形状、表面色、阴影与内边距。
 *
 * @param minWidth 内容最小宽度，避免纯图标/短文案菜单过窄；全宽菜单可传 0.dp。
 * @param fillWidth 内容是否撑满外层 modifier 宽度（如全宽单位选择器）。
 */
@Composable
fun QfDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    minWidth: Dp = 172.dp,
    fillWidth: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(vertical = 6.dp),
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
            modifier = Modifier
                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier.widthIn(min = minWidth))
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            content = content,
        )
    }
}
