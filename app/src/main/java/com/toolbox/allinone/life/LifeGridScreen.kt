package com.toolbox.allinone.life

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import ui.feice.mochi.basic.MochiTextField


@Composable
fun LifeGridScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { lifePrefs(context) }
    var birthText by remember { mutableStateOf(prefs.getString("lifegrid_birth", "2000-01-01") ?: "2000-01-01") }
    var lifespan by remember { mutableStateOf(prefs.getInt("lifegrid_years", 85)) }
    var eventLabel by remember { mutableStateOf("") }
    var eventDate by remember { mutableStateOf(LocalDate.now().plusDays(30).toString()) }
    val events = remember { mutableStateListOf<JSONObject>() }
    if (events.isEmpty()) {
        runCatching {
            val arr = lifeGetArray(prefs, "lifegrid_events")
            for (i in 0 until arr.length()) events.add(arr.getJSONObject(i))
        }
    }
    val birth = lifeEpoch(birthText)
    val today = lifeToday().toEpochDay()
    val ageDays = birth?.let { max(0L, today - it) }
    val ageYears = birth?.let { ChronoUnit.YEARS.between(lifeDate(it), lifeToday()).toInt() } ?: 0
    val livedWeeks = ageDays?.div(7) ?: 0L
    val totalWeeks = lifespan.toLong() * 52L
    val pct = if (totalWeeks > 0) (livedWeeks * 100.0 / totalWeeks).coerceIn(0.0, 100.0) else 0.0

    LifePage("人生小格", "用格子看见一生与重要日子", onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LifeCard {
                    LifeRow {
                        MochiTextField(
                            value = birthText,
                            onValueChange = {
                            birthText = it
                            prefs.edit().putString("lifegrid_birth", it).apply()
                        },
                            modifier = Modifier.weight(1f),
                            placeholder = "出生日期 YYYY-MM-DD",
                            singleLine = true,
                        )
                    }
                    LifeRow {
                        Text("预期寿命", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = { lifespan = (lifespan - 5).coerceAtLeast(40); prefs.edit().putInt("lifegrid_years", lifespan).apply() }) { Text("-5") }
                        Text("$lifespan 岁", fontWeight = FontWeight.SemiBold)
                        OutlinedButton(onClick = { lifespan = (lifespan + 5).coerceAtMost(120); prefs.edit().putInt("lifegrid_years", lifespan).apply() }) { Text("+5") }
                    }
                    if (birth == null) Text("请输入正确的出生日期，例如 2000-01-01", color = MaterialTheme.colorScheme.error)
                }
            }
            item {
                LifeCard {
                    Text("人生进度", style = MaterialTheme.typography.labelLarge)
                    Text("${String.format("%.2f", pct)}%", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                    LifeKeyValue("已走过", "$ageDays 天 · $livedWeeks 周 · ${ageYears} 年")
                    LifeKeyValue("剩余（按 $lifespan 岁）", "${max(0L, lifespan.toLong() * 365 - (ageDays ?: 0L))} 天")
                    LifeKeyValue("今天的年龄", if (birth != null) "${ageYears} 岁 ${ChronoUnit.DAYS.between(LocalDate.ofEpochDay(birth).plusYears(ageYears.toLong()), lifeToday()) + 1} 天" else "--")
                }
            }
            item {
                if (birth != null && totalWeeks in 1..12000) {
                    Canvas(modifier = Modifier.fillMaxWidth().height(230.dp)) {
                        val cols = 52
                        val rows = lifespan
                        val cw = size.width / cols
                        val ch = size.height / rows
                        for (row in 0 until rows) {
                            for (col in 0 until cols) {
                                val idx = row * cols + col
                                val lived = idx < livedWeeks
                                drawRect(
                                    color = if (lived) androidx.compose.ui.graphics.Color(0xFFE57373) else androidx.compose.ui.graphics.Color(0x33FFFFFF),
                                    topLeft = Offset(col * cw, row * ch),
                                    size = Size(cw - 0.45f, ch - 0.45f),
                                )
                            }
                        }
                    }
                    Text("每一小格代表一周；红色为已经走过的时间。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                LifeCard {
                    Text("重要日子倒数", fontWeight = FontWeight.SemiBold)
                    LifeRow {
                        MochiTextField(
                            value = eventLabel,
                            onValueChange = { eventLabel = it },
                            modifier = Modifier.weight(1f),
                            placeholder = "名称",
                            singleLine = true,
                        )
                        MochiTextField(
                            value = eventDate,
                            onValueChange = { eventDate = it },
                            modifier = Modifier.weight(1.2f),
                            placeholder = "YYYY-MM-DD",
                            singleLine = true,
                        )
                    }
                    Button(onClick = {
                        val d = lifeEpoch(eventDate)
                        if (eventLabel.isNotBlank() && d != null) {
                            events.add(JSONObject().put("label", eventLabel.trim()).put("date", d))
                            val arr = JSONArray(); events.forEach { arr.put(it) }
                            lifePutArray(prefs, "lifegrid_events", arr)
                            eventLabel = ""
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("添加日子") }
                }
            }
            if (events.isNotEmpty()) {
                items(events.size) { index ->
                    val e = events[index]
                    val epoch = e.optLong("date", today)
                    val diff = epoch - today
                    LifeCard {
                        LifeRow {
                            Text(e.optString("label"), fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                            Text(if (diff >= 0) "还有 $diff 天" else "已过 ${-diff} 天", color = if (diff >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                            TextButton(onClick = {
                                events.removeAt(index)
                                val arr = JSONArray(); events.forEach { arr.put(it) }
                                lifePutArray(prefs, "lifegrid_events", arr)
                            }) { Text("删除") }
                        }
                        Text(lifeDateText(epoch), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}