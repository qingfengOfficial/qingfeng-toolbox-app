package com.toolbox.allinone.life

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import java.io.IOException
import java.net.URLEncoder
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import ui.feice.mochi.basic.MochiTextField

@Composable
internal fun OilTabBar(selected: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf("今日", "走势", "原油", "油费").forEach { tab ->
            LifeChip(text = tab, selected = selected == tab, onClick = { onSelect(tab) })
        }
    }
}

internal data class OilHistoryPoint(
    val date: String,
    val v92: Double?,
    val v95: Double?,
    val v0: Double?,
    val v89: Double?,
    val z92: Double?,
    val z95: Double?,
    val z0: Double?,
    val z89: Double?,
)

internal data class NationalAdjustment(
    val date: String,
    val gasoline: Double?,
    val diesel: Double?,
    val gasolineDelta: Double?,
    val dieselDelta: Double?,
)

internal data class ProvinceOilPrice(
    val province: String,
    val v92: Double?,
    val v95: Double?,
    val v0: Double?,
    val v89: Double?,
    val z92: Double?,
    val z95: Double?,
    val z0: Double?,
    val z89: Double?,
)

internal data class MarketQuote(
    val label: String,
    val code: String,
    val price: Double,
    val prev: Double?,
    val high: Double?,
    val low: Double?,
    val time: String,
    val date: String,
    val unit: String,
)

private object OilExtraApi {
    private const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36"
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun get(url: String, referer: String = "https://data.eastmoney.com/"): String {
        val req = Request.Builder().url(url).header("User-Agent", UA).header("Referer", referer)
            .header("Accept-Language", "zh-CN,zh;q=0.9").get().build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            return body
        }
    }

    private fun datacenterUrl(report: String, filter: String?, pageSize: Int): String {
        val sb = StringBuilder("https://datacenter-web.eastmoney.com/api/data/v1/get?")
        sb.append("pageSize=").append(pageSize)
        sb.append("&sortTypes=-1&sortColumns=DIM_DATE&pageNumber=1")
        sb.append("&reportName=").append(report)
        sb.append("&columns=ALL&source=WEB&client=WEB")
        if (!filter.isNullOrBlank()) sb.append("&filter=").append(URLEncoder.encode(filter, "UTF-8"))
        return sb.toString()
    }

    suspend fun historyRaw(province: String): String = withContext(Dispatchers.IO) {
        val raw = get(datacenterUrl("RPTA_WEB_YJ_JH", "(CITYNAME=\"$province\")", 80))
        val root = JSONObject(raw)
        if (!root.optBoolean("success", false)) throw IOException(root.optString("message").ifBlank { "数据源未返回该省历史油价" })
        raw
    }

    suspend fun nationalAdjustRaw(): String = withContext(Dispatchers.IO) {
        val raw = get(datacenterUrl("RPTA_WEB_YJ_BD", null, 20))
        val root = JSONObject(raw)
        if (!root.optBoolean("success", false)) throw IOException(root.optString("message").ifBlank { "未获取到调价历史" })
        raw
    }

    suspend fun nationalRankRaw(): String = withContext(Dispatchers.IO) {
        val raw = get(datacenterUrl("RPTA_WEB_YJ_JH", null, 120))
        val root = JSONObject(raw)
        if (!root.optBoolean("success", false)) throw IOException(root.optString("message").ifBlank { "未获取到全国油价排行" })
        raw
    }

    suspend fun marketRaw(): String = withContext(Dispatchers.IO) {
        val codes = "hf_OIL,hf_CL,hf_NG,hf_HO,nf_SC0,nf_FU0,nf_LU0"
        get("https://hq.sinajs.cn/list=$codes", referer = "https://finance.sina.com.cn/")
    }
}

private fun jDouble(o: JSONObject, key: String): Double? =
    o.optDouble(key, Double.NaN).takeUnless { it.isNaN() || it.isInfinite() }

private fun parseHistory(raw: String): List<OilHistoryPoint> {
    val arr = JSONObject(raw).optJSONObject("result")?.optJSONArray("data") ?: return emptyList()
    val out = ArrayList<OilHistoryPoint>(arr.length())
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val date = o.optString("DIM_DATE").take(10)
        if (date.length < 10) continue
        out += OilHistoryPoint(
            date = date,
            v92 = jDouble(o, "V92"), v95 = jDouble(o, "V95"), v0 = jDouble(o, "V0"), v89 = jDouble(o, "V89"),
            z92 = jDouble(o, "ZDE92"), z95 = jDouble(o, "ZDE95"), z0 = jDouble(o, "ZDE0"), z89 = jDouble(o, "ZDE89"),
        )
    }
    return out.distinctBy { it.date }.sortedBy { it.date }
}

private fun parseNationalAdjust(raw: String): List<NationalAdjustment> {
    val arr = JSONObject(raw).optJSONObject("result")?.optJSONArray("data") ?: return emptyList()
    val out = ArrayList<NationalAdjustment>(arr.length())
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val date = o.optString("DIM_DATE").take(10)
        if (date.length < 10) continue
        out += NationalAdjustment(
            date = date,
            gasoline = jDouble(o, "VALUE"),
            diesel = jDouble(o, "CY_JG"),
            gasolineDelta = jDouble(o, "QY_FD"),
            dieselDelta = jDouble(o, "CY_FD"),
        )
    }
    return out.sortedByDescending { it.date }
}

private fun parseNationalRank(raw: String): List<ProvinceOilPrice> {
    val arr = JSONObject(raw).optJSONObject("result")?.optJSONArray("data") ?: return emptyList()
    val rows = ArrayList<Pair<String, JSONObject>>()
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val date = o.optString("DIM_DATE").take(10)
        if (date.length < 10) continue
        rows += date to o
    }
    val latest = rows.maxOfOrNull { it.first } ?: return emptyList()
    return rows.filter { it.first == latest }.mapNotNull { (_, o) ->
        val province = o.optString("CITYNAME").trim()
        if (province.isBlank()) return@mapNotNull null
        ProvinceOilPrice(
            province = province,
            v92 = jDouble(o, "V92"), v95 = jDouble(o, "V95"), v0 = jDouble(o, "V0"), v89 = jDouble(o, "V89"),
            z92 = jDouble(o, "ZDE92"), z95 = jDouble(o, "ZDE95"), z0 = jDouble(o, "ZDE0"), z89 = jDouble(o, "ZDE89"),
        )
    }.distinctBy { it.province }
}

private val marketMeta = mapOf(
    "hf_OIL" to ("布伦特原油" to "美元/桶"),
    "hf_CL" to ("WTI 原油" to "美元/桶"),
    "hf_NG" to ("美国天然气" to "美元/百万英热"),
    "hf_HO" to ("美燃油" to "美元/加仑"),
    "nf_SC0" to ("上海原油连续" to "元/桶"),
    "nf_FU0" to ("燃料油连续" to "元/吨"),
    "nf_LU0" to ("低硫燃料油连续" to "元/吨"),
)

private fun parseMarket(raw: String): List<MarketQuote> {
    val out = ArrayList<MarketQuote>()
    val dateRegex = Regex("\\d{4}-\\d{2}-\\d{2}")
    raw.lineSequence().forEach { line ->
        val m = Regex("hq_str_([A-Za-z0-9_]+)=\"([^\"]*)\"").find(line) ?: return@forEach
        val code = m.groupValues[1]
        val body = m.groupValues[2]
        val meta = marketMeta[code] ?: return@forEach
        if (body.isBlank()) return@forEach
        val f = body.split(",")
        val isGlobal = code.startsWith("hf_")
        val price = if (isGlobal) f.getOrNull(0)?.toDoubleOrNull()
        else f.getOrNull(8)?.toDoubleOrNull() ?: f.getOrNull(6)?.toDoubleOrNull()
        if (price == null || price <= 0.0) return@forEach
        val prev = if (isGlobal) {
            f.getOrNull(7)?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: f.getOrNull(8)?.toDoubleOrNull()
        } else {
            f.getOrNull(10)?.toDoubleOrNull()?.takeIf { it > 0.0 }
        }
        val high = if (isGlobal) f.getOrNull(4)?.toDoubleOrNull() else f.getOrNull(3)?.toDoubleOrNull()
        val low = if (isGlobal) f.getOrNull(5)?.toDoubleOrNull() else f.getOrNull(4)?.toDoubleOrNull()
        val time = f.getOrNull(if (isGlobal) 6 else 1).orEmpty()
        val date = f.firstOrNull { dateRegex.matches(it) }.orEmpty()
        out += MarketQuote(
            label = meta.first,
            code = code,
            price = price,
            prev = prev?.takeIf { it > 0.0 },
            high = high?.takeIf { it > 0.0 },
            low = low?.takeIf { it > 0.0 },
            time = time,
            date = date,
            unit = meta.second,
        )
    }
    return out
}

private fun fmt2(v: Double?): String = if (v == null) "--" else String.format(Locale.CHINA, "%.2f", v)

private fun signed(v: Double?): String = when {
    v == null -> "--"
    v > 0 -> String.format(Locale.CHINA, "+%.2f", v)
    else -> String.format(Locale.CHINA, "%.2f", v)
}

private fun fmtDateCn(date: String): String {
    val p = date.split("-")
    return if (p.size == 3) "${p[1].toIntOrNull() ?: p[1]}月${p[2].toIntOrNull() ?: p[2]}日" else date
}

private fun oilGradeValue(p: OilHistoryPoint, grade: String): Double? = when (grade) {
    "95#" -> p.v95
    "0#" -> p.v0
    "89#" -> p.v89
    else -> p.v92
}
private fun oilGradeDelta(p: OilHistoryPoint, grade: String): Double? = when (grade) {
    "95#" -> p.z95
    "0#" -> p.z0
    "89#" -> p.z89
    else -> p.z92
}
private fun provinceGrade(p: ProvinceOilPrice, grade: String): Double? = when (grade) {
    "95#" -> p.v95
    "0#" -> p.v0
    "89#" -> p.v89
    else -> p.v92
}
private fun provinceDelta(p: ProvinceOilPrice, grade: String): Double? = when (grade) {
    "95#" -> p.z95
    "0#" -> p.z0
    "89#" -> p.z89
    else -> p.z92
}

@Composable
internal fun ColumnScope.OilTrendTab() {
    val context = LocalContext.current
    val prefs = remember { lifePrefs(context) }
    val scope = rememberCoroutineScope()

    var mode by remember { mutableStateOf(prefs.getString("oil_trend_mode", "本省").orEmpty().ifBlank { "本省" }) }
    var province by remember { mutableStateOf(prefs.getString("oil_selected_region", "北京").orEmpty().ifBlank { "北京" }) }
    var grade by remember { mutableStateOf(prefs.getString("oil_trend_grade", "92#").orEmpty().ifBlank { "92#" }) }
    var range by remember { mutableStateOf(prefs.getString("oil_trend_range", "全部").orEmpty().ifBlank { "全部" }) }
    var history by remember { mutableStateOf<List<OilHistoryPoint>>(emptyList()) }
    var adjustments by remember { mutableStateOf<List<NationalAdjustment>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var savedAt by remember { mutableLongStateOf(0L) }
    var fromCache by remember { mutableStateOf(false) }

    val requestId = remember { intArrayOf(0) }

    fun load(force: Boolean) {
        val targetMode = mode
        val targetProvince = province
        val myReq = requestId[0] + 1
        requestId[0] = myReq
        loading = true
        error = null
        fromCache = false
        scope.launch {
            try {
                if (targetMode == "本省") {
                    val key = "oil_hist_$targetProvince"
                    try {
                        val raw = OilExtraApi.historyRaw(targetProvince)
                        val parsed = withContext(Dispatchers.Default) { parseHistory(raw) }
                        if (myReq != requestId[0]) return@launch
                        val now = System.currentTimeMillis()
                        LifeWeb.cachePut(prefs, key, raw, now)
                        history = parsed
                        savedAt = now
                    } catch (t: Throwable) {
                        val cached = LifeWeb.cacheGet(prefs, key)
                        val parsed = cached?.let { runCatching { parseHistory(it) }.getOrNull() }
                        if (!parsed.isNullOrEmpty()) {
                            if (myReq != requestId[0]) return@launch
                            history = parsed
                            savedAt = LifeWeb.cacheSavedAt(prefs, key)
                            fromCache = true
                            error = LifeWeb.errorText(t)
                        } else throw t
                    }
                } else {
                    val key = "oil_national_adjust"
                    try {
                        val raw = OilExtraApi.nationalAdjustRaw()
                        val parsed = withContext(Dispatchers.Default) { parseNationalAdjust(raw) }
                        if (myReq != requestId[0]) return@launch
                        val now = System.currentTimeMillis()
                        LifeWeb.cachePut(prefs, key, raw, now)
                        adjustments = parsed
                        savedAt = now
                    } catch (t: Throwable) {
                        val cached = LifeWeb.cacheGet(prefs, key)
                        val parsed = cached?.let { runCatching { parseNationalAdjust(it) }.getOrNull() }
                        if (!parsed.isNullOrEmpty()) {
                            if (myReq != requestId[0]) return@launch
                            adjustments = parsed
                            savedAt = LifeWeb.cacheSavedAt(prefs, key)
                            fromCache = true
                            error = LifeWeb.errorText(t)
                        } else throw t
                    }
                }
            } catch (t: Throwable) {
                if (myReq == requestId[0] && error == null) error = LifeWeb.errorText(t)
            } finally {
                if (myReq == requestId[0]) loading = false
            }
        }
    }

    LaunchedEffect(mode, province) {
        if (mode == "本省") {
            val cached = LifeWeb.cacheGet(prefs, "oil_hist_$province")
            val parsed = cached?.let { runCatching { parseHistory(it) }.getOrNull() }
            if (!parsed.isNullOrEmpty()) {
                history = parsed
                savedAt = LifeWeb.cacheSavedAt(prefs, "oil_hist_$province")
            }
            if (parsed.isNullOrEmpty() || System.currentTimeMillis() - savedAt > 10 * 60_000L) load(force = false)
        } else {
            val cached = LifeWeb.cacheGet(prefs, "oil_national_adjust")
            val parsed = cached?.let { runCatching { parseNationalAdjust(it) }.getOrNull() }
            if (!parsed.isNullOrEmpty()) {
                adjustments = parsed
                savedAt = LifeWeb.cacheSavedAt(prefs, "oil_national_adjust")
            }
            if (parsed.isNullOrEmpty() || System.currentTimeMillis() - savedAt > 10 * 60_000L) load(force = false)
        }
    }

    val filteredHistory = remember(history, range) {
        val sorted = history.sortedBy { it.date }
        when (range) {
            "近6次" -> sorted.takeLast(6)
            "近1年" -> sorted.filter { it.date >= LocalDate.now().minusYears(1).toString() }.ifEmpty { sorted.takeLast(12) }
            else -> sorted
        }
    }
    val points = remember(filteredHistory, grade) {
        filteredHistory.mapNotNull { p -> oilGradeValue(p, grade)?.let { p.date to it } }
    }

    LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            LifeCard {
                Text("油价走势", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("本省", "全国").forEach { m ->
                        LifeChip(text = if (m == "本省") "本省历次调价" else "全国调价窗口", selected = mode == m, onClick = {
                            mode = m
                            prefs.edit().putString("oil_trend_mode", m).apply()
                            error = null
                        })
                    }
                }
                if (mode == "本省") {
                    Text("选择省份（${oilRegions.size} 个）", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        oilRegions.forEach { r ->
                            LifeChip(text = r, selected = province == r, onClick = {
                                province = r
                                prefs.edit().putString("oil_selected_region", r).apply()
                                error = null
                            })
                        }
                    }
                    Text("油品", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("92#", "95#", "0#", "89#").forEach { g ->
                            LifeChip(text = g, selected = grade == g, onClick = {
                                grade = g
                                prefs.edit().putString("oil_trend_grade", g).apply()
                            })
                        }
                    }
                    Text("时间范围", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("近6次", "近1年", "全部").forEach { r ->
                            LifeChip(text = r, selected = range == r, onClick = {
                                range = r
                                prefs.edit().putString("oil_trend_range", r).apply()
                            })
                        }
                    }
                }
                Button(onClick = { load(force = true) }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                    Text(if (loading) "加载中…" else if (mode == "本省") "刷新 $province 历史油价" else "刷新全国调价历史")
                }
                Text(
                    if (savedAt > 0L) "更新于 ${LifeWeb.formatTime(savedAt)}（${LifeWeb.formatAgo(savedAt)}）" + if (fromCache) " · 当前为本地缓存" else ""
                    else "数据来自东方财富数据中心公开接口，按调价日汇总。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (loading) item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) }
        error?.let { msg ->
            item {
                LifeCard {
                    Text(if (fromCache) "刷新失败，已显示上次缓存" else "加载失败", color = if (fromCache) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    Text(msg, style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = { load(force = true) }, enabled = !loading) { Text("重试") }
                }
            }
        }

        if (mode == "本省") {
            if (points.isNotEmpty()) {
                val first = points.first().second
                val last = points.last().second
                val highPt = points.maxByOrNull { it.second }
                val lowPt = points.minByOrNull { it.second }
                val high = highPt?.second ?: last
                val low = lowPt?.second ?: last
                val avg = points.map { it.second }.average()
                val diff = last - first
                val upCount = filteredHistory.count { (oilGradeDelta(it, grade) ?: 0.0) > 0 }
                val downCount = filteredHistory.count { (oilGradeDelta(it, grade) ?: 0.0) < 0 }
                val flatCount = filteredHistory.size - upCount - downCount
                val rangeLabel = if (range == "全部") "全部记录" else range
                item {
                    LifeCard {
                        Text("$province · $grade · ${points.first().first} 至 ${points.last().first}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("区间：$rangeLabel · ${filteredHistory.size} 次调价记录", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("最新价", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(fmt2(last), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("区间涨跌", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(signed(diff), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("区间均价", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(fmt2(avg), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        OilLineChart(points = points.map { it.second })
                        Text(
                            "最高 ${fmt2(high)}（${fmtDateCn(highPt?.first ?: points.last().first)}）· 最低 ${fmt2(low)}（${fmtDateCn(lowPt?.first ?: points.last().first)}）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "区间内上调 $upCount 次 · 下调 $downCount 次 · 持平 $flatCount 次",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                item {
                    LifeCard {
                        Text("历次调价", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        filteredHistory.sortedByDescending { it.date }.take(20).forEach { p ->
                            val valNow = oilGradeValue(p, grade)
                            val d = oilGradeDelta(p, grade)
                            if (valNow != null) {
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(fmtDateCn(p.date), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                    Text(fmt2(valNow) + " 元/升", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "  " + (if (d == null) "--" else if (d > 0) "↑${fmt2(d)}" else if (d < 0) "↓${fmt2(-d)}" else "持平"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (d != null && d > 0) MaterialTheme.colorScheme.error else if (d != null && d < 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (!loading) {
                item { LifeCard { Text("暂无 $province 的 $grade 历史油价数据，可切换其他油品或稍后重试。", style = MaterialTheme.typography.bodySmall) } }
            }
        } else {
            if (adjustments.isNotEmpty()) {
                item {
                    LifeCard {
                        Text("全国成品油调价历史", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text("汽油/柴油每吨调整幅度，负数为下调、正数为上调。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        adjustments.take(16).forEach { a ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(fmtDateCn(a.date), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                Column(horizontalAlignment = Alignment.End) {
                                    Row {
                                        Text("汽油 ${a.gasoline?.toInt() ?: "--"} 元/吨 ", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            (if ((a.gasolineDelta ?: 0.0) >= 0) "↑" else "↓") + "${kotlin.math.abs(a.gasolineDelta ?: 0.0).toInt()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if ((a.gasolineDelta ?: 0.0) > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    Row {
                                        Text("柴油 ${a.diesel?.toInt() ?: "--"} 元/吨 ", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            (if ((a.dieselDelta ?: 0.0) >= 0) "↑" else "↓") + "${kotlin.math.abs(a.dieselDelta ?: 0.0).toInt()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if ((a.dieselDelta ?: 0.0) > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (!loading) {
                item { LifeCard { Text("暂无全国调价历史数据。", style = MaterialTheme.typography.bodySmall) } }
            }
        }

        item {
            LifeCard {
                Text(
                    "数据来源：东方财富数据中心公开接口（RPTA_WEB_YJ_JH / RPTA_WEB_YJ_BD）· 仅展示历史与最新已公布数据，不预测未公布的调价幅度。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun OilLineChart(points: List<Double>) {
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val fillColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    Canvas(modifier = Modifier.fillMaxWidth().height(150.dp).padding(vertical = 6.dp)) {
        if (points.size < 2) {
            drawLine(gridColor, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), strokeWidth = 1.5f)
            return@Canvas
        }
        val minV = points.minOrNull() ?: 0.0
        val maxV = points.maxOrNull() ?: 1.0
        val span = (maxV - minV).takeIf { it > 1e-6 } ?: 1.0
        val pad = 10f
        val w = size.width - pad * 2
        val h = size.height - pad * 2
        // 三条水平参考线
        listOf(0f, 0.5f, 1f).forEach { frac ->
            val y = pad + h * frac
            drawLine(gridColor, Offset(pad, y), Offset(size.width - pad, y), strokeWidth = 1f)
        }
        fun xy(index: Int): Offset {
            val x = pad + w * index / (points.size - 1).toFloat()
            val y = pad + h * (1f - ((points[index] - minV) / span).toFloat())
            return Offset(x, y)
        }
        val path = Path()
        val fill = Path()
        val first = xy(0)
        val lastPoint = xy(points.lastIndex)
        path.moveTo(first.x, first.y)
        fill.moveTo(first.x, size.height - pad)
        fill.lineTo(first.x, first.y)
        for (i in 1 until points.size) {
            val p = xy(i)
            path.lineTo(p.x, p.y)
            fill.lineTo(p.x, p.y)
        }
        fill.lineTo(lastPoint.x, size.height - pad)
        fill.close()
        drawPath(fill, fillColor)
        drawPath(path, lineColor, style = Stroke(width = 2.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // 最新点高亮
        drawCircle(lineColor, radius = 4.5f, center = lastPoint)
        drawCircle(fillColor, radius = 8f, center = lastPoint)
    }
}

@Composable
internal fun NationalOilRankCard(selectedRegion: String) {
    val context = LocalContext.current
    val prefs = remember { lifePrefs(context) }
    val scope = rememberCoroutineScope()
    var grade by remember { mutableStateOf(prefs.getString("oil_rank_grade", "92#").orEmpty().ifBlank { "92#" }) }
    var rows by remember { mutableStateOf<List<ProvinceOilPrice>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf(false) }
    var loadedOnce by remember { mutableStateOf(false) }

    fun load() {
        if (loading) return
        loading = true
        error = null
        scope.launch {
            val key = "oil_national_rank"
            try {
                val raw = OilExtraApi.nationalRankRaw()
                val now = System.currentTimeMillis()
                LifeWeb.cachePut(prefs, key, raw, now)
                rows = withContext(Dispatchers.Default) { parseNationalRank(raw) }
            } catch (t: Throwable) {
                val cached = LifeWeb.cacheGet(prefs, key)
                val parsed = cached?.let { runCatching { parseNationalRank(it) }.getOrNull() }
                if (!parsed.isNullOrEmpty()) {
                    rows = parsed
                    error = LifeWeb.errorText(t)
                } else {
                    error = LifeWeb.errorText(t)
                }
            } finally {
                loading = false
                loadedOnce = true
            }
        }
    }

    LaunchedEffect(Unit) {
        val cached = LifeWeb.cacheGet(prefs, "oil_national_rank")
        val parsed = cached?.let { runCatching { parseNationalRank(it) }.getOrNull() }
        if (!parsed.isNullOrEmpty()) {
            rows = parsed
            loadedOnce = true
        }
        load()
    }

    LifeCard {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("全国油价排行", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            if (loadedOnce && rows.isNotEmpty()) {
                Text(if (loading) "刷新中…" else "已更新", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val ranked = remember(rows, grade) {
            rows.mapNotNull { p -> provinceGrade(p, grade)?.let { p to it } }.sortedBy { it.second }
        }
        if (rows.isNotEmpty()) {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("92#", "95#", "0#", "89#").forEach { g ->
                    LifeChip(text = g, selected = grade == g, onClick = {
                        grade = g
                        prefs.edit().putString("oil_rank_grade", g).apply()
                    })
                }
            }
            val mine = ranked.firstOrNull { it.first.province == selectedRegion }
            if (mine != null) {
                val avg = ranked.map { it.second }.average()
                val rank = ranked.indexOfFirst { it.first.province == selectedRegion } + 1
                val diff = mine.second - avg
                Text(
                    "$selectedRegion $grade ${fmt2(mine.second)} 元/升 · 全国第 $rank 低（共 ${ranked.size} 省）",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "全国均价 ${fmt2(avg)} 元/升 · 本地较均价 ${if (diff >= 0) "高" else "低"} ${fmt2(kotlin.math.abs(diff))} 元/升",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val lastDelta = provinceDelta(mine.first, grade)
                if (lastDelta != null) {
                    Text(
                        "本地上次调价：$grade " + (if (lastDelta > 0) "↑${fmt2(lastDelta)}" else if (lastDelta < 0) "↓${fmt2(-lastDelta)}" else "持平") + " 元/升",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (lastDelta > 0) MaterialTheme.colorScheme.error else if (lastDelta < 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                "最低：${ranked.take(3).joinToString("、") { "${it.first.province} ${fmt2(it.second)}" }}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "最高：${ranked.takeLast(3).reversed().joinToString("、") { "${it.first.province} ${fmt2(it.second)}" }}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (expanded) {
                ranked.forEachIndexed { idx, (p, v) ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${idx + 1}", modifier = Modifier.padding(end = 10.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(p.province, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = if (p.province == selectedRegion) FontWeight.SemiBold else FontWeight.Normal)
                        Text("${fmt2(v)} 元/升", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            OutlinedButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                Text(if (expanded) "收起全国排行" else "展开全国 ${ranked.size} 省排行")
            }
            OutlinedButton(onClick = { load() }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                Text(if (loading) "刷新中…" else "刷新全国排行")
            }
        }
        if (loading && rows.isEmpty()) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        error?.let { msg ->
            Text("排行加载失败：$msg", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = { load() }, enabled = !loading) { Text("重试加载全国排行") }
        }
        if (!loading && loadedOnce && rows.isEmpty() && error == null) {
            Text("暂无全国排行数据。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun ColumnScope.OilMarketTab() {
    val context = LocalContext.current
    val prefs = remember { lifePrefs(context) }
    val scope = rememberCoroutineScope()
    val cacheKey = "oil_market_quotes"
    var quotes by remember {
        mutableStateOf(LifeWeb.cacheGet(prefs, cacheKey)?.let { runCatching { parseMarket(it) }.getOrDefault(emptyList()) } ?: emptyList())
    }
    var savedAt by remember { mutableLongStateOf(LifeWeb.cacheSavedAt(prefs, cacheKey)) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var fromCache by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf(prefs.getString("oil_market_sort", "默认").orEmpty().ifBlank { "默认" }) }

    fun load(force: Boolean) {
        if (loading) return
        loading = true
        error = null
        fromCache = false
        scope.launch {
            try {
                val raw = OilExtraApi.marketRaw()
                val parsed = withContext(Dispatchers.Default) { parseMarket(raw) }
                if (parsed.isEmpty()) throw IOException("行情接口暂未返回有效报价")
                val now = System.currentTimeMillis()
                LifeWeb.cachePut(prefs, cacheKey, raw, now)
                quotes = parsed
                savedAt = now
            } catch (t: Throwable) {
                val cached = LifeWeb.cacheGet(prefs, cacheKey)
                val parsed = cached?.let { runCatching { parseMarket(it) }.getOrNull() }
                if (!parsed.isNullOrEmpty()) {
                    quotes = parsed
                    savedAt = LifeWeb.cacheSavedAt(prefs, cacheKey)
                    fromCache = true
                    error = LifeWeb.errorText(t)
                } else {
                    error = LifeWeb.errorText(t)
                }
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        if (quotes.isEmpty() || System.currentTimeMillis() - savedAt > 60_000L) load(force = false)
    }

    LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            LifeCard {
                Text("原油与能源行情", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(
                    "覆盖布伦特、WTI、美国天然气、美燃油及国内上海原油、燃料油、低硫燃料油连续合约；行情有延迟，仅供参考。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (quotes.isNotEmpty()) {
                    val upCount = quotes.count { q -> q.prev?.let { q.price > it } == true }
                    val downCount = quotes.count { q -> q.prev?.let { q.price < it } == true }
                    val flatCount = quotes.size - upCount - downCount
                    Text(
                        "行情速览：上涨 $upCount · 下跌 $downCount · 平盘 $flatCount（红涨绿跌）",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("默认", "涨幅榜").forEach { m ->
                            LifeChip(text = if (m == "涨幅榜") "按涨幅排序" else "默认排序", selected = sortMode == m, onClick = {
                                sortMode = m
                                prefs.edit().putString("oil_market_sort", m).apply()
                            })
                        }
                    }
                }
                Button(onClick = { load(force = true) }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                    Text(if (loading) "刷新中…" else "刷新国际原油与能源行情")
                }
                Text(
                    if (savedAt > 0L) "行情时间约 ${LifeWeb.formatTime(savedAt)}（${LifeWeb.formatAgo(savedAt)}）" + if (fromCache) " · 当前为本地缓存" else ""
                    else "数据来源：新浪财经公开行情接口",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (loading) item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) }
        error?.let { msg ->
            item {
                LifeCard {
                    Text(if (fromCache) "刷新失败，已显示上次缓存" else "行情加载失败", color = if (fromCache) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    Text(msg, style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = { load(force = true) }, enabled = !loading) { Text("重试") }
                }
            }
        }
        if (quotes.isNotEmpty()) {
            val displayQuotes = if (sortMode == "涨幅榜") {
                quotes.sortedByDescending { q -> q.prev?.takeIf { it > 0.0 }?.let { (q.price - it) / it } ?: Double.NEGATIVE_INFINITY }
            } else quotes
            items(displayQuotes, key = { it.code }) { q ->
                val pct = q.prev?.takeIf { it > 0.0 }?.let { (q.price - it) / it * 100.0 }
                val up = pct != null && pct > 0.0
                LifeCard {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(q.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("${q.date} ${q.time}".trim(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                fmt2(q.price) + " " + q.unit,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            if (pct != null) {
                                Text(
                                    (if (pct >= 0) "+" else "") + String.format(Locale.CHINA, "%.2f%%", pct),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (up) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("昨收 ${fmt2(q.prev)} · 最高 ${fmt2(q.high)} · 最低 ${fmt2(q.low)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else if (!loading && error == null) {
            item { LifeCard { Text("点击上方按钮刷新行情。", style = MaterialTheme.typography.bodySmall) } }
        }
        item {
            LifeCard {
                Text(
                    "数据来源：新浪财经公开行情接口（hq.sinajs.cn）· 需联网 · 海外期货以美元计价，国内连续合约以人民币计价，仅供学习与出行参考，不构成投资建议。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun cachedFuelPrice(context: android.content.Context, grade: String): Double? {
    val prefs = lifePrefs(context)
    val region = prefs.getString("oil_selected_region", "北京") ?: "北京"
    val raw = LifeWeb.cacheGet(prefs, oilCacheKey(region)) ?: return null
    val items = (LifeWeb.dataFromRaw(raw) as? JSONObject)?.optJSONArray("items") ?: return null
    val needle = when (grade) {
        "95#" -> "95"
        "0#" -> "0#"
        else -> "92"
    }
    for (i in 0 until items.length()) {
        val o = items.optJSONObject(i) ?: continue
        val name = o.optString("name")
        if (name.contains(needle)) {
            val p = o.optDouble("price", Double.NaN)
            if (!p.isNaN() && p > 0.0) return p
        }
    }
    return null
}

@Composable
internal fun ColumnScope.OilCostTab() {
    val context = LocalContext.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val prefs = remember { lifePrefs(context) }
    val region = remember { prefs.getString("oil_selected_region", "北京") ?: "北京" }

    var distance by remember { mutableStateOf(prefs.getString("oil_cost_distance", "100").orEmpty().ifBlank { "100" }) }
    var consumption by remember { mutableStateOf(prefs.getString("oil_cost_consumption", "8.0").orEmpty().ifBlank { "8.0" }) }
    var price by remember { mutableStateOf(prefs.getString("oil_cost_price", "").orEmpty()) }
    var monthlyKm by remember { mutableStateOf(prefs.getString("oil_cost_monthly_km", "1000").orEmpty().ifBlank { "1000" }) }
    var grade by remember { mutableStateOf(prefs.getString("oil_cost_grade", "92#").orEmpty().ifBlank { "92#" }) }
    var liters by remember { mutableStateOf(prefs.getString("oil_cost_liters", "40").orEmpty().ifBlank { "40" }) }
    var actualKm by remember { mutableStateOf(prefs.getString("oil_cost_actual_km", "500").orEmpty().ifBlank { "500" }) }
    var roundTrip by remember { mutableStateOf(prefs.getBoolean("oil_cost_round_trip", false)) }
    var tip by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (price.isBlank()) cachedFuelPrice(context, "92#")?.let { price = String.format(Locale.CHINA, "%.2f", it) }
    }
    LaunchedEffect(distance, consumption, price, monthlyKm, liters, actualKm, roundTrip, grade) {
        prefs.edit()
            .putString("oil_cost_distance", distance)
            .putString("oil_cost_consumption", consumption)
            .putString("oil_cost_price", price)
            .putString("oil_cost_monthly_km", monthlyKm)
            .putString("oil_cost_liters", liters)
            .putString("oil_cost_actual_km", actualKm)
            .putString("oil_cost_grade", grade)
            .putBoolean("oil_cost_round_trip", roundTrip)
            .apply()
    }

    fun fillPrice(g: String) {
        grade = g
        val p = cachedFuelPrice(context, g)
        if (p != null) {
            price = String.format(Locale.CHINA, "%.2f", p)
            tip = "已带入 $region 的 $g 油价 ${String.format(Locale.CHINA, "%.2f", p)} 元/升"
        } else {
            tip = "本机还没有 $region 的今日油价缓存，请先到「今日」视图刷新一次。"
        }
    }

    val dist = distance.toDoubleOrNull()
    val effectiveDist = if (roundTrip && dist != null) dist * 2 else dist
    val cons = consumption.toDoubleOrNull()
    val pr = price.toDoubleOrNull()
    val cost = if (effectiveDist != null && cons != null && pr != null && effectiveDist > 0 && cons > 0 && pr > 0) effectiveDist / 100.0 * cons * pr else null
    val perKm = if (cost != null && effectiveDist != null && effectiveDist > 0) cost / effectiveDist else null
    val monthly = monthlyKm.toDoubleOrNull()?.takeIf { it > 0 }?.let { mk -> perKm?.let { it * mk } }
    val yearly = monthly?.let { it * 12 }
    val actualLiters = liters.toDoubleOrNull()
    val actualDistance = actualKm.toDoubleOrNull()
    val actualCons = if (actualLiters != null && actualDistance != null && actualLiters > 0 && actualDistance > 0) actualLiters / actualDistance * 100.0 else null
    val actualCostPerKm = if (actualCons != null && pr != null && pr > 0) actualCons / 100.0 * pr else null

    LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            LifeCard {
                Text("行程油费估算", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text("先选择油品一键带入 $region 当前油价，再填写里程与油耗即可估算花费；输入会自动保存。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("92#", "95#", "0#").forEach { g ->
                        LifeChip(text = "带入 $g", selected = grade == g, onClick = { fillPrice(g) })
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LifeChip(text = "单程", selected = !roundTrip, onClick = { roundTrip = false })
                    LifeChip(text = "往返（2 倍里程）", selected = roundTrip, onClick = { roundTrip = true })
                }
                tip?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
                MochiTextField(value = distance, onValueChange = { distance = it.filter { c -> c.isDigit() || c == '.' } }, modifier = Modifier.fillMaxWidth(), placeholder = "单程里程（公里）", singleLine = true)
                MochiTextField(value = consumption, onValueChange = { consumption = it.filter { c -> c.isDigit() || c == '.' } }, modifier = Modifier.fillMaxWidth(), placeholder = "百公里油耗（升/100 公里）", singleLine = true)
                MochiTextField(value = price, onValueChange = { price = it.filter { c -> c.isDigit() || c == '.' } }, modifier = Modifier.fillMaxWidth(), placeholder = "油价（元/升）", singleLine = true)
                MochiTextField(value = monthlyKm, onValueChange = { monthlyKm = it.filter { c -> c.isDigit() || c == '.' } }, modifier = Modifier.fillMaxWidth(), placeholder = "每月行驶里程（公里，用于月度估算）", singleLine = true)
                if (cost != null) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (roundTrip) "本次油费（往返 ${effectiveDist?.toInt() ?: 0} 公里）" else "本次油费（单程 ${effectiveDist?.toInt() ?: 0} 公里）", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("¥${fmt2(cost)}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("每公里成本", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("¥${String.format(Locale.CHINA, "%.3f", perKm ?: 0.0)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (monthly != null && yearly != null) {
                        Text("按每月 ${monthlyKm.toDoubleOrNull()?.toInt() ?: 0} 公里估算：月油费 ¥${fmt2(monthly)}，年油费 ¥${fmt2(yearly)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedButton(onClick = {
                        val text = "【油费估算】${if (roundTrip) "往返" else "单程"} ${effectiveDist?.toInt() ?: 0} 公里 · 油耗 ${fmt2(cons)} 升/100公里 · 油价 ${fmt2(pr)} 元/升 · 本次油费 ¥${fmt2(cost)} · 每公里 ¥${String.format(Locale.CHINA, "%.3f", perKm ?: 0.0)}"
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(text))
                        tip = "估算结果已复制"
                    }, modifier = Modifier.fillMaxWidth()) { Text("复制估算结果") }
                } else {
                    Text("请填写大于 0 的里程、油耗和油价。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            LifeCard {
                Text("实际油耗换算", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text("加了多少升油、跑了多少公里 → 实际百公里油耗与每公里油费。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                MochiTextField(value = liters, onValueChange = { liters = it.filter { c -> c.isDigit() || c == '.' } }, modifier = Modifier.fillMaxWidth(), placeholder = "本次加油量（升）", singleLine = true)
                MochiTextField(value = actualKm, onValueChange = { actualKm = it.filter { c -> c.isDigit() || c == '.' } }, modifier = Modifier.fillMaxWidth(), placeholder = "行驶里程（公里）", singleLine = true)
                if (actualCons != null) {
                    LifeKeyValue("实际百公里油耗", String.format(Locale.CHINA, "%.2f 升/100公里", actualCons))
                    if (actualCostPerKm != null) LifeKeyValue("每公里油费", "¥" + String.format(Locale.CHINA, "%.3f", actualCostPerKm))
                } else {
                    Text("填写大于 0 的加油量和行驶里程后自动计算。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            LifeCard {
                Text(
                    "计算结果为估算值，实际油耗受路况、载重、空调与驾驶习惯影响；油价来自本机缓存的今日油价或手动填写。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
