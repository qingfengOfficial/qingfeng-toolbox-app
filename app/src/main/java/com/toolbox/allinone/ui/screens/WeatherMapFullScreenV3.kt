package com.toolbox.allinone.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Cyclone
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import com.toolbox.allinone.weather.CityInfo
import com.toolbox.allinone.weather.WeatherMapPoint
import com.toolbox.allinone.weather.WeatherMapService
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val WeatherMapVisualLayer.icon: ImageVector
    get() = when (this) {
        WeatherMapVisualLayer.PRECIP -> Icons.Default.WaterDrop
        WeatherMapVisualLayer.TYPHOON -> Icons.Default.Cyclone
        WeatherMapVisualLayer.TEMP -> Icons.Default.Thermostat
        WeatherMapVisualLayer.PRESSURE -> Icons.Default.Speed
        WeatherMapVisualLayer.WIND -> Icons.Default.Air
        WeatherMapVisualLayer.HUMIDITY -> Icons.Default.Opacity
        WeatherMapVisualLayer.CLOUD -> Icons.Default.Cloud
    }

private fun WeatherMapVisualLayer.toMapLayer(): MapLayer = when (this) {
    WeatherMapVisualLayer.PRECIP -> MapLayer.PRECIP
    WeatherMapVisualLayer.TYPHOON -> MapLayer.WIND
    WeatherMapVisualLayer.TEMP -> MapLayer.TEMP
    WeatherMapVisualLayer.PRESSURE -> MapLayer.PRESSURE
    WeatherMapVisualLayer.WIND -> MapLayer.WIND
    WeatherMapVisualLayer.HUMIDITY -> MapLayer.FEELS
    WeatherMapVisualLayer.CLOUD -> MapLayer.AQI
}

private fun isRainWeatherCode(code: Int): Boolean =
    code in 51..67 || code in 80..82 || code in 95..99

private fun buildForecastText(
    focusPoint: WeatherMapPoint?,
    dataLoaded: Boolean,
    error: String,
    canPickCity: Boolean,
): String {
    if (!dataLoaded) {
        return if (error.isNotBlank()) "地图数据加载失败：$error" else "正在获取最新天气数据…"
    }
    if (focusPoint == null) return "点击地图上的城市查看实时天气"
    if (canPickCity) {
        val temp = if (focusPoint.temp.isFinite()) "${focusPoint.temp.toInt()}°" else ""
        val condition = wmoLabel(focusPoint.weatherCode)
        val info = listOf(focusPoint.city, temp, condition).filter { it.isNotBlank() }.joinToString(" · ")
        return "$info   点击查看天气 →"
    }
    val rainyNow = (focusPoint.precipitation.isFinite() && focusPoint.precipitation >= 0.1) ||
        isRainWeatherCode(focusPoint.weatherCode)
    val likelyRain = focusPoint.precipProbabilityMax >= 50
    return when {
        rainyNow -> "当前正在下雨，出门记得带伞~"
        likelyRain -> "未来两小时可能有雨，出门记得带伞~"
        else -> "未来两小时不会下雨，您可以放心出门~"
    }
}

/**
 * 全屏全国天气地图（参考版式）：
 * 白色简洁顶栏 + 浅色全幅地图 + 左侧色标/刷新/复位 + 右侧七图层竖栏 + 底部天气提示气泡与时间轴。
 * 仍保留真实瓦片底图、双指缩放/拖动、点选省会、当前城市图钉与真实天气数据图层。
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
    var snapshot by remember { mutableStateOf(WeatherMapService.peek(context)) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var refreshTick by remember { mutableStateOf(0) }
    var reloadTick by remember { mutableStateOf(0) }
    var resetTick by remember { mutableStateOf(0) }
    var layer by remember { mutableStateOf(WeatherMapVisualLayer.PRECIP) }
    var selectedProvince by remember {
        mutableStateOf(currentCity.province.ifBlank { currentCity.name }.ifBlank { "北京" })
    }

    BackHandler(onBack = onDismiss)

    // 全屏地图为浅色底，进入时把状态栏/导航栏图标切为深色，退出恢复宿主天气页的浅色图标。
    val view = LocalView.current
    DisposableEffect(view) {
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        val controller = dialogWindow?.let { WindowCompat.getInsetsController(it, view) }
        val previousLightStatus = controller?.isAppearanceLightStatusBars ?: true
        val previousLightNavigation = controller?.isAppearanceLightNavigationBars ?: false
        controller?.let {
            it.isAppearanceLightStatusBars = true
            it.isAppearanceLightNavigationBars = true
        }
        onDispose {
            controller?.let {
                it.isAppearanceLightStatusBars = previousLightStatus
                it.isAppearanceLightNavigationBars = previousLightNavigation
            }
        }
    }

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
    val provinceNames = remember(data) { data?.points?.map { it.province }.orEmpty() }
    val activeProvince = selectedProvince.takeIf { provinceNames.isEmpty() || it in provinceNames }
        ?: provinceNames.firstOrNull() ?: selectedProvince
    val activePoint = pointByProvince[activeProvince] ?: pointByProvince[currentCity.province]
    val focusPoint = activePoint ?: pointByProvince[currentCity.province.ifBlank { currentCity.name }] ?: data?.points?.firstOrNull()
    val activeCityProvince = currentCity.province.ifBlank { currentCity.name }
    val canPickCity = activePoint != null && activeProvince != activeCityProvince
    val forecastText = buildForecastText(
        focusPoint = focusPoint,
        dataLoaded = data != null,
        error = error,
        canPickCity = canPickCity,
    )
    val initialCenter = remember(currentCity) {
        val hasGeo = currentCity.lat.isFinite() && currentCity.lon.isFinite() &&
            currentCity.lat in 15.0..50.0 && currentCity.lon in 72.0..136.0
        val lat = if (hasGeo) (currentCity.lat + 4.2).coerceIn(27.0, 36.0) else 31.0
        val lon = if (hasGeo) (currentCity.lon - 2.2).coerceIn(102.0, 118.0) else 112.8
        lat to lon
    }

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
                .background(Color.White),
        ) {
            Column(Modifier.fillMaxSize()) {
                // 参考版式顶栏：仅返回箭头 + 当前城市/县名
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White)
                        .statusBarsPadding()
                        .height(56.dp)
                        .padding(start = 2.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowLeft,
                            contentDescription = "关闭全屏地图",
                            tint = Color(0xFF16181C),
                            modifier = Modifier.size(30.dp),
                        )
                    }
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = currentCity.name.ifBlank { "全国天气地图" },
                        color = Color(0xFF16181C),
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }

                // 全幅地图与四周悬浮面板
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    WeatherRealTileMap(
                        points = data?.points.orEmpty(),
                        fieldPoints = data?.fieldPoints.orEmpty(),
                        layer = layer.toMapLayer(),
                        selectedProvince = activeProvince,
                        activePoint = activePoint,
                        currentCity = currentCity,
                        onSelectProvince = { selectedProvince = it },
                        modifier = Modifier.fillMaxSize(),
                        interactive = true,
                        referenceStyle = true,
                        visualLayer = layer,
                        showBuiltInControls = false,
                        showAttribution = false,
                        initialCenterLat = initialCenter.first,
                        initialCenterLon = initialCenter.second,
                        zoomBias = 1.55f,
                        resetSignal = resetTick,
                        reloadSignal = reloadTick,
                    )

                    // 左侧：色标图例 + 刷新 + 复位全览
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 14.dp, top = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        FullMapLegend(layer)
                        MapSquareButton(
                            icon = Icons.Default.Refresh,
                            contentDescription = "刷新天气",
                            loading = loading,
                        ) {
                            refreshTick++
                            reloadTick++
                        }
                        MapSquareButton(
                            icon = Icons.Default.OpenInFull,
                            contentDescription = "复位地图视图",
                        ) {
                            resetTick++
                        }
                    }

                    // 右侧：降水 / 台风 / 温度 / 气压 / 风场 / 湿度 / 云图
                    FullMapLayerRail(
                        layer = layer,
                        onSelect = { layer = it },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 14.dp, top = 18.dp),
                    )

                    if (loading && data == null) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.94f))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = Color(0xFF1E88E5))
                            Spacer(Modifier.width(8.dp))
                            Text("正在加载全国天气…", color = Color(0xFF374151), fontSize = 12.sp)
                        }
                    }
                    if (layer == WeatherMapVisualLayer.TYPHOON && data != null) {
                        Text(
                            text = "当前数据源暂无台风路径",
                            color = Color(0xFF4B5563),
                            fontSize = 10.sp,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 18.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.94f))
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                        )
                    }
                    if (error.isNotBlank() && data != null) {
                        Text(
                            text = "刷新失败，已显示缓存数据",
                            color = Color(0xFF4B5563),
                            fontSize = 10.sp,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 18.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.94f))
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                        )
                    }

                    // 底部：天气提示气泡 + 时间轴 + 真实数据来源
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp)
                            .padding(bottom = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ForecastBubble(
                            text = forecastText,
                            canPick = canPickCity && activePoint != null,
                            onClick = {
                                scope.launch {
                                    WeatherMapService.cityInfoFor(context, activeProvince)?.let(onPickCity)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(10.dp))
                        ForecastTimelineCard(modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "天气信息由 Open-Meteo 提供",
                            color = Color(0xFF4B5563).copy(alpha = 0.68f),
                            fontSize = 10.sp,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = "底图 © 高德地图 / OpenStreetMap",
                            color = Color(0xFF4B5563).copy(alpha = 0.58f),
                            fontSize = 9.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FullMapLegend(layer: WeatherMapVisualLayer) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.96f),
        shadowElevation = 3.dp,
        modifier = Modifier
            .width(48.dp)
            .height(158.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(Brush.verticalGradient(layer.gradient)),
            )
            Spacer(Modifier.width(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(1f),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.Start,
            ) {
                Text(layer.lowLabel, color = Color(0xFF4B5563), fontSize = 10.sp, maxLines = 1)
                Text(layer.midLabel, color = Color(0xFF4B5563), fontSize = 10.sp, maxLines = 1)
                Text(layer.highLabel, color = Color(0xFF4B5563), fontSize = 10.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun MapSquareButton(
    icon: ImageVector,
    contentDescription: String,
    loading: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(13.dp),
        color = Color.White.copy(alpha = 0.96f),
        shadowElevation = 3.dp,
        modifier = Modifier.size(46.dp),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (loading) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF1E88E5))
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = Color(0xFF1F2937),
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
}

@Composable
private fun FullMapLayerRail(
    layer: WeatherMapVisualLayer,
    onSelect: (WeatherMapVisualLayer) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White.copy(alpha = 0.96f),
        shadowElevation = 4.dp,
        modifier = modifier.width(48.dp),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            WeatherMapVisualLayer.values().forEach { item ->
                val selected = item == layer
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(item) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = if (selected) Color(0xFF1E88E5) else Color(0xFF262A30),
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = item.label,
                        color = if (selected) Color(0xFF1E88E5) else Color(0xFF4B5563),
                        fontSize = 9.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun ForecastBubble(
    text: String,
    canPick: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        shape = shape,
        color = Color.White.copy(alpha = 0.97f),
        shadowElevation = 4.dp,
        modifier = modifier
            .clip(shape)
            .clickable(enabled = canPick, onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 13.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                color = Color(0xFF374151),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun forecastTimelineLabels(): List<String> {
    val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
    val base = Calendar.getInstance().timeInMillis
    val offsets = intArrayOf(-64, -36, -7, 21, 50)
    return offsets.map { minutes ->
        val cal = Calendar.getInstance()
        cal.timeInMillis = base + minutes * 60_000L
        formatter.format(Date(cal.timeInMillis))
    }
}

@Composable
private fun ForecastTimelineCard(modifier: Modifier = Modifier) {
    val labels = remember { forecastTimelineLabels() }
    var playing by remember { mutableStateOf(true) }
    var progress by remember { mutableFloatStateOf(0.55f) }

    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = (now - last) / 1_000_000_000f
            last = now
            progress = (progress + dt / 16f).let { if (it >= 1f) 0f else it }
        }
    }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = Color.White.copy(alpha = 0.96f),
        shadowElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable { playing = !playing },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF1F3F5)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (playing) "暂停时间轴" else "播放时间轴",
                        tint = Color(0xFF1E88E5),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.width(2.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp),
                ) {
                    val tickFractions = listOf(0.10f, 0.30f, 0.50f, 0.70f, 0.90f)
                    tickFractions.forEach { fraction ->
                        val x = size.width * fraction
                        drawLine(
                            color = Color(0xFFCBD5E1),
                            start = Offset(x, 0f),
                            end = Offset(x, 5.dp.toPx()),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                    val px = size.width * progress.coerceIn(0f, 1f)
                    drawLine(
                        color = Color(0xFF1E88E5),
                        start = Offset(px, 0f),
                        end = Offset(px, size.height),
                        strokeWidth = 2.2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
                Row(Modifier.fillMaxWidth()) {
                    labels.forEach { label ->
                        Text(
                            text = label,
                            color = Color(0xFF6B7280),
                            fontSize = 11.sp,
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}
