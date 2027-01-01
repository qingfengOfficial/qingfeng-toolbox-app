package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.LocalQfBottomChromeVisible
import com.toolbox.allinone.ui.rememberQfBackAction
import com.toolbox.allinone.ui.theme.QfTopAppBar

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.toolbox.allinone.ToolboxApp
import androidx.navigation.NavController
import com.toolbox.allinone.statistics.StatisticsViewModel
import com.toolbox.allinone.ui.theme.QfMetricHero
import com.toolbox.allinone.ui.theme.QfSkeletonList
import com.toolbox.allinone.ui.animation.AnimatedItemVisibility
import com.toolbox.allinone.feel.rememberCountUp
import androidx.compose.material.icons.filled.BarChart
import com.toolbox.chart.ChartCard
import com.toolbox.chart.ChartExporter
import com.toolbox.chart.ChartPeriod
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.basic.MochiChip



@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    navController: NavController,
    providedViewModel: StatisticsViewModel? = null
) {
    val context = LocalContext.current
    val qfBack = rememberQfBackAction(navController)
    val container = remember { (context.applicationContext as ToolboxApp).container }
    val injectedViewModel: StatisticsViewModel = viewModel(
        factory = remember(container.statistics) { StatisticsViewModel.Factory(container.statistics) }
    )
    val activeViewModel = providedViewModel ?: injectedViewModel
    val state by activeViewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { activeViewModel.load() }

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("数据统计") },
                navigationIcon = { IconButton(onClick = qfBack) { Icon(Icons.Default.ArrowBack, "返回") } },
                actions = { IconButton(onClick = { activeViewModel.load(state.period) }) { Icon(Icons.Default.Refresh, "刷新统计") } }
            )
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp, 10.dp, 16.dp, if (LocalQfBottomChromeVisible.current) 104.dp else 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            var chartOrder = 0
            item {
                QfMetricHero(
                    title = "当前统计周期",
                    value = state.period.title,
                    caption = "所有记录均来自本机，图表按当前周期聚合。",
                    icon = Icons.Default.BarChart,
                    trailing = { Text(if (state.loading) "同步中" else "已更新", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }
                )
            }
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("本地数据概览", fontWeight = FontWeight.SemiBold)
                        Text("只读取本机业务记录，统计计算在本地完成。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ChartPeriod.values().forEach { period ->
                                MochiChip(
                                    label = period.title,
                                    selected = state.period == period,
                                    onClick = { activeViewModel.load(period) },
                                )
                            }
                        }
                    }
                }
            }
            state.error?.let { message ->
                item {
                    MochiListCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Text("统计读取失败", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error)
                            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
            if (state.loading) {
                item {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("正在聚合本地记录…", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        QfSkeletonList(count = 3, rows = 3)
                    }
                }
            } else {
                state.steps?.let { ds -> val order = chartOrder++; item { AnimatedItemVisibility(order) { ChartCard(dataset = ds, modifier = Modifier.fillMaxWidth().animateItem(), action = { Row(verticalAlignment = Alignment.CenterVertically) { ChartTotalBadge(ds); ExportButton(context, ds, state.period) } }) } } }
                state.toolUsage?.let { ds -> val order = chartOrder++; item { AnimatedItemVisibility(order) { ChartCard(dataset = ds, modifier = Modifier.fillMaxWidth().animateItem(), action = { Row(verticalAlignment = Alignment.CenterVertically) { ChartTotalBadge(ds); ExportButton(context, ds, state.period) } }) } } }
                state.activity?.let { ds -> val order = chartOrder++; item { AnimatedItemVisibility(order) { ChartCard(dataset = ds, modifier = Modifier.fillMaxWidth().animateItem(), action = { Row(verticalAlignment = Alignment.CenterVertically) { ChartTotalBadge(ds); ExportButton(context, ds, state.period) } }) } } }
                state.notes?.let { ds -> val order = chartOrder++; item { AnimatedItemVisibility(order) { ChartCard(dataset = ds, modifier = Modifier.fillMaxWidth().animateItem(), action = { Row(verticalAlignment = Alignment.CenterVertically) { ChartTotalBadge(ds); ExportButton(context, ds, state.period) } }) } } }
                state.growth?.let { ds -> val order = chartOrder++; item { AnimatedItemVisibility(order) { ChartCard(dataset = ds, modifier = Modifier.fillMaxWidth().animateItem(), action = { Row(verticalAlignment = Alignment.CenterVertically) { ChartTotalBadge(ds); ExportButton(context, ds, state.period) } }) } } }
                state.mood?.let { ds -> val order = chartOrder++; item { AnimatedItemVisibility(order) { ChartCard(dataset = ds, modifier = Modifier.fillMaxWidth().animateItem(), action = { Row(verticalAlignment = Alignment.CenterVertically) { ChartTotalBadge(ds); ExportButton(context, ds, state.period) } }) } } }
                state.mediaPlayback?.let { ds -> val order = chartOrder++; item { AnimatedItemVisibility(order) { ChartCard(dataset = ds, modifier = Modifier.fillMaxWidth().animateItem(), action = { Row(verticalAlignment = Alignment.CenterVertically) { ChartTotalBadge(ds); ExportButton(context, ds, state.period) } }) } } }
                state.readerReading?.let { ds -> val order = chartOrder++; item { AnimatedItemVisibility(order) { ChartCard(dataset = ds, modifier = Modifier.fillMaxWidth().animateItem(), action = { Row(verticalAlignment = Alignment.CenterVertically) { ChartTotalBadge(ds); ExportButton(context, ds, state.period) } }) } } }
                if (listOf(state.steps, state.toolUsage, state.activity, state.notes, state.growth, state.mood, state.mediaPlayback, state.readerReading).all { it == null }) {
                    item {
                        MochiListCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("多使用工具，即可生成统计", fontWeight = FontWeight.SemiBold)
                                Text("当前还没有足够的本地记录。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportButton(context: android.content.Context, dataset: com.toolbox.chart.ChartDataset, period: ChartPeriod) {
    IconButton(onClick = {
        val bitmap = ChartExporter.renderShareCard(context, dataset, period.title)
        ChartExporter.saveToDownloads(context, bitmap, "清风统计_${System.currentTimeMillis()}").fold(
            onSuccess = { Toast.makeText(context, "已保存到 Download/清风工具箱/photos", Toast.LENGTH_SHORT).show() },
            onFailure = { Toast.makeText(context, "保存失败：${it.message ?: "未知错误"}", Toast.LENGTH_SHORT).show() }
        )
    }) {
        Icon(Icons.Default.Download, contentDescription = "保存统计卡片")
    }
}


/** 数据集合计徽标：折线取点求和、柱状/饼图取条目求和；数值用 420ms 里程表滚到目标。 */
@Composable
private fun ChartTotalBadge(dataset: com.toolbox.chart.ChartDataset) {
    val series = dataset.line
    val total = when {
        series != null -> series.points.sumOf { it.value } to series.unit
        dataset.bars.isNotEmpty() -> dataset.bars.sumOf { it.value } to ""
        dataset.pie.isNotEmpty() -> dataset.pie.sumOf { it.value } to ""
        else -> return
    }
    if (total.first <= 0.0001) return
    val animated = rememberCountUp(total.first.toFloat())
    val value = animated.toDouble()
    val formatted = if (value >= 100.0 || kotlin.math.abs(value - value.toLong()) < 0.05) {
        String.format(java.util.Locale.getDefault(), "%,d", value.toLong())
    } else {
        String.format(java.util.Locale.getDefault(), "%.1f", value)
    }
    Text(
        text = "合计 $formatted${total.second}",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(end = 6.dp),
    )
}
