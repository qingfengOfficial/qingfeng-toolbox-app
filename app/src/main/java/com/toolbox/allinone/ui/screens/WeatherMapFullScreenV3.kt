package com.toolbox.allinone.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.toolbox.allinone.weather.CityInfo
import com.toolbox.allinone.weather.ChinaMapLoader
import com.toolbox.allinone.weather.WeatherMapPoint
import com.toolbox.allinone.weather.WeatherMapService
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private fun mapScreenPoint(base: Offset, canvas: Size, zoom: Float, pan: Offset): Offset {
    val cx = canvas.width / 2f
    val cy = canvas.height / 2f
    return Offset(cx + (base.x - cx) * zoom + pan.x, cy + (base.y - cy) * zoom + pan.y)
}

private fun clampMapPan(pan: Offset, canvas: Size, zoom: Float): Offset {
    if (canvas.width <= 0f || canvas.height <= 0f) return Offset.Zero
    val maxX = max(0f, canvas.width * (zoom - 1f) / 2f + canvas.width * 0.12f)
    val maxY = max(0f, canvas.height * (zoom - 1f) / 2f + canvas.height * 0.12f)
    return Offset(pan.x.coerceIn(-maxX, maxX), pan.y.coerceIn(-maxY, maxY))
}

private fun fmt(value: Double, digits: Int = 0, suffix: String = ""): String? {
    if (!value.isFinite()) return null
    return String.format(Locale.US, "%.${digits}f%s", value, suffix)
}

private fun friendlyTime(raw: String): String {
    val value = raw.trim()
    if (value.isBlank()) return ""
    return if (value.contains('T')) value.substringAfter('T').take(5) else value.take(5)
}

/**
 * 全屏全国天气地图：真实在线栅格瓦片底图（不跳转外部地图 App），支持双指缩放/单指拖动、
 * 点击选中最近省会/首府、定位当前城市、六类指标图层与 34 个省级点位，并可回填到天气首页。
 * 数据与首页地图卡共用 [WeatherMapService] 缓存。
 */
@Composable
fun WeatherMapFullScreenV3(
    currentCity: CityInfo,
    onPickCity: (CityInfo) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val geometry = remember { ChinaMapLoader.load(context) }
    val textMeasurer = rememberTextMeasurer()
    var snapshot by remember { mutableStateOf(WeatherMapService.peek(context)) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var refreshTick by remember { mutableStateOf(0) }
    var layer by remember { mutableStateOf(MapLayer.TEMP) }
    var selectedProvince by remember {
        mutableStateOf(currentCity.province.ifBlank { currentCity.name }.ifBlank { "北京" })
    }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    BackHandler(onBack = onDismiss)

    LaunchedEffect(refreshTick) {
        loading = true
        error = ""
        WeatherMapService.load(context, force = refreshTick > 0).fold(
            onSuccess = { snapshot = it },
            onFailure = { error = it.message?.take(60)?.ifBlank { "全国天气加载失败" } ?: "全国天气加载失败" },
        )
        loading = false
    }

    val data = snapshot
    val pointByProvince = remember(data) { data?.points?.associateBy { it.province }.orEmpty() }
    val provinceNames = remember(geometry, data) {
        geometry?.provinces?.map { it.name }.orEmpty().ifEmpty { data?.points?.map { it.province }.orEmpty() }
    }
    val activeProvince = selectedProvince.takeIf { provinceNames.isEmpty() || it in provinceNames }
        ?: provinceNames.firstOrNull() ?: "北京"
    val activePoint = pointByProvince[activeProvince]

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF071A2B), Color(0xFF0A2438), Color(0xFF06121E))
                    )
                ),
        ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.09f)),
            ) {
                Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "关闭全屏地图", tint = Color.White)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("全国天气地图", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                val updated = data?.let {
                    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(it.updatedAt)) +
                        if (it.fromCache) " · 缓存" else ""
                } ?: "尚未加载"
                Text(
                    "$updated · 真实瓦片地图 · 双指缩放 / 拖动",
                    color = Color.White.copy(alpha = 0.58f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (zoom > 1.05f) {
                Surface(
                    onClick = { zoom = 1f; pan = Offset.Zero },
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF256A8F).copy(alpha = 0.88f),
                    modifier = Modifier.height(36.dp),
                ) {
                    Box(Modifier.padding(horizontal = 11.dp), contentAlignment = Alignment.Center) {
                        Text("复位", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.width(6.dp))
            }
            IconButton(
                onClick = { refreshTick++ },
                enabled = !loading,
                modifier = Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.09f)),
            ) {
                if (loading) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Icon(Icons.Default.Refresh, contentDescription = "刷新", tint = Color.White, modifier = Modifier.size(19.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        // 图层选择（横向滚动）
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MapLayer.values().forEach { item ->
                val selected = item == layer
                Box(
                    Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) Color.White else Color.White.copy(alpha = 0.09f))
                        .border(
                            1.dp,
                            if (selected) Color.White.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.12f),
                            RoundedCornerShape(50),
                        )
                        .clickable { layer = item },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        item.label,
                        color = if (selected) Color(0xFF0E2537) else Color.White.copy(alpha = 0.86f),
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        // 地图舞台
        val mapShape = RoundedCornerShape(20.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(mapShape)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF0B2236).copy(alpha = 0.94f), Color(0xFF061522).copy(alpha = 0.98f))
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.12f), mapShape)
                .onSizeChanged { boxSize = it },
        ) {
            // R143：真实在线栅格瓦片地图（高德路网/地名为主，OSM 兜底），支持双指缩放、拖动与选城市。
            WeatherRealTileMap(
                points = data?.points.orEmpty(),
                layer = layer,
                selectedProvince = activeProvince,
                activePoint = activePoint,
                currentCity = currentCity,
                onSelectProvince = { selectedProvince = it },
                modifier = Modifier.fillMaxSize(),
                interactive = true,
            )
            // 加载/错误提示叠层
            if (loading && data == null) {
                Row(
                    Modifier.align(Alignment.Center).clip(RoundedCornerShape(50)).background(Color(0xFF123A55).copy(alpha = 0.92f))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text("正在加载全国天气…", color = Color.White, fontSize = 12.sp)
                }
            }
            if (error.isNotBlank()) {
                Text(
                    error,
                    color = Color(0xFFFFCC80),
                    fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp)
                        .clip(RoundedCornerShape(50)).background(Color(0xFF061522).copy(alpha = 0.85f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // 指标图例
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            layerLegend(layer).forEach { (label, color) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(9.dp).clip(RoundedCornerShape(3.dp)).background(color))
                    Spacer(Modifier.width(4.dp))
                    Text(label, color = Color.White.copy(alpha = 0.68f), fontSize = 10.sp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        // 省份快选（辅助点击地图选省，单手也能操作）
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            provinceNames.forEach { name ->
                val selected = name == activeProvince
                Box(
                    Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) Color(0xFF256A8F) else Color.White.copy(alpha = 0.07f))
                        .border(1.dp, Color.White.copy(alpha = if (selected) 0.5f else 0.10f), RoundedCornerShape(50))
                        .clickable { selectedProvince = name },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        name,
                        color = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 11.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        // 选中省份完整数据面板
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 230.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White.copy(alpha = 0.06f))
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (activePoint == null || data == null) {
                Text("选择省份后查看实时天气数据", color = Color.White.copy(alpha = 0.62f), fontSize = 12.sp)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${activePoint.province} · ${activePoint.city}",
                            color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            listOfNotNull(
                                wmoLabel(activePoint.weatherCode).takeIf { it.isNotBlank() },
                                layerDetail(activePoint, data),
                            ).distinct().joinToString(" · "),
                            color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (activePoint.temp.isFinite()) {
                        Text(
                            "${activePoint.temp.toInt()}°",
                            color = Color.White,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                val metrics = buildList {
                    fmt(activePoint.feelsLike, 0, "°")?.let { add("体感" to it) }
                    if (activePoint.humidity in 0..100) add("湿度" to "${activePoint.humidity}%")
                    fmt(activePoint.precipitation, 1, " mm")?.let { add("降水" to it) }
                    if (activePoint.precipProbabilityMax in 0..100) add("降水概率" to "${activePoint.precipProbabilityMax}%")
                    if (activePoint.cloudCover in 0..100) add("云量" to "${activePoint.cloudCover}%")
                    fmt(activePoint.pressure, 0, " hPa")?.let { add("气压" to it) }
                    if (activePoint.windSpeed.isFinite()) {
                        val dir = windDirectionLabel(activePoint.windDirection)
                        add("风向" to dir.ifBlank { "—" })
                        add("风速" to "${windScaleOf(activePoint.windSpeed.toFloat())}级 ${String.format(Locale.US, "%.0f", activePoint.windSpeed)} km/h")
                    }
                    fmt(activePoint.windGust, 0, " km/h")?.let { add("阵风" to it) }
                    fmt(activePoint.dewPoint, 0, "°")?.let { add("露点" to it) }
                    if (activePoint.tempMax.isFinite() && activePoint.tempMin.isFinite()) {
                        add("今日高低温" to "${activePoint.tempMax.toInt()}° / ${activePoint.tempMin.toInt()}°")
                    }
                    fmt(activePoint.uvIndexMax, 1)?.let { add("紫外线峰值" to it) }
                    fmt(activePoint.visibilityKm, 1, " km")?.let { add("能见度" to it) }
                    if (activePoint.isDay == 0 || activePoint.isDay == 1) add("昼夜" to if (activePoint.isDay == 1) "白天" else "夜间")
                    fmt(activePoint.rain, 1, " mm")?.let { add("降雨" to it) }
                    fmt(activePoint.showers, 1, " mm")?.let { if (it != "0.0 mm") add("阵雨" to it) }
                    fmt(activePoint.snowfall, 1, " cm")?.let { if (it != "0.0 cm") add("降雪" to it) }
                    fmt(activePoint.surfacePressure, 0, " hPa")?.let { add("本站气压" to it) }
                    friendlyTime(activePoint.sunrise).takeIf { it.isNotBlank() }?.let { add("日出" to it) }
                    friendlyTime(activePoint.sunset).takeIf { it.isNotBlank() }?.let { add("日落" to it) }
                    runCatching {
                        val fmtTime = java.text.SimpleDateFormat("HH:mm", Locale.US)
                        val rise = fmtTime.parse(friendlyTime(activePoint.sunrise))
                        val set = fmtTime.parse(friendlyTime(activePoint.sunset))
                        if (rise != null && set != null) {
                            val minutes = ((set.time - rise.time) / 60000L).let { if (it < 0) it + 24 * 60 else it }
                            add("昼长" to "${minutes / 60}小时${minutes % 60}分")
                        }
                    }
                    if (activePoint.hasAqi) add("空气质量" to "${activePoint.aqi} ${aqiCategory(activePoint.aqi)}")
                    if (activePoint.europeanAqi >= 0) add("欧洲 AQI" to activePoint.europeanAqi.toString())
                    fmt(activePoint.pm25, 1, " μg/m³")?.let { add("PM2.5" to it) }
                    fmt(activePoint.pm10, 1, " μg/m³")?.let { add("PM10" to it) }
                    fmt(activePoint.ozone, 0, " μg/m³")?.let { add("臭氧 O₃" to it) }
                    fmt(activePoint.no2, 0, " μg/m³")?.let { add("二氧化氮 NO₂" to it) }
                    fmt(activePoint.so2, 0, " μg/m³")?.let { add("二氧化硫 SO₂" to it) }
                    fmt(activePoint.co, 0, " μg/m³")?.let { add("一氧化碳 CO" to it) }
                }
                if (metrics.isEmpty()) {
                    Text("该点位暂无更多指标", color = Color.White.copy(alpha = 0.58f), fontSize = 11.sp)
                } else {
                    metrics.chunked(3).forEach { rowItems ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowItems.forEach { (label, value) ->
                                Column(
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White.copy(alpha = 0.055f))
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                ) {
                                    Text(label, color = Color.White.copy(alpha = 0.52f), fontSize = 9.sp, maxLines = 1)
                                    Text(
                                        value,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            repeat(3 - rowItems.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = {
                            val target = currentCity.province.ifBlank { currentCity.name }
                            if (target in provinceNames) selectedProvince = target
                            val shape = geometry?.provinces?.firstOrNull { it.name == selectedProvince }
                            val cw = boxSize.width.toFloat()
                            val ch = boxSize.height.toFloat()
                            if (geometry != null && shape != null && cw > 0f && ch > 0f) {
                                val fit = fitMap(cw, ch, geometry.width, geometry.height)
                                val base = if (currentCity.lat.isFinite() && currentCity.lon.isFinite() &&
                                    currentCity.lat in 0.0..60.0 && currentCity.lon in 70.0..140.0
                                ) {
                                    fit.toPx(ChinaMapLoader.project(currentCity.lat, currentCity.lon))
                                } else {
                                    fit.toPx(shape.label)
                                }
                                val targetZoom = 2.4f
                                zoom = targetZoom
                                pan = clampMapPan(
                                    Offset(-(base.x - cw / 2f) * targetZoom, -(base.y - ch / 2f) * targetZoom),
                                    Size(cw, ch),
                                    targetZoom,
                                )
                            }
                        },
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.09f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier.weight(1f).height(40.dp),
                    ) {
                        Row(
                            Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.MyLocation, contentDescription = null, tint = Color(0xFFFFD54F), modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("定位当前城市", color = Color(0xFFFFD54F), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                    Surface(
                        onClick = {
                            scope.launch {
                                WeatherMapService.cityInfoFor(context, activePoint.province)?.let(onPickCity)
                            }
                        },
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF256A8F),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
                        modifier = Modifier.weight(1f).height(40.dp),
                    ) {
                        Row(
                            Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "查看 ${activePoint.city} 天气 →",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
        }
    }
}
