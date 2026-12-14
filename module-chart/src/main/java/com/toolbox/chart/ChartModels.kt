package com.toolbox.chart

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** 通用统计周期，业务模块无需各自实现一套时间筛选器。 */
enum class ChartPeriod(val title: String) {
    WEEK("本周"),
    MONTH("本月"),
    THREE_MONTHS("近三月"),
    ALL("全部")
}

data class ChartWindow(val startMillis: Long?, val endMillis: Long = System.currentTimeMillis())

data class ChartPoint(val label: String, val value: Double, val timestamp: Long? = null)

data class ChartBarEntry(val label: String, val value: Double, val secondary: Double? = null)

data class ChartPieSlice(val label: String, val value: Double)

data class ChartHeatCell(val timestamp: Long, val value: Double, val label: String = "")

data class ChartProgress(val value: Double, val max: Double = 1.0, val label: String = "")

data class ChartSeries(
    val title: String,
    val unit: String = "",
    val points: List<ChartPoint> = emptyList()
)

data class ChartDataset(
    val title: String,
    val subtitle: String = "",
    val line: ChartSeries? = null,
    val bars: List<ChartBarEntry> = emptyList(),
    val pie: List<ChartPieSlice> = emptyList(),
    val heat: List<ChartHeatCell> = emptyList(),
    val progress: ChartProgress? = null
)

fun ChartPeriod.window(nowMillis: Long = System.currentTimeMillis(), zoneId: ZoneId = ZoneId.systemDefault()): ChartWindow {
    val now = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
    val start = when (this) {
        ChartPeriod.WEEK -> now.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toLocalDate().atStartOfDay(zoneId)
        ChartPeriod.MONTH -> now.withDayOfMonth(1).toLocalDate().atStartOfDay(zoneId)
        ChartPeriod.THREE_MONTHS -> now.minusMonths(2).withDayOfMonth(1).toLocalDate().atStartOfDay(zoneId)
        ChartPeriod.ALL -> null
    }
    return ChartWindow(start?.toInstant()?.toEpochMilli(), nowMillis)
}
