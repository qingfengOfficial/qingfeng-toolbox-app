package com.toolbox.allinone.ui.screens.calculator

import org.apache.commons.math3.stat.descriptive.DescriptiveStatistics
import org.apache.commons.math3.stat.regression.SimpleRegression

data class LinearRegressionSummary(
    val pairs: Int,
    val slope: Double,
    val intercept: Double,
    val r: Double,
    val r2: Double,
)

data class StatisticsSummary(
    val count: Int,
    val sum: Double,
    val mean: Double,
    val median: Double,
    val variance: Double,
    val stdDev: Double,
    val min: Double,
    val max: Double,
    val q1: Double,
    val q3: Double,
    val regression: LinearRegressionSummary?,
)

/**
 * R76 / 开源清单 #40：计算器统计增强。
 * 直接依赖 Apache Commons Math 3.6.1（Apache-2.0）的 DescriptiveStatistics 与 SimpleRegression：
 * 计算均值/中位数/方差/标准差/四分位/极值，并在每行恰好两个数时给出线性回归。
 */
object StatisticsEngine {
    private val SEPARATOR = Regex("[\\s,，;；]+")

    fun analyze(input: String): StatisticsSummary {
        val lines = input.lines().map { it.trim() }.filter { it.isNotEmpty() }
        require(lines.isNotEmpty()) { "请输入至少一个数字" }
        val tokens = lines.flatMap { line -> line.split(SEPARATOR).filter { it.isNotEmpty() } }
        require(tokens.isNotEmpty()) { "请输入至少一个数字" }
        val values = tokens.map { token ->
            val value = token.toDoubleOrNull() ?: throw IllegalArgumentException("无法解析数字：$token")
            if (!value.isFinite()) throw IllegalArgumentException("包含非有限数字：$token")
            value
        }
        val stats = DescriptiveStatistics()
        values.forEach { stats.addValue(it) }
        val hasSpread = values.size >= 2
        val variance = if (hasSpread) stats.variance else 0.0
        val stdDev = if (hasSpread) stats.standardDeviation else 0.0
        return StatisticsSummary(
            count = values.size,
            sum = stats.sum,
            mean = stats.mean,
            median = stats.getPercentile(50.0),
            variance = variance,
            stdDev = stdDev,
            min = stats.min,
            max = stats.max,
            q1 = stats.getPercentile(25.0),
            q3 = stats.getPercentile(75.0),
            regression = regressionOf(lines),
        )
    }

    private fun regressionOf(lines: List<String>): LinearRegressionSummary? {
        if (lines.size < 2) return null
        val pairs = lines.map { line ->
            val parts = line.split(SEPARATOR).filter { it.isNotEmpty() }
            if (parts.size != 2) return null
            val x = parts[0].toDoubleOrNull() ?: return null
            val y = parts[1].toDoubleOrNull() ?: return null
            if (!x.isFinite() || !y.isFinite()) return null
            x to y
        }
        if (pairs.size < 2) return null
        val regression = SimpleRegression()
        pairs.forEach { (x, y) -> regression.addData(x, y) }
        return runCatching {
            val slope = regression.slope
            val intercept = regression.intercept
            if (!slope.isFinite() || !intercept.isFinite()) return null
            val r = regression.r
            val r2 = regression.rSquare
            LinearRegressionSummary(
                pairs = pairs.size,
                slope = slope,
                intercept = intercept,
                r = if (r.isFinite()) r else 0.0,
                r2 = if (r2.isFinite()) r2 else 0.0,
            )
        }.getOrNull()
    }
}