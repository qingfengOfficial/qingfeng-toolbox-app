package com.toolbox.allinone.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.ui.resolveToolDestination
import com.toolbox.allinone.ui.theme.qfClickable
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.ToolAccentColor
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.recordToolUsage
import androidx.compose.ui.platform.LocalContext
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField



private val toolEnglishKeys = mapOf(
    "计算器" to "calculator", "单位换算" to "converter", "汇率换算" to "currency", "文字工具" to "text",
    "文件工具" to "file", "文件与文档" to "file", "文档与图像" to "docs", "二维码" to "qrcode", "随机工具" to "random",
    "时间与专注" to "time", "传感器与检测" to "sensor",
    "设备与应用" to "device", "网络与接口" to "network", "阅读中心" to "reader", "数据中心" to "data",
    "统计" to "statistics", "小说阅读" to "reader",
    "密码生成" to "password", "备忘录" to "memo", "日历" to "calendar", "日期计算" to "date",
    "指南针" to "compass", "水平仪" to "level", "手电筒" to "flashlight",
    "放大镜" to "magnifier", "设备信息" to "device",
    "网速测试" to "speed", "健康工具" to "health", "自动化" to "automation",
    "待办清单" to "todo", "倒数日" to "countdown", "番茄钟" to "pomodoro", "白噪音" to "noise", "垃圾分类" to "garbage", "八字排盘" to "bazi"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolIndexScreen(navController: NavController) {
    val context = LocalContext.current
    var sortMode by remember { mutableStateOf("feature") }
    var query by remember { mutableStateOf("") }
    var layoutRevision by remember { mutableIntStateOf(0) }
    val prefs = remember { context.getSharedPreferences("toolbox_prefs", android.content.Context.MODE_PRIVATE) }
    DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "tool_layout_order" || key == "tool_layout_hidden") layoutRevision++
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val filtered = remember(sortMode, query, layoutRevision) {
        // 默认只列一级入口；一旦输入关键词，连合集内的二级页一起搜。
        // 否则用户搜「时钟」「PDF」时，会因为页面被合并进合集而得到空结果。
        val source = if (query.isBlank()) ToolLayoutStore.visible(context) else toolItems
        val base = source
            .filter { query.isBlank() || it.name.contains(query, true) || it.description.contains(query, true) }
        when (sortMode) {
            "az" -> base.sortedBy { toolEnglishKeys[it.name] ?: it.name }
            else -> base.sortedWith(compareBy<ToolItem>({ categoryOrder(it.category) }, { it.name }))
        }
    }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                FeatureHero(
                    title = "工具索引",
                    subtitle = "按英文首字母或功能分类快速定位，适合大量功能快速跳转。",
                    icon = Icons.Default.SortByAlpha,
                    eyebrow = "快速定位",
                    accent = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(10.dp))
                MochiTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "搜索功能名称或说明",
                    singleLine = true,
                    leading = { Icon(Icons.Default.Search, null) },
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MochiChip(
                        label = "功能排序",
                        selected = sortMode == "feature",
                        onClick = { sortMode = "feature" },
                        modifier = Modifier.weight(1f),
                    )
                    MochiChip(
                        label = "A–Z",
                        selected = sortMode == "az",
                        onClick = { sortMode = "az" },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            if (sortMode == "feature") {
                orderedCategories(filtered).forEach { category ->
                    val group = filtered.filter { it.category == category }
                    if (group.isNotEmpty()) {
                        item { QfSectionHeader(category, "${group.size} 项工具", modifier = Modifier.padding(top = 6.dp)) }
                        items(group, key = { it.route }) { tool -> IndexRow(tool) { recordToolUsage(context, tool.route); navController.navigate(resolveToolDestination(tool.route)) } }
                    }
                }
            } else {
                items(filtered, key = { it.route }) { tool -> IndexRow(tool) { recordToolUsage(context, tool.route); navController.navigate(resolveToolDestination(tool.route)) } }
            }
            item { Spacer(Modifier.height(18.dp)) }
        }
    }
}

/**
 * 分类排序改为「按现有工具动态生成 + 预设优先级」。
 * 以前是写死六个类名，结果 文件 / 媒体 / 阅读 / 安全 / 开发 / 数据 这些工具在
 * 「按功能分类」视图里整组消失，只剩 A–Z 能看到。现在新增分类不必再改这里。
 */
private val CATEGORY_PRIORITY = listOf(
    "计算", "文本", "文件", "媒体", "阅读", "生活", "成长", "测量", "设计", "安全", "系统", "开发", "数据", "常用"
)

private fun categoryOrder(category: String): Int =
    CATEGORY_PRIORITY.indexOf(category).let { if (it < 0) CATEGORY_PRIORITY.size else it }

private fun orderedCategories(tools: List<ToolItem>): List<String> {
    val present = tools.map { it.category }.distinct()
    return present.sortedWith(
        compareBy<String> { category ->
            val index = CATEGORY_PRIORITY.indexOf(category)
            if (index < 0) CATEGORY_PRIORITY.size else index
        }.thenBy { it }
    )
}

@Composable
private fun IndexRow(tool: ToolItem, onClick: () -> Unit) {
    val accent = ToolAccentColor(tool.category)
    ElevatedCard(modifier = Modifier.fillMaxWidth().qfClickable(onClick), colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(Modifier.size(46.dp), shape = MaterialTheme.shapes.medium, color = accent.copy(alpha = 0.13f)) {
                Icon(tool.icon, null, Modifier.padding(10.dp), tint = accent)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tool.name, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(7.dp))
                    Text(tool.category, style = MaterialTheme.typography.labelSmall, color = accent)
                    if (tool.hiddenInGrid) {
                        Spacer(Modifier.width(6.dp))
                        Text("合集内", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(tool.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Text(toolEnglishKeys[tool.name]?.firstOrNull()?.uppercase() ?: "#", color = accent, fontWeight = FontWeight.Bold)
        }
    }
}
