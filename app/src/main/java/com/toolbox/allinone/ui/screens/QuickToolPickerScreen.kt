@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.toolbox.allinone.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.navigation.NavController
import com.toolbox.allinone.ui.theme.NativeSurfaceCard
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import com.toolbox.allinone.ui.theme.ToolAccentColor
import com.toolbox.allinone.ui.theme.qfClickable

/**
 * 快捷入口选择器：首页固定 8 个格子，由用户从全部一级工具里挑。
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
    val selected = remember(revision) { ToolLayoutStore.quickRoutes(context) }
    val hidden = remember(revision) { ToolLayoutStore.hiddenRoutes(context) }
    val candidates = remember { ToolLayoutStore.candidates() }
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
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("已选 ${selected.size}/${ToolLayoutStore.QUICK_LIMIT}", fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.weight(1f))
                            Text(
                                if (full) "已满，移除一个再添加" else "点下方工具添加或移除",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (full) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LinearProgressIndicator(
                            progress = { selected.size.toFloat() / ToolLayoutStore.QUICK_LIMIT },
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        )
                    }
                }
            }
            item {
                QfSectionHeader("首页格子", "按添加顺序从左到右排列，点 × 可移除")
            }
            if (selected.isEmpty()) {
                item {
                    Text(
                        "还没有快捷入口，从下面挑几个常用的。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    leadingIcon = { Icon(Icons.Default.Search, null, Modifier.size(19.dp)) },
                    placeholder = { Text("搜索工具名称或分类") }
                )
            }
            item {
                QfSectionHeader("全部工具", "共 ${filtered.size} 项 · 隐藏的工具不会出现在首页")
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
            Surface(
                modifier = Modifier.align(Alignment.TopEnd).size(18.dp).qfClickable(onRemove),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Icon(Icons.Default.Close, "移除 ${tool.name}", Modifier.padding(3.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
    NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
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
                        if (hidden) append(" · 已隐藏")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            IconButton(onClick = onToggle, enabled = enabled, modifier = Modifier.size(36.dp)) {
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
