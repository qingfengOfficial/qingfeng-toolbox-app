package com.toolbox.allinone.ui.screens
import androidx.activity.compose.BackHandler
import com.toolbox.allinone.ui.LocalQfBottomChromeVisible
import com.toolbox.allinone.ui.theme.QfTopAppBar
import com.toolbox.allinone.ui.theme.QfTintedSurface
import com.toolbox.allinone.ui.theme.QfCardDefaults
import com.toolbox.allinone.ui.theme.QfCapabilityPanel
import com.toolbox.allinone.ui.theme.QfQuickAction
import com.toolbox.allinone.ui.theme.QfQuickActionRail
import com.toolbox.allinone.ui.theme.QfMetricGrid
import com.toolbox.allinone.ui.theme.QfMetricItem
import com.toolbox.allinone.ui.theme.QfStatePanel
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.material3.MochiMaterialTheme

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.runtime.*
import androidx.compose.animation.core.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.core.AppLogger
import com.toolbox.allinone.core.permission.ModulePermissionGate
import com.toolbox.allinone.core.permission.PermissionCenter
import com.toolbox.allinone.weather.*
import com.toolbox.allinone.ui.animation.QfLoadingPulse
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.widget.WidgetRefresh
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfRadioButton as RadioButton
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import com.toolbox.allinone.ui.theme.QfHorizontalDivider as HorizontalDivider


@Composable
fun WeatherScreen() {
    // R134：天气页接入组件库主题桥，城市搜索与 API 管理输入框统一改用组件库。
    MochiMaterialTheme(useMochiControls = true) {
    ModulePermissionGate(PermissionCenter.requirement(PermissionCenter.Module.WEATHER)) {
        WeatherScreenContent()
    }
    }
}

private fun weatherIcon(icon: Int): androidx.compose.ui.graphics.vector.ImageVector = when (icon) {
    0, 100, 150 -> Icons.Default.WbSunny
    1, 101, 151, 2, 102, 103, 152, 153 -> Icons.Default.CloudQueue
    3, 104, 154 -> Icons.Default.Cloud
    45, 48, 500, 501, 502, 503, 504, 509, 510, 511, 512, 513, 514, 515 -> Icons.Default.BlurOn
    51, 53, 55, 300, 301, 305, 306, 307, 308, 309, 310, 311, 312, 61, 63, 65, 80, 81, 82, 302, 303, 304 -> Icons.Default.WaterDrop
    66, 67, 71, 73, 75, 77, 85, 86, 400, 401, 402, 403, 404, 405, 406, 407, 408, 409, 410, 456, 457 -> Icons.Default.AcUnit
    95, 96, 99 -> Icons.Default.Thunderstorm
    else -> Icons.Default.CloudQueue
}

private fun weatherIconKey(icon: Int): String = when (icon) {
    0, 100, 150 -> "sunny"
    1, 101, 151, 2, 102, 103, 152, 153 -> "partly_cloudy"
    3, 104, 154 -> "cloudy"
    45, 48, 500, 501, 502, 503, 504, 509, 510, 511, 512, 513, 514, 515 -> "fog"
    51, 53, 55, 300, 301, 305, 306, 307, 308, 309, 310, 311, 312, 61, 63, 65, 80, 81, 82, 302, 303, 304 -> "rain"
    66, 67, 71, 73, 75, 77, 85, 86, 400, 401, 402, 403, 404, 405, 406, 407, 408, 409, 410, 456, 457 -> "snow"
    95, 96, 99 -> "storm"
    else -> "partly_cloudy"
}

private fun qualityColor(aqi: Int): Color = when {
    aqi <= 50 -> Color(0xFF43A047)
    aqi <= 100 -> Color(0xFFF9A825)
    aqi <= 150 -> Color(0xFFFB8C00)
    else -> Color(0xFFE53935)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterialApi::class)
@Composable
private fun WeatherScreenContent() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("weather_preferences", Context.MODE_PRIVATE) }
    val appPrefs = remember { context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val initialCity = remember {
        CityInfo(
            name = prefs.getString("city_name", "") ?: "",
            province = prefs.getString("city_province", "") ?: "",
            adcode = prefs.getString("city_adcode", "") ?: "",
            lat = prefs.getString("city_lat", "")?.toDoubleOrNull() ?: 0.0,
            lon = prefs.getString("city_lon", "")?.toDoubleOrNull() ?: 0.0,
            district = prefs.getString("city_district", "") ?: "",
            town = prefs.getString("city_town", "") ?: "",
            isLocation = prefs.getBoolean("city_location", false)
        )
    }
    var apiSettings by remember { mutableStateOf(WeatherProviderSettingsStore.load(context)) }
    val service = remember {
        WeatherService(
            apiSettings.activeKey,
            apiSettings.provider,
            apiSettings.customUrl,
            apiSettings.customKeyParam,
            apiSettings.customKeyHeader,
            apiSettings.qweatherHost
        )
    }
    var data by remember { mutableStateOf(WeatherData(city = initialCity)) }
    LaunchedEffect(Unit) {
        data = WeatherCache.loadAsync(context) ?: data
    }
    var city by remember { mutableStateOf(initialCity) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var citySheet by remember { mutableStateOf(false) }
    var settingsSheet by remember { mutableStateOf(false) }
    var expandedDays by remember { mutableStateOf(false) }
    var locating by remember { mutableStateOf(false) }

    fun saveCity(value: CityInfo) {
        prefs.edit().putString("city_name", value.name).putString("city_province", value.province)
            .putString("city_adcode", value.adcode).putString("city_lat", value.lat.toString())
            .putString("city_lon", value.lon.toString()).putString("city_district", value.district)
            .putString("city_town", value.town).putBoolean("city_location", value.isLocation).apply()
    }
    fun refresh(target: CityInfo = city) {
        scope.launch {
            loading = true; error = ""
            if (target.name.isBlank() && (target.lat == 0.0 || target.lon == 0.0)) {
                loading = false
                error = "请先定位或选择城市"
                return@launch
            }
            runCatching {
                service.loadAll(target)
            }.onSuccess { result ->
                data = result
                city = target
                saveCity(target)
                WeatherCache.saveAsync(context, result)
                WidgetRefresh.saveWeather(
                    context = context,
                    temp = result.current.temp,
                    condition = result.current.condition,
                    icon = weatherIconKey(result.current.icon),
                    city = target.displayName().ifBlank { "当前位置" },
                    humidity = result.current.humidity,
                    windSpeed = result.current.windSpeed.toFloat()
                )
            }.onFailure { e ->
                if (e is kotlinx.coroutines.CancellationException) return@onFailure
                AppLogger.e(context, "Weather", "load failed city=${target.name}", e)
                error = e.message?.ifBlank { null } ?: "天气数据加载失败"
            }
            loading = false
        }
    }
    fun locatePrecisely() {
        scope.launch {
            locating = true
            runCatching { PreciseLocationResolver.resolve(context) }.onSuccess { located ->
                if (located != null) refresh(located) else error = "暂时无法获取县乡级定位，请确认系统定位服务已开启"
            }.onFailure { e -> error = e.message ?: "定位失败" }
            locating = false
        }
    }

    LaunchedEffect(Unit) {
        val hasStoredCity = initialCity.name.isNotBlank() || (initialCity.lat != 0.0 && initialCity.lon != 0.0)
        val last = prefs.getLong("last_refresh_at", 0L)
        val stale = last <= 0L || System.currentTimeMillis() - last >= 60L * 60L * 1000L
        val automaticRefreshEnabled = appPrefs.getBoolean("auto_refresh", true)
        when {
            !hasStoredCity -> locatePrecisely()
            automaticRefreshEnabled && stale -> refresh(initialCity)
            else -> loading = false
        }
    }

    if (citySheet) {
        CitySearchSheet(onDismiss = { citySheet = false }, onCitySelected = { citySheet = false; refresh(it) })
        return
    }
    if (settingsSheet) {
        WeatherSettingsSheet(
            settings = apiSettings,
            onDismiss = { settingsSheet = false },
            onSave = { updated ->
                apiSettings = WeatherProviderSettingsStore.save(
                    context, updated.provider, updated.qweatherKey, updated.customKey,
                    updated.customUrl, updated.customKeyParam, updated.customKeyHeader, updated.qweatherHost,
                    updated.weatherApiKey
                )
                service.setApiKey(apiSettings.activeKey)
                service.configureProvider(apiSettings.provider, apiSettings.customUrl, apiSettings.customKeyParam, apiSettings.customKeyHeader, apiSettings.qweatherHost)
                settingsSheet = false; refresh()
            }
        )
        return
    }

    val isNight = data.current.condition.contains("夜") || data.current.condition.contains("月")
    val sky = if (data.current.isValid) weatherSky(data.current.condition, isNight) else listOf(Color(0xFF46546A), Color(0xFF252E3A), Color(0xFF151A22))
    val pullState = rememberPullRefreshState(refreshing = loading, onRefresh = { refresh() })
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(sky)).pullRefresh(pullState)) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 12.dp, end = 12.dp, top = 2.dp,
                bottom = if (LocalQfBottomChromeVisible.current) 104.dp else 20.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { citySheet = true }) { Icon(Icons.Default.LocationOn, "城市", tint = Color.White) }
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(city.name.ifBlank { "当前位置" }, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(5.dp))
                            Icon(Icons.Default.KeyboardArrowDown, null, tint = Color.White.copy(.72f), modifier = Modifier.size(17.dp))
                        }
                        Text(
                            if (city.isLocation) listOf(city.district, city.town).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "已定位到当前区域" }
                            else "县 / 区 / 乡镇 · 本地天气",
                            color = Color.White.copy(.68f), fontSize = 10.sp, maxLines = 1
                        )
                    }
                    IconButton(enabled = !locating, onClick = { locatePrecisely() }) { Icon(Icons.Default.MyLocation, "精确定位", tint = Color.White) }
                    IconButton(onClick = { settingsSheet = true }) { Icon(Icons.Default.MoreVert, "更多", tint = Color.White) }
                }
            }
            item {
                Column(Modifier.fillMaxWidth().padding(top = 0.dp, bottom = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (data.current.isValid) {
                        WeatherHeroVisual(isNight = isNight, condition = data.current.condition, temp = data.current.temp)
                    } else {
                        Box(Modifier.size(120.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.CloudOff, contentDescription = null, tint = Color.White.copy(.78f), modifier = Modifier.size(46.dp))
                        }
                    }
                    Text(if (data.current.isValid) data.current.condition.ifBlank { "天气待同步" } else "暂无有效实况", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Text(if (data.current.isValid) "最高 ${data.daily.firstOrNull()?.tempMax ?: data.current.temp}°  ·  最低 ${data.daily.firstOrNull()?.tempMin ?: data.current.temp}°  ·  体感 ${data.current.feelsLike}°" else "天气服务恢复后会显示实时温度", color = Color.White.copy(.82f), fontSize = 11.sp)
                    if (loading) { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) { QfLoadingPulse(Modifier.size(10.dp)); LinearProgressIndicator(Modifier.width(90.dp), color = Color.White.copy(.8f), trackColor = Color.White.copy(.15f)) } }
                }
            }
            item {
                GlassWeatherCard {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (!data.current.isValid) Icons.Default.CloudOff else if (data.current.condition.contains("雨")) Icons.Default.WaterDrop else Icons.Default.WbSunny, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (data.current.isValid) weatherTip(data.current) else "暂无有效实时天气，请检查网络或配置", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text("本地天气 · ${if (loading) "更新中" else if (data.current.isValid) "数据正常" else "数据不可用"}", color = Color.White.copy(.56f), fontSize = 9.sp)
                        }
                        TextButton(enabled = !loading, onClick = { refresh() }) { Text("刷新", color = Color.White) }
                    }
                }
            }
            item {
                QfQuickActionRail(
                    actions = listOf(
                        QfQuickAction("地区", Icons.Default.LocationCity) { citySheet = true },
                        QfQuickAction("刷新", Icons.Default.Refresh, enabled = !loading) { refresh() },
                        QfQuickAction("定位", Icons.Default.MyLocation, enabled = !locating) { locatePrecisely() },
                        QfQuickAction("设置", Icons.Default.Settings) { settingsSheet = true }
                    ),
                    title = "天气操作"
                )
            }
            item { HourlyForecastCard(data.hourly, data.current.temp) }
            item {
                DailyForecastCard(days = if (expandedDays) data.daily.take(15) else data.daily.take(7), expanded = expandedDays, onExpand = { expandedDays = !expandedDays })
            }
            if (data.current.isValid) item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetricCard("体感", "${data.current.feelsLike}°", feelText(data.current.feelsLike - data.current.temp), Modifier.weight(1f))
                    WindCompassCard(data.current, Modifier.weight(1f))
                }
            }
            if (data.current.isValid) item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetricCard("湿度", "${data.current.humidity}%", humidityText(data.current.humidity), Modifier.weight(1f))
                    UvCard(data.current.uvIndex, Modifier.weight(1f))
                }
            }
            if (data.current.isValid) item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetricCard("能见度", "${data.current.visibility.coerceAtLeast(0.0).let { String.format(Locale.getDefault(), "%.1f", it) }} km", "视野", Modifier.weight(1f))
                    PressureCard(data.current.pressure, Modifier.weight(1f))
                }
            }
            item {
                AirQualityGauge(data.airQuality, apiSettings.provider)
            }
            if (data.current.isValid) item {
                SunriseSunsetCard(data.current.sunrise, data.current.sunset)
            }
            item {
                MoonPhaseCard()
            }
            item {
                LifeIndexGrid(data.indices)
            }
            if (data.alerts.isNotEmpty()) item { AlertCard(data.alerts.first()) }
            else if (!loading && (data.current.isValid || error.isNotBlank())) item {
                val alertsUnsupported = apiSettings.provider in setOf("openmeteo", "metno", "visualcrossing", "weatherapi", "custom")
                WeatherSection("天气预警", when { data.alertsAvailable -> "暂无预警"; alertsUnsupported -> "当前数据源未提供"; else -> "数据暂不可用" }) {
                    Text(
                        when { data.alertsAvailable -> "预警接口已正常响应，当前没有需要关注的天气预警。"; alertsUnsupported -> "当前选择的天气服务未接入预警数据，因此无法用此服务确认官方预警。"; else -> "当前无法确认是否存在天气预警，请稍后重试。" },
                        color = Color.White.copy(.76f), fontSize = 12.sp, modifier = Modifier.padding(14.dp)
                    )
                }
            }
            if (error.isNotBlank()) item {
                QfStatePanel(
                    title = "天气数据暂时不可用",
                    message = if (data.current.isValid) "$error\n当前保留的是上次成功获取的天气数据，并非最新实时结果。" else error,
                    icon = Icons.Default.CloudOff,
                    actionLabel = "重新加载",
                    onAction = { refresh() },
                    error = true
                )
            }
            item {
                val refreshedAt = prefs.getLong("last_refresh_at", 0L)
                val timeText = if (refreshedAt > 0L) SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(refreshedAt)) else "暂无"
                Text("数据源：${apiSettings.provider} · 最近更新 $timeText · 下拉可刷新", color = Color.White.copy(.66f), fontSize = 10.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
        }
        PullRefreshIndicator(
            refreshing = loading,
            state = pullState,
            modifier = Modifier.align(Alignment.TopCenter),
            backgroundColor = Color(0xFF193449),
            contentColor = Color.White
        )
    }
}

@Composable
private fun WeatherHeroVisual(isNight: Boolean, condition: String, temp: Int) {
    val motionEnabled = LocalMotionEnabled.current
    val motion = rememberInfiniteTransition(label = "weatherHeroMotion")
    val drift by motion.animateFloat(
        initialValue = if (motionEnabled) -7f else 0f,
        targetValue = if (motionEnabled) 7f else 0f,
        animationSpec = infiniteRepeatable(tween(if (motionEnabled) 2400 else 1, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "weatherDrift"
    )
    val glow by motion.animateFloat(
        initialValue = if (motionEnabled) 0.72f else 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(if (motionEnabled) 1600 else 1, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "weatherGlow"
    )
    val normalized = condition.lowercase()
    val rainy = normalized.contains("雨")
    val snowy = normalized.contains("雪")
    val storm = normalized.contains("雷")
    val cloudy = normalized.contains("云") || normalized.contains("阴") || normalized.contains("雾")
    Box(modifier = Modifier.fillMaxWidth().height(156.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxWidth().height(142.dp)) {
            val center = Offset(size.width / 2f, 56f)
            if (isNight) {
                drawCircle(Color(0xFF9EC5FF).copy(alpha = .08f * glow), 74f, center)
                drawCircle(Color(0xFFEAF3FF).copy(alpha = .9f), 31f, Offset(center.x - 12f, center.y))
                drawCircle(Color(0xFF102338), 28f, Offset(center.x + 1f, center.y - 8f))
                for (i in 0 until 8) {
                    val a = i * Math.PI / 4.0
                    drawCircle(Color.White.copy(alpha = .62f), 2.1f, Offset(center.x + cos(a).toFloat() * 57f, center.y + sin(a).toFloat() * 57f))
                }
            } else {
                drawCircle(Color(0xFFFFD166).copy(alpha = .08f * glow), 74f, center)
                drawCircle(Color(0xFFFFD166).copy(alpha = .22f * glow), 54f, center)
                drawCircle(Color(0xFFFFD166), 28f, center)
                for (i in 0 until 12) {
                    val a = i * Math.PI / 6.0
                    drawLine(Color(0xFFFFE7A0).copy(alpha = .9f * glow), Offset(center.x + cos(a).toFloat() * 40f, center.y + sin(a).toFloat() * 40f), Offset(center.x + cos(a).toFloat() * 52f, center.y + sin(a).toFloat() * 52f), strokeWidth = 3.5f, cap = StrokeCap.Round)
                }
            }
            if (cloudy || rainy || snowy || storm || isNight) {
                val cloudY = 92f + drift
                val back = Color.White.copy(alpha = if (isNight) .12f else .18f)
                val front = Color.White.copy(alpha = if (isNight) .78f else .92f)
                drawCircle(back, 29f, Offset(center.x - 34f + drift, cloudY))
                drawCircle(back, 23f, Offset(center.x - 5f + drift, cloudY - 12f))
                drawCircle(back, 34f, Offset(center.x + 18f + drift, cloudY))
                drawRoundRect(back, topLeft = Offset(center.x - 58f + drift, cloudY), size = Size(108f, 30f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(15f, 15f))
                drawCircle(front, 25f, Offset(center.x - 24f - drift * .4f, cloudY + 8f))
                drawCircle(front, 30f, Offset(center.x + 5f - drift * .4f, cloudY - 4f))
                drawCircle(front, 24f, Offset(center.x + 29f - drift * .4f, cloudY + 8f))
                drawRoundRect(front, topLeft = Offset(center.x - 48f - drift * .4f, cloudY + 8f), size = Size(96f, 25f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(13f, 13f))
            }
            when {
                storm -> {
                    drawLine(Color(0xFFFFD166), Offset(center.x + 8f, 116f), Offset(center.x - 2f, 137f), strokeWidth = 5f, cap = StrokeCap.Round)
                    drawLine(Color(0xFFFFD166), Offset(center.x - 2f, 137f), Offset(center.x + 9f, 133f), strokeWidth = 5f, cap = StrokeCap.Round)
                }
                rainy -> {
                    for (i in 0 until 5) {
                        val x = center.x - 34f + i * 17f
                        drawLine(Color(0xFF8EC8FF).copy(alpha = .9f), Offset(x, 121f), Offset(x - 4f, 138f), strokeWidth = 3f, cap = StrokeCap.Round)
                    }
                }
                snowy -> {
                    for (i in 0 until 6) {
                        val x = center.x - 38f + i * 15f
                        drawCircle(Color(0xFFCDEBFF), 3f, Offset(x, 126f + (i % 2) * 7f))
                    }
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(68.dp))
            Text("$temp°", color = Color.White, fontSize = 56.sp, lineHeight = 58.sp, fontWeight = FontWeight.Light)
            Text(if (storm) "雷雨天气" else if (rainy) "降雨 · 出行留意路况" else if (snowy) "降雪 · 注意保暖" else if (isNight) "夜间 · 保持舒适" else if (cloudy) "多云 · 光线柔和" else "晴朗 · 今日体感", color = Color.White.copy(alpha = .88f), fontSize = 11.sp)
        }
    }
}

private fun weatherSky(condition: String, isNight: Boolean): List<Color> {
    if (isNight) return listOf(Color(0xFF07111E), Color(0xFF102438), Color(0xFF1E3A52))
    val text = condition.lowercase()
    return when {
        text.contains("雷") -> listOf(Color(0xFF24334B), Color(0xFF3D4C69), Color(0xFF586986))
        text.contains("雨") -> listOf(Color(0xFF214866), Color(0xFF336985), Color(0xFF4E8499))
        text.contains("雪") -> listOf(Color(0xFF5B8BA5), Color(0xFF7AA9BC), Color(0xFF9AC5D5))
        text.contains("云") || text.contains("阴") || text.contains("雾") -> listOf(Color(0xFF365B74), Color(0xFF5A7B8D), Color(0xFF7894A3))
        else -> listOf(Color(0xFF1E5C86), Color(0xFF3D80A1), Color(0xFF66A1B8))
    }
}

private fun weatherTip(current: CurrentWeather): String = when {
    current.condition.contains("雨") -> "降雨期间路滑，请注意出行安全"
    current.uvIndex >= 7 -> "紫外线较强，外出注意防晒"
    current.humidity >= 75 -> "空气湿润，体感可能偏闷"
    current.feelsLike - current.temp >= 3 -> "体感温度偏高，注意补水"
    else -> "微风轻拂，注意防护，保持舒适"
}
private fun feelText(delta: Int) = when { delta >= 4 -> "偏热"; delta <= -3 -> "偏凉"; else -> "较舒适" }
private fun humidityText(value: Int) = when { value < 35 -> "偏干"; value > 75 -> "偏湿"; else -> "适中" }

@Composable private fun GlassWeatherCard(content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White.copy(.12f)), border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(.16f))) {
        Box(Modifier.padding(horizontal = 11.dp, vertical = 9.dp)) { content() }
    }
}

@Composable private fun HourlyForecastCard(items: List<HourlyForecast>, currentTemp: Int) {
    WeatherSection("24 小时预报", "温度 · 降水 · 风力") {
        val shown = items.take(12)
        if (shown.isEmpty()) { Text("暂无逐小时数据", color = Color.White.copy(.7f), modifier = Modifier.padding(16.dp)); return@WeatherSection }
        Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                shown.forEachIndexed { index, item ->
                    Column(Modifier.width(62.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (index == 0) "现在" else "${item.hour}:00", color = Color.White.copy(.8f), fontSize = 10.sp)
                        Icon(weatherIcon(item.icon), contentDescription = null, modifier = Modifier.padding(vertical = 6.dp).size(20.dp), tint = Color.White)
                        Text("${item.temp}°", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("${item.pop}%", color = Color.White.copy(.55f), fontSize = 9.sp)
                        Text(item.windScale.ifBlank { WeatherService.speedToScale(item.windSpeed) }, color = Color.White.copy(.55f), fontSize = 9.sp)
                    }
                }
            }
        }
        if (shown.size >= 2) TemperatureLineChart(shown, currentTemp)
    }
}

@Composable private fun TemperatureLineChart(items: List<HourlyForecast>, currentTemp: Int) {
    Canvas(Modifier.fillMaxWidth().height(88.dp).padding(horizontal = 16.dp, vertical = 4.dp)) {
        val maxT = items.maxOf { it.temp }.coerceAtLeast(currentTemp + 1).toFloat()
        val minT = items.minOf { it.temp }.coerceAtMost(currentTemp - 1).toFloat()
        val span = max(1f, maxT - minT)
        val points = items.mapIndexed { i, it -> Offset(i * size.width / max(1, items.lastIndex), size.height - ((it.temp - minT) / span) * size.height) }
        val path = Path().apply { points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
        drawPath(path, Color(0xFFFFA726), style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        points.forEachIndexed { i, p -> drawCircle(Color.White, radius = if (i == 0) 6f else 4f, center = p); drawCircle(Color(0xFFFFA726), radius = 3f, center = p) }
    }
}

@Composable private fun DailyForecastCard(days: List<DailyForecast>, expanded: Boolean, onExpand: () -> Unit) {
    WeatherSection("未来天气", if (expanded) "已展开 15 天" else "未来 7 天") {
        Column {
            days.forEachIndexed { index, day ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.width(58.dp)) { Text(day.weekDay.ifBlank { if (index == 0) "今天" else "第${index + 1}天" }, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp); Text(day.date.takeLast(5), color = Color.White.copy(.5f), fontSize = 9.sp) }
                    Icon(weatherIcon(day.iconDay), contentDescription = null, modifier = Modifier.width(40.dp).size(22.dp), tint = Color.White)
                    Text(day.conditionDay.ifBlank { "天气" }, color = Color.White.copy(.82f), fontSize = 11.sp, modifier = Modifier.weight(1f))
                    Text("${day.tempMin}° / ${day.tempMax}°", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Spacer(Modifier.width(8.dp)); Text("${day.pop}%", color = if (day.pop >= 60) Color(0xFFFFAB91) else Color.White.copy(.55f), fontSize = 10.sp)
                }
                if (index < days.lastIndex) HorizontalDivider(color = Color.White.copy(.08f))
            }
            TextButton(onClick = onExpand, modifier = Modifier.fillMaxWidth()) { Text(if (expanded) "收起" else "查看更多天气") }
        }
    }
}

@Composable private fun MetricCard(title: String, value: String, subtitle: String, modifier: Modifier = Modifier) {
    WeatherSection(title, subtitle, modifier) {
        Text(
            value,
            color = Color.White,
            fontSize = 24.sp,
            lineHeight = 27.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 10.dp, end = 10.dp, bottom = 3.dp)
        )
    }
}

@Composable private fun WindCompassCard(current: CurrentWeather, modifier: Modifier) {
    WeatherSection("风向风力", current.windScale, modifier) {
        Box(Modifier.fillMaxWidth().height(122.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(86.dp)) {
                drawCircle(Color.White.copy(.07f), style = Stroke(2f))
                drawCircle(Color.White.copy(.16f), radius = size.minDimension * .34f, style = Stroke(1f))
                val deg = when (current.windDir.substring(0, min(1, current.windDir.length))) { "东" -> 90f; "南" -> 180f; "西" -> 270f; else -> 0f }
                val rad = Math.toRadians((deg - 90).toDouble())
                val center = Offset(size.width / 2, size.height / 2)
                val end = Offset(center.x + cos(rad).toFloat() * 29f, center.y + sin(rad).toFloat() * 29f)
                drawLine(Color(0xFFFFB74D), center, end, 5f, cap = StrokeCap.Round)
                drawCircle(Color.White, 4f, center)
            }
            Text(current.windDir.ifBlank { "北风" }, color = Color.White, fontSize = 11.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp))
        }
    }
}

@Composable private fun UvCard(index: Int, modifier: Modifier) {
    WeatherSection("紫外线", when { index >= 8 -> "极强"; index >= 6 -> "很强"; index >= 3 -> "中等"; else -> "较弱" }, modifier) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) { Text("UV $index", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold); LinearProgressIndicator({ com.toolbox.allinone.ui.animation.safeProgress(index / 11f) }, Modifier.fillMaxWidth(), color = Color(0xFFFFCA28), trackColor = Color.White.copy(.10f)); Spacer(Modifier.height(6.dp)) }
    }
}

@Composable private fun PressureCard(pressure: Int, modifier: Modifier) {
    WeatherSection("气压", "趋势", modifier) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Gauge(pressure); Spacer(Modifier.width(10.dp)); Column { Text("${pressure.coerceAtLeast(0)} hPa", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp); Text("当前气压", color = Color.White.copy(.55f), fontSize = 10.sp) } }
    }
}

@Composable private fun Gauge(value: Int) {
    Canvas(Modifier.size(70.dp)) {
        val stroke = Stroke(width = 8f, cap = StrokeCap.Round)
        drawArc(Color.White.copy(.12f), 135f, 270f, false, style = stroke)
        val progress = com.toolbox.allinone.ui.animation.safeProgress((value - 970f) / 90f)
        drawArc(Color(0xFF64B5F6), 135f, 270f * progress, false, style = stroke)
        val a = Math.toRadians((135 + 270 * progress - 180).toDouble())
        val c = Offset(size.width / 2, size.height / 2); val e = Offset(c.x + cos(a).toFloat() * 25, c.y + sin(a).toFloat() * 25)
        drawLine(Color.White, c, e, 3f, cap = StrokeCap.Round)
    }
}

@Composable private fun AirQualityGauge(aqi: AirQuality?, provider: String) {
    WeatherSection("空气质量", "AQI · PM2.5 · PM10 · SO₂") {
        if (aqi == null) {
            val unsupported = provider in setOf("openmeteo", "visualcrossing", "weatherapi", "custom")
            Text(if (unsupported) "当前数据源未提供空气质量数据" else "暂无 AQI 数据", color = Color.White.copy(.7f), modifier = Modifier.padding(14.dp))
            return@WeatherSection
        }
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(94.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) { drawArc(Color.White.copy(.10f), -90f, 360f, false, style = Stroke(9f)); drawArc(qualityColor(aqi.aqi), -90f, 360f * (aqi.aqi.coerceIn(0, 300) / 300f), false, style = Stroke(9f, cap = StrokeCap.Round)) }
                Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("${aqi.aqi}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp); Text(aqi.category, color = qualityColor(aqi.aqi), fontSize = 10.sp) }
            }
            Spacer(Modifier.width(16.dp)); Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(18.dp)) { Pollutant("PM2.5", aqi.pm25); Pollutant("PM10", aqi.pm10); Pollutant("SO₂", aqi.so2); Pollutant("O₃", aqi.o3) }
        }
    }
}

@Composable private fun Pollutant(name: String, value: Double) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("${value.toInt()}", color = Color.White, fontWeight = FontWeight.Bold); Text(name, color = Color.White.copy(.52f), fontSize = 10.sp) } }

@Composable private fun SunriseSunsetCard(sunrise: String, sunset: String) {
    WeatherSection("日出日落", "今日光照") {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.weight(1f).height(64.dp)) { drawArc(Color.White.copy(.10f), 180f, 180f, false, style = Stroke(4f)); drawCircle(Color(0xFFFFC107), 6f, Offset(size.width * .5f, size.height * .2f)) }
            Column(horizontalAlignment = Alignment.End) { Text("日出 $sunrise", color = Color.White, fontSize = 12.sp); Text("日落 $sunset", color = Color.White.copy(.7f), fontSize = 12.sp) }
        }
    }
}

@Composable private fun MoonPhaseCard() {
    WeatherSection("夜晚月相", "点击预览月相变化") {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.DarkMode, contentDescription = "月相", tint = Color.White, modifier = Modifier.size(44.dp)); Spacer(Modifier.width(14.dp)); Column { Text("今晚月相", color = Color.White, fontWeight = FontWeight.Bold); Text("适合夜间观测 · 轻触可播放动画", color = Color.White.copy(.55f), fontSize = 10.sp) }
        }
    }
}

@Composable private fun LifeIndexGrid(items: List<LifeIndex>) {
    WeatherSection("生活指数", if (items.isEmpty()) "当前数据源未提供生活指数" else "服务商返回的生活建议") {
        if (items.isEmpty()) {
            Text("暂无可验证的生活指数数据，不显示默认的“适宜”建议。", color = Color.White.copy(.68f), modifier = Modifier.padding(14.dp))
        } else Column(Modifier.padding(10.dp)) {
            items.take(8).chunked(4).forEach { row -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { row.forEach { index ->
                        val name = index.name
                        val desc = index.category
                        Surface(Modifier.weight(1f).padding(3.dp), color = Color.White.copy(.06f), shape = RoundedCornerShape(14.dp)) { Column(Modifier.padding(10.dp)) { Text(name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 11.sp); Text(desc, color = Color.White.copy(.55f), fontSize = 9.sp, maxLines = 2) } } } } }
        }
    }
}

@Composable private fun AlertCard(alert: WeatherAlert) { WeatherSection("天气预警", alert.level.ifBlank { alert.type }) { Text(alert.content, color = Color.White.copy(.82f), fontSize = 12.sp, modifier = Modifier.padding(14.dp)) } }

@Composable private fun WeatherSection(title: String, subtitle: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0E2537).copy(.68f)),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(.14f))
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(subtitle, color = Color.White.copy(.52f), fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CitySearchSheet(onDismiss: () -> Unit, onCitySelected: (CityInfo) -> Unit) {
    var query by remember { mutableStateOf("") }
    var remote by remember { mutableStateOf(emptyList<CityInfo>()) }
    var geoResults by remember { mutableStateOf(emptyList<CityInfo>()) }
    var loading by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val apiSettings = remember { WeatherProviderSettingsStore.load(context) }
    val service = remember {
        WeatherService(apiSettings.activeKey, apiSettings.provider, apiSettings.customUrl, apiSettings.customKeyParam, apiSettings.customKeyHeader, apiSettings.qweatherHost)
    }
    val scope = rememberCoroutineScope()
    var locating by remember { mutableStateOf(false) }
    val local = remember(query) { if (query.isBlank()) emptyList() else ChinaCities.search(query).map { CityInfo(it.name, it.province, it.adcode, it.lat, it.lon, it.district, it.town) } }
    val chromeVisible = LocalQfBottomChromeVisible.current
    BackHandler(onBack = onDismiss)
    LaunchedEffect(query) {
        if (query.length >= 2 && local.isEmpty()) {
            loading = true
            geoResults = PreciseLocationResolver.resolveName(context, query)
            remote = if (geoResults.isEmpty()) runCatching { service.searchCity(query) }.getOrDefault(emptyList()) else emptyList()
            loading = false
        } else {
            geoResults = emptyList()
            remote = emptyList()
        }
    }
    Scaffold(topBar = { QfTopAppBar(
        title = { Text("选择地区") },
        navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Default.ArrowBack, "返回") } },
        actions = {
            TextButton(enabled = !locating, onClick = {
                scope.launch {
                    locating = true
                    val city = PreciseLocationResolver.resolve(context)
                    locating = false
                    if (city != null) onCitySelected(city)
                }
            }) { Text(if (locating) "定位中" else "定位到乡镇") }
        }
    ) }) { p ->
        Column(Modifier.fillMaxSize().padding(p).padding(16.dp).padding(bottom = if (chromeVisible) 84.dp else 0.dp)) {
            MochiTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), placeholder = "搜索省 / 市 / 县", singleLine = true, leading = { Icon(Icons.Default.Search, null) })
            Spacer(Modifier.height(12.dp))
            if (loading) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { QfLoadingPulse(Modifier.size(12.dp)); LinearProgressIndicator(Modifier.weight(1f)) }
            val results = when { local.isNotEmpty() -> local; geoResults.isNotEmpty() -> geoResults; else -> remote }
            LazyColumn { items(results, key = { "${it.adcode}:${it.name}" }) { c -> ListItem(headlineContent = { Text(c.name) }, supportingContent = { Text(listOf(c.province, c.district, c.adcode).filter { it.isNotBlank() }.distinct().joinToString(" · ")) }, leadingContent = { Icon(Icons.Default.LocationOn, null) }, modifier = Modifier.clickable { onCitySelected(c) }) } }
        }
    }
}

/** 明确展示当前服务能提供哪些数据，避免切换后才发现预警/生活指数缺失。 */
@Composable
private fun ProviderCapabilityCard(provider: String) {
    val rows = when (provider) {
        "qweather", "auto" -> listOf(
            Triple("实时 / 小时 / 逐日", "完整", true),
            Triple("空气质量", "和风 AQI（需 Key）", true),
            Triple("官方预警", "和风预警（需 Key）", true),
            Triple("生活指数", "和风生活指数（需 Key）", true),
        )
        "openmeteo" -> listOf(
            Triple("实时 / 小时 / 逐日", "完整", true),
            Triple("空气质量", "Open-Meteo US AQI", true),
            Triple("官方预警", "未接入", false),
            Triple("生活指数", "未接入", false),
        )
        "metno" -> listOf(
            Triple("实时 / 小时", "MET Norway", true),
            Triple("逐日 / 日出日落 / UV", "Open-Meteo 补足", true),
            Triple("空气质量", "Open-Meteo US AQI", true),
            Triple("官方预警 / 生活指数", "未接入", false),
        )
        "visualcrossing", "weatherapi" -> listOf(
            Triple("实时 / 小时 / 逐日", "完整", true),
            Triple("空气质量", "Open-Meteo US AQI", true),
            Triple("官方预警", "未接入", false),
            Triple("生活指数", "未接入", false),
        )
        "caiyun" -> listOf(
            Triple("实时 / 48 小时 / 15 日", "国内天气接口", true),
            Triple("空气质量", "国内 AQI（中国标准）", true),
            Triple("官方预警", "公共预警接口", true),
            Triple("生活指数", "紫外线 / 穿衣 / 舒适度 / 洗车 / 感冒", true),
        )
        "custom" -> listOf(
            Triple("实时", "自定义接口", true),
            Triple("小时 / 逐日", "Open-Meteo 补足", true),
            Triple("空气质量", "Open-Meteo US AQI", true),
            Triple("官方预警 / 生活指数", "未接入", false),
        )
        else -> emptyList()
    }
    QfTintedSurface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .55f),
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("当前服务能力", fontWeight = FontWeight.SemiBold)
            rows.forEach { (name, detail, available) ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(name, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Text(
                        detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (available) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (available) FontWeight.Medium else FontWeight.Normal,
                    )
                }
            }
            Text(
                "“Open-Meteo 补足”表示该部分使用 Open-Meteo 的免 Key 数据；不会把补足数据伪装成主服务返回。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherSettingsSheet(
    settings: WeatherProviderSettings,
    onDismiss: () -> Unit,
    onSave: (WeatherProviderSettings) -> Unit,
    testCity: CityInfo = CityInfo(),
    onTestConnection: (suspend (WeatherProviderSettings, CityInfo) -> WeatherConnectionTestResult)? = null,
) {
    val testScope = rememberCoroutineScope()
    var testingConnection by remember { mutableStateOf(false) }
    var connectionTestResult by remember { mutableStateOf<WeatherConnectionTestResult?>(null) }
    var selected by remember(settings.provider) { mutableStateOf(settings.provider) }
    var qweatherKey by remember(settings.qweatherKey) { mutableStateOf(settings.qweatherKey) }
    var weatherApiKey by remember(settings.weatherApiKey) { mutableStateOf(settings.weatherApiKey) }
    var customKey by remember(settings.customKey) { mutableStateOf(settings.customKey) }
    var url by remember(settings.customUrl) { mutableStateOf(settings.customUrl) }
    var param by remember(settings.customKeyParam) { mutableStateOf(settings.customKeyParam) }
    BackHandler(onBack = onDismiss)
    var header by remember(settings.customKeyHeader) { mutableStateOf(settings.customKeyHeader) }
    var host by remember(settings.qweatherHost) { mutableStateOf(settings.qweatherHost) }
    var revealKey by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("天气 API 管理") },
                navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Default.ArrowBack, "返回") } }
            )
        }
    ) { insets ->
        LazyColumn(
            Modifier.fillMaxSize().padding(insets).padding(horizontal = 16.dp, vertical = 12.dp),
            contentPadding = PaddingValues(bottom = if (LocalQfBottomChromeVisible.current) 84.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                QfTintedSurface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = .48f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("数据源管理", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("每个服务独立保存密钥。未完成接口适配的服务不会显示为可选项，避免切换后请求失败或混用数据。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                Text("选择天气服务", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                val choices = listOf(
                    Triple("auto", "自动模式", "和风天气优先；失败时回退 Open-Meteo"),
                    Triple("qweather", "和风天气", "devapi.qweather.com / 专属 Host；中国地区数据，需要 Key"),
                    Triple("openmeteo", "Open-Meteo", "api.open-meteo.com/v1 · 免 Key；实时、小时、逐日与地理编码，限非商业用途"),
                    Triple("metno", "MET Norway", "api.met.no · 免 Key；全球模型，逐日/日出日落与 AQI 由 Open-Meteo 补足"),
                    Triple("visualcrossing", "Visual Crossing", "weather.visualcrossing.com/.../timeline · 免 Key 公平使用入口"),
                    Triple("weatherapi", "WeatherAPI.com", "api.weatherapi.com/v1 · 免费层 100,000 次/月、3 日预报，需要独立 Key"),
                    Triple("caiyun", "国内天气接口", "国内气象与预警公共接口 · 免 Key；实时、48 小时、15 日、AQI、预警、生活指数"),
                    Triple("custom", "自定义接口", "使用兼容当前 CurrentWeather 字段的 HTTPS JSON 接口")
                )
                choices.forEach { (id, title, summary) ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { selected = id },
                        shape = QfCardDefaults.shape,
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected == id) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
                        ),
                        border = if (selected == id) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null
                    ) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = selected == id, onClick = { selected = id })
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(title, fontWeight = FontWeight.SemiBold)
                                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            when (id) {
                                "openmeteo", "visualcrossing", "metno", "caiyun" -> Text("免 Key", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                                "weatherapi" -> Text("需 Key", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
            item {
                ProviderCapabilityCard(selected)
            }
            if (selected == "auto" || selected == "qweather") {
                item {
                    Text("和风天气凭据", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    MochiTextField(
                        value = host, onValueChange = { host = it }, modifier = Modifier.fillMaxWidth(),
                        placeholder = "专属 API Host（xxx.xy.qweatherapi.com）", singleLine = true,
                        supportingText = "填写开发者控制台分配的 Host；不要填写路径或 Key。"
                    )
                    MochiTextField(
                        value = qweatherKey, onValueChange = { qweatherKey = it }, modifier = Modifier.fillMaxWidth(),
                        placeholder = "和风天气 API Key", singleLine = true,
                        secure = !revealKey, onRevealChange = { revealKey = it },
                        supportingText = "密钥只保存在本机加密保管箱，不写入普通设置或备份。"
                    )
                }
            }
            if (selected == "weatherapi") {
                item {
                    Text("WeatherAPI.com 凭据", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    MochiTextField(
                        value = weatherApiKey, onValueChange = { weatherApiKey = it }, modifier = Modifier.fillMaxWidth(),
                        placeholder = "WeatherAPI.com API Key", singleLine = true,
                        secure = !revealKey, onRevealChange = { revealKey = it },
                        supportingText = "使用独立加密槽位保存，不与和风天气或自定义接口共用密钥。"
                    )
                    QfTintedSurface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .65f),
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("免费层能力说明", fontWeight = FontWeight.SemiBold)
                            Text("接口地址：api.weatherapi.com/v1。官方免费层当前标注每月 100,000 次调用、3 日预报；当前已适配实时天气、逐小时预报、未来 3 日预报和城市搜索。为避免把套餐受限功能误标为可用，本版本请求未启用 AQI / alerts，空气质量、官方预警和生活指数会明确显示未提供。套餐规则以服务商控制台为准。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (selected == "custom") {
                item {
                    Text("自定义服务", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    MochiTextField(
                        value = url, onValueChange = { url = it }, modifier = Modifier.fillMaxWidth(),
                        placeholder = "HTTPS 请求地址：https://example.com/weather?lat={lat}&lon={lon}",
                        singleLine = false, maxLines = 3,
                        supportingText = "支持占位符：{lat}、{lon}、{city}、{key}。必须使用 HTTPS。"
                    )
                    MochiTextField(
                        value = customKey, onValueChange = { customKey = it }, modifier = Modifier.fillMaxWidth(),
                        placeholder = "自定义服务 Key", singleLine = true,
                        secure = !revealKey, onRevealChange = { revealKey = it },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MochiTextField(value = param, onValueChange = { param = it }, modifier = Modifier.weight(1f), placeholder = "Key 参数名", singleLine = true)
                        MochiTextField(value = header, onValueChange = { header = it }, modifier = Modifier.weight(1f), placeholder = "认证请求头（可选）", singleLine = true)
                    }
                    Text("认证头只会附加到这一条自定义请求，不会发送到 Open-Meteo 的回退或城市搜索请求。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (selected == "openmeteo" || selected == "visualcrossing" || selected == "metno" || selected == "caiyun") {
                item {
                    QfTintedSurface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .65f),
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                when (selected) {
                                    "openmeteo" -> "Open-Meteo · 免 Key"
                                    "metno" -> "MET Norway · 免 Key"
                                    "caiyun" -> "国内天气接口 · 免 Key"
                                    else -> "Visual Crossing · 免 Key 公平使用入口"
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                when (selected) {
                                    "openmeteo" -> "已适配实时天气、逐小时预报、逐日预报、城市地理编码与 Open-Meteo 空气质量。免费接口仅限非商业用途，官方建议每日请求量低于 10,000 次，需按条款注明数据来源。官方预警和生活指数未接入。"
                                    "metno" -> "已适配 MET Norway 实时天气与逐小时预报，逐日、日出日落、UV 和 AQI 由 Open-Meteo 补足。MET Norway 要求请求携带可识别的 User-Agent；数据按 CC BY 4.0 署名，免费层有公平使用限制。官方预警和生活指数未接入。"
                                    "caiyun" -> "免 Key 公共天气与预警接口：天气预报 + 天气预警。已适配实时天气、48 小时逐小时、15 日逐日、中国标准 AQI、官方预警与 5 项生活指数；无需填写密钥。公共入口可用性取决于服务方，若返回异常会自动在诊断里标注。"
                                    else -> "已适配实时天气、逐小时预报和逐日预报。免 Key 请求采用 IP 公平使用策略，官方未给出固定的永久免费请求数；高频或复杂请求可能触发限流。建议低频刷新，当前使用 15 分钟内存缓存。空气质量、官方预警和生活指数未接入。数据展示区会标注 Visual Crossing 来源。"
                                },
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item {
                if (selected == "weatherapi" && weatherApiKey.isBlank()) {
                    Text("请先填写 WeatherAPI.com API Key 后再保存。", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
                if (selected == "qweather" && qweatherKey.isBlank()) {
                    Text("请先填写和风天气 API Key 后再保存。", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
                val candidateSettings = WeatherProviderSettings(
                    selected, qweatherKey.trim(), customKey.trim(), url.trim(),
                    param.trim().ifBlank { "key" }, header.trim(), host.trim(), weatherApiKey.trim()
                )
                if (onTestConnection != null) {
                    OutlinedButton(
                        onClick = {
                            testScope.launch {
                                testingConnection = true
                                connectionTestResult = null
                                connectionTestResult = runCatching { onTestConnection(candidateSettings, testCity) }
                                    .getOrElse { error -> WeatherConnectionTestResult(false, WeatherProviderSettingsStore.displayName(selected), message = error.message?.take(120) ?: "连通性测试失败") }
                                testingConnection = false
                            }
                        },
                        enabled = !testingConnection && (testCity.lat != 0.0 || testCity.lon != 0.0),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (testingConnection) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (testingConnection) "正在测试实时天气接口…" else "测试当前配置连通性")
                    }
                    connectionTestResult?.let { result ->
                        val testContainer = if (result.success) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = .65f) else MaterialTheme.colorScheme.errorContainer.copy(alpha = .65f)
                        val testContent = if (result.success) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer
                        QfTintedSurface(color = testContainer, contentColor = testContent) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(if (result.success) "接口测试成功" else "接口测试失败", fontWeight = FontWeight.SemiBold, color = if (result.success) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer)
                                Text("数据源：${result.sourceLabel} · ${result.elapsedMs} ms${result.httpStatus?.let { " · HTTP $it" } ?: ""}", style = MaterialTheme.typography.bodySmall)
                                Text(result.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (testCity.lat == 0.0 && testCity.lon == 0.0) {
                        Text("请先选择或定位城市，再测试数据源连通性。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Button(
                    onClick = {
                        if (selected == "custom" && !url.startsWith("https://", ignoreCase = true)) return@Button
                        onSave(candidateSettings)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = (selected != "custom" || url.startsWith("https://", ignoreCase = true)) &&
                        (selected != "weatherapi" || weatherApiKey.isNotBlank()) &&
                        (selected != "qweather" || qweatherKey.isNotBlank())
                ) { Text("保存配置并刷新天气") }
                Text("不同数据源的地区覆盖、免费额度和功能范围不同；未接入的空气质量、官方预警与生活指数会明确显示不可用，不会混用其他服务数据。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
