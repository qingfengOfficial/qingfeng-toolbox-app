@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.toolbox.allinone.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.toolbox.allinone.ui.QfRoutes
import com.toolbox.allinone.ui.theme.NativeSurfaceCard
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import com.toolbox.allinone.ui.theme.ToolAccentColor

/**
 * 工具管理：首页 / 工具中心显示什么、按什么顺序，交给用户自己决定。
 * 顺序用上下箭头而不是拖拽：手机上不会误触，也不需要额外的手势状态机。
 */
@Composable
fun ToolManagerScreen(navController: NavController) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE) }
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "tool_layout_order" || key == "tool_layout_hidden" ||
                key == "favorite_tools" || key == "quick_tool_routes"
            ) revision++
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    val all = remember { ToolLayoutStore.candidates() }
    val visible = remember(revision) { ToolLayoutStore.visible(context) }
    val hidden = remember(revision) {
        val visibleRoutes = visible.map { it.route }.toSet()
        ToolLayoutStore.ordered(context).filterNot { it.route in visibleRoutes }
    }
    val favorites = remember(revision) {
        prefs.getStringSet("favorite_tools", emptySet())?.toSet() ?: emptySet()
    }
    val quickCount = remember(revision) { ToolLayoutStore.quickRoutes(context).size }
    var showReset by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        QfTopAppBarBack(
            onBack = { navController.popBackStack() },
            title = "工具管理",
            subtitle = "显示、排序与快捷入口",
            actions = {
                TextButton(onClick = { showReset = true }) {
                    Icon(Icons.Default.Restore, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("恢复默认")
                }
            }
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("当前布局", fontWeight = FontWeight.SemiBold)
                            Text(
                                "显示 ${visible.size} 项 · 隐藏 ${hidden.size} 项 · 共 ${all.size} 项",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatPill("快捷", "$quickCount/${ToolLayoutStore.QUICK_LIMIT}")
                    }
                }
            }
            item {
                NativeSurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { navController.navigate(QfRoutes.QUICK_TOOLS) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                            Icon(
                                Icons.Default.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(8.dp).size(19.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("快捷入口", fontWeight = FontWeight.SemiBold)
                            Text(
                                "首页那 8 个格子，自己挑",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text("$quickCount/${ToolLayoutStore.QUICK_LIMIT}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                QfSectionHeader(
                    title = "已显示",
                    subtitle = "共 ${visible.size} 项 · 用箭头调整首页顺序",
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            itemsIndexed(visible, key = { _, tool -> tool.route }) { index, tool ->
                ManagedToolRow(
                    tool = tool,
                    index = index,
                    visible = true,
                    favorite = tool.route in favorites,
                    canMoveUp = index > 0,
                    canMoveDown = index < visible.lastIndex,
                    onToggleFavorite = { toggleFavorite(prefs, tool.route) },
                    onMoveUp = { ToolLayoutStore.move(context, tool.route, -1) },
                    onMoveDown = { ToolLayoutStore.move(context, tool.route, 1) },
                    onToggleVisible = { ToolLayoutStore.setHidden(context, tool.route, true) }
                )
            }
            if (hidden.isNotEmpty()) {
                item {
                    QfSectionHeader(
                        title = "已隐藏",
                        subtitle = "共 ${hidden.size} 项 · 不在首页与工具中心出现",
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
                items(hidden, key = { it.route }) { tool ->
                    ManagedToolRow(
                        tool = tool,
                        index = -1,
                        visible = false,
                        favorite = tool.route in favorites,
                        canMoveUp = false,
                        canMoveDown = false,
                        onToggleFavorite = { toggleFavorite(prefs, tool.route) },
                        onMoveUp = {},
                        onMoveDown = {},
                        onToggleVisible = { ToolLayoutStore.setHidden(context, tool.route, false) }
                    )
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Tune, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "隐藏只影响首页、工具中心与索引；全局搜索和桌面快捷方式仍可直接打开。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showReset) {
        AlertDialog(
            onDismissRequest = { showReset = false },
            title = { Text("恢复默认布局？") },
            text = { Text("只重置显示顺序与隐藏状态，收藏和快捷入口保持不变。") },
            confirmButton = {
                TextButton(onClick = {
                    ToolLayoutStore.resetLayout(context)
                    showReset = false
                }) { Text("恢复") }
            },
            dismissButton = {
                TextButton(onClick = { showReset = false }) { Text("取消") }
            }
        )
    }
}

private fun toggleFavorite(prefs: android.content.SharedPreferences, route: String) {
    val current = prefs.getStringSet("favorite_tools", emptySet())?.toMutableSet() ?: mutableSetOf()
    if (!current.add(route)) current.remove(route)
    prefs.edit().putStringSet("favorite_tools", current).apply()
}

@Composable
private fun StatPill(label: String, value: String) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun ManagedToolRow(
    tool: ToolItem,
    index: Int,
    visible: Boolean,
    favorite: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggleFavorite: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleVisible: () -> Unit
) {
    val accent = ToolAccentColor(tool.category)
    NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (visible) {
                Text(
                    (index + 1).toString().padStart(2, '0'),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.width(24.dp)
                )
            } else {
                Box24()
            }
            Surface(shape = RoundedCornerShape(11.dp), color = accent.copy(alpha = 0.13f)) {
                Icon(
                    tool.icon,
                    contentDescription = null,
                    tint = if (visible) accent else accent.copy(alpha = 0.5f),
                    modifier = Modifier.padding(8.dp).size(19.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    tool.name,
                    fontWeight = FontWeight.SemiBold,
                    color = if (visible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    if (visible) tool.category else "已隐藏 · ${tool.category}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            if (visible) {
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(30.dp)) {
                    Icon(
                        if (favorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = if (favorite) "取消收藏" else "收藏",
                        tint = if (favorite) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(onClick = onMoveUp, enabled = canMoveUp, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.ArrowUpward, "上移", Modifier.size(16.dp))
                }
                IconButton(onClick = onMoveDown, enabled = canMoveDown, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.ArrowDownward, "下移", Modifier.size(16.dp))
                }
            } else {
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(30.dp)) {
                    Icon(
                        if (favorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = if (favorite) "取消收藏" else "收藏",
                        tint = if (favorite) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Switch(checked = visible, onCheckedChange = { onToggleVisible() })
        }
    }
}

@Composable
private fun Box24() {
    Spacer(Modifier.width(24.dp))
}

