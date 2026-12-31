@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.toolbox.allinone.ui.screens

import androidx.compose.foundation.layout.height
import com.toolbox.allinone.ui.theme.QfWavyProgress
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.navigation.NavController
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import com.toolbox.allinone.ui.theme.ToolAccentColor
import com.toolbox.allinone.ui.theme.qfClickable
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.basic.MochiTextField



/**
 * 快捷入口选择器：首页固定 8 个格子，由用户从全部工具里挑（含归并入口里的二级页）。
 * 顺序按添加先后，想换位置就移除再添加——比拖拽更稳，手指也不会挡住格子。
 */
@Composable
fun QuickToolPickerScreen(navController: NavController) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE) }
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "quick_tool_routes" || key == "tool_layout_hidden") revision++
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    var query by remember { mutableStateOf("") }
    var sorting by remember { mutableStateOf(false) }
    val quickListState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(quickListState) { from, to ->
        val current = ToolLayoutStore.quickRoutes(context).toMutableList()
        val fromIndex = current.indexOf(from.key as? String)
        val toIndex = current.indexOf(to.key as? String)
        if (fromIndex >= 0 && toIndex >= 0 && fromIndex != toIndex) {
            val moved = current.removeAt(fromIndex)
            current.add(toIndex.coerceIn(0, current.size), moved)
            ToolLayoutStore.setQuickRoutes(context, current)
        }
    }
    val selected = remember(revision) { ToolLayoutStore.quickRoutes(context) }
    val hidden = remember(revision) { ToolLayoutStore.hiddenRoutes(context) }
    // 一级入口优先，合集内的二级工具（时钟 / 待办 / 小说阅读等）也可直接设为快捷入口。
    val candidates = remember {
        toolItems.filterNot { it.hiddenInGrid } + toolItems.filter { it.hiddenInGrid }
    }
    val selectedSet = selected.toSet()
    val full = selected.size >= ToolLayoutStore.QUICK_LIMIT
    val filtered = remember(query, revision) {
        candidates.filter { tool ->
            query.isBlank() ||
                tool.name.contains(query, true) ||
                tool.description.contains(query, true) ||
                tool.category.contains(query, true)
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        QfTopAppBarBack(
            onBack = { navController.popBackStack() },
            title = "快捷工具",
            subtitle = "首页快捷入口 · 最多 ${ToolLayoutStore.QUICK_LIMIT} 个",
            actions = {
                TextButton(onClick = { ToolLayoutStore.resetQuick(context) }) {
                    Icon(Icons.Default.Restore, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("恢复默认")
                }
            }
        )
        LazyColumn(
            state = quickListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                MochiListCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("已选 ${selected.size}/${ToolLayoutStore.QUICK_LIMIT}", fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { sorting = !sorting }, enabled = selected.size > 1) {
                                Text(if (sorting) "完成排序" else "调整顺序")
                            }
                        }
                        Text(
                            when {
                                sorting -> "长按右侧手柄拖动，或点 ↑ ↓ 微调；修改会立即同步到首页，无需保存。"
                                full -> "已满，移除一个再添加"
                                else -> "点下方工具添加或移除"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (full && !sorting) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        QfWavyProgress(
                            progress = { selected.size.toFloat() / ToolLayoutStore.QUICK_LIMIT },
                            modifier = Modifier.fillMaxWidth().height(16.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            waving = full
                        )
                    }
                }
            }
            item {
                QfSectionHeader(
                    if (sorting) "首页顺序" else "首页格子",
                    if (sorting) "从上到下对应首页从左到右、从上到下" else "按添加顺序从左到右排列，可点「调整顺序」前移/后移"
                )
            }
            if (selected.isEmpty()) {
                item {
                    Text(
                        "还没有快捷入口，从下面挑几个常用的。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (sorting) {
                items(selected.size, key = { index -> selected[index] }) { index ->
                    val route = selected[index]
                    val tool = candidates.firstOrNull { it.route == route }
                    if (tool != null) {
                        ReorderableItem(state = reorderState, key = route) { isDragging ->
                            SelectedQuickSortRow(
                                tool = tool,
                                index = index,
                                canMoveUp = index > 0,
                                canMoveDown = index < selected.lastIndex,
                                onMoveUp = { ToolLayoutStore.moveQuick(context, route, -1) },
                                onMoveDown = { ToolLayoutStore.moveQuick(context, route, 1) },
                                dragHandleModifier = Modifier.draggableHandle(),
                                dragging = isDragging,
                            )
                        }
                    }
                }
            } else {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        selected.chunked(4).forEach { rowRoutes ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                rowRoutes.forEach { route ->
                                    val tool = candidates.firstOrNull { it.route == route }
                                    if (tool != null) {
                                        SelectedQuickCell(tool, Modifier.weight(1f)) {
                                            ToolLayoutStore.toggleQuick(context, route)
                                        }
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                                repeat(4 - rowRoutes.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
            item {
                MochiTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "搜索工具名称或分类",
                    singleLine = true,
                    leading = { Icon(Icons.Default.Search, null, Modifier.size(19.dp)) },
                    shape = RoundedCornerShape(16.dp),
                )
            }
            item {
                QfSectionHeader("全部工具", "共 ${filtered.size} 项 · 合集内功能也可设为快捷入口")
            }
            items(filtered, key = { it.route }) { tool ->
                QuickCandidateRow(
                    tool = tool,
                    selected = tool.route in selectedSet,
                    enabled = tool.route in selectedSet || !full,
                    hidden = tool.route in hidden,
                    onToggle = { ToolLayoutStore.toggleQuick(context, tool.route) }
                )
            }
        }
    }
}

@Composable
private fun SelectedQuickSortRow(
    tool: ToolItem,
    index: Int,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    dragHandleModifier: Modifier = Modifier,
    dragging: Boolean = false,
) {
    val accent = ToolAccentColor(tool.category)
    MochiListCard(modifier = Modifier.fillMaxWidth().then(if (dragging) Modifier.zIndex(1f) else Modifier)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "${index + 1}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(22.dp),
            )
            Surface(shape = RoundedCornerShape(10.dp), color = accent.copy(alpha = 0.13f)) {
                Icon(tool.icon, null, tint = accent, modifier = Modifier.padding(7.dp).size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(
                tool.name,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onMoveUp, enabled = canMoveUp, modifier = Modifier.size(44.dp)) {
                Icon(
                    Icons.Default.KeyboardArrowUp,
                    contentDescription = "上移 ${tool.name}",
                    tint = if (canMoveUp) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.30f),
                )
            }
            IconButton(onClick = onMoveDown, enabled = canMoveDown, modifier = Modifier.size(44.dp)) {
                Icon(
                    Icons.Default.KeyboardArrowDown,
                    contentDescription = "下移 ${tool.name}",
                    tint = if (canMoveDown) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.30f),
                )
            }
            Icon(
                Icons.Default.DragIndicator,
                contentDescription = "长按拖动 ${tool.name}",
                tint = if (dragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = dragHandleModifier.size(34.dp).padding(start = 4.dp),
            )
        }
    }
}

@Composable
private fun SelectedQuickCell(tool: ToolItem, modifier: Modifier, onRemove: () -> Unit) {
    val accent = ToolAccentColor(tool.category)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box {
            Surface(
                modifier = Modifier.size(50.dp),
                shape = RoundedCornerShape(16.dp),
                color = accent.copy(alpha = 0.13f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(tool.icon, null, Modifier.size(22.dp), tint = accent)
                }
            }
            Box(
                modifier = Modifier.align(Alignment.TopEnd).size(44.dp).qfClickable(onRemove),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier.size(20.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Icon(Icons.Default.Close, "移除 ${tool.name}", Modifier.padding(3.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Text(
            tool.name,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickCandidateRow(
    tool: ToolItem,
    selected: Boolean,
    enabled: Boolean,
    hidden: Boolean,
    onToggle: () -> Unit
) {
    val accent = ToolAccentColor(tool.category)
    MochiListCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(shape = RoundedCornerShape(11.dp), color = accent.copy(alpha = 0.13f)) {
                Icon(tool.icon, null, tint = accent, modifier = Modifier.padding(8.dp).size(19.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    tool.name,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    buildString {
                        append(tool.category)
                        if (tool.hiddenInGrid) append(" · 合集内")
                        if (hidden) append(" · 已隐藏")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            IconButton(onClick = onToggle, enabled = enabled, modifier = Modifier.size(44.dp)) {
                Icon(
                    if (selected) Icons.Default.CheckCircle else Icons.Default.AddCircleOutline,
                    contentDescription = if (selected) "移除 ${tool.name}" else "添加 ${tool.name}",
                    tint = when {
                        selected -> MaterialTheme.colorScheme.primary
                        enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    },
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
