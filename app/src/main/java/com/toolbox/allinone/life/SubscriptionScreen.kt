package com.toolbox.allinone.life

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import ui.feice.mochi.basic.MochiTextField


private val subscriptionCycles = listOf("月" to 1.0, "季" to 3.0, "年" to 12.0, "周" to 0.2308)

@Composable
fun SubscriptionScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { lifePrefs(context) }
    val subs = remember { mutableStateListOf<JSONObject>() }
    if (subs.isEmpty()) {
        val arr = lifeGetArray(prefs, "subscriptions")
        for (i in 0 until arr.length()) runCatching { subs.add(arr.getJSONObject(i)) }
    }
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var cycle by remember { mutableStateOf("月") }
    var nextDate by remember { mutableStateOf(LocalDate.now().plusDays(30).toString()) }
    var category by remember { mutableStateOf("影音娱乐") }

    fun persist() {
        val arr = JSONArray(); subs.forEach { arr.put(it) }
        lifePutArray(prefs, "subscriptions", arr)
    }

    fun monthlyOf(item: JSONObject): Double {
        val amt = item.optDouble("amount", 0.0)
        return when (item.optString("cycle", "月")) {
            "年" -> amt / 12.0
            "季" -> amt / 3.0
            "周" -> amt * 52.0 / 12.0
            else -> amt
        }
    }
    val monthlyTotal = subs.sumOf { monthlyOf(it) }
    val yearlyTotal = monthlyTotal * 12.0
    val sorted = subs.sortedBy { it.optLong("next", Long.MAX_VALUE) }
    val today = lifeToday()

    LifePage("订阅管理", "订阅周期、月均支出与续费提醒", onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LifeCard {
                    Text("月度支出估算", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("¥${String.format(Locale.CHINA, "%.2f", monthlyTotal)}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    LifeKeyValue("年度支出", "¥${String.format(Locale.CHINA, "%.2f", yearlyTotal)}")
                    LifeKeyValue("订阅数量", "${subs.size} 项")
                }
            }
            item {
                LifeCard {
                    Text("添加订阅", fontWeight = FontWeight.SemiBold)
                    MochiTextField(
                        value = name,
                        onValueChange = { name = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "服务名称，如 视频会员",
                        singleLine = true,
                    )
                    LifeRow {
                        MochiTextField(
                            value = amount,
                            onValueChange = { amount = it.filter { c -> c.isDigit() || c == '.' } },
                            modifier = Modifier.weight(1f),
                            placeholder = "金额（元）",
                            singleLine = true,
                        )
                        MochiTextField(
                            value = nextDate,
                            onValueChange = { nextDate = it },
                            modifier = Modifier.weight(1.3f),
                            placeholder = "下次扣费 YYYY-MM-DD",
                            singleLine = true,
                        )
                    }
                    MochiTextField(
                        value = category,
                        onValueChange = { category = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "分类，如 影音娱乐 / 云服务",
                        singleLine = true,
                    )
                    LifeRow {
                        subscriptionCycles.forEach { (label, _) ->
                            LifeChip(label, selected = cycle == label, onClick = { cycle = label })
                        }
                    }
                    Button(onClick = {
                        val amt = amount.toDoubleOrNull()
                        val next = lifeEpoch(nextDate)
                        if (name.isNotBlank() && amt != null && amt >= 0 && next != null) {
                            subs.add(JSONObject()
                                .put("name", name.trim()).put("amount", amt).put("cycle", cycle)
                                .put("next", next).put("category", category.trim().ifBlank { "其他" }))
                            persist()
                            name = ""; amount = ""
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("添加订阅") }
                }
            }
            item { Text("我的订阅（按扣费日期排序）", fontWeight = FontWeight.SemiBold) }
            if (sorted.isEmpty()) item { Text("暂无订阅，添加后会显示月均成本和下次续费天数。", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(sorted.size) { index ->
                val item = sorted[index]
                val next = item.optLong("next")
                val days = ChronoUnit.DAYS.between(today, lifeDate(next))
                LifeCard {
                    LifeRow {
                        Text(item.optString("name"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text("¥${item.optDouble("amount")} / ${item.optString("cycle")}", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                    }
                    LifeKeyValue("分类 / 月均", "${item.optString("category", "其他")} / ¥${String.format(Locale.CHINA, "%.2f", monthlyOf(item))}")
                    LifeKeyValue("下次扣费", "${lifeDateText(next)}（${if (days >= 0) "还有 $days 天" else "已过 ${-days} 天"}）")
                    LifeRow {
                        OutlinedButton(onClick = {
                            val base = lifeDate(next)
                            val updated = when (item.optString("cycle", "月")) {
                                "年" -> base.plusYears(1)
                                "季" -> base.plusMonths(3)
                                "周" -> base.plusWeeks(1)
                                else -> base.plusMonths(1)
                            }
                            item.put("next", updated.toEpochDay())
                            persist()
                        }, modifier = Modifier.weight(1f)) { Text("标记已续费") }
                        TextButton(onClick = {
                            subs.remove(item)
                            persist()
                        }) { Text("删除") }
                    }
                }
            }
            item { Text("续费按所选周期顺延，不接入支付渠道，也不会在后台自动扣费。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}