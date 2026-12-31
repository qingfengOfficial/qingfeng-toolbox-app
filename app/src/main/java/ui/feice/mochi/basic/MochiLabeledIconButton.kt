// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0
//
// R130 适配说明（清风工具箱）：
// 上游 main 分支的 MochiLabeledIconButton 直接调用核心库 internal 的 ButtonCore / bodyGlassSpec /
// IconLabel。官方 0.7.0 AAR 中这些符号仍为 internal，无法直接调用。本文件按上游公开 API 与外观语义
// 做等价实现：圆形图标按钮复用 0.7.0 公开的 MochiIconButton，下方标签使用 MochiTheme 脚注字阶；
// 整格可点击与无障碍角色保持一致。未纳入依赖菜单内核的 MochiLabeledIconDropdown。

package ui.feice.mochi.basic

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiTheme

/**
 * 圆形图标按钮，下面带一行小字，适合把几个常用操作并排放在一起（如「分享」「下载」「更多」）。
 *
 * 点图标和点文字效果相同；[label] 同时作为读屏名称。并排摆放时可给每个按钮设置
 * `Modifier.weight(1f)`，并保持 `Row` 顶部对齐。
 *
 * @param onClick 点击图标或文字时调用。
 * @param label 图标下面的文字，最多两行，超出以省略号结尾。
 * @param enabled 是否可点击；禁用时图标与文字一起变淡。
 * @param style 圆形按钮的强调程度与默认配色。
 * @param colors 圆形按钮配色，默认按 [style] 取主题颜色。
 * @param size 圆形按钮直径，不包含文字。
 * @param icon 按钮内的图标，居中显示；名称由 [label] 提供。
 */
@Composable
public fun MochiLabeledIconButton(
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: MochiButtonStyle = MochiButtonStyle.Tonal,
    colors: MochiButtonColors = MochiButtonDefaults.colors(style),
    size: Dp = MochiButtonDefaults.IconSize,
    icon: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val labelColor = LocalContentColor.current.copy(alpha = if (enabled) 1f else 0.45f)
    Column(
        modifier = modifier
            .defaultMinSize(minWidth = 64.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MochiIconButton(
            onClick = onClick,
            enabled = enabled,
            style = style,
            colors = colors,
            cornerRadius = null,
            size = size,
            modifier = Modifier.clearAndSetSemantics {},
        ) {
            Box(contentAlignment = Alignment.Center) { icon() }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            color = labelColor,
            style = MochiTheme.textStyles.footnote,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 96.dp).padding(horizontal = 2.dp),
        )
    }
}