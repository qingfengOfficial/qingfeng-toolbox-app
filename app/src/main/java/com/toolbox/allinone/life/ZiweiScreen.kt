package com.toolbox.allinone.life

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import ui.feice.mochi.basic.MochiTextField


private val ZIWEI_TIME_LABELS = listOf(
    "早子 00-01", "丑 01-03", "寅 03-05", "卯 05-07", "辰 07-09", "巳 09-11", "午 11-13",
    "未 13-15", "申 15-17", "酉 17-19", "戌 19-21", "亥 21-23", "晚子 23-24",
)

private fun ziweiStars(arr: JSONArray?): String {
    if (arr == null || arr.length() == 0) return ""
    val parts = ArrayList<String>()
    for (i in 0 until arr.length()) {
        val s = arr.optJSONObject(i) ?: continue
        val name = s.optString("name")
        if (name.isBlank()) continue
        val b = s.optString("brightness")
        val m = s.optString("mutagen")
        parts.add(buildString {
            append(name)
            if (b.isNotBlank()) append("($b)")
            if (m.isNotBlank()) append(" 化$m")
        })
    }
    return parts.joinToString(" · ")
}

@Composable
fun ZiweiScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { lifePrefs(context) }
    val engine = remember(context) { ZiweiEngine(context) }
    DisposableEffect(engine) { onDispose { engine.close() } }
    val scope = rememberCoroutineScope()

    var year by remember { mutableStateOf(prefs.getString("ziwei_year", "2000") ?: "2000") }
    var month by remember { mutableStateOf(prefs.getString("ziwei_month", "8") ?: "8") }
    var day by remember { mutableStateOf(prefs.getString("ziwei_day", "16") ?: "16") }
    var timeIndex by remember { mutableIntStateOf(prefs.getInt("ziwei_time", 2)) }
    var male by remember { mutableStateOf(prefs.getBoolean("ziwei_male", true)) }
    var fixLeap by remember { mutableStateOf(prefs.getBoolean("ziwei_fix_leap", true)) }
    var version by remember { mutableStateOf("2.6.5") }
    var chart by remember { mutableStateOf<JSONObject?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    fun runChart() {
        val y = year.toIntOrNull()
        val m = month.toIntOrNull()
        val d = day.toIntOrNull()
        val date = if (y != null && m != null && d != null) runCatching { LocalDate.of(y, m, d) }.getOrNull() else null
        if (date == null || y !in 1900..2100) {
            error = "请输入 1900–2100 年内的有效公历生日"
            chart = null
            return
        }
        loading = true
        error = null
        prefs.edit().putString("ziwei_year", year).putString("ziwei_month", month).putString("ziwei_day", day)
            .putInt("ziwei_time", timeIndex).putBoolean("ziwei_male", male).putBoolean("ziwei_fix_leap", fixLeap).apply()
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    engine.chart(
                        year = date.year,
                        month = date.monthValue,
                        day = date.dayOfMonth,
                        timeIndex = timeIndex,
                        gender = if (male) "男" else "女",
                        fixLeap = fixLeap,
                        targetDate = LocalDate.now().toString(),
                    )
                }
            }
            loading = false
            result.onSuccess {
                chart = it
                version = it.optString("version", "2.6.5").ifBlank { "2.6.5" }
            }.onFailure {
                chart = null
                error = "排盘失败：${it.message ?: "未知错误"}"
            }
        }
    }

    LaunchedEffect(Unit) { runChart() }

    LifePage("紫微斗数", "开源移植 · iztro $version · 离线排盘", onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LifeCard {
                    LifeRow {
                        MochiTextField(
                            value = year,
                            onValueChange = { year = it.filter { c -> c.isDigit() }.take(4) },
                            modifier = Modifier.weight(1.2f),
                            placeholder = "公历年",
                            singleLine = true,
                        )
                        MochiTextField(
                            value = month,
                            onValueChange = { month = it.filter { c -> c.isDigit() }.take(2) },
                            modifier = Modifier.weight(0.8f),
                            placeholder = "月",
                            singleLine = true,
                        )
                        MochiTextField(
                            value = day,
                            onValueChange = { day = it.filter { c -> c.isDigit() }.take(2) },
                            modifier = Modifier.weight(0.8f),
                            placeholder = "日",
                            singleLine = true,
                        )
                    }
                    LifeRow {
                        Text("性别", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LifeChip("男", male, onClick = { male = true })
                        LifeChip("女", !male, onClick = { male = false })
                        LifeChip("闰月调整", fixLeap, onClick = { fixLeap = !fixLeap })
                    }
                    Text("出生时辰（13 时辰）", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ZIWEI_TIME_LABELS.size) { i ->
                            LifeChip(ZIWEI_TIME_LABELS[i], timeIndex == i, onClick = { timeIndex = i })
                        }
                    }
                    Button(onClick = { runChart() }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                        if (loading) {
                            CircularProgressIndicator(modifier = Modifier.padding(end = 8.dp).size(18.dp), strokeWidth = 2.dp)
                        }
                        Text(if (loading) "排盘中…" else "开始排盘")
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    Text("排盘结果依据 iztro $version 上游脚本；命理内容仅供传统文化参考。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            val data = chart
            if (data != null) {
                val palaces = data.optJSONArray("palaces") ?: JSONArray()
                item {
                    LifeCard {
                        Text("命盘概览", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        LifeKeyValue("公历 / 农历", "${data.optString("solarDate")} · ${data.optString("lunarDate")}")
                        LifeKeyValue("四柱", data.optString("chineseDate"))
                        LifeKeyValue("时辰", "${data.optString("time")} ${data.optString("timeRange")}")
                        LifeKeyValue("五行局", data.optString("fiveElementsClass"))
                        LifeKeyValue("命主 / 身主", "${data.optString("soul")} / ${data.optString("body")}")
                        LifeKeyValue("命宫 / 身宫", "${data.optString("soulPalaceBranch")}宫 / ${data.optString("bodyPalaceBranch")}宫")
                        LifeKeyValue("生肖 / 星座", "${data.optString("zodiac")} · ${data.optString("sign")}")
                    }
                }
                val horoscope = data.optJSONObject("horoscope")
                if (horoscope != null) {
                    item {
                        LifeCard {
                            Text("今日运势宫位（${horoscope.optString("solarDate")}）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            listOf("decadal" to "大限", "yearly" to "流年", "age" to "小限", "monthly" to "流月", "daily" to "流日", "hourly" to "流时").forEach { (key, label) ->
                                val stage = horoscope.optJSONObject(key) ?: return@forEach
                                val idx = stage.optInt("index", -1)
                                val palaceName = if (idx in 0 until palaces.length()) palaces.optJSONObject(idx)?.optString("name") ?: "" else ""
                                val mArr = stage.optJSONArray("mutagen") ?: JSONArray()
                                val mutagens = (0 until mArr.length()).mapNotNull { mArr.optString(it).ifBlank { null } }.joinToString("、")
                                val line = buildString {
                                    append(stage.optString("heavenlyStem"))
                                    append(stage.optString("earthlyBranch"))
                                    if (palaceName.isNotBlank()) append(" · 入$palaceName")
                                    if (mutagens.isNotBlank()) append(" · 四化 $mutagens")
                                }
                                LifeRow {
                                    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.25f))
                                    Text(line.ifBlank { "—" }, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.75f))
                                }
                            }
                        }
                    }
                }
                item {
                    Text("十二宫（含主星、辅星、杂曜与大限）", fontWeight = FontWeight.SemiBold)
                }
                items(palaces.length()) { i ->
                    val p = palaces.optJSONObject(i) ?: return@items
                    val name = p.optString("name").let { if (it.endsWith("宫")) it else "${it}宫" }
                    LifeCard {
                        LifeRow {
                            Text("$name · ${p.optString("heavenlyStem")}${p.optString("earthlyBranch")}", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            if (p.optBoolean("isBodyPalace")) LifeChip("身宫", true, onClick = {})
                            if (p.optBoolean("isOriginalPalace")) LifeChip("原局", false, onClick = {})
                        }
                        val major = ziweiStars(p.optJSONArray("majorStars"))
                        val minor = ziweiStars(p.optJSONArray("minorStars"))
                        val adj = ziweiStars(p.optJSONArray("adjectiveStars"))
                        LifeKeyValue("主星", major.ifBlank { "空宫（借对宫）" })
                        if (minor.isNotBlank()) LifeKeyValue("辅煞", minor)
                        if (adj.isNotBlank()) LifeKeyValue("杂曜", adj)
                        LifeKeyValue("长生十二神", p.optString("changsheng12").ifBlank { "—" })
                        LifeKeyValue("博士 / 将前 / 岁前", "${p.optString("boshi12")} · ${p.optString("jiangqian12")} · ${p.optString("suiqian12")}")
                        LifeKeyValue("大限", p.optString("decadal").ifBlank { "—" })
                    }
                }
            }
        }
    }
}

