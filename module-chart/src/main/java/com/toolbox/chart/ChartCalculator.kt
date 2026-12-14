package com.toolbox.chart

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ChartCalculator {
    fun sum(points: List<ChartPoint>): Double = points.sumOf { it.value }

    fun average(points: List<ChartPoint>): Double = if (points.isEmpty()) 0.0 else sum(points) / points.size

    fun groupByLabel(points: List<ChartPoint>): List<ChartBarEntry> = points
        .groupBy { it.label }
        .map { (label, values) -> ChartBarEntry(label, values.sumOf { it.value }) }
        .sortedByDescending { it.value }

    fun groupPie(points: List<ChartPoint>): List<ChartPieSlice> = groupByLabel(points).map { ChartPieSlice(it.label, it.value) }

    fun dailyBuckets(points: List<ChartPoint>): List<ChartPoint> {
        val format = SimpleDateFormat("MM-dd", Locale.getDefault())
        return points.groupBy { point ->
            val timestamp = point.timestamp ?: 0L
            if (timestamp == 0L) point.label else format.format(Date(timestamp))
        }.map { (label, values) ->
            ChartPoint(label, values.sumOf { it.value }, values.minOfOrNull { it.timestamp ?: Long.MAX_VALUE })
        }.sortedBy { it.timestamp ?: Long.MAX_VALUE }
    }

    fun normalize(values: List<Double>): List<Double> {
        val max = values.maxOrNull() ?: 0.0
        if (max <= 0.0) return values.map { 0.0 }
        return values.map { it / max }
    }
}
