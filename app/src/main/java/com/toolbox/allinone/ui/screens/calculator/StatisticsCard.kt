package com.toolbox.allinone.ui.screens.calculator

import com.toolbox.allinone.ui.theme.QfSurface
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.DecimalFormat
import ui.feice.mochi.basic.MochiTextField


/**
 * R76：计算器的统计与回归面板（Commons Math 3.6.1 直用）。
 * 输入用空格、逗号或换行分隔；当每一行恰好两个数字时，同步显示最小二乘线性回归。
 */
@Composable
fun StatisticsCard() {
    var input by remember { mutableStateOf("1, 2, 3, 4, 5") }
    val result = remember(input) { runCatching { StatisticsEngine.analyze(input) } }

    QfSurface(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(
                    "统计与线性回归",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "Commons Math 3.6.1",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            MochiTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "数据（空格 / 逗号 / 换行分隔）",
                singleLine = false,
                maxLines = 6,
                supportingText = "每行两个数字（x y）时同步计算 y = a·x + b 与 R²",
            )
            result.onSuccess { stats ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatCell("样本数", stats.count.toString(), Modifier.weight(1f))
                            StatCell("总和", formatStat(stats.sum), Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatCell("平均值", formatStat(stats.mean), Modifier.weight(1f))
                            StatCell("中位数", formatStat(stats.median), Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatCell("标准差（样本）", formatStat(stats.stdDev), Modifier.weight(1f))
                            StatCell("方差（样本）", formatStat(stats.variance), Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatCell("最小值", formatStat(stats.min), Modifier.weight(1f))
                            StatCell("最大值", formatStat(stats.max), Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatCell("Q1（25%）", formatStat(stats.q1), Modifier.weight(1f))
                            StatCell("Q3（75%）", formatStat(stats.q3), Modifier.weight(1f))
                        }
                    }
                }
                val regression = stats.regression
                if (regression != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "线性回归（${regression.pairs} 组数据）",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                "y = ${formatStat(regression.slope)} x + ${formatStat(regression.intercept)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "r = ${formatStat(regression.r)} · R² = ${formatStat(regression.r2)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    Text(
                        "回归提示：把数据按「x y」每行一组输入（至少 2 行），可计算线性回归。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }.onFailure { error ->
                Text(
                    error.message ?: "无法计算统计结果",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun StatCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

private fun formatStat(value: Double): String {
    if (!value.isFinite()) return "—"
    val magnitude = kotlin.math.abs(value)
    if (magnitude != 0.0 && (magnitude < 1e-5 || magnitude >= 1e9)) {
        return String.format(java.util.Locale.US, "%.4e", value)
    }
    return DecimalFormat("0.######").format(value)
}