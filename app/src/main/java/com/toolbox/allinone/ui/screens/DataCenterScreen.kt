package com.toolbox.allinone.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.toolbox.allinone.ToolboxApp
import com.toolbox.allinone.statistics.StatisticsViewModel
import com.toolbox.allinone.ui.theme.NativeSurfaceCard
import com.toolbox.allinone.ui.theme.QfMetricHero
import com.toolbox.allinone.ui.theme.QfStatePanel
import com.toolbox.allinone.ui.theme.QfTopAppBar
import com.toolbox.chart.ChartDataset
import com.toolbox.chart.ChartPeriod

/**
 * 数据中心：把统计仓库的真实结果以“总览 + 数据模块 + 导出/操作入口”呈现。
 * 这里不生成演示数字；没有数据时明确显示空态，而不是固定的 23 次 / 428 MB。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataCenterScreen(navController: NavController) {
    val context = LocalContext.current
    val container = remember { (context.applicationContext as ToolboxApp).container }
    val viewModel: StatisticsViewModel = viewModel(
        factory = remember(container.statistics) { StatisticsViewModel.Factory(container.statistics) },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load(ChartPeriod.MONTH) }

    val hasAny = listOf(
        state.steps, state.toolUsage, state.activity, state.notes,
        state.growth, state.mood, state.mediaPlayback, state.readerReading,
    ).any { it != null }
    val overviewMetricCount = listOf(
        state.steps, state.toolUsage, state.notes, state.mediaPlayback, state.readerReading,
        state.growth, state.mood,
    ).count { it != null }

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("数据中心", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.load(state.period) }) {
                        Icon(Icons.Default.Refresh, "刷新统计")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                QfMetricHero(
                    title = "本机数据概览",
                    value = when {
                        state.loading -> "读取中"
                        state.error != null -> "读取失败"
                        !hasAny -> "暂无数据"
                        else -> "$overviewMetricCount 项"
                    },
                    caption = "统计周期：${state.period.title}；数据来自本机数据库，不上传任何记录。",
                    icon = Icons.Default.Assessment,
                    trailing = {
                        when {
                            state.loading -> CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            state.error != null -> Text("读取失败", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                            else -> Text("已汇总", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    },
                )
            }
            item {
                NativeSurfaceCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("统计周期", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ChartPeriod.values().forEach { period ->
                                FilterChip(
                                    selected = state.period == period,
                                    onClick = { viewModel.load(period) },
                                    label = { Text(period.title) },
                                )
                            }
                        }
                        Text(
                            "步数、工具使用、备忘录、媒体播放、阅读时长与本机记录合并展示。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (state.error != null) {
                item {
                    QfStatePanel(
                        title = "统计读取失败",
                        message = state.error ?: "本机记录暂时不可用",
                        error = true,
                        actionLabel = "重新读取",
                        onAction = { viewModel.load(state.period) },
                    )
                }
            } else if (state.loading) {
                item {
                    NativeSurfaceCard(Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.fillMaxWidth().padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator()
                            Text("正在聚合本机记录…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else if (!hasAny) {
                item {
                    QfStatePanel(
                        title = "还没有可统计的数据",
                        message = "使用工具、记录步数或播放媒体后，这里会自动出现趋势与合计。",
                        icon = Icons.Default.Inbox,
                        actionLabel = "查看统计",
                        onAction = { navController.navigate("statistics") },
                    )
                }
            } else {
                item {
                    NativeSurfaceCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("本周期概览", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            DataOverviewRows(state.steps, state.toolUsage, state.notes, state.mediaPlayback, state.readerReading, state.growth, state.mood)
                        }
                    }
                }
                item {
                    NativeSurfaceCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("数据模块", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            DataModuleLine("步数与活动", state.steps != null || state.activity != null, "步数趋势、生活工具活跃度")
                            DataModuleLine("工具使用", state.toolUsage != null, "工具类别分布与使用次数")
                            DataModuleLine("备忘录", state.notes != null, "记录数量与每日趋势")
                            DataModuleLine("媒体与阅读", state.mediaPlayback != null || state.readerReading != null, "播放/阅读时长")
                            DataModuleLine("成长与情绪", state.growth != null || state.mood != null, "成长树打卡与情绪热力")
                        }
                    }
                }
            }

            item {
                NativeSurfaceCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("下一步", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("查看完整图表、导出 CSV/PNG，或回到操作记录核对来源。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(onClick = { navController.navigate("statistics") }, label = { Text("完整统计") }, leadingIcon = { Icon(Icons.Default.BarChart, null, Modifier.size(16.dp)) })
                            AssistChip(onClick = { navController.navigate("recent_operations") }, label = { Text("操作记录") }, leadingIcon = { Icon(Icons.Default.History, null, Modifier.size(16.dp)) })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(onClick = { navController.navigate("task_center") }, label = { Text("任务中心") }, leadingIcon = { Icon(Icons.Default.TaskAlt, null, Modifier.size(16.dp)) })
                            AssistChip(onClick = { navController.navigate("diagnostics") }, label = { Text("诊断中心") }, leadingIcon = { Icon(Icons.Default.Build, null, Modifier.size(16.dp)) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DataOverviewRows(
    steps: ChartDataset?,
    tools: ChartDataset?,
    notes: ChartDataset?,
    media: ChartDataset?,
    reader: ChartDataset?,
    growth: ChartDataset?,
    mood: ChartDataset?,
) {
    val rows = buildList {
        if (steps != null) add(Triple("步数合计", formatDataNumber(sumPoints(steps), "步"), Icons.Default.DirectionsWalk))
        if (tools != null) add(Triple("工具使用", formatDataNumber(sumPieOrPoints(tools), "次"), Icons.Default.Apps))
        if (notes != null) add(Triple("备忘记录", formatDataNumber(sumPoints(notes), "条"), Icons.Default.EditNote))
        if (media != null) add(Triple("媒体播放", formatDataNumber(sumPoints(media), "分钟"), Icons.Default.PlayCircle))
        if (reader != null) add(Triple("阅读时长", formatDataNumber(sumPoints(reader), "分钟"), Icons.Default.MenuBook))
        growth?.progress?.let { progress ->
            add(Triple("成长打卡", "${progress.value.toInt()} / ${progress.max.toInt().coerceAtLeast(1)} 天", Icons.Default.EmojiEvents))
        }
        if (!mood?.heat.isNullOrEmpty()) {
            add(Triple("情绪记录", "${mood.heat.size} 天", Icons.Default.Mood))
        }
    }
    if (rows.isEmpty()) {
        Text("本周期暂无记录", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
        rows.forEach { (label, value, icon) -> DataRow(label = label, value = value, icon = icon) }
    }
}

private fun sumPoints(dataset: ChartDataset): Double {
    val points = dataset.line?.points.orEmpty()
    return if (points.isNotEmpty()) points.sumOf { it.value } else dataset.bars.sumOf { it.value }
}

private fun sumPieOrPoints(dataset: ChartDataset): Double {
    return if (dataset.pie.isNotEmpty()) dataset.pie.sumOf { it.value } else sumPoints(dataset)
}

private fun formatDataNumber(value: Double, unit: String): String {
    val rounded = if (value % 1.0 == 0.0) value.toLong().toString() else String.format(java.util.Locale.CHINA, "%.1f", value)
    return "$rounded $unit"
}

@Composable
private fun DataModuleLine(title: String, available: Boolean, detail: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Icon(
            if (available) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
            null,
            tint = if (available) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Text(if (available) "有数据" else "暂无", style = MaterialTheme.typography.labelSmall, color = if (available) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DataRow(label: String, value: String, icon: ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
            Icon(icon, null, Modifier.padding(8.dp).size(18.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Spacer(Modifier.width(12.dp))
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(value, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
    }
}
