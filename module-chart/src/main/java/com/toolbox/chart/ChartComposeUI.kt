package com.toolbox.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.min
import java.util.Locale

@Composable
fun ChartCard(
    dataset: ChartDataset,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(dataset.title, fontWeight = FontWeight.SemiBold)
                    if (dataset.subtitle.isNotBlank()) {
                        Text(dataset.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                action?.invoke()
            }
            Spacer(Modifier.height(12.dp))
            when {
                dataset.line != null -> LineChart(dataset.line.points)
                dataset.bars.isNotEmpty() -> BarChart(dataset.bars)
                dataset.pie.isNotEmpty() -> PieChart(dataset.pie)
                dataset.heat.isNotEmpty() -> HeatmapChart(dataset.heat)
                dataset.progress != null -> ProgressChart(dataset.progress)
                else -> EmptyChartState()
            }
        }
    }
}

@Composable
private fun EmptyChartState() {
    Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
        Text("多使用工具，即可生成统计", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun LineChart(points: List<ChartPoint>, modifier: Modifier = Modifier) {
    val palette = chartPalette()
    val lineColor = palette.first()
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(180.dp)) {
            val values = points.map { it.value }
            val max = values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
            val min = values.minOrNull() ?: 0.0
            val range = (max - min).coerceAtLeast(1.0)
            val step = if (points.size <= 1) size.width else size.width / (points.size - 1)
            for (row in 0..3) {
                val y = size.height * row / 3f
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1f)
            }
            if (points.isNotEmpty()) {
                val path = Path()
                points.forEachIndexed { index, point ->
                    val x = if (points.size <= 1) size.width / 2f else step * index
                    val y = size.height - ((point.value - min) / range).toFloat() * (size.height - 20.dp.toPx()) - 10.dp.toPx()
                    if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    drawCircle(lineColor, 4.dp.toPx(), Offset(x, y))
                }
                drawPath(path, color = lineColor, style = Stroke(width = 3.dp.toPx()))
            }
        }
        if (points.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(points.first().label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(points.last().label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun BarChart(entries: List<ChartBarEntry>, modifier: Modifier = Modifier) {
    val palette = chartPalette()
    val barColor = palette.first()
    val max = entries.maxOfOrNull { it.value }?.coerceAtLeast(1.0) ?: 1.0
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(180.dp)) {
            val count = entries.size.coerceAtLeast(1)
            val slot = size.width / count
            entries.forEachIndexed { index, entry ->
                val h = (entry.value / max).toFloat() * (size.height - 30.dp.toPx())
                val width = min(slot * 0.58f, 42.dp.toPx())
                val left = index * slot + (slot - width) / 2f
                drawRoundRect(barColor, topLeft = Offset(left, size.height - h), size = Size(width, h), cornerRadius = androidx.compose.ui.geometry.CornerRadius(width / 2f, width / 2f))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            entries.take(6).forEach { entry -> Text(entry.label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
        }
    }
}

@Composable
fun PieChart(slices: List<ChartPieSlice>, modifier: Modifier = Modifier) {
    val palette = chartPalette()
    val surfaceColor = MaterialTheme.colorScheme.surface
    val total = slices.sumOf { it.value }.coerceAtLeast(1.0)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(150.dp)) {
            val diameter = min(size.width, size.height)
            val rect = Rect(Offset.Zero, Size(diameter, diameter))
            var start = -90f
            slices.take(8).forEachIndexed { index, slice ->
                val sweep = ((slice.value / total) * 360f).toFloat()
                drawArc(palette[index % palette.size], startAngle = start, sweepAngle = sweep, useCenter = true, topLeft = rect.topLeft, size = rect.size)
                start += sweep
            }
            drawCircle(surfaceColor, radius = diameter * 0.28f, center = Offset(diameter / 2f, diameter / 2f))
        }
        Spacer(Modifier.size(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            slices.take(8).forEachIndexed { index, slice ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(9.dp).background(palette[index % palette.size], RoundedCornerShape(3.dp)))
                    Spacer(Modifier.size(6.dp))
                    Text(slice.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f), maxLines = 1)
                    Text(String.format(Locale.getDefault(), "%.0f", slice.value), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun HeatmapChart(cells: List<ChartHeatCell>, modifier: Modifier = Modifier) {
    val palette = chartPalette()
    val max = cells.maxOfOrNull { it.value }?.coerceAtLeast(1.0) ?: 1.0
    val sorted = cells.sortedBy { it.timestamp }.takeLast(35)
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(130.dp)) {
            val columns = 7
            val rows = 5
            val gap = 5.dp.toPx()
            val cellW = (size.width - gap * (columns - 1)) / columns
            val cellH = (size.height - gap * (rows - 1)) / rows
            sorted.forEachIndexed { index, cell ->
                val normalized = (cell.value / max).coerceIn(0.08, 1.0).toFloat()
                val x = (index % columns) * (cellW + gap)
                val y = (index / columns) * (cellH + gap)
                drawRoundRect(palette.first().copy(alpha = normalized), topLeft = Offset(x, y), size = Size(cellW, cellH), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx(), 8.dp.toPx()))
            }
        }
        Text("颜色越深，记录越集中", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ProgressChart(progress: ChartProgress, modifier: Modifier = Modifier) {
    val ratio = if (progress.max <= 0) 0.0 else (progress.value / progress.max).coerceIn(0.0, 1.0)
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${(ratio * 100).toInt()}%", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.size(10.dp))
            Text(progress.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(10.dp))
        androidx.compose.material3.LinearProgressIndicator(progress = { ratio.toFloat() }, modifier = Modifier.fillMaxWidth())
    }
}
