package com.toolbox.allinone.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.input.pointer.pointerInput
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
import com.toolbox.allinone.weather.CityInfo
import com.toolbox.allinone.weather.ChinaMapLoader
import com.toolbox.allinone.weather.WeatherMapPoint
import com.toolbox.allinone.weather.WeatherMapService
import com.toolbox.allinone.weather.WeatherMapSnapshot
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

/** 天气地图图层（指标切换 + 分级图例）。 */
internal enum class MapLayer(val label: String, val unit: String) {
    TEMP("气温", "°C"),
    FEELS("体感", "°C"),
    PRECIP("降水", "mm"),
    AQI("空气", "US AQI"),
    WIND("风力", "级"),
    PRESSURE("气压", "hPa"),
}

internal fun layerValue(point: WeatherMapPoint, layer: MapLayer): Float? = when (layer) {
    MapLayer.TEMP -> if (point.temp.isFinite()) point.temp.toFloat() else null
    MapLayer.FEELS -> if (point.feelsLike.isFinite()) point.feelsLike.toFloat() else null
    MapLayer.PRECIP -> if (point.precipitation.isFinite()) point.precipitation.toFloat() else null
    MapLayer.AQI -> if (point.hasAqi) point.aqi.toFloat() else null
    MapLayer.WIND -> if (point.windSpeed.isFinite()) point.windSpeed.toFloat() else null
    MapLayer.PRESSURE -> if (point.pressure.isFinite()) point.pressure.toFloat() else null
}

internal fun layerColor(value: Float?, layer: MapLayer): Color {
    if (value == null) return Color.White.copy(alpha = 0.07f)
    return when (layer) {
        MapLayer.TEMP -> when {
            value <= -10f -> Color(0xFF5C6BC0)
            value <= 0f -> Color(0xFF42A5F5)
            value <= 10f -> Color(0xFF4DD0E1)
            value <= 20f -> Color(0xFF66BB6A)
            value <= 30f -> Color(0xFFFFCA28)
            else -> Color(0xFFEF5350)
        }
        MapLayer.FEELS -> when {
            value <= -10f -> Color(0xFF5C6BC0)
            value <= 0f -> Color(0xFF42A5F5)
            value <= 10f -> Color(0xFF4DD0E1)
            value <= 20f -> Color(0xFF66BB6A)
            value <= 28f -> Color(0xFFFFCA28)
            value <= 35f -> Color(0xFFFF9800)
            else -> Color(0xFFEF5350)
        }
        MapLayer.PRESSURE -> when {
            value < 990f -> Color(0xFF7E57C2)
            value < 1005f -> Color(0xFF4FC3F7)
            value < 1015f -> Color(0xFF66BB6A)
            value < 1025f -> Color(0xFFFFCA28)
            else -> Color(0xFFFF7043)
        }
        MapLayer.PRECIP -> when {
            value <= 0.05f -> Color(0xFF455A64)
            value <= 2f -> Color(0xFF4FC3F7)
            value <= 10f -> Color(0xFF29B6F6)
            value <= 25f -> Color(0xFF1565C0)
            else -> Color(0xFF7E57C2)
        }
        MapLayer.AQI -> when {
            value <= 50f -> Color(0xFF66BB6A)
            value <= 100f -> Color(0xFFFFCA28)
            value <= 150f -> Color(0xFFFF9800)
            value <= 200f -> Color(0xFFF4511E)
            value <= 300f -> Color(0xFFAB47BC)
            else -> Color(0xFF7B1FA2)
        }
        MapLayer.WIND -> when {
            value < 6f -> Color(0xFF90CAF9)
            value < 12f -> Color(0xFF4FC3F7)
            value < 20f -> Color(0xFF4DB6AC)
            value < 29f -> Color(0xFFFFD54F)
            value < 39f -> Color(0xFFFF9800)
            else -> Color(0xFFE53935)
        }
    }
}

internal fun layerLegend(layer: MapLayer): List<Pair<String, Color>> = when (layer) {
    MapLayer.TEMP -> listOf(
        "≤-10°" to Color(0xFF5C6BC0), "-10~0°" to Color(0xFF42A5F5), "0~10°" to Color(0xFF4DD0E1),
        "10~20°" to Color(0xFF66BB6A), "20~30°" to Color(0xFFFFCA28), ">30°" to Color(0xFFEF5350),
    )
    MapLayer.FEELS -> listOf(
        "≤-10°" to Color(0xFF5C6BC0), "-10~0°" to Color(0xFF42A5F5), "0~10°" to Color(0xFF4DD0E1),
        "10~20°" to Color(0xFF66BB6A), "20~28°" to Color(0xFFFFCA28), "28~35°" to Color(0xFFFF9800), ">35°" to Color(0xFFEF5350),
    )
    MapLayer.PRESSURE -> listOf(
        "<990" to Color(0xFF7E57C2), "990~1005" to Color(0xFF4FC3F7), "1005~1015" to Color(0xFF66BB6A),
        "1015~1025" to Color(0xFFFFCA28), ">1025" to Color(0xFFFF7043),
    )
    MapLayer.PRECIP -> listOf(
        "无雨" to Color(0xFF455A64), "≤2" to Color(0xFF4FC3F7), "≤10" to Color(0xFF29B6F6),
        "≤25" to Color(0xFF1565C0), ">25" to Color(0xFF7E57C2),
    )
    MapLayer.AQI -> listOf(
        "优" to Color(0xFF66BB6A), "良" to Color(0xFFFFCA28), "轻度" to Color(0xFFFF9800),
        "中度" to Color(0xFFF4511E), "重度" to Color(0xFFAB47BC), "严重" to Color(0xFF7B1FA2),
    )
    MapLayer.WIND -> listOf(
        "0-1级" to Color(0xFF90CAF9), "2级" to Color(0xFF4FC3F7), "3级" to Color(0xFF4DB6AC),
        "4级" to Color(0xFFFFD54F), "5级" to Color(0xFFFF9800), "6级+" to Color(0xFFE53935),
    )
}

/** 风速（km/h）换算蒲福风级，与风力图层图例的 0-1级 / 2级 / 3级… 分档保持一致。 */
internal fun windScaleOf(speedKmh: Float): Int = when {
    speedKmh < 1f -> 0
    speedKmh < 6f -> 1
    speedKmh < 12f -> 2
    speedKmh < 20f -> 3
    speedKmh < 29f -> 4
    speedKmh < 39f -> 5
    speedKmh < 50f -> 6
    speedKmh < 62f -> 7
    speedKmh < 75f -> 8
    speedKmh < 89f -> 9
    speedKmh < 103f -> 10
    speedKmh < 118f -> 11
    else -> 12
}

internal fun windDirectionLabel(degrees: Double): String {
    if (!degrees.isFinite()) return ""
    val normalized = ((degrees % 360.0) + 360.0) % 360.0
    val labels = arrayOf("北风", "东北风", "东风", "东南风", "南风", "西南风", "西风", "西北风")
    return labels[((normalized + 22.5) / 45.0).toInt() % labels.size]
}

internal fun layerValueText(value: Float?, layer: MapLayer): String {
    if (value == null) return "暂无数据"
    return when (layer) {
        MapLayer.TEMP, MapLayer.FEELS -> "${value.toInt()}°"
        MapLayer.PRECIP -> if (value < 0.05f) "0 mm" else String.format(Locale.US, "%.1f mm", value)
        MapLayer.AQI -> "${value.toInt()} AQI"
        MapLayer.WIND -> "${windScaleOf(value)} 级"
        MapLayer.PRESSURE -> String.format(Locale.US, "%.0f hPa", value)
    }
}

internal fun layerDetail(point: WeatherMapPoint, snapshot: WeatherMapSnapshot): String {
    val parts = ArrayList<String>()
    if (point.temp.isFinite()) parts += "${point.temp.toInt()}° ${wmoLabel(point.weatherCode)}"
    if (point.feelsLike.isFinite()) parts += "体感 ${point.feelsLike.toInt()}°"
    if (point.precipitation.isFinite()) parts += String.format(Locale.US, "降水 %.1f mm", point.precipitation)
    if (point.hasAqi) parts += "空气 ${point.aqi} ${aqiCategory(point.aqi)}"
    if (point.windSpeed.isFinite()) {
        val direction = windDirectionLabel(point.windDirection)
        val scale = windScaleOf(point.windSpeed.toFloat())
        parts += listOf(direction, "${scale}级").filter { it.isNotBlank() }.joinToString(" ")
    }
    if (point.humidity in 0..100) parts += "湿度 ${point.humidity}%"
    if (point.pressure.isFinite()) parts += String.format(Locale.US, "气压 %.0f hPa", point.pressure)
    if (parts.isEmpty()) return "暂无该点位数据"
    val suffix = if (!snapshot.aqiAvailable) " · AQI 暂不可用" else ""
    return parts.joinToString(" · ") + suffix
}

internal fun aqiCategory(aqi: Int): String = when {
    aqi <= 50 -> "优"; aqi <= 100 -> "良"; aqi <= 150 -> "轻度"; aqi <= 200 -> "中度"
    aqi <= 300 -> "重度"; else -> "严重"
}

/** WMO 天气编码 → 简短中文（只用于地图信息条）。 */
internal fun wmoLabel(code: Int): String = when (code) {
    0 -> "晴"; 1 -> "大部晴"; 2 -> "多云"; 3 -> "阴"
    45, 48 -> "雾"; 51, 53, 55, 56, 57 -> "毛毛雨"
    61 -> "小雨"; 63 -> "中雨"; 65 -> "大雨"; 66, 67 -> "冻雨"
    71 -> "小雪"; 73 -> "中雪"; 75, 77 -> "大雪"
    80 -> "阵雨"; 81 -> "强阵雨"; 82 -> "暴雨"; 85, 86 -> "阵雪"
    95 -> "雷暴"; 96, 99 -> "强雷暴"
    else -> ""
}

internal data class MapFit(val scale: Float, val dx: Float, val dy: Float) {
    fun toPx(p: Offset): Offset = Offset(p.x * scale + dx, p.y * scale + dy)
    fun toMap(p: Offset): Offset = Offset((p.x - dx) / scale, (p.y - dy) / scale)
}

internal fun fitMap(canvasW: Float, canvasH: Float, mapW: Float, mapH: Float): MapFit {
    if (canvasW <= 0f || canvasH <= 0f || mapW <= 0f || mapH <= 0f) return MapFit(1f, 0f, 0f)
    val s = min(canvasW / mapW, canvasH / mapH)
    return MapFit(s, (canvasW - mapW * s) / 2f, (canvasH - mapH * s) / 2f)
}

/**
 * 全国天气地图卡：省份分级填色 + 指标切换 + 图例 + 南海诸岛插图，
 * 批量取 34 个省会/首府/特区的公开实时天气与 AQI，与当前天气源相互独立。
 */
@Composable
fun WeatherMapCardV3(
    currentCity: CityInfo,
    onPickCity: (CityInfo) -> Unit,
    modifier: Modifier = Modifier,
    onOpenFullMap: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var layer by remember { mutableStateOf(MapLayer.TEMP) }
    var snapshot by remember { mutableStateOf(WeatherMapService.peek(context)) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var refreshTick by remember { mutableStateOf(0) }
    var selectedProvince by remember { mutableStateOf<String?>(null) }
    val geometry = remember { ChinaMapLoader.load(context) }
    val textMeasurer = rememberTextMeasurer()

    LaunchedEffect(refreshTick) {
        loading = true
        error = ""
        WeatherMapService.load(context, force = refreshTick > 0).fold(
            onSuccess = { snapshot = it },
            onFailure = { error = it.message?.take(48)?.ifBlank { "全国天气加载失败" } ?: "全国天气加载失败" },
        )
        loading = false
    }

    val provinceNames = remember(geometry) { geometry?.provinces?.map { it.name }.orEmpty() }
    val currentProvince = remember(currentCity.province, currentCity.name, provinceNames) {
        provinceNames.firstOrNull { it == currentCity.province }
            ?: provinceNames.firstOrNull { it == currentCity.name }
            ?: "北京"
    }
    val activeProvince = selectedProvince ?: currentProvince

    WeatherSectionV3("天气地图", "真实地图 · 全国 34 省市 · ${layer.label}（${layer.unit}）· 点击全屏可缩放", modifier, iconKind = "map") {
        Column(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MapLayer.values().forEach { item ->
                        val selected = item == layer
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) Color.White else Color.White.copy(alpha = 0.09f))
                                .border(1.dp, if (selected) Color.White.copy(alpha = .55f) else Color.White.copy(alpha = 0.10f), RoundedCornerShape(50))
                                .clickable { layer = item }
                                .padding(horizontal = 13.dp, vertical = 5.dp),
                        ) {
                            Text(
                                item.label,
                                color = if (selected) Color(0xFF0E2537) else Color.White.copy(alpha = 0.88f),
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
                if (onOpenFullMap != null) {
                    Surface(
                        onClick = onOpenFullMap,
                        enabled = geometry != null,
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                        modifier = Modifier.padding(start = 6.dp),
                    ) {
                        Text(
                            "全屏地图",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
                IconButton(
                    onClick = { refreshTick++ },
                    enabled = !loading,
                    modifier = Modifier.padding(start = 4.dp).size(32.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f)),
                ) {
                    if (loading) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White.copy(alpha = 0.8f))
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = "刷新全国天气", tint = Color.White.copy(alpha = 0.82f), modifier = Modifier.size(18.dp))
                    }
                }
            }

            if (geometry == null) {
                Box(
                    Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF081B2B).copy(alpha = 0.78f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("地图资源加载失败，暂无法显示全国天气地图", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
                }
            } else if (snapshot == null) {
                // 未加载时的紧凑地图预览：真实省界轮廓 + 加载入口，避免巨大空黑框
                val shape = RoundedCornerShape(20.dp)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(142.dp)
                        .clip(shape)
                        .background(Color(0xFF081B2B).copy(alpha = 0.70f))
                        .border(1.dp, Color.White.copy(alpha = .10f), shape)
                        .clickable(enabled = !loading && error.isBlank()) { refreshTick++ },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(
                            Brush.radialGradient(
                                listOf(Color(0xFF2E86B8).copy(alpha = .28f), Color.Transparent),
                                center = Offset(size.width * .62f, size.height * .42f),
                                radius = size.width * .58f
                            )
                        )
                        val fit = fitMap(size.width, size.height, geometry.width, geometry.height)
                        withTransform({
                            translate(fit.dx, fit.dy)
                            scale(fit.scale, fit.scale, Offset.Zero)
                        }) {
                            geometry.provinces.forEach { province ->
                                drawPath(province.path, Color.White.copy(alpha = .055f))
                                drawPath(province.path, Color.White.copy(alpha = .16f), style = Stroke(2.2f))
                            }
                        }
                    }
                    Surface(
                        color = Color(0xFF123A55).copy(alpha = .90f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = .22f)),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 15.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (loading) {
                                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = Color.White.copy(alpha = .85f))
                            } else {
                                Icon(Icons.Default.Refresh, null, tint = Color.White.copy(alpha = .9f), modifier = Modifier.size(15.dp))
                            }
                            Spacer(Modifier.width(7.dp))
                            Text(
                                when {
                                    error.isNotBlank() -> "重新加载全国天气"
                                    loading -> "正在加载全国天气…"
                                    else -> "加载全国天气地图"
                                },
                                color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (error.isNotBlank()) {
                        Text(
                            error, color = Color(0xFFFFCC80), fontSize = 10.sp,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
                        )
                    }
                }
            } else {
                val data = snapshot!!
                var boxSize by remember { mutableStateOf(IntSize.Zero) }
                val pointByProvince = remember(data) { data.points.associateBy { it.province } }
                val activePoint = data.points.firstOrNull { it.province == activeProvince }

                WeatherRealTileMap(
                    points = data.points,
                    layer = layer,
                    selectedProvince = activeProvince,
                    activePoint = activePoint,
                    currentCity = currentCity,
                    onSelectProvince = { selectedProvince = it },
                    onMapTap = onOpenFullMap,
                    interactive = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2290f / 1683f)
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.dp, Color.White.copy(alpha = .12f), RoundedCornerShape(20.dp)),
                )
                // 选中省份详情条
                if (activePoint != null) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${activePoint.province} · ${activePoint.city}",
                                color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                layerDetail(activePoint, data),
                                color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp,
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        TextButton(onClick = {
                            scope.launch {
                                WeatherMapService.cityInfoFor(context, activePoint.province)?.let(onPickCity)
                            }
                        }) {
                            Text("查看天气", color = Color(0xFF81D4FA), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    Text("点击地图上的省份查看该地天气", color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp)
                }

                // 极值摘要
                val validPoints = remember(data, layer) { data.points.filter { layerValue(it, layer) != null } }
                if (validPoints.isNotEmpty()) {
                    val maxPoint = validPoints.maxByOrNull { layerValue(it, layer) ?: Float.NEGATIVE_INFINITY }
                    val minPoint = validPoints.minByOrNull { layerValue(it, layer) ?: Float.POSITIVE_INFINITY }
                    val maxValue = maxPoint?.let { layerValue(it, layer) }
                    val minValue = minPoint?.let { layerValue(it, layer) }
                    val summary = when (layer) {
                        MapLayer.TEMP, MapLayer.FEELS -> "最高 ${maxPoint?.city} ${layerValueText(maxValue, layer)} · 最低 ${minPoint?.city} ${layerValueText(minValue, layer)}"
                        MapLayer.PRECIP -> "降水最多 ${maxPoint?.city} ${layerValueText(maxValue, layer)}"
                        MapLayer.AQI -> "最优 ${minPoint?.city} ${layerValueText(minValue, layer)} · 最差 ${maxPoint?.city} ${layerValueText(maxValue, layer)}"
                        MapLayer.WIND -> "风力最大 ${maxPoint?.city} ${layerValueText(maxValue, layer)}"
                        MapLayer.PRESSURE -> "最高 ${maxPoint?.city} ${layerValueText(maxValue, layer)} · 最低 ${minPoint?.city} ${layerValueText(minValue, layer)}"
                    }
                    Text(summary, color = Color.White.copy(alpha = 0.58f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (layer == MapLayer.AQI && !data.aqiAvailable) {
                    Text("空气质量图层暂不可用（仅影响该图层，其余天气正常）", color = Color(0xFFFFCC80).copy(alpha = 0.85f), fontSize = 10.sp)
                }

                // 分级图例
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    layerLegend(layer).forEach { (label, color) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(9.dp).clip(RoundedCornerShape(3.dp)).background(color))
                            Spacer(Modifier.width(4.dp))
                            Text(label, color = Color.White.copy(alpha = 0.66f), fontSize = 9.sp)
                        }
                    }
                }
            }

            // 页脚：更新时间与来源署名
            val updatedText = snapshot?.let { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it.updatedAt)) } ?: "--:--"
            val cacheTag = if (snapshot?.fromCache == true) " · 缓存" else ""
            val loadingTag = if (loading && snapshot != null) " · 刷新中…" else ""
            val errorTag = if (error.isNotBlank() && snapshot != null) " · 刷新失败：$error" else if (error.isNotBlank()) " · $error" else ""
            Text(
                if (snapshot == null) {
                    "真实地图 · 全国 34 省市实时天气 · 点击地图或刷新按钮加载" +
                        if (loading) "中…" else if (error.isNotBlank()) " · $error" else ""
                } else {
                    "全国 34 省市 · 更新 $updatedText$cacheTag$loadingTag$errorTag"
                },
                color = Color.White.copy(alpha = if (error.isNotBlank()) 0.72f else 0.48f),
                fontSize = 9.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}