package com.toolbox.allinone.life

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.rememberScrollState
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.net.URLEncoder
import java.util.Locale
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private const val GOLD_CACHE = "gold_price"

private data class MetalRow(
    val name: String,
    val sell: String,
    val today: String,
    val high: String,
    val low: String,
    val unit: String,
    val updated: String,
)

private data class GoldRow(
    val name: String,
    val details: List<Pair<String, String>>,
    val updated: String,
)

private fun metalRows(arr: JSONArray?): List<MetalRow> {
    if (arr == null) return emptyList()
    return List(arr.length()) { i ->
        val o = arr.optJSONObject(i) ?: JSONObject()
        MetalRow(
            name = o.optString("name"),
            sell = o.optString("sell_price").ifBlank { o.optString("price") },
            today = o.optString("today_price"),
            high = o.optString("high_price"),
            low = o.optString("low_price"),
            unit = o.optString("unit"),
            updated = o.optString("updated"),
        )
    }.filter { it.name.isNotBlank() }
}

private fun goldFieldLabel(key: String): String = when (key) {
    "sell_price" -> "卖出"
    "recycle_price", "recycle" -> "回收"
    "buy_price" -> "买入"
    "today_price" -> "今日"
    "high_price" -> "最高"
    "low_price" -> "最低"
    else -> key
}

private fun goldRows(arr: JSONArray?): List<GoldRow> {
    if (arr == null) return emptyList()
    return List(arr.length()) { i ->
        val o = arr.optJSONObject(i) ?: JSONObject()
        val name = o.optString("name").ifBlank { o.optString("brand").ifBlank { o.optString("bank") } }
        val unit = o.optString("unit")
        val keys = LinkedHashSet<String>()
        listOf("price", "sell_price", "recycle_price", "recycle", "buy_price", "today_price", "high_price", "low_price")
            .forEach { k -> if (o.has(k)) keys.add(k) }
        val iterator = o.keys()
        while (iterator.hasNext()) {
            val k = iterator.next()
            if (k.contains("price", ignoreCase = true) || k == "recycle") keys.add(k)
        }
        val details = mutableListOf<Pair<String, String>>()
        keys.forEach { k ->
            val v = o.optString(k)
            if (v.isNotBlank() && v != "null" && v != "-") {
                val suffix = if (unit.isNotBlank() && !v.contains("元")) " $unit" else ""
                details += goldFieldLabel(k) to "$v$suffix"
            }
        }
        GoldRow(name = name.ifBlank { "未命名" }, details = details, updated = o.optString("updated"))
    }.filter { it.name.isNotBlank() || it.details.isNotEmpty() }
}

private fun openExternalUrl(context: android.content.Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        .onFailure { Toast.makeText(context, "无法打开链接", Toast.LENGTH_SHORT).show() }
}

/** R80：参考实现 gold_price 对应页面，数据来自 60s API /v2/gold-price。 */
@Composable
fun GoldPriceScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { lifePrefs(context) }
    val scope = rememberCoroutineScope()

    var raw by remember { mutableStateOf(LifeWeb.cacheGet(prefs, GOLD_CACHE)) }
    var savedAt by remember { mutableLongStateOf(LifeWeb.cacheSavedAt(prefs, GOLD_CACHE)) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        if (loading) return
        loading = true
        error = null
        scope.launch {
            try {
                val fresh = LifeWeb.fetch60sRaw("/v2/gold-price")
                LifeWeb.cachePut(prefs, GOLD_CACHE, fresh)
                raw = fresh
                savedAt = LifeWeb.cacheSavedAt(prefs, GOLD_CACHE)
            } catch (t: Throwable) {
                error = LifeWeb.errorText(t)
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        val age = System.currentTimeMillis() - savedAt
        if (raw == null || age > 10 * 60_000L) refresh()
    }

    val data = LifeWeb.dataFromRaw(raw) as? JSONObject
    val date = data?.optString("date").orEmpty()
    val metals = remember(raw) { metalRows(data?.optJSONArray("metals")) }
    val stores = remember(raw) { goldRows(data?.optJSONArray("stores")) }
    val banks = remember(raw) { goldRows(data?.optJSONArray("banks")) }
    val recycle = remember(raw) { goldRows(data?.optJSONArray("recycle")) }

    LifePage("金价行情", "黄金/贵金属 · 60s API", onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LifeCard {
                    Text(
                        if (date.isNotBlank()) "$date 金价" else "金价行情",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (savedAt > 0L) "缓存 ${LifeWeb.formatTime(savedAt)}（${LifeWeb.formatAgo(savedAt)}）" else "尚未缓存",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { refresh() },
                        enabled = !loading,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (loading) "刷新中…" else "刷新金价") }
                    Text(
                        "价格与更新时间以数据源为准，仅供参考，不构成投资或交易建议。",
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
                        Text("$msg。可稍后重试，已保留上次缓存。", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = { refresh() }, enabled = !loading) { Text("重试") }
                    }
                }
            }

            if (metals.isNotEmpty()) {
                item {
                    Text("大盘/金属", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                }
                items(metals.size) { index ->
                    val m = metals[index]
                    LifeCard {
                        Text(m.name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.Bottom) {
                            Text(
                                m.sell,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            if (m.unit.isNotBlank()) {
                                Text(
                                    " ${m.unit}",
                                    modifier = Modifier.padding(bottom = 4.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (m.today.isNotBlank()) LifeKeyValue("今日", m.today)
                        if (m.high.isNotBlank() || m.low.isNotBlank()) {
                            LifeKeyValue("最高 / 最低", listOf(m.high, m.low).filter { it.isNotBlank() }.joinToString(" / "))
                        }
                        if (m.updated.isNotBlank()) {
                            Text("更新 ${m.updated}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            if (stores.isNotEmpty()) {
                item { Text("品牌金店", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary) }
                items(stores.size) { index -> GoldStoreCard(stores[index]) }
            }
            if (banks.isNotEmpty()) {
                item { Text("银行金条", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary) }
                items(banks.size) { index -> GoldStoreCard(banks[index]) }
            }
            if (recycle.isNotEmpty()) {
                item { Text("黄金回收", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary) }
                items(recycle.size) { index -> GoldStoreCard(recycle[index]) }
            }

            if (raw != null && !loading && stores.isEmpty() && banks.isEmpty() && recycle.isEmpty()) {
                item {
                    LifeCard {
                        Text("品牌金店 / 银行 / 回收报价", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            "数据源当前未返回这三类报价（接口字段为空），本页仅展示大盘金属价格，不编造品牌报价。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (raw == null && !loading) {
                item { LifeCard { Text("点击刷新获取金价数据。", style = MaterialTheme.typography.bodySmall) } }
            }

            item {
                LifeCard {
                    Text(
                        "数据来源：60s API 及其公共镜像（MIT，Vikiboss/60s）· 主域不可用时自动切换 · 失败时显示本地缓存。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun GoldStoreCard(row: GoldRow) {
    LifeCard {
        Text(row.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        row.details.forEach { (label, value) -> LifeKeyValue(label, value) }
        if (row.updated.isNotBlank()) {
            Text("更新 ${row.updated}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

internal val oilRegions = listOf(
    "北京", "天津", "河北", "山西", "内蒙古",
    "辽宁", "吉林", "黑龙江", "上海", "江苏",
    "浙江", "安徽", "福建", "江西", "山东",
    "河南", "湖北", "湖南", "广东", "广西",
    "海南", "重庆", "四川", "贵州", "云南",
    "西藏", "陕西", "甘肃", "青海", "宁夏", "新疆",
)

internal fun oilCacheKey(region: String): String = "oil_price_$region"

private const val OIL_FAV_REGIONS_KEY = "oil_fav_regions"

private fun loadFavRegions(prefs: android.content.SharedPreferences): List<String> {
    val arr = lifeGetArray(prefs, OIL_FAV_REGIONS_KEY)
    return (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { v -> v.isNotBlank() && v in oilRegions } }
}

/** R149：油价出行模块，今日油价 / 走势 / 原油 / 油费四个视图合并在一个界面。 */
@Composable
fun OilPriceScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { lifePrefs(context) }
    var tab by remember { mutableStateOf(prefs.getString("oil_main_tab", "今日").orEmpty().ifBlank { "今日" }) }
    LifePage("油价出行", "今日油价 · 走势 · 原油行情 · 油费估算", onBack) {
        OilTabBar(tab) { selected ->
            tab = selected
            prefs.edit().putString("oil_main_tab", selected).apply()
        }
        when (tab) {
            "走势" -> OilTrendTab()
            "原油" -> OilMarketTab()
            "油费" -> OilCostTab()
            else -> OilTodayTab()
        }
    }
}

@Composable
private fun ColumnScope.OilTodayTab() {
    val context = LocalContext.current
    val prefs = remember { lifePrefs(context) }
    val scope = rememberCoroutineScope()

    var selected by remember { mutableStateOf(prefs.getString("oil_selected_region", "北京") ?: "北京") }
    var raw by remember { mutableStateOf(LifeWeb.cacheGet(prefs, oilCacheKey(selected))) }
    var savedAt by remember { mutableLongStateOf(LifeWeb.cacheSavedAt(prefs, oilCacheKey(selected))) }
    var loadingRegion by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var favRegions by remember { mutableStateOf(loadFavRegions(prefs)) }
    val lastAttempts = remember { mutableMapOf<String, Long>() }

    fun toggleFavorite(region: String) {
        if (region !in oilRegions) return
        val next = if (region in favRegions) favRegions - region else (listOf(region) + favRegions).take(8)
        favRegions = next
        lifePutArray(prefs, OIL_FAV_REGIONS_KEY, JSONArray(next))
    }

    fun load(region: String, force: Boolean) {
        if (loadingRegion != null) return
        val now = System.currentTimeMillis()
        if (!force && now - (lastAttempts[region] ?: 0L) < 60_000L) return
        lastAttempts[region] = now
        loadingRegion = region
        if (selected == region) error = null
        scope.launch {
            try {
                val encoded = URLEncoder.encode(region, "UTF-8")
                val fresh = LifeWeb.fetch60sRaw("/v2/fuel-price?region=$encoded")
                LifeWeb.cachePut(prefs, oilCacheKey(region), fresh)
                if (selected == region) {
                    raw = fresh
                    savedAt = LifeWeb.cacheSavedAt(prefs, oilCacheKey(region))
                    error = null
                }
            } catch (t: Throwable) {
                if (selected == region) error = LifeWeb.errorText(t)
            } finally {
                if (loadingRegion == region) loadingRegion = null
            }
        }
    }

    fun choose(region: String) {
        if (region == selected) return
        selected = region
        prefs.edit().putString("oil_selected_region", region).apply()
        raw = LifeWeb.cacheGet(prefs, oilCacheKey(region))
        savedAt = LifeWeb.cacheSavedAt(prefs, oilCacheKey(region))
        error = null
    }

    LaunchedEffect(selected) {
        val currentRaw = LifeWeb.cacheGet(prefs, oilCacheKey(selected))
        raw = currentRaw
        savedAt = LifeWeb.cacheSavedAt(prefs, oilCacheKey(selected))
        val age = System.currentTimeMillis() - savedAt
        if (currentRaw == null || age > 10 * 60_000L) load(selected, force = false)
    }

    val data = LifeWeb.dataFromRaw(raw) as? JSONObject
    val regionName = data?.optString("region").orEmpty().ifBlank { selected }
    val trend = data?.optJSONObject("trend")
    val itemsArr = data?.optJSONArray("items")
    val fuelItems = remember(raw) {
        if (itemsArr == null) emptyList() else List(itemsArr.length()) { i ->
            val o = itemsArr.optJSONObject(i) ?: JSONObject()
            val price = o.optString("price_desc").ifBlank {
                o.optDouble("price", Double.NaN).let { if (it.isNaN()) "" else String.format(Locale.CHINA, "%.2f 元/升", it) }
            }
            o.optString("name") to price
        }.filter { it.first.isNotBlank() }
    }
    val link = data?.optString("link").orEmpty()
    val updated = data?.optString("updated").orEmpty()

    LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LifeCard {
                    Text("选择省份（共 ${oilRegions.size} 个省区市）", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        oilRegions.forEach { region ->
                            LifeChip(text = region, selected = selected == region, onClick = { choose(region) })
                        }
                    }
                    if (favRegions.isNotEmpty()) {
                        Text("常用地区（置顶）", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            favRegions.forEach { region ->
                                LifeChip(text = "★ $region", selected = selected == region, onClick = { choose(region) })
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { toggleFavorite(selected) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (selected in favRegions) "★ 已收藏 $selected 为常用地区" else "☆ 收藏 $selected 为常用地区") }
                    Text(
                        "$regionName · " + if (savedAt > 0L) "缓存 ${LifeWeb.formatTime(savedAt)}（${LifeWeb.formatAgo(savedAt)}）" else "尚未缓存",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (updated.isNotBlank()) {
                        Text("数据源更新 $updated", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        onClick = { load(selected, force = true) },
                        enabled = loadingRegion == null,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (loadingRegion == selected) "刷新中…" else "刷新 $regionName 油价") }
                }
            }

            if (loadingRegion == selected) item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) }
            error?.let { msg ->
                item {
                    LifeCard {
                        Text("加载失败", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                        Text("$msg。已自动尝试备用镜像，仍失败时请稍后重试；已保留该省上次缓存。", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = { load(selected, force = true) }, enabled = loadingRegion == null) { Text("重试") }
                    }
                }
            }

            if (trend != null && trend.length() > 0) {
                item {
                    LifeCard {
                        Text("下次调价", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        val direction = trend.optString("direction")
                        val headline = listOf(trend.optString("next_adjustment_date"), trend.optString("change_ton_desc"))
                            .filter { it.isNotBlank() }.joinToString(" · ")
                        if (headline.isNotBlank()) {
                            Text(
                                (if (direction.isNotBlank()) "$direction · " else "") + headline,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        val liter = trend.optString("change_liter_desc")
                        if (liter.isNotBlank()) LifeKeyValue("折合升价", liter)
                        val minL = trend.optDouble("change_liter_min", Double.NaN)
                        val maxL = trend.optDouble("change_liter_max", Double.NaN)
                        if (!minL.isNaN() && !maxL.isNaN()) {
                            val wave = if (direction.contains("上调")) "多花" else if (direction.contains("下调")) "少花" else "变化"
                            Text(
                                "按 50 升油箱加满估算：约${wave} ${String.format(Locale.CHINA, "%.2f", kotlin.math.abs(minL) * 50)}–${String.format(Locale.CHINA, "%.2f", kotlin.math.abs(maxL) * 50)} 元",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        val nextDate = trend.optString("next_adjustment_date")
                        val md = Regex("(\\d+)月(\\d+)日").find(nextDate)
                        if (md != null) {
                            val month = md.groupValues[1].toIntOrNull()
                            val day = md.groupValues[2].toIntOrNull()
                            if (month != null && day != null) {
                                val days = runCatching {
                                    val today = java.time.LocalDate.now()
                                    var target = java.time.LocalDate.of(today.year, month, day)
                                    if (target.isBefore(today)) target = target.plusYears(1)
                                    java.time.temporal.ChronoUnit.DAYS.between(today, target)
                                }.getOrNull()
                                if (days != null) {
                                    Text(
                                        if (days <= 0L) "调价窗口就在今天，请留意晚间公布结果。" else "距下次调价窗口约 $days 天，最终幅度以国家发改委公布为准。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                        val desc = trend.optString("description")
                        if (desc.isNotBlank()) {
                            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            item { NationalOilRankCard(selected) }

            if (fuelItems.isNotEmpty()) {
                items(fuelItems.size) { index ->
                    val (name, price) = fuelItems[index]
                    LifeCard {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Text(name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                price,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 22.sp,
                            )
                        }
                    }
                }
            } else if (raw != null && loadingRegion != selected) {
                item { LifeCard { Text("$regionName 暂无油价数据，请稍后刷新。", style = MaterialTheme.typography.bodySmall) } }
            }

            item {
                LifeCard {
                    Text(
                        "油费估算也可在本页顶部「油费」视图直接计算；「生活百宝箱 → 油费油耗」保留原有入口。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (link.startsWith("http")) {
                        OutlinedButton(onClick = { openExternalUrl(context, link) }) { Text("查看油价来源") }
                    }
                    Text(
                        "数据来源：60s API 及其公共镜像（MIT，Vikiboss/60s）· 主域不可用时自动切换 · 失败时显示本地缓存。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
}