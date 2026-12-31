package com.toolbox.allinone.life

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val YAO_LABELS = listOf("初爻", "二爻", "三爻", "四爻", "五爻", "上爻")
private val YAO_CHOICES = listOf(
    3 to "老阳",
    1 to "少阳",
    2 to "少阴",
    4 to "老阴",
)

@Composable
fun NajiaScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val values = remember { mutableStateListOf(2, 2, 1, 2, 4, 2) }
    var chart by remember { mutableStateOf(NajiaEngine.compile(context, values.toList())) }

    LifePage("六爻纳甲", "开源移植 · bopo/najia 2.0.1 · 离线装卦", onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LifeCard {
                    Text("摇卦结果（自下而上：初爻 → 上爻）", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    for (i in 5 downTo 0) {
                        LifeRow {
                            Text(YAO_LABELS[i].removeSuffix("爻"), style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(0.14f))
                            YAO_CHOICES.forEach { (value, label) ->
                                LifeChip(label, values[i] == value, onClick = { values[i] = value }, modifier = Modifier.weight(0.215f))
                            }
                        }
                    }
                    LifeRow {
                        Button(onClick = { chart = NajiaEngine.compile(context, values.toList()) }, modifier = Modifier.weight(1f)) {
                            Text("装卦排盘")
                        }
                        Button(onClick = {
                            values.clear()
                            values.addAll(listOf(2, 2, 1, 2, 4, 2))
                            chart = NajiaEngine.compile(context, values.toList())
                        }, modifier = Modifier.weight(0.65f)) {
                            Text("示例")
                        }
                    }
                    Text("老阳/老阴为动爻，少阳/少阴为静爻；日期取今天（${chart.dayGanZhi} 日，旬空 ${chart.xunKong}）。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                LifeCard {
                    Text(chart.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    LifeKeyValue("卦宫 / 卦性", "${chart.gong}宫${if (chart.type.isBlank()) "" else " · ${chart.type}"}")
                    LifeKeyValue("世应", "世在${chart.lines.getOrNull(chart.shi - 1)?.let { YAO_LABELS[it.position] } ?: "?"}，应在${chart.lines.getOrNull(chart.ying - 1)?.let { YAO_LABELS[it.position] } ?: "?"}")
                    LifeKeyValue("日干支 / 旬空", "${chart.dayGanZhi} · ${chart.xunKong}")
                    LifeKeyValue("动爻", chart.lines.filter { it.moving }.joinToString("、") { YAO_LABELS[it.position] }.ifBlank { "静卦（无动爻）" })
                    LifeKeyValue("卦码", chart.mark)
                    if (chart.hideName != null) LifeKeyValue("伏神本宫卦", "${chart.hideName}（伏神位：${chart.hiddenSeats.joinToString("、") { YAO_LABELS[it] }.ifBlank { "无" }}）")
                }
            }
            item { Text("六爻盘（上爻在上，初爻在下）", fontWeight = FontWeight.SemiBold) }
            items(6) { row ->
                val i = 5 - row
                val line = chart.lines[i]
                val symbol = if (line.isYang) "━━━━━━━━" else "━━━　━━━"
                val movingMark = when (line.raw) {
                    3 -> " ○"
                    4 -> " ×"
                    else -> ""
                }
                LifeCard {
                    LifeRow {
                        Text(YAO_LABELS[line.position], style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.22f))
                        Text(line.god, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.22f))
                        Text(line.shiYing, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.16f))
                        Text(line.qin + " " + line.ganZhi + line.wuXing.takeLast(1), fontWeight = FontWeight.Medium, modifier = Modifier.weight(0.4f))
                    }
                    Text(symbol + movingMark, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.titleMedium, color = if (line.moving) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                    line.hidden?.let { LifeKeyValue("伏神", it) }
                    line.bianQin?.let { LifeKeyValue("变爻", "→ ${line.bianQin} ${line.bianGanZhi ?: ""}") }
                }
            }
            if (chart.bianName != null) {
                item {
                    LifeCard {
                        Text("变卦：${chart.bianName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        LifeKeyValue("变卦宫 / 卦性", "${chart.bianGong ?: "?"}宫${if (chart.bianType.isNullOrBlank()) "" else " · ${chart.bianType}"}")
                        LifeKeyValue("变卦码", chart.bianMark ?: "—")
                    }
                }
            }
            item {
                LifeCard {
                    Text("本卦卦辞", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(chart.guaci ?: "上游 bopo/najia 2.0.1 的 guaci 数据未收录此卦。", style = MaterialTheme.typography.bodySmall)
                    val bianGuaci = chart.bianGuaci
                    if (chart.bianName != null && bianGuaci != null) {
                        Text("变卦卦辞 · ${chart.bianName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(bianGuaci, style = MaterialTheme.typography.bodySmall)
                    }
                    Text("卦辞来自 bopo/najia 内置《周易》文本；六爻内容仅供传统文化参考，不替代现实决策。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}