package com.toolbox.allinone.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import com.toolbox.allinone.ui.theme.QfFilledTonalButton as FilledTonalButton
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.feel.feelEnter
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiSegmentedControl


@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun QfTopAppBar(
    title: @Composable () -> Unit,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {}
) {
    val style = LocalThemeStyle.current
    val barModifier = Modifier
        .fillMaxWidth()
        .padding(
            horizontal = androidx.compose.ui.res.dimensionResource(com.toolbox.allinone.R.dimen.qf_top_bar_horizontal_margin),
            vertical = androidx.compose.ui.res.dimensionResource(com.toolbox.allinone.R.dimen.qf_top_bar_vertical_margin)
        )
    val barColors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
        containerColor = Color.Transparent,
        scrolledContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
        actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
    )
    if (style == ThemeStyle.GLASS) {
        // R125：玻璃主题的顶栏是浮层栏，走 Regular 中性玻璃（Haze 模糊 + 顶沿高光 + 细描边高光）。
        QfHazeGlassSurface(
            modifier = barModifier,
            shape = QfCardDefaults.shape,
            tintAlpha = 0.66f,
        ) {
            CompositionLocalProvider(LocalQfInTopBar provides true) {
                TopAppBar(title = title, navigationIcon = navigationIcon, actions = actions, colors = barColors)
            }
        }
    } else {
        // iOS 顶栏是实色分组栏（无描边无阴影）；其它主题保持原卡片材质。
        Surface(
            modifier = barModifier,
            shape = QfCardDefaults.shape,
            color = MaterialTheme.colorScheme.surface.copy(alpha = QfCardDefaults.surfaceAlpha),
            border = QfCardDefaults.border,
            tonalElevation = 0.dp,
            shadowElevation = QfCardDefaults.shadow
        ) {
            CompositionLocalProvider(LocalQfInTopBar provides true) {
                TopAppBar(title = title, navigationIcon = navigationIcon, actions = actions, colors = barColors)
            }
        }
    }
}

/**
 * 返回型顶栏的标准写法：标题 + 可选副标题 + 右侧动作。
 * 46 个页面里凡是「有一条返回箭头」的，都不该再各写一遍 IconButton 和两行标题。
 */
@Composable
fun QfTopAppBarBack(
    onBack: () -> Unit,
    title: String,
    subtitle: String? = null,
    backEnabled: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {}
) {
    QfTopAppBar(
        title = {
            Column {
                Text(
                    title,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        navigationIcon = {
            QfIconButton(onClick = onBack, enabled = backEnabled) {
                Icon(Icons.Default.ArrowBack, contentDescription = "返回")
            }
        },
        actions = actions
    )
}

/**
 * 清风 v2.0 统一的“功能视觉锚点”。
 * 每个功能页都可以复用这一套头部，而不用重新发明卡片、颜色和状态布局。
 */
@Composable
fun FeatureHero(
    title: String,
    subtitle: String,
    icon: ImageVector,
    eyebrow: String = "清风工具",
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    trailing: (@Composable BoxScope.() -> Unit)? = null,
    titleContent: (@Composable () -> Unit)? = null
) {
    QfSurface(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = QfShape.medium,
                color = accent.copy(alpha = 0.12f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(eyebrow, style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.SemiBold)
                if (titleContent != null) {
                    titleContent()
                } else {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            trailing?.let { Box(contentAlignment = Alignment.Center, content = it) }
        }
    }
}


@Composable
fun QfSectionHeader(
    title: String,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val style = LocalThemeStyle.current
    val marker = style == ThemeStyle.VOYAGE || style == ThemeStyle.IOS
    Row(
        modifier = modifier.fillMaxWidth().feelEnter(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (marker) 8.dp else 12.dp)
    ) {
        if (marker) {
            // 主题章节标记统一用色点（与首页分类小标题同一语言），不再使用易被误读成卡片边线的竖条。
            Box(
                Modifier
                    .size(if (style == ThemeStyle.VOYAGE) 6.dp else 5.dp)
                    .background(
                        MaterialTheme.colorScheme.primary.copy(alpha = if (style == ThemeStyle.VOYAGE) 0.92f else 0.72f),
                        QfShape.capsule
                    )
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (style == ThemeStyle.IOS || style == ThemeStyle.GLASS || style == ThemeStyle.GOOGLE) FontWeight.SemiBold else FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            subtitle?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        action?.invoke()
    }
}

@Composable
fun QfMetricHero(
    title: String,
    value: String,
    caption: String,
    icon: ImageVector,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    // 官方 mochi-compose 规范：正文卡片为实色分组画布，不放装饰渐变/柔光，也不跑无限循环呼吸动画。
    QfSurface(modifier = modifier) {
        Row(
            Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                modifier = Modifier.size(54.dp),
                shape = QfShape.medium,
                color = accent.copy(alpha = 0.14f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = accent, modifier = Modifier.size(26.dp))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            trailing?.invoke()
        }
    }
}

@Composable
fun QfEmptyState(
    title: String,
    message: String,
    icon: ImageVector,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    QfSurface(modifier = modifier) {
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.size(58.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(28.dp))
                }
            }
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 4,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis
            )
            if (actionLabel != null && onAction != null) {
                FilledTonalButton(onClick = onAction, modifier = Modifier.padding(top = 4.dp)) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun QfActionPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.qfClickable(onClick),
        shape = CircleShape,
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.20f))
    ) {
        Row(
            modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = accent, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun QfSegmentedTabs(
    items: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val current = selectedIndex.coerceIn(0, items.lastIndex)
    val haptics = LocalHapticFeedback.current
    val hapticEnabled = LocalHapticEnabled.current
    val selectWithHaptic: (Int) -> Unit = { index ->
        if (index != current) {
            if (hapticEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSelected(index)
        }
    }
    if (items.size in 2..5) {
        // 官方 mochi-compose 规范：2–5 个短选项必选其一使用 MochiSegmentedControl（自带果冻滑块、触感与无障碍）。
        val immutableItems = remember(items) { items.toImmutableList() }
        MochiSegmentedControl(
            selectedIndex = current,
            onSelect = { index -> if (index != current) onSelected(index) },
            items = immutableItems,
            modifier = modifier.fillMaxWidth(),
        )
        return
    }
    if (items.size <= 4) {
        // Material 3 Expressive 连接式按钮组：选中项形变为胶囊，切换时自带形状过渡。
        ButtonGroup(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            items.forEachIndexed { index, text ->
                val selected = index == current
                val shape = when {
                    index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes(
                        checkedShape = ButtonGroupDefaults.connectedButtonCheckedShape
                    )
                    index == items.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes(
                        checkedShape = ButtonGroupDefaults.connectedButtonCheckedShape
                    )
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes(
                        checkedShape = ButtonGroupDefaults.connectedButtonCheckedShape
                    )
                }
                ToggleButton(
                    checked = selected,
                    onCheckedChange = { if (!selected) selectWithHaptic(index) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shapes = shape,
                    colors = ToggleButtonDefaults.tonalToggleButtonColors(),
                ) {
                    Text(
                        text,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    } else {
        // 超过 4 项改为可横向滚动的独立 ToggleButton，保持 44dp 触控高度不压缩。
        Row(
            modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items.forEachIndexed { index, text ->
                val selected = index == current
                ToggleButton(
                    checked = selected,
                    onCheckedChange = { if (!selected) selectWithHaptic(index) },
                    modifier = Modifier.widthIn(min = 88.dp).heightIn(min = 48.dp),
                    shapes = ToggleButtonDefaults.shapes(),
                    colors = ToggleButtonDefaults.tonalToggleButtonColors(),
                ) {
                    Text(
                        text,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun QfStatTile(
    title: String,
    value: String,
    icon: ImageVector,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    QfSurface(modifier = modifier) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(Modifier.size(38.dp), shape = QfShape.small, color = accent.copy(alpha = 0.12f)) {
                Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = accent, modifier = Modifier.size(20.dp)) }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun FeatureStatusChip(
    text: String,
    icon: ImageVector = Icons.Default.AutoAwesome,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.24f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = accent)
            Text(text, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun ToolAccentColor(category: String): Color {
    // 暖纸主题下把工具分类色收进暖色纸面谱系，避免米纸底上出现高饱和的彩虹色块。
    if (LocalThemeStyle.current == ThemeStyle.VOYAGE) {
        return when (category) {
            "计算" -> QfVoyagePalette.Clay
            "文本" -> QfVoyagePalette.ClayDeep
            "文件" -> QfVoyagePalette.Amber
            "阅读", "成长" -> Color(0xFF7A7F4E)
            "媒体" -> Color(0xFFA85B68)
            "生活" -> Color(0xFFA96B3C)
            "测量" -> Color(0xFF687B74)
            "设计" -> Color(0xFF8A5A6E)
            "系统" -> Color(0xFF5F6E7A)
            "数据" -> QfVoyagePalette.Amber
            else -> QfVoyagePalette.Clay
        }
    }
    return when (category) {
        "计算" -> MaterialTheme.colorScheme.primary
        "文本" -> MaterialTheme.colorScheme.tertiary
        "文件" -> Color(0xFFB26824)
        "阅读" -> Color(0xFF3B8B58)
        "媒体" -> Color(0xFFB64D85)
        "生活" -> MaterialTheme.colorScheme.secondary
        "测量" -> Color(0xFF0C8F86)
        "设计" -> Color(0xFF7C58C7)
        "系统" -> Color(0xFF3A78C2)
        "数据" -> Color(0xFFB26824)
        "成长" -> Color(0xFF3B8B58)
        else -> MaterialTheme.colorScheme.primary
    }
}

@Composable
fun SectionSurface(
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    content: @Composable ColumnScope.() -> Unit
) {
    QfSurface(modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(accent.copy(alpha = 0.15f), accent, accent.copy(alpha = 0.15f))
                        ),
                        RoundedCornerShape(99.dp)
                    )
            )
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}
