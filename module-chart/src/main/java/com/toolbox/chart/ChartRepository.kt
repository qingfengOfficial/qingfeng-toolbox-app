package com.toolbox.chart

/**
 * 图表模块只认识统一的数据协议，不直接依赖业务数据库/Repository。
 * 业务层通过 ChartDataProvider 注入原始数据，避免 module-chart 反向依赖业务模块。
 */
interface ChartDataProvider {
    suspend fun points(metric: String, window: ChartWindow): List<ChartPoint>
}

class ChartRepository(private val provider: ChartDataProvider) {
    suspend fun line(metric: String, title: String, unit: String, window: ChartWindow): ChartDataset {
        val points = ChartCalculator.dailyBuckets(provider.points(metric, window))
        return ChartDataset(title = title, subtitle = unit, line = ChartSeries(title, unit, points))
    }

    suspend fun pie(metric: String, title: String, window: ChartWindow): ChartDataset {
        val pie = ChartCalculator.groupPie(provider.points(metric, window))
        return ChartDataset(title = title, pie = pie)
    }

    suspend fun bars(metric: String, title: String, window: ChartWindow): ChartDataset {
        val bars = ChartCalculator.groupByLabel(provider.points(metric, window))
        return ChartDataset(title = title, bars = bars)
    }

    suspend fun heat(metric: String, title: String, window: ChartWindow): ChartDataset {
        val cells = provider.points(metric, window).mapNotNull { p ->
            p.timestamp?.let { ChartHeatCell(it, p.value, p.label) }
        }
        return ChartDataset(title = title, heat = cells)
    }

    suspend fun progress(metric: String, title: String, window: ChartWindow, maxValue: Double = 1.0): ChartDataset {
        val points = provider.points(metric, window)
        val value = points.sumOf { it.value }
        return ChartDataset(title = title, progress = ChartProgress(value = value, max = maxValue))
    }
}
