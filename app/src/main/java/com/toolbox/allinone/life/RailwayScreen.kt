package com.toolbox.allinone.life

import android.content.Context
import android.content.SharedPreferences
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import ui.feice.mochi.basic.MochiTextField


internal data class RailwayStation(val code: String, val name: String, val pinyin: String, val initials: String, val city: String)

private data class TrainSeat(val label: String, val value: String)

private data class TrainRow(
    val code: String,
    val fromName: String,
    val toName: String,
    val start: String,
    val arrive: String,
    val duration: String,
    val canBuy: Boolean,
    val seats: List<TrainSeat>,
)

private class MemoryCookieJar : CookieJar {
    private val storage = mutableListOf<Cookie>()

    fun clear() = synchronized(storage) { storage.clear() }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        synchronized(storage) {
            storage.removeAll { old -> cookies.any { it.name == old.name && it.domain == old.domain } }
            storage.addAll(cookies)
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> = synchronized(storage) {
        storage.filter { it.matches(url) }
    }
}

/**
 * 中国铁路 12306 官方公开余票查询流程：
 * 1) 打开 leftTicket/init 建立会话并读取当前 CLeftTicketUrl 查询路径；
 * 2) 带 Cookie/Referer 请求 query 接口，解析 data.result 与 data.map。
 * 仅作只读查询，不下单、不绕过验证码；接口变更或校验失败时由页面提示稍后重试。
 */
private object RailwayApi {
    private const val INIT_URL = "https://kyfw.12306.cn/otn/leftTicket/init?linktypeid=dc"
    private const val DESKTOP_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36"
    private val cookieJar = MemoryCookieJar()
    private val client = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(40, TimeUnit.SECONDS)
        .build()

    private fun execute(url: String, headers: Map<String, String>): String {
        val builder = Request.Builder().url(url).header("User-Agent", DESKTOP_UA).header("Accept-Language", "zh-CN,zh;q=0.9")
        headers.forEach { (k, v) -> builder.header(k, v) }
        client.newCall(builder.get().build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.code == 302 || resp.code == 301) throw IOException("12306 要求重定向校验，请稍后重试")
            if (!resp.isSuccessful) throw IOException("12306 HTTP ${resp.code}")
            return body
        }
    }

    suspend fun query(date: String, fromCode: String, toCode: String): String = withContext(Dispatchers.IO) {
        synchronized(this@RailwayApi) {
            cookieJar.clear()
            val initHtml = execute(
                INIT_URL,
                mapOf("Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8", "Referer" to "https://www.12306.cn/"),
            )
            if (initHtml.contains("验证码") && !initHtml.contains("CLeftTicketUrl")) {
                throw IOException("12306 初始化返回验证页面，请稍后重试")
            }
            val configured = Regex("CLeftTicketUrl\\s*=\\s*'([^']+)'").find(initHtml)?.groupValues?.getOrNull(1)
                ?.trim()?.trimStart('/')?.takeIf { it.isNotBlank() }
            // 初始化页拿到的查询路径优先；若接口临时调整，按 12306 常用的 queryG/queryZ/queryA 依次回退重试。
            val paths = (listOfNotNull(configured) + listOf("leftTicket/queryG", "leftTicket/queryZ", "leftTicket/queryA")).distinct()
            var lastError: Throwable? = null
            var successRaw: String? = null
            for (path in paths) {
                try {
                    val url = "https://kyfw.12306.cn/otn/$path" +
                        "?leftTicketDTO.train_date=$date&leftTicketDTO.from_station=$fromCode" +
                        "&leftTicketDTO.to_station=$toCode&purpose_codes=ADULT"
                    val raw = execute(
                        url,
                        mapOf(
                            "Accept" to "application/json, text/javascript, */*; q=0.01",
                            "X-Requested-With" to "XMLHttpRequest",
                            "Referer" to INIT_URL,
                        ),
                    )
                    if (!raw.trimStart().startsWith("{")) {
                        throw IOException("12306 返回了非 JSON 页面（可能触发风控或系统维护）")
                    }
                    val root = JSONObject(raw)
                    val data = root.optJSONObject("data")
                    if (!root.optBoolean("status", false) || data == null || data.optJSONArray("result") == null) {
                        val msg = root.optString("messages").ifBlank { root.optString("c_url") }.ifBlank { "未获取到余票数据" }
                        throw IOException("12306：$msg")
                    }
                    successRaw = raw
                    break
                } catch (t: Throwable) {
                    lastError = t
                }
            }
            successRaw ?: throw (lastError ?: IOException("未获取到余票数据"))
        }
    }
}

internal fun loadStationAsset(context: Context): List<RailwayStation> = runCatching {
    val text = context.assets.open("life/railway_stations.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
    val arr = JSONArray(text)
    List(arr.length()) { i ->
        val o = arr.optJSONObject(i) ?: JSONObject()
        RailwayStation(
            code = o.optString("code"),
            name = o.optString("name"),
            pinyin = o.optString("pinyin"),
            initials = o.optString("initials"),
            city = o.optString("city"),
        )
    }.filter { it.code.isNotBlank() && it.name.isNotBlank() }
}.getOrDefault(emptyList())

internal fun stationMatches(station: RailwayStation, input: String): Boolean {
    val k = input.trim().lowercase(Locale.ROOT)
    if (k.isBlank()) return false
    return station.name.contains(k) || station.pinyin.contains(k) || station.initials.contains(k) || station.city.contains(k)
}

internal fun resolveStation(stations: List<RailwayStation>, input: String): RailwayStation? {
    val k = input.trim()
    if (k.isBlank()) return null
    val name = k.removeSuffix("站")
    return stations.firstOrNull { it.name == name }
        ?: stations.firstOrNull { it.pinyin.equals(k, ignoreCase = true) }
        ?: stations.firstOrNull { it.name == k }
}

private fun parse12306Trains(raw: String): List<TrainRow> {
    val root = JSONObject(raw)
    val data = root.optJSONObject("data") ?: return emptyList()
    val arr = data.optJSONArray("result") ?: return emptyList()
    val map = data.optJSONObject("map")
    val out = ArrayList<TrainRow>(arr.length())
    for (i in 0 until arr.length()) {
        val fields = arr.optString(i).split("|")
        fun at(idx: Int): String = fields.getOrNull(idx)?.trim().orEmpty()
        val code = at(3)
        if (code.isBlank()) continue
        val fromCode = at(6)
        val toCode = at(7)
        val fromName = map?.optString(fromCode)?.takeIf { it.isNotBlank() } ?: fromCode
        val toName = map?.optString(toCode)?.takeIf { it.isNotBlank() } ?: toCode
        val seatDefs = listOf(
            21 to "高级软卧", 23 to "软卧", 24 to "软座", 26 to "无座",
            28 to "硬卧", 29 to "硬座", 30 to "二等座", 31 to "一等座",
            32 to "商务座", 33 to "特等座",
        )
        val seats = seatDefs.mapNotNull { (idx, label) ->
            val v = at(idx)
            if (v.isBlank() || v == "--" || v == "*") null
            else TrainSeat(label, if (v == "无") "无" else if (v == "有") "有" else "$v 张")
        }
        out += TrainRow(
            code = code,
            fromName = fromName,
            toName = toName,
            start = at(8),
            arrive = at(9),
            duration = at(10),
            canBuy = at(11) == "Y",
            seats = seats,
        )
    }
    return out
}

private fun railwayCacheKey(date: String, fromCode: String, toCode: String) = "railway_${date}_${fromCode}_$toCode"

internal fun trainTypeLabel(code: String): String = when (code.firstOrNull()?.uppercaseChar()) {
    'G' -> "高铁"
    'D' -> "动车"
    'C' -> "城际"
    'Z' -> "直达"
    'T' -> "特快"
    'K' -> "快速"
    else -> if (code.firstOrNull()?.isDigit() == true) "普速" else "其他"
}

internal fun isHighSpeedTrain(code: String): Boolean {
    val c = code.firstOrNull()?.uppercaseChar()
    return c == 'G' || c == 'D' || c == 'C'
}

private fun durationMinutes(duration: String): Int {
    val parts = duration.split(":")
    if (parts.size != 2) return Int.MAX_VALUE
    val h = parts[0].trim().toIntOrNull() ?: return Int.MAX_VALUE
    val m = parts[1].trim().toIntOrNull() ?: return Int.MAX_VALUE
    return h * 60 + m
}

private fun hasAvailableSeat(train: TrainRow): Boolean =
    train.seats.any { it.value != "无" && it.value != "0" && it.value != "0 张" }

private const val RAIL_FAV_ROUTES_KEY = "railway_fav_routes"

private fun loadFavRoutes(prefs: SharedPreferences): List<String> {
    val arr = lifeGetArray(prefs, RAIL_FAV_ROUTES_KEY)
    return (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { v -> v.split("|").size >= 4 && v.isNotBlank() } }
}

private fun favRouteLabel(entry: String): String {
    val p = entry.split("|")
    return if (p.size >= 4) "${p[1]} → ${p[3]}" else entry
}

/** R149：铁路出行模块，包含站站余票、车次时刻与车站大屏三个视图。 */
@Composable
fun RailwayScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { lifePrefs(context) }
    var railTab by remember { mutableStateOf(prefs.getString("railway_main_tab", "站站").orEmpty().ifBlank { "站站" }) }
    LifePage("铁路出行", "站站余票 · 车次时刻 · 车站大屏", onBack) {
        RailwayTabBar(railTab) { tab ->
            railTab = tab
            prefs.edit().putString("railway_main_tab", tab).apply()
        }
        when (railTab) {
            "车次" -> TrainSearchTab()
            "车站" -> StationBoardTab()
            else -> StationTicketTab()
        }
    }
}

@Composable
private fun ColumnScope.StationTicketTab() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val prefs = remember { lifePrefs(context) }
    val scope = rememberCoroutineScope()

    var stations by remember { mutableStateOf<List<RailwayStation>?>(null) }
    LaunchedEffect(Unit) {
        stations = withContext(Dispatchers.IO) { loadStationAsset(context) }
    }

    val lastDate = prefs.getString("railway_last_date", null).orEmpty().ifBlank { LocalDate.now().toString() }
    val lastFromCode = prefs.getString("railway_last_from_code", null).orEmpty()
    val lastFromName = prefs.getString("railway_last_from_name", null).orEmpty()
    val lastToCode = prefs.getString("railway_last_to_code", null).orEmpty()
    val lastToName = prefs.getString("railway_last_to_name", null).orEmpty()

    var fromQuery by remember { mutableStateOf(lastFromName) }
    var fromCode by remember { mutableStateOf(lastFromCode) }
    var toQuery by remember { mutableStateOf(lastToName) }
    var toCode by remember { mutableStateOf(lastToCode) }
    var dateText by remember { mutableStateOf(lastDate) }

    val initialKey = railwayCacheKey(lastDate, lastFromCode, lastToCode)
    var raw by remember { mutableStateOf<String?>(
        if (lastFromCode.isNotBlank() && lastToCode.isNotBlank() && lastFromCode != lastToCode) LifeWeb.cacheGet(prefs, initialKey) else null
    ) }
    var savedAt by remember { mutableLongStateOf(if (lastFromCode.isNotBlank() && lastToCode.isNotBlank()) LifeWeb.cacheSavedAt(prefs, initialKey) else 0L) }
    var resultTitle by remember {
        mutableStateOf(
            if (lastFromCode.isNotBlank() && lastToCode.isNotBlank()) "$lastFromName → $lastToName · $lastDate" else "",
        )
    }
    var trains by remember { mutableStateOf<List<TrainRow>>(
        if (raw != null) runCatching { parse12306Trains(raw!!) }.getOrDefault(emptyList()) else emptyList()
    ) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var onlyAvailable by remember { mutableStateOf(false) }
    var trainType by remember { mutableStateOf("全部") }
    var sortMode by remember { mutableStateOf("发车时间") }
    var favRoutes by remember { mutableStateOf(loadFavRoutes(prefs)) }

    fun toggleFavRoute() {
        if (fromCode.isBlank() || toCode.isBlank() || fromCode == toCode) return
        val entry = "$fromCode|${fromQuery.trim()}|$toCode|${toQuery.trim()}"
        val next = if (entry in favRoutes) favRoutes - entry else listOf(entry) + favRoutes
        favRoutes = next.take(12)
        lifePutArray(prefs, RAIL_FAV_ROUTES_KEY, JSONArray(favRoutes))
    }

    fun queryTrains() {
        if (loading) return
        val stationList = stations ?: emptyList()
        val fcStation = resolveStation(stationList, fromQuery)
        val tcStation = resolveStation(stationList, toQuery)
        val fc = fromCode.ifBlank { fcStation?.code.orEmpty() }
        val tc = toCode.ifBlank { tcStation?.code.orEmpty() }
        if (fc.isBlank()) {
            error = "请选择或输入准确的出发站（如：北京 / 北京南 / beijing）"
            return
        }
        if (tc.isBlank()) {
            error = "请选择或输入准确的到达站"
            return
        }
        if (fc == tc) {
            error = "出发站与到达站不能相同"
            return
        }
        val today = LocalDate.now()
        val date = lifeEpoch(dateText)?.let { lifeDate(it) }
        if (date == null) {
            error = "日期格式应为 yyyy-MM-dd"
            return
        }
        if (date.isBefore(today)) {
            error = "查询日期不能早于今天"
            return
        }
        if (date.isAfter(today.plusDays(14))) {
            error = "12306 预售期通常为 15 天，请选择今天起 15 天内的日期"
            return
        }
        val fromName = fcStation?.name ?: fromQuery.trim()
        val toName = tcStation?.name ?: toQuery.trim()
        fromCode = fc
        toCode = tc
        fromQuery = fromName
        toQuery = toName
        loading = true
        error = null
        val queryDate = dateText.trim()
        scope.launch {
            try {
                val fresh = RailwayApi.query(queryDate, fc, tc)
                val parsed = parse12306Trains(fresh)
                val key = railwayCacheKey(queryDate, fc, tc)
                val now = System.currentTimeMillis()
                LifeWeb.cachePut(prefs, key, fresh, now)
                prefs.edit()
                    .putString("railway_last_date", queryDate)
                    .putString("railway_last_from_code", fc)
                    .putString("railway_last_from_name", fromName)
                    .putString("railway_last_to_code", tc)
                    .putString("railway_last_to_name", toName)
                    .apply()
                raw = fresh
                savedAt = now
                trains = parsed
                resultTitle = "$fromName → $toName · $queryDate"
            } catch (t: Throwable) {
                val key = railwayCacheKey(queryDate, fc, tc)
                val cached = LifeWeb.cacheGet(prefs, key)
                val cachedTrains = cached?.let { runCatching { parse12306Trains(it) }.getOrNull() }
                if (cached != null && cachedTrains != null && cachedTrains.isNotEmpty()) {
                    raw = cached
                    savedAt = LifeWeb.cacheSavedAt(prefs, key)
                    trains = cachedTrains
                    resultTitle = "$fromName → $toName · $queryDate"
                    error = LifeWeb.errorText(t) + "（已显示该区间上次缓存结果）"
                } else {
                    error = LifeWeb.errorText(t)
                }
            } finally {
                loading = false
            }
        }
    }

    fun chooseStation(origin: Boolean, station: RailwayStation) {
        if (origin) {
            fromQuery = station.name
            fromCode = station.code
        } else {
            toQuery = station.name
            toCode = station.code
        }
        error = null
    }

    val shownTrains = remember(trains, onlyAvailable, trainType, sortMode) {
        var list = trains
        if (onlyAvailable) list = list.filter { hasAvailableSeat(it) }
        when (trainType) {
            "高铁动车" -> list = list.filter { isHighSpeedTrain(it.code) }
            "普速" -> list = list.filter { !isHighSpeedTrain(it.code) }
        }
        when (sortMode) {
            "历时最短" -> list.sortedBy { durationMinutes(it.duration) }
            "发车时间" -> list.sortedBy { it.start }
            else -> list
        }
    }

    LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LifeCard {
                    Text("查询条件", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    StationInput(
                        label = "出发站",
                        query = fromQuery,
                        selectedCode = fromCode,
                        stations = stations ?: emptyList(),
                        onQueryChange = { fromQuery = it; fromCode = ""; error = null },
                        onPick = { chooseStation(true, it) },
                    )
                    StationInput(
                        label = "到达站",
                        query = toQuery,
                        selectedCode = toCode,
                        stations = stations ?: emptyList(),
                        onQueryChange = { toQuery = it; toCode = ""; error = null },
                        onPick = { chooseStation(false, it) },
                    )
                    OutlinedButton(
                        onClick = {
                            val q = fromQuery
                            val c = fromCode
                            fromQuery = toQuery
                            fromCode = toCode
                            toQuery = q
                            toCode = c
                            error = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("⇅ 交换出发站 / 到达站") }
                    MochiTextField(
                        value = dateText,
                        onValueChange = { dateText = it.trim(); error = null },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "出发日期（yyyy-MM-dd）",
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
                    Button(
                        onClick = { queryTrains() },
                        enabled = !loading,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (loading) "查询中…" else "查询余票") }
                    val currentFav = "$fromCode|${fromQuery.trim()}|$toCode|${toQuery.trim()}"
                    OutlinedButton(
                        onClick = { toggleFavRoute() },
                        enabled = fromCode.isNotBlank() && toCode.isNotBlank() && fromCode != toCode,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (currentFav in favRoutes) "★ 已收藏此线路" else "☆ 收藏此线路，下次一键查询") }
                    if (favRoutes.isNotEmpty()) {
                        Text("常用线路（点击直接查今天余票）", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            favRoutes.forEach { entry ->
                                val p = entry.split("|")
                                LifeChip(text = favRouteLabel(entry), selected = false, onClick = {
                                    if (p.size >= 4) {
                                        fromCode = p[0]
                                        fromQuery = p[1]
                                        toCode = p[2]
                                        toQuery = p[3]
                                        val now = LocalDate.now()
                                        val d = lifeEpoch(dateText)?.let { lifeDate(it) }
                                        if (d == null || d.isBefore(now)) dateText = now.toString()
                                        error = null
                                        queryTrains()
                                    }
                                })
                            }
                        }
                    }
                    Text(
                        "站名表内置 ${stations?.size ?: 0} 个 12306 车站，可输入中文、拼音或简拼；查询需联网。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (loading) item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) }
            error?.let { msg ->
                item {
                    LifeCard {
                        Text("查询失败", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                        Text("$msg。12306 可能临时限流、维护或调整接口；已自动尝试备用查询通道，稍后可重试。", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = { queryTrains() }, enabled = !loading) { Text("重试") }
                    }
                }
            }

            if (resultTitle.isNotBlank()) {
                item {
                    LifeCard {
                        Text(resultTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (raw != null) {
                                (if (shownTrains.size == trains.size) "${trains.size} 趟车次" else "显示 ${shownTrains.size} / 共 ${trains.size} 趟") +
                                    " · " + (if (savedAt > 0L) "查询于 ${LifeWeb.formatTime(savedAt)}（${LifeWeb.formatAgo(savedAt)}）" else "本地结果")
                            } else "暂无结果",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (trains.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LifeChip(text = "只看有票", selected = onlyAvailable, onClick = { onlyAvailable = !onlyAvailable })
                                listOf("全部", "高铁动车", "普速").forEach { type ->
                                    LifeChip(text = type, selected = trainType == type, onClick = { trainType = type })
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("排序", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                                listOf("发车时间", "历时最短").forEach { mode ->
                                    LifeChip(text = mode, selected = sortMode == mode, onClick = { sortMode = mode })
                                }
                            }
                            OutlinedButton(onClick = {
                                val text = buildString {
                                    appendLine("【12306 余票】$resultTitle（${shownTrains.size} 趟）")
                                    shownTrains.forEach { t ->
                                        val seat = t.seats.joinToString(" ") { "${it.label}${it.value}" }.ifBlank { "暂无席位" }
                                        appendLine("${t.code} ${t.start}-${t.arrive} 历时${t.duration} ${t.fromName}→${t.toName} $seat")
                                    }
                                }
                                clipboard.setText(AnnotatedString(text.trim()))
                                Toast.makeText(context, "余票结果已复制", Toast.LENGTH_SHORT).show()
                            }) { Text("复制当前列表") }
                        }
                    }
                }
                if (trains.isEmpty() && raw != null && !loading) {
                    item { LifeCard { Text("该日期与区间未查询到车次，或暂无席别信息。", style = MaterialTheme.typography.bodySmall) } }
                } else if (trains.isNotEmpty() && shownTrains.isEmpty() && !loading) {
                    item { LifeCard { Text("当前筛选条件下没有匹配车次，可切换「全部」或关闭「只看有票」。", style = MaterialTheme.typography.bodySmall) } }
                }
                itemsIndexed(shownTrains) { _, train ->
                    TrainCard(train)
                }
            } else if (!loading && raw == null && error == null) {
                item {
                    LifeCard {
                        Text("输入出发站、到达站并选择日期后点击“查询余票”。结果仅作出行参考，以 12306 官方实时余票与购票页面为准。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            item {
                LifeCard {
                    Text(
                        "数据来源：站名表来自 12306 官方 station_name.js（${stations?.size ?: 3423} 站，离线内置）；余票来自 12306 官方公开查询接口，需联网；接口异常时自动尝试备用查询通道并保留上次结果。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
}

@Composable
internal fun StationInput(
    label: String,
    query: String,
    selectedCode: String,
    stations: List<RailwayStation>,
    onQueryChange: (String) -> Unit,
    onPick: (RailwayStation) -> Unit,
) {
    MochiTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = label,
        singleLine = true,
    )
    if (selectedCode.isBlank() && query.isNotBlank() && stations.isNotEmpty()) {
        val matches = remember(query, stations) {
            stations.filter { stationMatches(it, query) }.distinctBy { it.name }.take(8)
        }
        if (matches.isNotEmpty()) {
            Text("点击确认站名：", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                matches.forEach { st ->
                    LifeChip(text = st.name, selected = false, onClick = { onPick(st) })
                }
            }
        }
    } else if (selectedCode.isNotBlank()) {
        Text(
            "已选：${query.removeSuffix("站")}站 · 电报码 $selectedCode",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun TrainCard(train: TrainRow) {
    LifeCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(train.start, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${train.code} · ${trainTypeLabel(train.code)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                Text("历时 ${train.duration}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(train.arrive, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${train.fromName} → ${train.toName}",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                if (train.canBuy) "可预订" else "暂不可订",
                style = MaterialTheme.typography.labelSmall,
                color = if (train.canBuy) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (train.seats.isEmpty()) {
            Text("暂无席位余票信息", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                train.seats.forEach { seat ->
                    val hasSeat = seat.value != "无" && seat.value != "0"
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (hasSeat) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                    ) {
                        Text(
                            "${seat.label} ${seat.value}",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hasSeat) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}