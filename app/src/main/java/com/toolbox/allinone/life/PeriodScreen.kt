package com.toolbox.allinone.life

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun PeriodScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { lifePrefs(context) }
    val starts = remember { mutableStateListOf<Long>() }
    val symptomMap = remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var refresh by remember { mutableStateOf(0) }

    if (starts.isEmpty() && refresh == 0) {
        runCatching {
            val arr = lifeGetArray(prefs, "period_starts")
            for (i in 0 until arr.length()) starts.add(arr.getLong(i))
            starts.sort()
        }
        val obj = lifeGetJson(prefs, "period_symptoms")
        if (obj != null) {
            val map = mutableMapOf<String, List<String>>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val list = mutableListOf<String>()
                val a = obj.optJSONArray(k) ?: JSONArray()
                for (i in 0 until a.length()) list.add(a.optString(i))
                map[k] = list
            }
            symptomMap.value = map
        }
    }

    fun persist() {
        val arr = JSONArray()
        starts.sorted().forEach { arr.put(it) }
        lifePutArray(prefs, "period_starts", arr)
        val obj = JSONObject()
        symptomMap.value.forEach { (k, v) ->
            val a = JSONArray(); v.forEach { a.put(it) }
            obj.put(k, a)
        }
        lifePutJson(prefs, "period_symptoms", obj)
    }

    val today = lifeToday().toEpochDay()
    val sorted = starts.sorted()
    val cycles = sorted.zipWithNext().map { (a, b) -> (b - a).toInt() }.filter { it in 18..60 }
    val avgCycle = if (cycles.isEmpty()) 28 else cycles.takeLast(6).average().roundToInt()
    val lastStart = sorted.lastOrNull()
    val nextStart = lastStart?.plus(avgCycle.toLong())
    val fertileStart = nextStart?.minus(16)
    val fertileEnd = nextStart?.minus(11)
    val currentDay = lastStart?.let { (today - it + 1).toInt() }
    val inPeriod = currentDay != null && currentDay in 1..5
    val daysToNext = nextStart?.minus(today)

    LifePage("经期助手", "本地周期记录与预测", onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LifeCard {
                    Text(
                        if (inPeriod) "经期第 ${currentDay} 天" else if (daysToNext != null && daysToNext >= 0) "预计还有 $daysToNext 天来经期" else "记录一次经期开始日，开始预测",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    LifeKeyValue("平均周期", if (cycles.isEmpty()) "暂无历史，默认 28 天" else "${avgCycle} 天（按最近 ${minOf(cycles.size, 6)} 次）")
                    if (nextStart != null) {
                        LifeKeyValue("下次预测", lifeDateText(nextStart))
                        LifeKeyValue("易孕窗口", "${lifeDateText(fertileStart!!)} ~ ${lifeDateText(fertileEnd!!)}")
                    }
                    LifeKeyValue("历史记录", "${sorted.size} 次")
                }
            }
            item {
                LifeCard {
                    Text("快速操作", fontWeight = FontWeight.SemiBold)
                    LifeRow {
                        if (starts.contains(today)) {
                            OutlinedButton(onClick = {
                                starts.remove(today); persist()
                            }, modifier = Modifier.weight(1f)) { Text("撤销今天") }
                        } else {
                            Button(onClick = {
                                starts.add(today); starts.sort(); persist()
                            }, modifier = Modifier.weight(1f)) { Text("今天来经期") }
                        }
                        OutlinedButton(onClick = {
                            starts.clear(); symptomMap.value = emptyMap(); persist()
                        }, modifier = Modifier.weight(1f)) { Text("清空记录") }
                    }
                    Text("预测仅供参考，不能替代医生诊断；周期波动较大请咨询专业医生。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                val todayKey = lifeDateText(today)
                val current = symptomMap.value[todayKey].orEmpty()
                LifeCard {
                    Text("今日症状（本地记录）", fontWeight = FontWeight.SemiBold)
                    LifeRow {
                        listOf("痛经", "腰酸", "情绪波动", "乏力").forEach { tag ->
                            LifeChip(tag, current.contains(tag), onClick = {
                                val next = if (current.contains(tag)) current - tag else current + tag
                                symptomMap.value = symptomMap.value + (todayKey to next)
                                persist()
                            })
                        }
                    }
                }
            }
            if (sorted.isNotEmpty()) {
                item { Text("历史周期", fontWeight = FontWeight.SemiBold) }
                items(sorted.reversed()) { day ->
                    LifeCard {
                        LifeRow {
                            Text(lifeDateText(day), modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                            val note = symptomMap.value[lifeDateText(day)].orEmpty().joinToString(" · ")
                            if (note.isNotBlank()) Text(note, style = MaterialTheme.typography.labelSmall)
                            TextButton(onClick = { starts.remove(day); persist() }) { Text("删除") }
                        }
                    }
                }
            }
        }
    }
}