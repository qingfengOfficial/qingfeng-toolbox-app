package com.toolbox.allinone.life

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import java.io.IOException
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import ui.feice.mochi.basic.MochiTextField

internal data class TrainHit(
    val code: String,
    val trainNo: String,
    val from: String,
    val to: String,
    val date: String,
    val totalNum: String,
)

internal data class TrainMeta(
    val trainClass: String = "",
    val startStation: String = "",
    val endStation: String = "",
)

internal data class TrainStop(
    val stationNo: String,
    val stationName: String,
    val arrive: String,
    val start: String,
    val stopover: String,
    val isStart: Boolean,
    val isEnd: Boolean,
)

internal data class BoardTrain(
    val code: String,
    val from: String,
    val to: String,
    val arrive: String,
    val start: String,
    val stopover: String,
    val style: String,
    val platform: String,
    val trainType: String,
    val isStart: Boolean,
    val isEnd: Boolean,
)

@Composable
internal fun RailwayTabBar(selected: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf("站站" to "站站余票", "车次" to "车次时刻", "车站" to "车站大屏").forEach { (key, label) ->
            LifeChip(text = label, selected = selected == key, onClick = { onSelect(key) })
        }
    }
}

private object RailwayExtraApi {
    private const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36"
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(35, TimeUnit.SECONDS)
        .build()

    private fun get(url: String, headers: Map<String, String> = emptyMap()): String {
        val b = Request.Builder().url(url).header("User-Agent", UA).header("Accept-Language", "zh-CN,zh;q=0.9")
        headers.forEach { (k, v) -> b.header(k, v) }
        client.newCall(b.get().build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IOException("12306 HTTP ${resp.code}")
            return body
        }
    }

    private fun post(url: String, form: Map<String, String>, headers: Map<String, String>): String {
        val fb = FormBody.Builder()
        form.forEach { (k, v) -> fb.add(k, v) }
        val b = Request.Builder().url(url).header("User-Agent", UA).header("Accept-Language", "zh-CN,zh;q=0.9")
        headers.forEach { (k, v) -> b.header(k, v) }
        client.newCall(b.post(fb.build()).build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IOException("12306 HTTP ${resp.code}")
            if (!body.trimStart().startsWith("{")) throw IOException("12306 返回了非 JSON 页面")
            return body
        }
    }

    suspend fun search(keyword: String, date: String): List<TrainHit> = withContext(Dispatchers.IO) {
        val compactDate = date.replace("-", "")
        val kw = URLEncoder.encode(keyword, "UTF-8")
        val raw = get("https://search.12306.cn/search/v1/train/search?keyword=$kw&date=$compactDate")
        val root = JSONObject(raw)
        val arr = root.optJSONArray("data") ?: return@withContext emptyList()
        val out = ArrayList<TrainHit>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val code = o.optString("station_train_code").trim()
            val trainNo = o.optString("train_no").trim()
            if (code.isBlank() || trainNo.isBlank()) continue
            out += TrainHit(
                code = code,
                trainNo = trainNo,
                from = o.optString("from_station").trim(),
                to = o.optString("to_station").trim(),
                date = o.optString("date").trim(),
                totalNum = o.optString("total_num").trim(),
            )
        }
        // 完全匹配车次号排最前，其余按车次号排序。
        out.sortedWith(compareBy<TrainHit> { if (it.code.equals(keyword, ignoreCase = true)) 0 else 1 }.thenBy { it.code })
    }

    suspend fun timetable(trainNo: String, date: String): String = withContext(Dispatchers.IO) {
        val url = "https://kyfw.12306.cn/otn/czxx/queryByTrainNo?train_no=${URLEncoder.encode(trainNo, "UTF-8")}" +
            "&from_station_telecode=&to_station_telecode=&depart_date=${URLEncoder.encode(date, "UTF-8")}"
        get(url, mapOf("Referer" to "https://kyfw.12306.cn/otn/leftTicket/init", "X-Requested-With" to "XMLHttpRequest"))
    }

    suspend fun stationBoard(stationCode: String, date: String): String = withContext(Dispatchers.IO) {
        post(
            "https://mobile.12306.cn/wxxcx/wechat/bigScreen/queryTrainByStation",
            mapOf("train_start_date" to date, "train_station_code" to stationCode),
            mapOf(
                "Referer" to "https://mobile.12306.cn/",
                "Origin" to "https://mobile.12306.cn",
                "User-Agent" to "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Mobile MicroMessenger/8.0",
            ),
        )
    }
}

private fun parseTrainStops(raw: String): List<TrainStop> {
    val root = JSONObject(raw)
    val data = root.optJSONObject("data") ?: return emptyList()
    val arr = data.optJSONArray("data") ?: return emptyList()
    val all = ArrayList<TrainStop>(arr.length())
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val name = o.optString("station_name").trim()
        if (name.isBlank()) continue
        val arrive = o.optString("arrive_time").trim().let { if (it == "----" || it == "--") "" else it }
        val start = o.optString("start_time").trim().let { if (it == "----" || it == "--") "" else it }
        val stop = o.optString("stopover_time").trim().let { if (it == "----" || it == "--" || it == "0") "" else it }
        all += TrainStop(
            stationNo = o.optString("station_no").trim().padStart(2, '0'),
            stationName = name,
            arrive = arrive,
            start = start,
            stopover = stop,
            isStart = false,
            isEnd = false,
        )
    }
    if (all.isEmpty()) return emptyList()
    return all.mapIndexed { idx, s ->
        s.copy(isStart = idx == 0, isEnd = idx == all.lastIndex).let {
            if (idx == 0) it.copy(arrive = "", start = s.start.ifBlank { s.arrive }) else it
        }
    }
}

private fun parseTrainMeta(raw: String): TrainMeta = runCatching {
    val o = JSONObject(raw).optJSONObject("data")?.optJSONArray("data")?.optJSONObject(0) ?: return@runCatching TrainMeta()
    TrainMeta(
        trainClass = o.optString("train_class_name").trim(),
        startStation = o.optString("start_station_name").trim(),
        endStation = o.optString("end_station_name").trim(),
    )
}.getOrDefault(TrainMeta())

private fun travelDurationText(stops: List<TrainStop>): String {
    if (stops.isEmpty()) return "--"
    val start = minuteOfDay(stops.first().start.ifBlank { stops.first().arrive })
    val end = minuteOfDay(stops.last().arrive.ifBlank { stops.last().start })
    if (start == Int.MAX_VALUE || end == Int.MAX_VALUE) return "--"
    var mins = end - start
    if (mins < 0) mins += 24 * 60
    return "${mins / 60}小时${mins % 60}分"
}

private fun parseStationBoard(raw: String, stationCode: String): List<BoardTrain> {
    val root = JSONObject(raw)
    val arr = root.optJSONArray("data") ?: return emptyList()
    val out = ArrayList<BoardTrain>(arr.length())
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val code = o.optString("station_train_code").trim()
        if (code.isBlank()) continue
        val arrive = o.optString("arrive_time").trim().let { if (it == "--" || it == "----") "" else it }
        val start = o.optString("start_time").trim().let { if (it == "--" || it == "----") "" else it }
        val startTele = o.optString("start_station_telecode").trim()
        val endTele = o.optString("end_station_telecode").trim()
        out += BoardTrain(
            code = code,
            from = o.optString("start_station_name").trim(),
            to = o.optString("end_station_name").trim(),
            arrive = arrive,
            start = start.ifBlank { arrive },
            stopover = o.optString("stopover_time").trim().let { if (it == "0" || it == "--") "" else it },
            style = o.optString("train_style").trim(),
            platform = o.optString("platform_no").trim(),
            trainType = o.optString("train_class_name").trim().ifBlank { o.optString("train_type_name").trim() },
            isStart = startTele == stationCode,
            isEnd = endTele == stationCode,
        )
    }
    return out
}

private fun compactToDate(s: String): String =
    if (s.length == 8 && s.all { it.isDigit() }) "${s.substring(0, 4)}-${s.substring(4, 6)}-${s.substring(6, 8)}" else s

private fun minuteOfDay(hhmm: String): Int {
    val p = hhmm.split(":")
    if (p.size != 2) return Int.MAX_VALUE
    val h = p[0].toIntOrNull() ?: return Int.MAX_VALUE
    val m = p[1].toIntOrNull() ?: return Int.MAX_VALUE
    return h * 60 + m
}

@Composable
internal fun ColumnScope.TrainSearchTab() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val prefs = remember { lifePrefs(context) }
    val scope = rememberCoroutineScope()

    var keyword by remember { mutableStateOf(prefs.getString("railway_train_keyword", "").orEmpty()) }
    var dateText by remember { mutableStateOf(prefs.getString("railway_train_date", "").orEmpty().ifBlank { LocalDate.now().toString() }) }
    var hits by remember { mutableStateOf<List<TrainHit>>(emptyList()) }
    var searchedKeyword by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<TrainHit?>(null) }
    var stops by remember { mutableStateOf<List<TrainStop>>(emptyList()) }
    var ttMeta by remember { mutableStateOf(TrainMeta()) }
    var ttLoading by remember { mutableStateOf(false) }
    var ttError by remember { mutableStateOf<String?>(null) }
    var ttSavedAt by remember { mutableLongStateOf(0L) }
    var ttFromCache by remember { mutableStateOf(false) }
    var recent by remember { mutableStateOf(lifeGetArray(prefs, "railway_train_recent").let { arr ->
        (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { v -> v.isNotBlank() } }
    }) }

    fun rememberRecent(kw: String, date: String) {
        val entry = "$kw|$date"
        val next = (listOf(entry) + recent.filterNot { it == entry }).take(8)
        recent = next
        lifePutArray(prefs, "railway_train_recent", JSONArray(next))
    }

    fun loadTimetable(hit: TrainHit) {
        if (ttLoading) return
        selected = hit
        ttError = null
        ttLoading = true
        stops = emptyList()
        ttMeta = TrainMeta()
        ttSavedAt = 0L
        ttFromCache = false
        val ttDate = compactToDate(hit.date).ifBlank { dateText.trim() }
        val key = "railway_tt_${hit.trainNo}_${ttDate.replace("-", "")}"
        scope.launch {
            try {
                val raw = RailwayExtraApi.timetable(hit.trainNo, ttDate)
                val loaded = withContext(Dispatchers.Default) { parseTrainStops(raw) to parseTrainMeta(raw) }
                val parsed = loaded.first
                if (parsed.isEmpty()) throw IOException("未获取到该车次经停站")
                val now = System.currentTimeMillis()
                LifeWeb.cachePut(prefs, key, raw, now)
                stops = parsed
                ttMeta = loaded.second
                ttSavedAt = now
            } catch (t: Throwable) {
                val cached = LifeWeb.cacheGet(prefs, key)
                val parsed = cached?.let { runCatching { parseTrainStops(it) to parseTrainMeta(it) }.getOrNull() }
                if (parsed != null && parsed.first.isNotEmpty()) {
                    stops = parsed.first
                    ttMeta = parsed.second
                    ttSavedAt = LifeWeb.cacheSavedAt(prefs, key)
                    ttFromCache = true
                    ttError = LifeWeb.errorText(t)
                } else {
                    ttError = LifeWeb.errorText(t)
                }
            } finally {
                ttLoading = false
            }
        }
    }

    fun runSearch() {
        if (searching) return
        val kw = keyword.trim().uppercase(Locale.ROOT)
        if (kw.isBlank()) {
            error = "请输入车次号，如 G501、D2318、K105"
            return
        }
        val today = LocalDate.now()
        val d = lifeEpoch(dateText)?.let { lifeDate(it) }
        if (d == null) {
            error = "日期格式应为 yyyy-MM-dd"
            return
        }
        if (d.isBefore(today) || d.isAfter(today.plusDays(14))) {
            error = "请选择今天起 15 天内的日期"
            return
        }
        keyword = kw
        searching = true
        error = null
        hits = emptyList()
        selected = null
        stops = emptyList()
        ttMeta = TrainMeta()
        ttError = null
        val date = dateText.trim()
        scope.launch {
            try {
                val found = RailwayExtraApi.search(kw, date)
                hits = found
                searchedKeyword = kw
                prefs.edit().putString("railway_train_keyword", kw).putString("railway_train_date", date).apply()
                rememberRecent(kw, date)
                if (found.isEmpty()) {
                    error = "未找到车次「$kw」，请确认输入的是完整车次号（如 G501）和日期在预售期内。"
                } else {
                    found.firstOrNull { it.code.equals(kw, ignoreCase = true) }?.let { loadTimetable(it) }
                }
            } catch (t: Throwable) {
                error = LifeWeb.errorText(t)
            } finally {
                searching = false
            }
        }
    }

    LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            LifeCard {
                Text("车次查询", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                MochiTextField(
                    value = keyword,
                    onValueChange = { keyword = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "车次号，如 G501 / D2318 / K105",
                    singleLine = true,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val today = LocalDate.now()
                    (0..14).forEach { offset ->
                        val d = today.plusDays(offset.toLong())
                        val label = when (offset) {
                            0 -> "今天"
                            1 -> "明天"
                            2 -> "后天"
                            else -> "周" + "一二三四五六日"[d.dayOfWeek.value - 1]
                        }
                        LifeChip(
                            text = "$label ${d.format(DateTimeFormatter.ofPattern("MM-dd"))}",
                            selected = dateText == d.toString(),
                            onClick = { dateText = d.toString(); error = null },
                        )
                    }
                }
                Button(onClick = { runSearch() }, enabled = !searching, modifier = Modifier.fillMaxWidth()) {
                    Text(if (searching) "查询中…" else "查询车次与时刻表")
                }
                if (recent.isNotEmpty()) {
                    Text("最近查询", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        recent.forEach { entry ->
                            val parts = entry.split("|")
                            val kw = parts.getOrNull(0).orEmpty()
                            val dt = parts.getOrNull(1).orEmpty()
                            if (kw.isNotBlank()) {
                                LifeChip(text = "$kw ${dt.takeLast(5)}", selected = false, onClick = {
                                    keyword = kw
                                    if (dt.isNotBlank()) dateText = dt
                                    runSearch()
                                })
                            }
                        }
                    }
                }
                Text(
                    "支持查询 12306 车次、始发终到站、日期和完整经停时刻表；只读查询，不下单。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (searching) item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) }
        error?.let { msg ->
            item {
                LifeCard {
                    Text(if (searchedKeyword.isBlank()) "提示" else "查询失败", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    Text(msg, style = MaterialTheme.typography.bodySmall)
                    if (searchedKeyword.isNotBlank()) {
                        OutlinedButton(onClick = { runSearch() }, enabled = !searching) { Text("重试") }
                    }
                }
            }
        }

        if (hits.isNotEmpty()) {
            item {
                LifeCard {
                    Text("匹配结果", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text("关键词「$searchedKeyword」· $dateText · 共 ${hits.size} 个车次，点击查看经停时刻表。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(hits, key = { it.trainNo + "_" + it.code + "_" + it.date }) { hit ->
                val active = selected?.trainNo == hit.trainNo
                LifeCard(modifier = Modifier.clickable { loadTimetable(hit) }) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(hit.code, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(
                            "  ${trainTypeLabel(hit.code)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            if (active) "  时刻表已展开" else "  查看时刻表 ›",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(if (hit.totalNum.isNotBlank()) "共 ${hit.totalNum} 站" else "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("${hit.from} → ${hit.to}", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        if (ttLoading) item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) }
        selected?.let { hit ->
            ttError?.let { msg ->
                item {
                    LifeCard {
                        Text(if (ttFromCache) "时刻表刷新失败，显示上次缓存" else "时刻表获取失败", color = if (ttFromCache) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                        Text(msg, style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = { loadTimetable(hit) }, enabled = !ttLoading) { Text("重试") }
                    }
                }
            }
            if (stops.isNotEmpty()) {
                item {
                    LifeCard {
                        val fromLabel = ttMeta.startStation.ifBlank { hit.from }
                        val toLabel = ttMeta.endStation.ifBlank { hit.to }
                        Text(
                            "${hit.code}" + (if (ttMeta.trainClass.isNotBlank()) " · ${ttMeta.trainClass}" else "") + " · $fromLabel → $toLabel",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "全程 ${travelDurationText(stops)} · 共 ${stops.size} 站（经停 ${maxOf(0, stops.size - 2)} 站） · ${compactToDate(hit.date).ifBlank { dateText }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            (if (ttSavedAt > 0L) (if (ttFromCache) "缓存于 " else "查询于 ") + LifeWeb.formatTime(ttSavedAt) + "（${LifeWeb.formatAgo(ttSavedAt)}）" else "") + " · 时刻表仅供出行参考",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(onClick = {
                            val text = buildString {
                                appendLine("【${hit.code}${if (ttMeta.trainClass.isNotBlank()) " ${ttMeta.trainClass}" else ""} 时刻表】${ttMeta.startStation.ifBlank { hit.from }} → ${ttMeta.endStation.ifBlank { hit.to }} · ${compactToDate(hit.date).ifBlank { dateText }} · 全程 ${travelDurationText(stops)}")
                                stops.forEach { s ->
                                    val time = if (s.isStart) "始发 ${s.start}" else if (s.isEnd) "终到 ${s.arrive}" else "到 ${s.arrive} 开 ${s.start}"
                                    val stop = if (s.stopover.isNotBlank()) " 停${s.stopover}" else ""
                                    appendLine("${s.stationNo} ${s.stationName}  $time$stop")
                                }
                            }
                            clipboard.setText(AnnotatedString(text.trim()))
                            Toast.makeText(context, "时刻表已复制", Toast.LENGTH_SHORT).show()
                        }, modifier = Modifier.fillMaxWidth()) { Text("复制时刻表") }
                        stops.forEachIndexed { index, stop ->
                            if (index > 0) {
                                Row(modifier = Modifier.fillMaxWidth().padding(start = 14.dp)) {
                                    Text("↓", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (stop.isStart || stop.isEnd) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                                ) {
                                    Text(
                                        stop.stationNo,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (stop.isStart || stop.isEnd) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(stop.stationName, style = MaterialTheme.typography.bodyMedium, fontWeight = if (stop.isStart || stop.isEnd) FontWeight.SemiBold else FontWeight.Normal)
                                    val sub = buildString {
                                        if (stop.isStart) append("始发 ").append(stop.start)
                                        else if (stop.isEnd) append("终到 ").append(stop.arrive)
                                        else append("到 ").append(stop.arrive).append("  开 ").append(stop.start)
                                        if (stop.stopover.isNotBlank()) append("  · 停").append(stop.stopover)
                                    }
                                    Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (stop.isStart) Text("始发", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                else if (stop.isEnd) Text("终到", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }

        item {
            LifeCard {
                Text(
                    "数据来源：12306 官方车次搜索、车次时刻表接口 · 需联网 · 结果仅供出行参考，以 12306 官方页面为准。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun ColumnScope.StationBoardTab() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val prefs = remember { lifePrefs(context) }
    val scope = rememberCoroutineScope()

    var stations by remember { mutableStateOf<List<RailwayStation>?>(null) }
    LaunchedEffect(Unit) { stations = withContext(Dispatchers.IO) { loadStationAsset(context) } }

    var stationQuery by remember { mutableStateOf(prefs.getString("railway_board_name", "北京南").orEmpty().ifBlank { "北京南" }) }
    var stationCode by remember { mutableStateOf(prefs.getString("railway_board_code", "VNP").orEmpty().ifBlank { "VNP" }) }
    var dateText by remember { mutableStateOf(prefs.getString("railway_board_date", "").orEmpty().ifBlank { LocalDate.now().toString() }) }
    val initialKey = "railway_board_${stationCode}_$dateText"
    var raw by remember { mutableStateOf(LifeWeb.cacheGet(prefs, initialKey)) }
    var savedAt by remember { mutableLongStateOf(LifeWeb.cacheSavedAt(prefs, initialKey)) }
    var trains by remember {
        mutableStateOf(raw?.let { runCatching { parseStationBoard(it, stationCode) }.getOrDefault(emptyList()) } ?: emptyList())
    }
    var boardStationName by remember { mutableStateOf(prefs.getString("railway_board_name", "北京南").orEmpty().ifBlank { "北京南" }) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var typeFilter by remember { mutableStateOf("全部") }
    var onlyWaiting by remember { mutableStateOf(false) }
    var onlyStart by remember { mutableStateOf(false) }
    var boardKeyword by remember { mutableStateOf("") }
    var visibleCount by remember { mutableIntStateOf(100) }

    fun load() {
        if (loading) return
        val list = stations ?: emptyList()
        val st = resolveStation(list, stationQuery)
        val code = st?.code ?: stationCode.takeIf { stationQuery.trim().removeSuffix("站") == boardStationName && it.isNotBlank() }
        if (code.isNullOrBlank()) {
            error = "请选择或输入准确的车站名（如：北京南 / 上海虹桥 / beijingnan）"
            return
        }
        val today = LocalDate.now()
        val d = lifeEpoch(dateText)?.let { lifeDate(it) }
        if (d == null) {
            error = "日期格式应为 yyyy-MM-dd"
            return
        }
        if (d.isBefore(today) || d.isAfter(today.plusDays(14))) {
            error = "请选择今天起 15 天内的日期"
            return
        }
        val name = st?.name ?: stationQuery.trim().removeSuffix("站")
        val date = dateText.trim()
        stationCode = code
        stationQuery = name
        boardStationName = name
        loading = true
        error = null
        onlyStart = false
        boardKeyword = ""
        visibleCount = 100
        scope.launch {
            val key = "railway_board_${code}_$date"
            try {
                val fresh = RailwayExtraApi.stationBoard(code, date)
                val parsed = withContext(Dispatchers.Default) { parseStationBoard(fresh, code) }
                if (parsed.isEmpty()) throw IOException("未获取到 $name 当日车次")
                val now = System.currentTimeMillis()
                LifeWeb.cachePut(prefs, key, fresh, now)
                prefs.edit()
                    .putString("railway_board_name", name)
                    .putString("railway_board_code", code)
                    .putString("railway_board_date", date)
                    .apply()
                raw = fresh
                savedAt = now
                trains = parsed
            } catch (t: Throwable) {
                val cached = LifeWeb.cacheGet(prefs, key)
                val parsed = cached?.let { runCatching { parseStationBoard(it, code) }.getOrNull() }
                if (!parsed.isNullOrEmpty()) {
                    raw = cached
                    savedAt = LifeWeb.cacheSavedAt(prefs, key)
                    trains = parsed
                    error = LifeWeb.errorText(t) + "（已显示该站上次缓存大屏）"
                } else {
                    error = LifeWeb.errorText(t)
                }
            } finally {
                loading = false
            }
        }
    }

    val isToday = dateText == LocalDate.now().toString()
    val nowMinutes = remember(trains, isToday) {
        if (isToday) {
            val t = LocalTime.now()
            t.hour * 60 + t.minute
        } else -1
    }
    val shown = remember(trains, typeFilter, onlyWaiting, onlyStart, boardKeyword, nowMinutes, isToday) {
        var list = trains
        when (typeFilter) {
            "高铁动车" -> list = list.filter { isHighSpeedTrain(it.code) }
            "普速" -> list = list.filter { !isHighSpeedTrain(it.code) }
        }
        if (onlyStart) list = list.filter { it.isStart }
        if (onlyWaiting && isToday && nowMinutes >= 0) {
            list = list.filter { minuteOfDay(it.start) > nowMinutes }
        }
        val kw = boardKeyword.trim().lowercase(Locale.ROOT)
        if (kw.isNotBlank()) {
            list = list.filter {
                it.code.lowercase(Locale.ROOT).contains(kw) ||
                    it.from.lowercase(Locale.ROOT).contains(kw) ||
                    it.to.lowercase(Locale.ROOT).contains(kw)
            }
        }
        list.sortedBy { minuteOfDay(it.start) }
    }
    val limited = shown.take(visibleCount)

    LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            LifeCard {
                Text("车站大屏", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                StationInput(
                    label = "车站名（如 北京南 / 上海虹桥）",
                    query = stationQuery,
                    selectedCode = stationCode,
                    stations = stations ?: emptyList(),
                    onQueryChange = { stationQuery = it; stationCode = ""; error = null },
                    onPick = {
                        stationQuery = it.name
                        stationCode = it.code
                        boardStationName = it.name
                        error = null
                    },
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val today = LocalDate.now()
                    (0..6).forEach { offset ->
                        val d = today.plusDays(offset.toLong())
                        val label = when (offset) {
                            0 -> "今天"
                            1 -> "明天"
                            2 -> "后天"
                            else -> "周" + "一二三四五六日"[d.dayOfWeek.value - 1]
                        }
                        LifeChip(
                            text = "$label ${d.format(DateTimeFormatter.ofPattern("MM-dd"))}",
                            selected = dateText == d.toString(),
                            onClick = { dateText = d.toString(); error = null },
                        )
                    }
                }
                Button(onClick = { load() }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                    Text(if (loading) "查询中…" else "查询车站大屏")
                }
                Text(
                    "车站大屏列出该站当日全部始发/经停车次、发到时刻、车型与检票口信息，数据来自 12306 官方接口。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (loading) item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) }
        error?.let { msg ->
            item {
                LifeCard {
                    Text("加载失败", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    Text(msg, style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = { load() }, enabled = !loading) { Text("重试") }
                }
            }
        }

        if (trains.isNotEmpty()) {
            item {
                LifeCard {
                    Text(
                        "$boardStationName · $dateText",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        (if (shown.size == trains.size) "共 ${trains.size} 趟车次" else "筛选后 ${shown.size} / 共 ${trains.size} 趟") +
                            (if (savedAt > 0L) " · 更新于 ${LifeWeb.formatTime(savedAt)}（${LifeWeb.formatAgo(savedAt)}）" else ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "始发 ${trains.count { it.isStart }} 趟 · 终到 ${trains.count { it.isEnd }} 趟 · 覆盖 ${trains.map { it.code }.distinct().size} 个车次",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    MochiTextField(
                        value = boardKeyword,
                        onValueChange = { boardKeyword = it; visibleCount = 100 },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "筛选车次号 / 始发站 / 终到站",
                        singleLine = true,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("全部", "高铁动车", "普速").forEach { type ->
                            LifeChip(text = type, selected = typeFilter == type, onClick = { typeFilter = type; visibleCount = 100 })
                        }
                        LifeChip(text = "只看始发", selected = onlyStart, onClick = { onlyStart = !onlyStart; visibleCount = 100 })
                        if (isToday) {
                            LifeChip(text = "仅看候车", selected = onlyWaiting, onClick = { onlyWaiting = !onlyWaiting; visibleCount = 100 })
                        }
                    }
                    OutlinedButton(onClick = {
                        val text = buildString {
                            appendLine("【车站大屏】$boardStationName · $dateText（${shown.size} 趟）")
                            shown.forEach { t ->
                                val extra = buildList {
                                    if (t.style.isNotBlank()) add(t.style)
                                    if (t.platform.isNotBlank()) add("检票口 ${t.platform}")
                                    if (t.isStart) add("始发")
                                    if (t.isEnd) add("终到")
                                }.joinToString(" ")
                                appendLine("${t.start} ${t.code} ${t.from}→${t.to} ${if (extra.isNotBlank()) " $extra" else ""}")
                            }
                        }
                        clipboard.setText(AnnotatedString(text.trim()))
                        Toast.makeText(context, "车站大屏已复制", Toast.LENGTH_SHORT).show()
                    }) { Text("复制当前列表") }
                }
            }
            if (limited.isEmpty()) {
                item { LifeCard { Text("当前筛选条件下没有匹配车次，可清空关键词，或切换「全部」、关闭「只看始发 / 仅看候车」。", style = MaterialTheme.typography.bodySmall) } }
            } else {
                itemsIndexed(limited, key = { idx, t -> "${idx}_${t.code}_${t.start}_${t.from}" }) { _, t ->
                    val status = when {
                        !isToday -> "计划"
                        minuteOfDay(t.start) <= nowMinutes -> "已开"
                        else -> "候车"
                    }
                    LifeCard {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(t.start, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    t.code + if (t.trainType.isNotBlank()) " · ${t.trainType}" else " · ${trainTypeLabel(t.code)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                if (t.style.isNotBlank()) {
                                    Text(t.style, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(if (t.arrive.isNotBlank()) t.arrive else t.start, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(status, style = MaterialTheme.typography.labelSmall, color = if (status == "候车") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("${t.from} → ${t.to}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val tags = buildList {
                                if (t.isStart) add("始发")
                                if (t.isEnd) add("终到")
                                if (t.stopover.isNotBlank()) add("停${t.stopover}")
                                if (t.platform.isNotBlank()) add("检票口 ${t.platform}")
                            }.joinToString(" · ")
                            if (tags.isNotBlank()) Text(tags, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (shown.size > limited.size) {
                    item {
                        OutlinedButton(onClick = { visibleCount += 100 }, modifier = Modifier.fillMaxWidth()) {
                            Text("显示更多（已显示 ${limited.size} / ${shown.size} 趟）")
                        }
                    }
                }
            }
        }

        item {
            LifeCard {
                Text(
                    "数据来源：12306 官方车站大屏接口 · 需联网 · 时刻与检票口以车站现场公告及 12306 官方为准。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
