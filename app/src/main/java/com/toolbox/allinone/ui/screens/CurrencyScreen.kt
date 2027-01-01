package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.theme.QfTopAppBar

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import com.toolbox.allinone.ui.theme.QfDropdownMenuItem



private val currencyCodes = listOf(
    "CNY" to "人民币", "USD" to "美元", "EUR" to "欧元", "JPY" to "日元",
    "HKD" to "港币", "TWD" to "新台币", "GBP" to "英镑", "KRW" to "韩元",
    "SGD" to "新加坡元", "AUD" to "澳元", "CAD" to "加元", "CHF" to "瑞士法郎"
)

private val currencySymbols = mapOf(
    "CNY" to "¥", "USD" to "$", "EUR" to "€", "JPY" to "¥",
    "HKD" to "HK$", "TWD" to "NT$", "GBP" to "£", "KRW" to "₩",
    "SGD" to "S$", "AUD" to "A$", "CAD" to "C$", "CHF" to "Fr",
)

private val boardOrder = listOf("USD", "EUR", "JPY", "HKD", "GBP", "KRW", "SGD", "AUD", "CAD", "CHF")
private const val CURRENCY_CACHE = "currency_cache"

private data class RatePoint(val date: LocalDate, val rate: Double)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurrencyScreen(navController: NavController) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(CURRENCY_CACHE, Context.MODE_PRIVATE) }
    var amount by remember { mutableStateOf("1") }
    var from by remember { mutableStateOf("CNY") }
    var to by remember { mutableStateOf("USD") }
    var rate by remember { mutableStateOf<Double?>(null) }
    var board by remember { mutableStateOf<Map<String, Double>>(emptyMap()) }
    var trend by remember { mutableStateOf<List<RatePoint>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var trendLoading by remember { mutableStateOf(false) }
    var offline by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var updatedAt by remember { mutableStateOf("") }
    var boardSource by remember { mutableStateOf<String?>(null) }
    var fromExpanded by remember { mutableStateOf(false) }
    var toExpanded by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun refresh() {
        loading = true
        error = null
        offline = false
        val base = from
        val fetched = withContext(Dispatchers.IO) {
            runCatching { fetchLatestRates(base) }
        }
        fetched.onSuccess { values ->
            board = values
            boardSource = base
            saveCurrencyCache(prefs, base, values)
            rate = if (base == to) 1.0 else values[to]
            updatedAt = "更新于 ${SimpleDateFormat("HH:mm:ss", Locale.CHINA).format(Date())}"
            if (rate == null && base != to) {
                val pair = withContext(Dispatchers.IO) { runCatching { fetchPairRate(base, to) } }
                pair.onSuccess { rate = it }
                    .onFailure { error = "汇率获取失败：${it.message ?: "网络不可用"}" }
            }
        }.onFailure {
            val cached = withContext(Dispatchers.IO) { loadCurrencyCache(prefs, base) }
            if (cached != null) {
                board = cached
                boardSource = base
                rate = if (base == to) 1.0 else cached[to]
                offline = true
                updatedAt = "离线缓存 · ${cacheTime(prefs, base)}"
                error = "网络不可用，已显示上次缓存汇率"
            } else {
                board = emptyMap()
                boardSource = null
                rate = null
                error = "汇率获取失败：${it.message ?: "网络不可用"}"
            }
        }
        loading = false
    }

    LaunchedEffect(from, to) {
        trend = emptyList()
        trendLoading = false
        if (from == to) {
            rate = 1.0
            error = null
            offline = false
            loading = false
            return@LaunchedEffect
        }
        loading = false
        if (!offline) error = null
        val needLatest = boardSource != from
        if (needLatest) {
            rate = null
            refresh()
        } else {
            val inBoard = board[to]
            if (inBoard != null) {
                rate = inBoard
            } else {
                rate = null
                loading = true
                val pair = withContext(Dispatchers.IO) { runCatching { fetchPairRate(from, to) } }
                pair.onSuccess { rate = it }
                    .onFailure { if (!offline) error = "汇率获取失败：${it.message ?: "网络不可用"}" }
                loading = false
            }
        }
        if (from == to) return@LaunchedEffect
        trendLoading = true
        trend = withContext(Dispatchers.IO) {
            runCatching { fetchTrend(from, to) }.getOrDefault(emptyList())
        }
        trendLoading = false
    }

    val value = amount.toDoubleOrNull()
    val result = value?.let { v -> rate?.let { v * it } }

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("汇率换算") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { if (!loading) scope.launch { refresh() } }, enabled = !loading) {
                        Icon(Icons.Default.Refresh, "刷新")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = androidx.compose.ui.graphics.Color.Transparent
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
                                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.78f),
                                    )
                                ),
                                RoundedCornerShape(24.dp)
                            )
                            .padding(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CurrencyExchange, null, tint = MaterialTheme.colorScheme.onPrimary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "多币种汇率",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    if (offline) "离线缓存" else "欧洲央行参考",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f)
                                )
                            }
                            MochiTextField(
                                value = amount,
                                onValueChange = { amount = it.filter { c -> c.isDigit() || c == '.' } },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = "金额",
                                singleLine = true,
                                leading = { Text(currencySymbols[from] ?: from, fontSize = 20.sp) },
                                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 24.sp),
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f)) {
                                    CurrencySelector("从", from, fromExpanded, { fromExpanded = it }) {
                                        from = it
                                        fromExpanded = false
                                    }
                                }
                                IconButton(onClick = {
                                    val tmp = from
                                    from = to
                                    to = tmp
                                }) {
                                    Icon(Icons.Default.SwapHoriz, "交换币种", tint = MaterialTheme.colorScheme.onPrimary)
                                }
                                Box(Modifier.weight(1f)) {
                                    CurrencySelector("兑换成", to, toExpanded, { toExpanded = it }) {
                                        to = it
                                        toExpanded = false
                                    }
                                }
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                                Text(
                                    result?.let { formatCurrency(it, to) } ?: "—",
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    rate?.let { "1 $from = ${"%.6f".format(it)} $to" } ?: "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.86f)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf("100", "500", "1000", "5000").forEach { quick ->
                        MochiChip(
                            label = "$quick ${currencySymbols[from] ?: ""}",
                            selected = false,
                            onClick = { amount = quick },
                        )
                    }
                }
            }

            error?.let { message ->
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = if (offline) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                    ) {
                        Text(
                            message,
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (offline) MaterialTheme.colorScheme.onTertiaryContainer
                            else MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("主要币种", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(updatedAt.ifBlank { "等待数据" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (loading && board.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(Modifier.size(26.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.height(7.dp))
                        Text("正在获取汇率…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else {
                val visibleCodes = boardOrder.filter { it != from && board.containsKey(it) }
                visibleCodes.chunked(2).forEach { rowCodes ->
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowCodes.forEach { code ->
                                BoardCell(
                                    code = code,
                                    from = from,
                                    rate = board[code] ?: 0.0,
                                    selected = code == to,
                                    onClick = { to = code },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (rowCodes.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                if (visibleCodes.isEmpty() && !loading) {
                    item {
                        Text(
                            "暂无可展示的交叉汇率；换一个基础币种或刷新重试。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("近 7 日走势", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("$from → $to", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        if (trendLoading) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        } else if (trend.size < 2) {
                            Text("走势数据暂不可用；换算结果不受影响。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            TrendBars(trend)
                            val min = trend.minOf { it.rate }
                            val max = trend.maxOf { it.rate }
                            Row(Modifier.fillMaxWidth()) {
                                Text("最低 ${"%.4f".format(min)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.weight(1f))
                                Text("最高 ${"%.4f".format(max)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("换算明细", fontWeight = FontWeight.Bold)
                        DetailLine("当前汇率", rate?.let { "1 $from = ${"%.6f".format(it)} $to" } ?: "—")
                        DetailLine("反向汇率", rate?.takeIf { it != 0.0 }?.let { "1 $to = ${"%.6f".format(1 / it)} $from" } ?: "—")
                        DetailLine("数据时间", updatedAt.ifBlank { "—" })
                        Text(
                            "数据源 Frankfurter / 欧洲央行参考汇率，仅供换算参考，不构成交易报价。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BoardCell(
    code: String,
    from: String,
    rate: Double,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surface,
        onClick = onClick
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(code, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text(currencySymbols[code] ?: "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(currencyCodes.firstOrNull { it.first == code }?.second ?: code, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "1 $from = ${"%.4f".format(rate)}",
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TrendBars(points: List<RatePoint>) {
    val min = points.minOf { it.rate }
    val max = points.maxOf { it.rate }
    val span = (max - min).takeIf { it > 0.0 } ?: 1.0
    Row(
        modifier = Modifier.fillMaxWidth().height(82.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        points.forEach { point ->
            val ratio = ((point.rate - min) / span).coerceIn(0.0, 1.0)
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height((12 + ratio * 48).dp)
                        .background(
                            MaterialTheme.colorScheme.primary.copy(alpha = (0.32 + ratio * 0.5).toFloat()),
                            RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
                        )
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    "${point.date.monthValue}/${point.date.dayOfMonth}",
                    fontSize = 8.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CurrencySelector(
    label: String,
    value: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelected: (String) -> Unit
) {
    val name = currencyCodes.firstOrNull { it.first == value }?.second ?: value
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = onExpandedChange) {
        MochiTextField(
            value = "$value · $name",
            onValueChange = {},
            placeholder = label,
            modifier = Modifier.menuAnchor().fillMaxWidth(),
            trailing = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            clearButton = false,
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
            shape = com.toolbox.allinone.ui.theme.QfPopupDefaults.dialogShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 4.dp,
            shadowElevation = 12.dp,
        ) {
            currencyCodes.forEach { (code, display) ->
                QfDropdownMenuItem(
                    text = { Text("$code · $display") },
                    onClick = { onSelected(code) }
                )
            }
        }
    }
}

private fun formatCurrency(value: Double, code: String): String {
    val symbol = currencySymbols[code] ?: ""
    return if (code == "JPY" || code == "KRW") {
        "%s%,.0f".format(symbol, value)
    } else {
        "%s%,.2f".format(symbol, value)
    }
}

private suspend fun fetchLatestRates(base: String): Map<String, Double> = withContext(Dispatchers.IO) {
    val body = fetchFrankfurter("/latest?from=$base")
    val rates = JSONObject(body).getJSONObject("rates")
    rates.keys().asSequence().associateWith { code ->
        rates.getDouble(code)
    } + (base to 1.0)
}

private suspend fun fetchPairRate(from: String, to: String): Double = withContext(Dispatchers.IO) {
    if (from == to) return@withContext 1.0
    val body = fetchFrankfurter("/latest?from=$from&to=$to")
    JSONObject(body).getJSONObject("rates").getDouble(to)
}

private suspend fun fetchTrend(from: String, to: String): List<RatePoint> = withContext(Dispatchers.IO) {
    if (from == to) return@withContext emptyList()
    val end = LocalDate.now()
    val start = end.minusDays(6)
    val body = fetchFrankfurter("/$start..$end?from=$from&to=$to")
    val rates = JSONObject(body).getJSONObject("rates")
    rates.keys().asSequence().mapNotNull { key ->
        val rate = rates.getJSONObject(key).optDouble(to, Double.NaN)
        if (rate.isNaN()) null else RatePoint(LocalDate.parse(key), rate)
    }.sortedBy { it.date }.toList()
}

/** 汇率数据源：优先直连 frankfurter.dev/v1（省一次 301 跳转），失败时回退旧域名。 */
private fun fetchFrankfurter(path: String): String {
    val bases = listOf("https://api.frankfurter.dev/v1", "https://api.frankfurter.app")
    var lastError: Throwable? = null
    for (base in bases) {
        try {
            return httpGet(base + path)
        } catch (t: Throwable) {
            lastError = t
        }
    }
    throw lastError ?: IllegalStateException("汇率接口不可用")
}

private fun httpGet(url: String): String {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 8000
        readTimeout = 10000
        instanceFollowRedirects = true
        setRequestProperty("Accept", "application/json")
        setRequestProperty("User-Agent", "QingFengToolbox/2.6 (Android; life-tools)")
    }
    return try {
        if (connection.responseCode !in 200..299) error("HTTP ${connection.responseCode}")
        connection.inputStream.bufferedReader().use { it.readText() }.ifBlank { error("服务器返回为空") }
    } finally {
        connection.disconnect()
    }
}

private fun saveCurrencyCache(prefs: android.content.SharedPreferences, base: String, rates: Map<String, Double>) {
    val json = JSONObject()
    rates.forEach { (code, value) -> json.put(code, value) }
    prefs.edit()
        .putString("rates_$base", json.toString())
        .putLong("rates_${base}_time", System.currentTimeMillis())
        .apply()
}

private fun loadCurrencyCache(prefs: android.content.SharedPreferences, base: String): Map<String, Double>? {
    val raw = prefs.getString("rates_$base", null) ?: return null
    return runCatching {
        val json = JSONObject(raw)
        json.keys().asSequence().associateWith { json.getDouble(it) } + (base to 1.0)
    }.getOrNull()
}

private fun cacheTime(prefs: android.content.SharedPreferences, base: String): String {
    val time = prefs.getLong("rates_${base}_time", 0L)
    if (time <= 0L) return "未知时间"
    return SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(time))
}
