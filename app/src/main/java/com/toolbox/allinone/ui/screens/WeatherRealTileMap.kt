package com.toolbox.allinone.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.weather.CityInfo
import com.toolbox.allinone.weather.WeatherFieldPoint
import com.toolbox.allinone.weather.WeatherMapPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

private data class TileKey(val z: Int, val x: Int, val y: Int)

private const val TILE_SIZE = 256.0
private const val MIN_TILE_ZOOM = 2.6f
private const val MAX_TILE_ZOOM = 12f
private const val MAP_DEFAULT_LAT = 35.5
private const val MAP_DEFAULT_LON = 104.0

/** 全屏天气地图右侧图层栏的七个图层，与参考版式的顺序保持一致。 */
internal enum class WeatherMapVisualLayer(
    val label: String,
    val lowLabel: String,
    val midLabel: String,
    val highLabel: String,
    val gradient: List<Color>,
) {
    PRECIP(
        "降水", "小", "中", "大",
        listOf(Color(0xFF2F80ED), Color(0xFF22D3EE), Color(0xFF34D399), Color(0xFFFACC15), Color(0xFFFB923C), Color(0xFFEF4444)),
    ),
    TYPHOON(
        "台风", "弱", "中", "强",
        listOf(Color(0xFF38BDF8), Color(0xFF22D3EE), Color(0xFF34D399), Color(0xFFFACC15), Color(0xFFFB923C), Color(0xFFEF4444)),
    ),
    TEMP(
        "温度", "冷", "适", "热",
        listOf(Color(0xFF3B82F6), Color(0xFF22D3EE), Color(0xFF34D399), Color(0xFFFACC15), Color(0xFFFB923C), Color(0xFFEF4444)),
    ),
    PRESSURE(
        "气压", "低", "中", "高",
        listOf(Color(0xFF6366F1), Color(0xFF38BDF8), Color(0xFF34D399), Color(0xFFFACC15), Color(0xFFFB923C), Color(0xFFEF4444)),
    ),
    WIND(
        "风场", "弱", "中", "强",
        listOf(Color(0xFF0EA5E9), Color(0xFF22D3EE), Color(0xFF34D399), Color(0xFFFDE047), Color(0xFFFB923C), Color(0xFFEF4444)),
    ),
    HUMIDITY(
        "湿度", "干", "中", "湿",
        listOf(Color(0xFFFDE68A), Color(0xFFBAE6FD), Color(0xFF7DD3FC), Color(0xFF38BDF8), Color(0xFF2563EB), Color(0xFF1D4ED8)),
    ),
    CLOUD(
        "云图", "薄", "中", "厚",
        listOf(Color(0xFFF8FAFC), Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0xFF94A3B8), Color(0xFF64748B), Color(0xFF475569)),
    ),
}

internal fun lonToTileWorldX(lon: Double, zoom: Float): Double {
    val n = TILE_SIZE * 2.0.pow(zoom.toDouble())
    return (lon + 180.0) / 360.0 * n
}

internal fun latToTileWorldY(lat: Double, zoom: Float): Double {
    val clamped = lat.coerceIn(-85.0, 85.0)
    val rad = clamped * PI / 180.0
    val n = TILE_SIZE * 2.0.pow(zoom.toDouble())
    // 等价于墨卡托: ln(tan(lat) + sec(lat))
    val merc = ln(tan(rad) + 1.0 / cos(rad))
    return (1.0 - merc / PI) / 2.0 * n
}

internal fun tileWorldXToLon(x: Double, zoom: Float): Double {
    val n = TILE_SIZE * 2.0.pow(zoom.toDouble())
    return x / n * 360.0 - 180.0
}

internal fun tileWorldYToLat(y: Double, zoom: Float): Double {
    val n = TILE_SIZE * 2.0.pow(zoom.toDouble())
    val merc = PI * (1.0 - 2.0 * y / n)
    return (2.0 * kotlin.math.atan(kotlin.math.exp(merc)) - PI / 2.0) * 180.0 / PI
}

private fun fitChinaZoom(w: Int, h: Int): Float {
    if (w <= 0 || h <= 0) return 3.05f
    // 中国经度跨度约 50°（按 Web Mercator 约占 36×2^z 像素），纬度跨度约 36°（约占 30×2^z 像素）。
    val zx = log2(w.toDouble() / 39.0)
    val zy = log2(h.toDouble() / 32.0)
    return min(zx, zy).toFloat().coerceIn(2.7f, 4.1f)
}

/**
 * 真实在线栅格瓦片地图（Web Mercator XYZ），不依赖系统地图 App / WebView / 额外 SDK：
 * - 主源高德公开栅格瓦片（中文路网/地名），失败回退 OpenStreetMap；
 * - 内存 LRU + 磁盘 cacheDir 缓存；双指缩放、拖动，浮层显示全国 34 个省级天气点位与当前城市；
 * - 点击地图在 interactive=true 时选中最近省会/首府；卡片模式可把点击交给 onMapTap 打开全屏。
 * - referenceStyle=true 时切换为全屏参考版式：浅色去饱和底图、红圈城市标记、图钉定位与分层气象叠层。
 */
@Composable
internal fun WeatherRealTileMap(
    points: List<WeatherMapPoint>,
    layer: MapLayer,
    fieldPoints: List<WeatherFieldPoint> = emptyList(),
    selectedProvince: String?,
    activePoint: WeatherMapPoint?,
    currentCity: CityInfo,
    onSelectProvince: (String) -> Unit,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    onMapTap: (() -> Unit)? = null,
    referenceStyle: Boolean = false,
    visualLayer: WeatherMapVisualLayer? = null,
    showBuiltInControls: Boolean = interactive,
    showAttribution: Boolean = true,
    initialCenterLat: Double = MAP_DEFAULT_LAT,
    initialCenterLon: Double = MAP_DEFAULT_LON,
    zoomBias: Float = 0f,
    resetSignal: Int = 0,
    reloadSignal: Int = 0,
) {
    val context = LocalContext.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val tileStore = remember(context) { WeatherTileStore(context.applicationContext) }
    val scope = rememberCoroutineScope()
    // 全屏参考版式的真实气象场：网格气压等压线 / 位图云图 / 动态风线。
    val referenceFieldGrid = remember(referenceStyle, fieldPoints, points) {
        if (referenceStyle && points.isNotEmpty()) buildWeatherFieldGrid(fieldPoints, points) else null
    }
    val pressureContours = remember(referenceFieldGrid, visualLayer) {
        if (referenceFieldGrid != null && visualLayer == WeatherMapVisualLayer.PRESSURE) {
            buildPressureContours(referenceFieldGrid)
        } else {
            PressureContours.Empty
        }
    }
    val cloudBitmap = remember(referenceFieldGrid, visualLayer) {
        if (referenceFieldGrid != null && visualLayer == WeatherMapVisualLayer.CLOUD) {
            buildCloudBitmap(referenceFieldGrid)
        } else {
            null
        }
    }
    val windStreaks = remember(referenceFieldGrid, visualLayer) {
        if (referenceFieldGrid != null && visualLayer == WeatherMapVisualLayer.WIND) {
            buildWindStreaks(referenceFieldGrid)
        } else {
            emptyList()
        }
    }
    var windPhase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(referenceStyle, visualLayer, windStreaks.isNotEmpty()) {
        if (!referenceStyle || visualLayer != WeatherMapVisualLayer.WIND || windStreaks.isEmpty()) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
            last = now
            windPhase = (windPhase + dt) % 1f
        }
    }
    val tiles = remember { mutableStateMapOf<TileKey, ImageBitmap>() }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var centerLat by remember { mutableStateOf(initialCenterLat) }
    var centerLon by remember { mutableStateOf(initialCenterLon) }
    var zoom by remember { mutableStateOf(3.05f) }
    var initialized by remember { mutableStateOf(false) }
    var lastReloadToken by remember { mutableStateOf(0) }
    val requested = remember { mutableSetOf<TileKey>() }
    // 交互式地图的 pointerInput 只启动一次；天气刷新后 points / 回调变化必须通过 State 读取最新值。
    val latestPoints by rememberUpdatedState(points)
    val latestOnMapTap by rememberUpdatedState(onMapTap)
    val latestOnSelectProvince by rememberUpdatedState(onSelectProvince)
    val lightTileFilter = remember(referenceStyle) {
        if (referenceStyle) {
            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.10f) })
        } else {
            null
        }
    }

    fun viewportKeys(): List<TileKey> {
        val w = boxSize.width
        val h = boxSize.height
        if (w <= 0 || h <= 0) return emptyList()
        val z = floor(zoom).toInt().coerceIn(2, 18)
        val n = 1 shl z
        val scale = 2.0.pow((zoom - z).toDouble())
        val tilePx = TILE_SIZE * scale
        val cx = lonToTileWorldX(centerLon, zoom)
        val cy = latToTileWorldY(centerLat, zoom)
        val minX = floor((cx - w / 2.0) / tilePx).toInt().coerceAtLeast(0)
        val maxX = floor((cx + w / 2.0) / tilePx).toInt().coerceAtMost(n - 1)
        val minY = floor((cy - h / 2.0) / tilePx).toInt().coerceAtLeast(0)
        val maxY = floor((cy + h / 2.0) / tilePx).toInt().coerceAtMost(n - 1)
        val out = ArrayList<TileKey>((maxX - minX + 1).coerceAtLeast(0) * (maxY - minY + 1).coerceAtLeast(0))
        for (y in minY..maxY) for (x in minX..maxX) out.add(TileKey(z, x, y))
        return out
    }

    LaunchedEffect(boxSize, tileStore, reloadSignal) {
        if (reloadSignal != lastReloadToken) {
            lastReloadToken = reloadSignal
            tiles.clear()
            tileStore.clearMemory()
            synchronized(requested) { requested.clear() }
        }
        snapshotFlow {
            val w = boxSize.width
            val h = boxSize.height
            if (w <= 0 || h <= 0) emptyList() else {
                val z = floor(zoom).toInt().coerceIn(2, 18)
                val n = 1 shl z
                val tilePx = TILE_SIZE * 2.0.pow((zoom - z).toDouble())
                val cx = lonToTileWorldX(centerLon, zoom)
                val cy = latToTileWorldY(centerLat, zoom)
                val minX = floor((cx - w / 2.0) / tilePx).toInt().coerceAtLeast(0)
                val maxX = floor((cx + w / 2.0) / tilePx).toInt().coerceAtMost(n - 1)
                val minY = floor((cy - h / 2.0) / tilePx).toInt().coerceAtLeast(0)
                val maxY = floor((cy + h / 2.0) / tilePx).toInt().coerceAtMost(n - 1)
                // 限定单屏最多取 6×6 块，避免异常缩放时一次请求爆炸。
                val strideX = max(1, (maxX - minX + 1 + 5) / 6)
                val strideY = max(1, (maxY - minY + 1 + 5) / 6)
                buildList {
                    var y = minY
                    while (y <= maxY) {
                        var x = minX
                        while (x <= maxX) {
                            add(TileKey(z, x, y))
                            x += strideX
                        }
                        y += strideY
                    }
                }
            }
        }.distinctUntilChanged().collect { keys ->
            keys.forEach { key ->
                val loaded = tiles.containsKey(key)
                val busy = synchronized(requested) { key in requested }
                if (!loaded && !busy) {
                    synchronized(requested) { requested.add(key) }
                    scope.launch {
                        val bmp = tileStore.load(key.z, key.x, key.y)
                        if (bmp != null) tiles[key] = bmp
                        synchronized(requested) { requested.remove(key) }
                    }
                }
            }
        }
    }

    LaunchedEffect(resetSignal, boxSize) {
        if (resetSignal > 0 && boxSize.width > 0 && boxSize.height > 0) {
            zoom = fitChinaZoom(boxSize.width, boxSize.height) + zoomBias
            centerLat = initialCenterLat
            centerLon = initialCenterLon
        }
    }

    fun applyGesture(centroid: Offset, pan: Offset, zoomChange: Float) {
        val w = boxSize.width.toFloat()
        val h = boxSize.height.toFloat()
        if (w <= 0f || h <= 0f) return
        val oldZoom = zoom
        val newZoom = (oldZoom * zoomChange).coerceIn(MIN_TILE_ZOOM, MAX_TILE_ZOOM)
        val oldCx = lonToTileWorldX(centerLon, oldZoom)
        val oldCy = latToTileWorldY(centerLat, oldZoom)
        // 双指中心下的地理坐标，缩放后仍保持在双指中心（并叠加本次 pan）。
        val geoLonAtCentroid = tileWorldXToLon(oldCx + (centroid.x - w / 2f), oldZoom)
        val geoLatAtCentroid = tileWorldYToLat(oldCy + (centroid.y - h / 2f), oldZoom)
        val anchorX = lonToTileWorldX(geoLonAtCentroid, newZoom) - (centroid.x + pan.x - w / 2f)
        val anchorY = latToTileWorldY(geoLatAtCentroid, newZoom) - (centroid.y + pan.y - h / 2f)
        val newLon = tileWorldXToLon(anchorX, newZoom)
        val newLat = tileWorldYToLat(anchorY, newZoom)
        zoom = newZoom
        centerLat = newLat.coerceIn(4.0, 58.0)
        centerLon = newLon.coerceIn(62.0, 145.0)
    }

    fun nearestPoint(tap: Offset, w: Float, h: Float): WeatherMapPoint? {
        val currentPoints = latestPoints
        if (currentPoints.isEmpty()) return null
        val cx = lonToTileWorldX(centerLon, zoom)
        val cy = latToTileWorldY(centerLat, zoom)
        var best: WeatherMapPoint? = null
        var bestD = Float.MAX_VALUE
        currentPoints.forEach { p ->
            if (!p.lat.isFinite() || !p.lon.isFinite()) return@forEach
            val dx = (lonToTileWorldX(p.lon, zoom) - cx + w / 2.0).toFloat()
            val dy = (latToTileWorldY(p.lat, zoom) - cy + h / 2.0).toFloat()
            val d = sqrt((dx - tap.x) * (dx - tap.x) + (dy - tap.y) * (dy - tap.y))
            if (d < bestD) {
                bestD = d
                best = p
            }
        }
        val threshold = with(density) { if (interactive) 44.dp.toPx() else 28.dp.toPx() }
        return if (bestD <= threshold) best else null
    }

    val gestureModifier = if (interactive) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var moved = false
                var multi = false
                do {
                    val event = awaitPointerEvent()
                    val pressed = event.changes.filter { it.pressed }
                    if (pressed.size >= 2) {
                        multi = true
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()
                        if (kotlin.math.abs(zoomChange - 1f) > 0.0005f || panChange != Offset.Zero) moved = true
                        val centroid = pressed.fold(Offset.Zero) { acc, c -> acc + c.position } / pressed.size.toFloat()
                        if (kotlin.math.abs(zoomChange - 1f) > 0.0005f || panChange != Offset.Zero) {
                            applyGesture(centroid, panChange, zoomChange)
                        }
                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                    } else if (pressed.size == 1) {
                        val change = pressed.first()
                        val delta = change.position - change.previousPosition
                        if (delta.getDistance() > 0.5f) {
                            moved = true
                            applyGesture(change.position, delta, 1f)
                            if (change.positionChanged()) change.consume()
                        }
                    }
                } while (event.changes.any { it.pressed })
                if (!moved && !multi) {
                    if (latestOnMapTap != null) latestOnMapTap?.invoke()
                    else nearestPoint(down.position, boxSize.width.toFloat(), boxSize.height.toFloat())
                        ?.let { latestOnSelectProvince(it.province) }
                }
            }
        }
    } else {
        Modifier.pointerInput(interactive) {
            detectTapGestures { tap ->
                if (latestOnMapTap != null) latestOnMapTap?.invoke()
                else nearestPoint(tap, boxSize.width.toFloat(), boxSize.height.toFloat())
                    ?.let { latestOnSelectProvince(it.province) }
            }
        }
    }

    Box(
        modifier = modifier
            .onSizeChanged { size ->
                boxSize = size
                if (!initialized && size.width > 0 && size.height > 0) {
                    initialized = true
                    zoom = fitChinaZoom(size.width, size.height) + zoomBias
                }
            }
            .then(gestureModifier),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas
            drawRect(if (referenceStyle) Color(0xFFF0F2F5) else Color(0xFF0C2437))
            val z = floor(zoom).toInt().coerceIn(2, 18)
            val n = 1 shl z
            val scale = 2.0.pow((zoom - z).toDouble())
            val tilePx = TILE_SIZE * scale
            val cx = lonToTileWorldX(centerLon, zoom)
            val cy = latToTileWorldY(centerLat, zoom)
            val minX = floor((cx - w / 2.0) / tilePx).toInt().coerceAtLeast(0)
            val maxX = floor((cx + w / 2.0) / tilePx).toInt().coerceAtMost(n - 1)
            val minY = floor((cy - h / 2.0) / tilePx).toInt().coerceAtLeast(0)
            val maxY = floor((cy + h / 2.0) / tilePx).toInt().coerceAtMost(n - 1)
            val dst = tilePx.roundToInt().coerceAtLeast(32)
            for (ty in minY..maxY) {
                for (tx in minX..maxX) {
                    val px = (tx * tilePx - cx + w / 2.0).roundToInt()
                    val py = (ty * tilePx - cy + h / 2.0).roundToInt()
                    val bmp = tiles[TileKey(z, tx, ty)]
                    if (bmp != null) {
                        drawImage(
                            image = bmp,
                            srcOffset = IntOffset.Zero,
                            srcSize = IntSize(bmp.width, bmp.height),
                            dstOffset = IntOffset(px, py),
                            dstSize = IntSize(dst + 1, dst + 1),
                            filterQuality = FilterQuality.Low,
                            colorFilter = lightTileFilter,
                        )
                    } else {
                        drawRect(
                            if (referenceStyle) Color(0xFFF7F8FA) else Color(0xFF143550),
                            topLeft = Offset(px.toFloat(), py.toFloat()),
                            size = Size(tilePx.toFloat(), tilePx.toFloat()),
                        )
                        drawRect(
                            if (referenceStyle) Color.Black.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.05f),
                            topLeft = Offset(px.toFloat(), py.toFloat()),
                            size = Size(tilePx.toFloat(), tilePx.toFloat()),
                            style = Stroke(width = 1f),
                        )
                    }
                }
            }

            if (referenceStyle) {
                val darkWind = visualLayer == WeatherMapVisualLayer.WIND
                if (darkWind) {
                    // 风场层使用深色底图（参考风场截图），让发光风线更清晰；真实瓦片仍以低对比透出。
                    drawRect(Color(0xFF0B1118).copy(alpha = 0.86f))
                    drawRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFF1A2A3A).copy(alpha = 0.22f), Color(0xFF05080C).copy(alpha = 0.40f))
                        )
                    )
                }
                // 全屏参考版式：浅色干净底图 + 真实数据驱动的图层叠色 + 城市红圈/图钉。
                drawReferenceWeatherDecor(
                    visualLayer = visualLayer,
                    points = points,
                    currentCity = currentCity,
                    selectedProvince = selectedProvince,
                    centerLat = centerLat,
                    centerLon = centerLon,
                    zoom = zoom,
                    textMeasurer = textMeasurer,
                    fieldGrid = referenceFieldGrid,
                    pressureContours = pressureContours,
                    cloudBitmap = cloudBitmap,
                    windStreaks = windStreaks,
                    windPhase = windPhase,
                )
            } else {
                // 轻微暗角，让白底路网上的天气点位/文字更清楚。
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF04121E).copy(alpha = 0.06f), Color(0xFF04121E).copy(alpha = 0.28f))
                    )
                )

                val pointPositions = ArrayList<Pair<WeatherMapPoint, Offset>>(points.size)
                points.forEach { p ->
                    if (!p.lat.isFinite() || !p.lon.isFinite()) return@forEach
                    val x = (lonToTileWorldX(p.lon, zoom) - cx + w / 2.0).toFloat()
                    val y = (latToTileWorldY(p.lat, zoom) - cy + h / 2.0).toFloat()
                    if (x < -50f || y < -50f || x > w + 50f || y > h + 50f) return@forEach
                    pointPositions.add(p to Offset(x, y))
                    val value = layerValue(p, layer)
                    if (value == null && layer == MapLayer.AQI) return@forEach
                    val color = layerColor(value, layer)
                    val selected = p.province == selectedProvince
                    drawCircle(
                        Color(0xFF061522).copy(alpha = 0.35f),
                        radius = (if (selected) 6.5.dp.toPx() else 4.8.dp.toPx()),
                        center = Offset(x, y + 1.5.dp.toPx()),
                    )
                    drawCircle(
                        color.copy(alpha = 0.96f),
                        radius = if (selected) 5.4.dp.toPx() else 4.0.dp.toPx(),
                        center = Offset(x, y),
                    )
                    drawCircle(
                        Color.White.copy(alpha = if (selected) 0.98f else 0.78f),
                        radius = if (selected) 5.4.dp.toPx() else 4.0.dp.toPx(),
                        center = Offset(x, y),
                        style = Stroke(width = if (selected) 2.0.dp.toPx() else 1.2.dp.toPx()),
                    )
                }

                // 当前城市图钉（黄色）。
                if (currentCity.lat.isFinite() && currentCity.lon.isFinite() && currentCity.lat != 0.0 && currentCity.lon != 0.0) {
                    val x = (lonToTileWorldX(currentCity.lon, zoom) - cx + w / 2.0).toFloat()
                    val y = (latToTileWorldY(currentCity.lat, zoom) - cy + h / 2.0).toFloat()
                    if (x in -20f..w + 20f && y in -20f..h + 20f) {
                        drawCircle(Color(0xFFFFD54F).copy(alpha = 0.28f), radius = 10.dp.toPx(), center = Offset(x, y))
                        drawCircle(Color(0xFFFFD54F), radius = 4.dp.toPx(), center = Offset(x, y), style = Stroke(width = 1.8.dp.toPx()))
                        drawCircle(Color(0xFFFFD54F), radius = 1.6.dp.toPx(), center = Offset(x, y))
                    }
                }

                // 选中点位气泡：显示省/市 + 当前图层数值。
                val selectedPos = pointPositions.firstOrNull { it.first.province == selectedProvince }?.second
                val selectedPoint = activePoint ?: pointPositions.firstOrNull { it.first.province == selectedProvince }?.first
                if (selectedPos != null && selectedPoint != null) {
                    val value = layerValue(selectedPoint, layer)
                    val label = "${selectedPoint.province} · ${selectedPoint.city} ${layerValueText(value, layer)}"
                    val layout = textMeasurer.measure(
                        text = label,
                        style = TextStyle(color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    )
                    val padH = 8.dp.toPx()
                    val padV = 4.dp.toPx()
                    val bw = layout.size.width + padH * 2f
                    val bh = layout.size.height + padV * 2f
                    val margin = 4.dp.toPx()
                    val bx = (selectedPos.x - bw / 2f).coerceIn(margin, (w - bw - margin).coerceAtLeast(margin))
                    val by = (selectedPos.y - bh - 13.dp.toPx()).coerceAtLeast(margin)
                    drawRoundRect(
                        Color(0xFF081C2B).copy(alpha = 0.94f),
                        topLeft = Offset(bx, by),
                        size = Size(bw, bh),
                        cornerRadius = CornerRadius(bh / 2f, bh / 2f),
                    )
                    drawRoundRect(
                        Color.White.copy(alpha = 0.38f),
                        topLeft = Offset(bx, by),
                        size = Size(bw, bh),
                        cornerRadius = CornerRadius(bh / 2f, bh / 2f),
                        style = Stroke(width = 1f),
                    )
                    drawText(layout, topLeft = Offset(bx + padH, by + padV))
                }
            }
        }

        // 真实地图来源署名（按工信部/OSM 要求保留）。
        if (showAttribution) {
            Text(
                "© 高德地图 / OpenStreetMap",
                color = Color.White.copy(alpha = 0.86f),
                fontSize = 8.sp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 6.dp, bottom = 5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF061522).copy(alpha = 0.62f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }

        if (interactive && showBuiltInControls) {
            Row(
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TileIconButton(Icons.Default.Add, "放大") {
                    val c = Offset(boxSize.width / 2f, boxSize.height / 2f)
                    applyGesture(c, Offset.Zero, 1.35f)
                }
                TileIconButton(Icons.Default.Remove, "缩小") {
                    val c = Offset(boxSize.width / 2f, boxSize.height / 2f)
                    applyGesture(c, Offset.Zero, 1f / 1.35f)
                }
                TileIconButton(Icons.Default.CenterFocusStrong, "回到全国视图") {
                    zoom = fitChinaZoom(boxSize.width, boxSize.height) + zoomBias
                    centerLat = initialCenterLat
                    centerLon = initialCenterLon
                }
            }
        }

        if (tiles.isEmpty()) {
            Text(
                "正在加载真实地图瓦片…",
                color = if (referenceStyle) Color(0xFF4B5563) else Color.White.copy(alpha = 0.88f),
                fontSize = 11.sp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(50))
                    .background(if (referenceStyle) Color.White.copy(alpha = 0.92f) else Color(0xFF081C2B).copy(alpha = 0.78f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun TileIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, contentDescription: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color(0xFF081C2B).copy(alpha = 0.78f))
            .border(1.dp, Color.White.copy(alpha = 0.26f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

// ================= 全屏参考版式：浅色地图叠层与标记 =================

private fun DrawScope.projectOnMap(
    lat: Double,
    lon: Double,
    centerLat: Double,
    centerLon: Double,
    zoom: Float,
): Offset {
    val cx = lonToTileWorldX(centerLon, zoom)
    val cy = latToTileWorldY(centerLat, zoom)
    return Offset(
        (lonToTileWorldX(lon, zoom) - cx + size.width / 2.0).toFloat(),
        (latToTileWorldY(lat, zoom) - cy + size.height / 2.0).toFloat(),
    )
}

private fun lerpColor(a: Color, b: Color, t: Float): Color {
    val f = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * f,
        green = a.green + (b.green - a.green) * f,
        blue = a.blue + (b.blue - a.blue) * f,
        alpha = a.alpha + (b.alpha - a.alpha) * f,
    )
}

private fun tempOverlayColor(temp: Double): Color? {
    if (!temp.isFinite()) return null
    return when {
        temp <= -10.0 -> Color(0xFF4F46E5)
        temp <= 0.0 -> Color(0xFF3B82F6)
        temp <= 10.0 -> Color(0xFF22D3EE)
        temp <= 18.0 -> Color(0xFF34D399)
        temp <= 26.0 -> Color(0xFFFACC15)
        temp <= 32.0 -> Color(0xFFFB923C)
        else -> Color(0xFFEF4444)
    }
}

private fun humidityOverlayColor(value: Int): Color? {
    if (value !in 0..100) return null
    val t = value / 100f
    return when {
        t < 0.4f -> lerpColor(Color(0xFFFDE68A), Color(0xFFBAE6FD), t / 0.4f)
        t < 0.75f -> lerpColor(Color(0xFFBAE6FD), Color(0xFF38BDF8), (t - 0.4f) / 0.35f)
        else -> lerpColor(Color(0xFF38BDF8), Color(0xFF1D4ED8), (t - 0.75f) / 0.25f)
    }
}

private fun rectsOverlap(a: Rect, b: Rect): Boolean =
    a.left < b.right && a.right > b.left && a.top < b.bottom && a.bottom > b.top

private fun DrawScope.drawStarPath(center: Offset, radius: Float, color: Color) {
    val path = Path()
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) radius else radius * 0.44f
        val angle = (-90.0 + i * 36.0) * PI / 180.0
        val x = center.x + (cos(angle) * r).toFloat()
        val y = center.y + (sin(angle) * r).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
}

// ================= 全屏地图真实气象场：网格 / 等压线 / 云图 / 动态风线 =================

private data class FieldGrid(
    val rows: Int,
    val cols: Int,
    val latMin: Double,
    val latMax: Double,
    val lonMin: Double,
    val lonMax: Double,
    val nodes: List<WeatherFieldPoint>,
) {
    val dLat: Double get() = (latMax - latMin) / (rows - 1).coerceAtLeast(1)
    val dLon: Double get() = (lonMax - lonMin) / (cols - 1).coerceAtLeast(1)
    fun node(row: Int, col: Int): WeatherFieldPoint =
        nodes[row.coerceIn(0, rows - 1) * cols + col.coerceIn(0, cols - 1)]
}

private fun gridFromFieldPoints(fieldPoints: List<WeatherFieldPoint>): FieldGrid? {
    val valid = fieldPoints.filter { it.lat.isFinite() && it.lon.isFinite() }
    if (valid.size < 16) return null
    val lats = valid.map { (it.lat * 1000.0).roundToInt() }.distinct().sorted()
    val lons = valid.map { (it.lon * 1000.0).roundToInt() }.distinct().sorted()
    if (lats.size < 4 || lons.size < 4 || lats.size * lons.size != valid.size) return null
    val byKey = valid.associateBy { (it.lat * 1000.0).roundToInt() to (it.lon * 1000.0).roundToInt() }
    val nodes = ArrayList<WeatherFieldPoint>(valid.size)
    for (lat in lats) {
        for (lon in lons) {
            nodes += byKey[lat to lon] ?: return null
        }
    }
    return FieldGrid(
        rows = lats.size,
        cols = lons.size,
        latMin = lats.first() / 1000.0,
        latMax = lats.last() / 1000.0,
        lonMin = lons.first() / 1000.0,
        lonMax = lons.last() / 1000.0,
        nodes = nodes,
    )
}

/**
 * 优先使用接口返回的规则网格；没有网格（旧缓存 / 网格请求失败）时用城市点位做反距离加权插值，
 * 生成覆盖中国（18–54°N，73–135°E）的 10×14 规则网格，保证等压线 / 云图 / 风场图层始终有真实数据可画。
 */
private fun buildWeatherFieldGrid(fieldPoints: List<WeatherFieldPoint>, points: List<WeatherMapPoint>): FieldGrid? {
    gridFromFieldPoints(fieldPoints)?.let { return it }
    val sources = fieldPoints.ifEmpty {
        points.filter { it.lat.isFinite() && it.lon.isFinite() }.map { p ->
            WeatherFieldPoint(
                lat = p.lat,
                lon = p.lon,
                pressure = p.pressure,
                cloudCover = p.cloudCover,
                windSpeed = p.windSpeed,
                windDirection = p.windDirection,
                temp = p.temp,
                precipitation = p.precipitation,
                humidity = p.humidity,
            )
        }
    }
    if (sources.isEmpty()) return null
    val rows = 10
    val cols = 14
    val latMin = 18.0
    val latMax = 54.0
    val lonMin = 73.0
    val lonMax = 135.0
    val nodes = ArrayList<WeatherFieldPoint>(rows * cols)
    for (r in 0 until rows) {
        val lat = latMin + (latMax - latMin) * r / (rows - 1)
        for (c in 0 until cols) {
            val lon = lonMin + (lonMax - lonMin) * c / (cols - 1)
            var pSum = 0.0; var pW = 0.0
            var cSum = 0.0; var cW = 0.0
            var hSum = 0.0; var hW = 0.0
            var tSum = 0.0; var tW = 0.0
            var rSum = 0.0; var rW = 0.0
            var uSum = 0.0; var vSum = 0.0; var wW = 0.0
            sources.forEach { src ->
                if (!src.lat.isFinite() || !src.lon.isFinite()) return@forEach
                val dx = (src.lon - lon) * cos(lat * PI / 180.0)
                val dy = src.lat - lat
                val weight = 1.0 / ((dx * dx + dy * dy).pow(1.35) + 0.08)
                if (src.pressure.isFinite()) { pSum += src.pressure * weight; pW += weight }
                if (src.cloudCover in 0..100) { cSum += src.cloudCover * weight; cW += weight }
                if (src.humidity in 0..100) { hSum += src.humidity * weight; hW += weight }
                if (src.temp.isFinite()) { tSum += src.temp * weight; tW += weight }
                if (src.precipitation.isFinite()) { rSum += src.precipitation * weight; rW += weight }
                if (src.windSpeed.isFinite() && src.windDirection.isFinite()) {
                    val rad = src.windDirection * PI / 180.0
                    uSum += (-src.windSpeed * sin(rad)) * weight
                    vSum += (src.windSpeed * cos(rad)) * weight
                    wW += weight
                }
            }
            val uAvg = if (wW > 0) uSum / wW else Double.NaN
            val vAvg = if (wW > 0) vSum / wW else Double.NaN
            val speed = if (uAvg.isFinite() && vAvg.isFinite()) hypot(uAvg, vAvg) else Double.NaN
            var dir = Double.NaN
            if (speed.isFinite() && speed > 0.01) {
                dir = atan2(-uAvg, vAvg) * 180.0 / PI
                if (dir < 0.0) dir += 360.0
            }
            nodes += WeatherFieldPoint(
                lat = lat,
                lon = lon,
                pressure = if (pW > 0) pSum / pW else Double.NaN,
                cloudCover = if (cW > 0) Math.round(cSum / cW).toInt().coerceIn(0, 100) else -1,
                windSpeed = speed,
                windDirection = dir,
                temp = if (tW > 0) tSum / tW else Double.NaN,
                precipitation = if (rW > 0) rSum / rW else Double.NaN,
                humidity = if (hW > 0) Math.round(hSum / hW).toInt().coerceIn(0, 100) else -1,
            )
        }
    }
    return FieldGrid(rows, cols, latMin, latMax, lonMin, lonMax, nodes)
}

private data class GeoPoint(val lat: Double, val lon: Double)

private data class PressureSegment(val a: GeoPoint, val b: GeoPoint, val level: Double)

private data class PressureLabel(
    val lat: Double,
    val lon: Double,
    val angle: Float,
    val text: String,
    val major: Boolean,
)

private data class PressureContours(
    val segments: List<PressureSegment>,
    val labels: List<PressureLabel>,
) {
    companion object {
        val Empty = PressureContours(emptyList(), emptyList())
    }
}

private fun isMajorPressureLevel(level: Double): Boolean =
    abs(level % 5.0) < 0.01 || abs(level % 5.0 - 5.0) < 0.01

/** 双线性加密网格（气压场 ×2），让等压线在 4° 格距下也保持平滑曲线。 */
private fun upsamplePressureGrid(grid: FieldGrid, factor: Int = 2): FieldGrid {
    val rows = (grid.rows - 1) * factor + 1
    val cols = (grid.cols - 1) * factor + 1
    val nodes = ArrayList<WeatherFieldPoint>(rows * cols)
    for (r in 0 until rows) {
        val sr = r.toDouble() / factor
        val r0 = floor(sr).toInt().coerceIn(0, grid.rows - 1)
        val r1 = (r0 + 1).coerceAtMost(grid.rows - 1)
        val tr = sr - r0
        for (c in 0 until cols) {
            val sc = c.toDouble() / factor
            val c0 = floor(sc).toInt().coerceIn(0, grid.cols - 1)
            val c1 = (c0 + 1).coerceAtMost(grid.cols - 1)
            val tc = sc - c0
            val v00 = grid.node(r0, c0).pressure
            val v01 = grid.node(r0, c1).pressure
            val v10 = grid.node(r1, c0).pressure
            val v11 = grid.node(r1, c1).pressure
            val pressure = if (v00.isFinite() && v01.isFinite() && v10.isFinite() && v11.isFinite()) {
                val top = v00 + (v01 - v00) * tc
                val bottom = v10 + (v11 - v10) * tc
                top + (bottom - top) * tr
            } else {
                Double.NaN
            }
            nodes += WeatherFieldPoint(
                lat = grid.latMin + grid.dLat * sr,
                lon = grid.lonMin + grid.dLon * sc,
                pressure = pressure,
            )
        }
    }
    return FieldGrid(rows, cols, grid.latMin, grid.latMax, grid.lonMin, grid.lonMax, nodes)
}

/**
 * marching squares：从规则网格提取覆盖全国的等压线。
 * 以 1 hPa 为间隔绘制密集等压线（5 hPa 倍数加粗为标注主线），先双线性加密 ×4 让曲线平滑。
 */
private fun buildPressureContours(sourceGrid: FieldGrid): PressureContours {
    val grid = upsamplePressureGrid(sourceGrid, factor = 4)
    val finite = grid.nodes.map { it.pressure }.filter { it.isFinite() }
    if (finite.size < 6) return PressureContours.Empty
    val minP = finite.minOrNull() ?: return PressureContours.Empty
    val maxP = finite.maxOrNull() ?: return PressureContours.Empty
    if (maxP - minP < 0.8) return PressureContours.Empty
    val interval = if (maxP - minP > 72.0) 2.0 else 1.0
    val levels = ArrayList<Double>()
    var level = ceil(minP / interval) * interval
    while (level <= maxP + 1e-6 && levels.size < 90) {
        levels += level
        level += interval
    }
    val allSegments = ArrayList<PressureSegment>(levels.size * grid.rows * grid.cols / 2)
    val byLevel = HashMap<Double, MutableList<PressureSegment>>()
    for (lv in levels) {
        val levelSegments = ArrayList<PressureSegment>()
        for (r in 0 until grid.rows - 1) {
            val lat0 = grid.latMin + grid.dLat * r
            val lat1 = grid.latMin + grid.dLat * (r + 1)
            for (c in 0 until grid.cols - 1) {
                val lon0 = grid.lonMin + grid.dLon * c
                val lon1 = grid.lonMin + grid.dLon * (c + 1)
                val v0 = grid.node(r, c).pressure
                val v1 = grid.node(r, c + 1).pressure
                val v2 = grid.node(r + 1, c + 1).pressure
                val v3 = grid.node(r + 1, c).pressure
                if (!v0.isFinite() || !v1.isFinite() || !v2.isFinite() || !v3.isFinite()) continue
                val h0 = v0 >= lv
                val h1 = v1 >= lv
                val h2 = v2 >= lv
                val h3 = v3 >= lv
                if (h0 == h1 && h1 == h2 && h2 == h3) continue
                val p0 = GeoPoint(lat0, lon0)
                val p1 = GeoPoint(lat0, lon1)
                val p2 = GeoPoint(lat1, lon1)
                val p3 = GeoPoint(lat1, lon0)
                fun crossing(a: GeoPoint, b: GeoPoint, va: Double, vb: Double): GeoPoint? {
                    if ((va >= lv) == (vb >= lv)) return null
                    val t = ((lv - va) / (vb - va)).coerceIn(0.0, 1.0)
                    return GeoPoint(a.lat + (b.lat - a.lat) * t, a.lon + (b.lon - a.lon) * t)
                }
                val crossings = ArrayList<GeoPoint>(4)
                crossing(p0, p1, v0, v1)?.let { crossings += it }
                crossing(p1, p2, v1, v2)?.let { crossings += it }
                crossing(p2, p3, v2, v3)?.let { crossings += it }
                crossing(p3, p0, v3, v0)?.let { crossings += it }
                if (crossings.size == 2) {
                    levelSegments += PressureSegment(crossings[0], crossings[1], lv)
                } else if (crossings.size == 4) {
                    if (h0) {
                        levelSegments += PressureSegment(crossings[0], crossings[1], lv)
                        levelSegments += PressureSegment(crossings[2], crossings[3], lv)
                    } else {
                        levelSegments += PressureSegment(crossings[3], crossings[0], lv)
                        levelSegments += PressureSegment(crossings[1], crossings[2], lv)
                    }
                }
            }
        }
        if (levelSegments.isNotEmpty()) {
            allSegments += levelSegments
            if (isMajorPressureLevel(lv)) byLevel[lv] = levelSegments
        }
    }
    val labels = ArrayList<PressureLabel>()
    val sortedLevels = byLevel.keys.sorted()
    val wanted = 3
    sortedLevels.forEach { lv ->
        val segs = byLevel[lv] ?: return@forEach
        for (k in 0 until wanted) {
            val idx = ((k + 0.5f) * segs.size / wanted).toInt().coerceIn(0, segs.size - 1)
            val seg = segs[idx]
            val midLat = (seg.a.lat + seg.b.lat) * 0.5
            val dx = (seg.b.lon - seg.a.lon) * cos(midLat * PI / 180.0)
            val dyNorth = seg.b.lat - seg.a.lat
            if (hypot(dx, dyNorth) < 0.45) continue
            var angle = Math.toDegrees(atan2(-dyNorth, dx)).toFloat()
            if (angle > 90f) angle -= 180f
            if (angle < -90f) angle += 180f
            labels += PressureLabel(
                lat = midLat,
                lon = (seg.a.lon + seg.b.lon) * 0.5,
                angle = angle,
                text = String.format(Locale.US, "%.0f", lv),
                major = isMajorPressureLevel(lv),
            )
        }
    }
    return PressureContours(allSegments, labels.take(36))
}

private data class WindStreak(
    val points: List<GeoPoint>,
    val cumulative: FloatArray,
    val speedNorm: Float,
    val offset: Float,
    val trail: Float,
    /** 0 青绿弱风 / 1 青色 / 2 黄色 / 3 橙金强风。 */
    val bucket: Int,
)

/**
 * 从规则网格风场积分出流线，再在每条流线上放 2 个错开相位的移动风带，
 * 形成密集的流场线条与逐帧流动的发光风线（弱风青绿细线 / 强风橙金粗光带）。
 */
private fun buildWindStreaks(grid: FieldGrid): List<WindStreak> {
    fun sampleVector(lat: Double, lon: Double): FloatArray? {
        val fr = (lat - grid.latMin) / grid.dLat
        val fc = (lon - grid.lonMin) / grid.dLon
        val r0 = floor(fr).toInt().coerceIn(0, grid.rows - 1)
        val r1 = (r0 + 1).coerceAtMost(grid.rows - 1)
        val c0 = floor(fc).toInt().coerceIn(0, grid.cols - 1)
        val c1 = (c0 + 1).coerceAtMost(grid.cols - 1)
        val tr = (fr - r0).coerceIn(0.0, 1.0)
        val tc = (fc - c0).coerceIn(0.0, 1.0)
        var u = 0.0
        var v = 0.0
        var w = 0.0
        fun add(r: Int, c: Int, weight: Double) {
            if (weight <= 0.0) return
            val n = grid.node(r, c)
            if (!n.windSpeed.isFinite() || !n.windDirection.isFinite()) return
            val rad = n.windDirection * PI / 180.0
            u += (-n.windSpeed * sin(rad)) * weight
            v += (n.windSpeed * cos(rad)) * weight
            w += weight
        }
        add(r0, c0, (1 - tr) * (1 - tc))
        add(r0, c1, (1 - tr) * tc)
        add(r1, c0, tr * (1 - tc))
        add(r1, c1, tr * tc)
        if (w <= 1e-6) return null
        val uu = u / w
        val vv = v / w
        val mag = hypot(uu, vv)
        if (!mag.isFinite() || mag < 0.05) return null
        return floatArrayOf(uu.toFloat(), vv.toFloat(), mag.toFloat())
    }

    val streaks = ArrayList<WindStreak>()
    var seed = 987654321L
    fun nextRand(): Float {
        seed = (seed * 1664525L + 1013904223L) and 0x7FFFFFFFL
        return seed / 2147483647f
    }
    val rows = 12
    val cols = 16
    val latBoundLo = grid.latMin + 0.2
    val latBoundHi = grid.latMax - 0.2
    val lonBoundLo = grid.lonMin + 0.2
    val lonBoundHi = grid.lonMax - 0.2
    for (gy in 0 until rows) {
        for (gx in 0 until cols) {
            var lat = (19.0 + gy * (34.0 / (rows - 1)) + (nextRand() - 0.5f) * 2.4)
                .coerceIn(latBoundLo + 0.4, latBoundHi - 0.4)
            var lon = (74.5 + gx * (58.0 / (cols - 1)) + (nextRand() - 0.5f) * 3.2)
                .coerceIn(lonBoundLo + 0.4, lonBoundHi - 0.4)
            val first = sampleVector(lat, lon) ?: continue
            if (first[2] < 1.2f) continue
            val pts = ArrayList<GeoPoint>()
            val speeds = ArrayList<Float>()
            pts += GeoPoint(lat, lon)
            speeds += first[2]
            for (step in 0 until 22) {
                val vec = sampleVector(lat, lon) ?: break
                val ux = vec[0].toDouble()
                val vy = vec[1].toDouble()
                val mag = vec[2].toDouble()
                if (mag < 0.8) break
                val stepDeg = 0.82
                val dLat = (vy / mag) * stepDeg
                val dLon = (ux / mag) * stepDeg / max(0.38, cos(lat * PI / 180.0))
                val nextLat = (lat + dLat).coerceIn(latBoundLo, latBoundHi)
                val nextLon = (lon + dLon).coerceIn(lonBoundLo, lonBoundHi)
                if (abs(nextLat - lat) < 1e-4 && abs(nextLon - lon) < 1e-4) break
                lat = nextLat
                lon = nextLon
                val nv = sampleVector(lat, lon) ?: break
                pts += GeoPoint(lat, lon)
                speeds += nv[2]
            }
            if (pts.size < 5) continue
            val cumulative = FloatArray(pts.size)
            var total = 0.0
            for (i in 1 until pts.size) {
                val dx = (pts[i].lon - pts[i - 1].lon) * cos(pts[i].lat * PI / 180.0)
                val dy = pts[i].lat - pts[i - 1].lat
                total += hypot(dx, dy)
                cumulative[i] = total.toFloat()
            }
            if (total < 1.2) continue
            for (i in cumulative.indices) cumulative[i] = (cumulative[i] / total.toFloat()).coerceIn(0f, 1f)
            val avgSpeed = speeds.average().toFloat()
            val bucket = when {
                avgSpeed >= 36f -> 3
                avgSpeed >= 22f -> 2
                avgSpeed >= 10f -> 1
                else -> 0
            }
            val speedNorm = (avgSpeed / 55f).coerceIn(0f, 1f)
            val baseOffset = nextRand()
            // 每条流线放两个错开半圈的移动风带，密度翻倍且首尾衔接更连续。
            for (particle in 0 until 2) {
                val trail = if (particle == 0) {
                    0.16f + speedNorm * 0.16f
                } else {
                    0.10f + nextRand() * 0.14f + speedNorm * 0.10f
                }
                streaks += WindStreak(
                    points = pts,
                    cumulative = cumulative,
                    speedNorm = speedNorm,
                    offset = (baseOffset + particle * 0.5f + nextRand() * 0.08f) % 1f,
                    trail = trail.coerceIn(0.08f, 0.34f),
                    bucket = if (particle == 1 && bucket == 3) 2 else bucket,
                )
            }
        }
    }
    return streaks
}

private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
    if (edge1 <= edge0) return if (x >= edge1) 1f else 0f
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun hash2(ix: Int, iy: Int, seed: Int): Float {
    var h = ix * 374761393 + iy * 668265263 + seed * 1274126177
    h = (h xor (h ushr 13)) * 1274126177
    h = h xor (h ushr 16)
    return (h and 0x7FFFFFFF).toFloat() / 2147483647f
}

private fun valueNoise(x: Float, y: Float, seed: Int): Float {
    val xi = floor(x).toInt()
    val yi = floor(y).toInt()
    val fx = x - xi
    val fy = y - yi
    val sx = fx * fx * (3f - 2f * fx)
    val sy = fy * fy * (3f - 2f * fy)
    val n00 = hash2(xi, yi, seed)
    val n10 = hash2(xi + 1, yi, seed)
    val n01 = hash2(xi, yi + 1, seed)
    val n11 = hash2(xi + 1, yi + 1, seed)
    val a = n00 + (n10 - n00) * sx
    val b = n01 + (n11 - n01) * sx
    return a + (b - a) * sy
}

private fun fractalNoise(u: Float, v: Float, seed: Int): Float {
    var amp = 0.5f
    var freq = 3.4f
    var sum = 0f
    var norm = 0f
    for (octave in 0 until 4) {
        sum += valueNoise(
            u * freq * 1.35f + octave * 17.3f,
            v * freq + octave * 9.1f,
            seed + octave * 131,
        ) * amp
        norm += amp
        amp *= 0.5f
        freq *= 2.05f
    }
    return if (norm > 0f) sum / norm else 0.5f
}

/**
 * 程序化卫星云图纹理：以真实网格云量 / 湿度 / 降水为主，叠加多尺度分形噪声生成连续云系与灰白层次，
 * 替代此前“34 个城市各画一个白灰圆斑”的近似。只在进入云图图层时生成一次位图。
 */
private fun buildCloudBitmap(grid: FieldGrid): ImageBitmap? {
    val width = 220
    val height = 150
    val pixels = IntArray(width * height)
    var anyCloud = false
    for (y in 0 until height) {
        val v = y / (height - 1f)
        val fr = (1f - v) * (grid.rows - 1)
        val r0 = floor(fr).toInt().coerceIn(0, grid.rows - 1)
        val r1 = (r0 + 1).coerceAtMost(grid.rows - 1)
        val tr = (fr - r0).coerceIn(0f, 1f)
        for (x in 0 until width) {
            val u = x / (width - 1f)
            val fc = u * (grid.cols - 1)
            val c0 = floor(fc).toInt().coerceIn(0, grid.cols - 1)
            val c1 = (c0 + 1).coerceAtMost(grid.cols - 1)
            val tc = (fc - c0).coerceIn(0f, 1f)
            fun bilinear(selector: (WeatherFieldPoint) -> Float): Float {
                val a = selector(grid.node(r0, c0))
                val b = selector(grid.node(r0, c1))
                val c = selector(grid.node(r1, c0))
                val d = selector(grid.node(r1, c1))
                val top = a + (b - a) * tc
                val bottom = c + (d - c) * tc
                return top + (bottom - top) * tr
            }
            val cover = bilinear { n -> if (n.cloudCover in 0..100) n.cloudCover / 100f else 0f }
            val humidity = bilinear { n -> if (n.humidity in 0..100) n.humidity / 100f else 0.5f }
            val rain = bilinear { n -> if (n.precipitation.isFinite()) n.precipitation.toFloat() else 0f }.coerceIn(0f, 10f) / 10f
            if (cover > 0.01f) anyCloud = true
            val n = fractalNoise(u, v, 73)
            val fine = valueNoise(u * 16f + 3.1f, v * 16f + 7.7f, 191)
            val shape = cover * 0.86f + (n - 0.5f) * 0.62f + (humidity - 0.5f) * 0.16f + rain * 0.25f + (fine - 0.5f) * 0.14f
            var alpha = smoothStep(0.26f, 0.72f, shape) * (0.50f + 0.40f * cover)
            val edge = minOf(1f, minOf(u, 1f - u) / 0.07f, minOf(v, 1f - v) / 0.07f).coerceIn(0f, 1f)
            alpha *= edge * 0.92f
            if (alpha < 0.018f) {
                pixels[y * width + x] = 0
                continue
            }
            // 卫星云图灰白层次：厚云更亮、云顶高光、薄云偏灰。
            val highlight = smoothStep(0.54f, 0.86f, fine) * cover
            val lum = (0.60f + 0.28f * n + 0.09f * fine + highlight * 0.20f).coerceIn(0.52f, 0.98f)
            val red = (lum * 252f).toInt().coerceIn(0, 255)
            val green = (lum * 254f).toInt().coerceIn(0, 255)
            val blue = minOf(255f, lum * 258f).toInt().coerceIn(0, 255)
            val a = (alpha * 255f).toInt().coerceIn(0, 255)
            pixels[y * width + x] = (a shl 24) or (red shl 16) or (green shl 8) or blue
        }
    }
    if (!anyCloud) return null
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
    return bitmap.asImageBitmap()
}

private class MapProjector(
    centerLat: Double,
    centerLon: Double,
    zoom: Float,
    private val width: Float,
    private val height: Float,
) {
    private val n = TILE_SIZE * 2.0.pow(zoom.toDouble())
    private val cx = (centerLon + 180.0) / 360.0 * n
    private val cy = run {
        val rad = centerLat.coerceIn(-85.0, 85.0) * PI / 180.0
        (1.0 - ln(tan(rad) + 1.0 / cos(rad)) / PI) / 2.0 * n
    }

    fun project(lat: Double, lon: Double): Offset {
        val x = (lon + 180.0) / 360.0 * n
        val rad = lat.coerceIn(-85.0, 85.0) * PI / 180.0
        val merc = ln(tan(rad) + 1.0 / cos(rad))
        val y = (1.0 - merc / PI) / 2.0 * n
        return Offset((x - cx + width / 2.0).toFloat(), (y - cy + height / 2.0).toFloat())
    }
}

private fun DrawScope.drawPressureContours(
    contours: PressureContours,
    projector: MapProjector,
    textMeasurer: TextMeasurer,
) {
    if (contours.segments.isEmpty()) return
    val w = size.width
    val h = size.height
    val minorPath = Path()
    val majorPath = Path()
    contours.segments.forEach { seg ->
        val a = projector.project(seg.a.lat, seg.a.lon)
        val b = projector.project(seg.b.lat, seg.b.lon)
        if ((a.x < -20f && b.x < -20f) || (a.x > w + 20f && b.x > w + 20f) ||
            (a.y < -20f && b.y < -20f) || (a.y > h + 20f && b.y > h + 20f)
        ) return@forEach
        val path = if (isMajorPressureLevel(seg.level)) majorPath else minorPath
        path.moveTo(a.x, a.y)
        path.lineTo(b.x, b.y)
    }
    drawPath(
        path = minorPath,
        color = Color(0xFF475569).copy(alpha = 0.40f),
        style = Stroke(width = 0.8.dp.toPx(), cap = StrokeCap.Round),
    )
    drawPath(
        path = majorPath,
        color = Color(0xFF1E293B).copy(alpha = 0.74f),
        style = Stroke(width = 1.35.dp.toPx(), cap = StrokeCap.Round),
    )
    contours.labels.forEach { label ->
        val pos = projector.project(label.lat, label.lon)
        if (pos.x < -40f || pos.y < -30f || pos.x > w + 40f || pos.y > h + 30f) return@forEach
        val fontSize = if (label.major) 9.5.sp else 8.5.sp
        val main = textMeasurer.measure(
            text = label.text,
            style = TextStyle(
                color = if (label.major) Color(0xFF111827) else Color(0xFF334155),
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
            ),
        )
        val halo = textMeasurer.measure(
            text = label.text,
            style = TextStyle(
                color = Color.White.copy(alpha = 0.90f),
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
            ),
        )
        rotate(degrees = label.angle, pivot = pos) {
            val left = pos.x - main.size.width / 2f
            val top = pos.y - main.size.height / 2f
            val dx = 1.1.dp.toPx()
            val dy = 1.1.dp.toPx()
            drawText(halo, topLeft = Offset(left - dx, top))
            drawText(halo, topLeft = Offset(left + dx, top))
            drawText(halo, topLeft = Offset(left, top - dy))
            drawText(halo, topLeft = Offset(left, top + dy))
            drawText(halo, topLeft = Offset(left - dx, top - dy))
            drawText(halo, topLeft = Offset(left + dx, top + dy))
            drawText(main, topLeft = Offset(left, top))
        }
    }
}

private fun DrawScope.drawCloudBitmap(
    bitmap: ImageBitmap?,
    grid: FieldGrid?,
    projector: MapProjector,
) {
    if (bitmap == null || grid == null) return
    val tl = projector.project(grid.latMax, grid.lonMin)
    val br = projector.project(grid.latMin, grid.lonMax)
    val dstW = (br.x - tl.x).roundToInt()
    val dstH = (br.y - tl.y).roundToInt()
    if (dstW <= 0 || dstH <= 0) return
    // 轻微压灰底图，让灰白真实云系更接近卫星云图观感。
    drawRect(Color(0xFFDCE3EB).copy(alpha = 0.26f))
    drawImage(
        image = bitmap,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(bitmap.width, bitmap.height),
        dstOffset = IntOffset(tl.x.roundToInt(), tl.y.roundToInt()),
        dstSize = IntSize(dstW, dstH),
        filterQuality = FilterQuality.High,
    )
}

private fun geoPointAlong(streak: WindStreak, t: Float): GeoPoint {
    val pts = streak.points
    if (pts.size <= 1) return pts.firstOrNull() ?: GeoPoint(0.0, 0.0)
    val tt = t.coerceIn(0f, 1f)
    val cumulative = streak.cumulative
    var index = 1
    while (index < cumulative.size - 1 && cumulative[index] < tt) index++
    val c0 = cumulative[index - 1]
    val c1 = cumulative[index]
    val fraction = if (c1 > c0 + 1e-5f) ((tt - c0) / (c1 - c0)).coerceIn(0f, 1f) else 0f
    val a = pts[index - 1]
    val b = pts[index]
    return GeoPoint(a.lat + (b.lat - a.lat) * fraction, a.lon + (b.lon - a.lon) * fraction)
}

/** 动态风线：按帧相位沿每条流线推进发光风带（青弱风 / 黄中风 / 橙金强风）。 */
/** 动态风线：先画一层低对比静态流线揭示完整流场，再按帧相位绘制 4 档发光风带。 */
private fun DrawScope.drawAnimatedWind(
    streaks: List<WindStreak>,
    projector: MapProjector,
    phase: Float,
) {
    if (streaks.isEmpty()) return
    val flowPath = Path()
    val paths = List(4) { Path() }
    val counts = IntArray(4)
    streaks.forEach { streak ->
        // 静态流线（每 4 个控制点取 1 个，避免每帧投影开销过大）。
        val pts = streak.points
        if (pts.size >= 2) {
            var started = false
            val step = max(1, pts.size / 10)
            var i = 0
            while (i < pts.size) {
                val p = projector.project(pts[i].lat, pts[i].lon)
                if (!started) {
                    flowPath.moveTo(p.x, p.y)
                    started = true
                } else {
                    flowPath.lineTo(p.x, p.y)
                }
                i += step
            }
            val last = projector.project(pts.last().lat, pts.last().lon)
            flowPath.lineTo(last.x, last.y)
        }

        val speedFactor = 0.18f + streak.speedNorm * 0.30f
        val head = (streak.offset + phase * speedFactor) % 1f
        if (head <= 0.002f) return@forEach
        val edgeFade = minOf(1f, head / 0.07f, (1f - head) / 0.10f).coerceIn(0.08f, 1f)
        val trail = streak.trail * edgeFade
        val tail = (head - trail).coerceAtLeast(0f)
        if (tail >= head - 0.002f) return@forEach
        val path = paths[streak.bucket]
        var started = false
        val samples = 6
        for (k in 0..samples) {
            val t = tail + (head - tail) * k / samples
            val geo = geoPointAlong(streak, t)
            val pos = projector.project(geo.lat, geo.lon)
            if (!started) {
                path.moveTo(pos.x, pos.y)
                started = true
            } else {
                path.lineTo(pos.x, pos.y)
            }
        }
        counts[streak.bucket]++
    }
    drawPath(
        path = flowPath,
        color = Color(0xFF7DD3FC).copy(alpha = 0.10f),
        style = Stroke(width = 0.8.dp.toPx(), cap = StrokeCap.Round),
    )
    val colors = listOf(
        Color(0xFF2DD4BF),
        Color(0xFF38BDF8),
        Color(0xFFFDE047),
        Color(0xFFFFA726),
    )
    val glowColors = listOf(
        Color(0xFF0F766E),
        Color(0xFF0284C7),
        Color(0xFFFACC15),
        Color(0xFFFB8C00),
    )
    val mainWidths = listOf(1.0f, 1.35f, 1.9f, 2.8f)
    val glowWidths = listOf(3.0f, 4.0f, 5.5f, 8.0f)
    val mainAlphas = listOf(0.78f, 0.82f, 0.88f, 0.94f)
    val glowAlphas = listOf(0.10f, 0.13f, 0.17f, 0.22f)
    for (bucket in 0..3) {
        if (counts[bucket] == 0) continue
        val path = paths[bucket]
        drawPath(
            path = path,
            color = glowColors[bucket].copy(alpha = glowAlphas[bucket]),
            style = Stroke(width = glowWidths[bucket].dp.toPx(), cap = StrokeCap.Round),
        )
        drawPath(
            path = path,
            color = colors[bucket].copy(alpha = mainAlphas[bucket]),
            style = Stroke(width = mainWidths[bucket].dp.toPx(), cap = StrokeCap.Round),
        )
        if (bucket == 3) {
            drawPath(
                path = path,
                color = Color(0xFFFFF0C2).copy(alpha = 0.52f),
                style = Stroke(width = 0.9.dp.toPx(), cap = StrokeCap.Round),
            )
        }
    }
}

private fun DrawScope.drawReferenceWeatherDecor(
    visualLayer: WeatherMapVisualLayer?,
    points: List<WeatherMapPoint>,
    currentCity: CityInfo,
    selectedProvince: String?,
    centerLat: Double,
    centerLon: Double,
    zoom: Float,
    textMeasurer: TextMeasurer,
    fieldGrid: FieldGrid?,
    pressureContours: PressureContours,
    cloudBitmap: ImageBitmap?,
    windStreaks: List<WindStreak>,
    windPhase: Float,
) {
    val w = size.width
    val h = size.height
    val darkWind = visualLayer == WeatherMapVisualLayer.WIND
    val visible = points.filter { it.lat.isFinite() && it.lon.isFinite() }
    val projected = visible.associateWith { projectOnMap(it.lat, it.lon, centerLat, centerLon, zoom) }
    val projector = MapProjector(centerLat, centerLon, zoom, w, h)

    if (visualLayer != null) {
        when (visualLayer) {
            WeatherMapVisualLayer.PRECIP -> drawPrecipOverlay(visible, projected, w, h)
            WeatherMapVisualLayer.TEMP -> drawHeatOverlay(visible, projected, w, h, 0.42f) { p -> tempOverlayColor(p.temp) }
            WeatherMapVisualLayer.HUMIDITY -> drawHeatOverlay(visible, projected, w, h, 0.40f) { p -> humidityOverlayColor(p.humidity) }
            WeatherMapVisualLayer.CLOUD -> drawCloudBitmap(cloudBitmap, fieldGrid, projector)
            WeatherMapVisualLayer.PRESSURE -> drawPressureContours(pressureContours, projector, textMeasurer)
            WeatherMapVisualLayer.WIND -> drawAnimatedWind(windStreaks, projector, windPhase)
            WeatherMapVisualLayer.TYPHOON -> Unit
        }
    }

    // 城市红圈 / 北京红星 + 城市名（优先当前选中的省份，自动避让避免堆字）。
    val placed = ArrayList<Rect>()
    val ordered = visible.sortedByDescending { it.province == selectedProvince }
    ordered.forEach { p ->
        val c = projected[p] ?: return@forEach
        if (c.x < -40f || c.y < -40f || c.x > w + 40f || c.y > h + 40f) return@forEach
        val selected = p.province == selectedProvince
        val markerColor = if (darkWind) Color(0xFFFB7185) else Color(0xFFE53935)
        if (selected) {
            drawCircle(
                if (darkWind) Color(0xFF60A5FA).copy(alpha = 0.22f) else Color(0xFF1E88E5).copy(alpha = 0.15f),
                radius = 12.dp.toPx(),
                center = c,
            )
        }
        if (p.city == "北京") {
            drawCircle(Color.White.copy(alpha = 0.94f), radius = 8.2.dp.toPx(), center = c)
            drawStarPath(center = c, radius = 7.2.dp.toPx(), color = markerColor)
        } else {
            drawCircle(Color.White.copy(alpha = 0.94f), radius = 5.4.dp.toPx(), center = c)
            drawCircle(markerColor.copy(alpha = 0.92f), radius = 5.4.dp.toPx(), center = c, style = Stroke(width = 1.7.dp.toPx()))
            drawCircle(markerColor, radius = 1.9.dp.toPx(), center = c)
        }

        val layout = textMeasurer.measure(
            text = p.city,
            style = TextStyle(
                color = if (darkWind) Color(0xFFF3F4F6) else Color(0xFF111827),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                shadow = Shadow(
                    color = if (darkWind) Color.Black.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.96f),
                    offset = Offset.Zero,
                    blurRadius = 8f,
                ),
            ),
        )
        val lw = layout.size.width.toFloat()
        val lh = layout.size.height.toFloat()
        val gap = 8.dp.toPx()
        val candidates = listOf(
            Offset(c.x - lw / 2f, c.y - lh - gap),
            Offset(c.x - lw / 2f, c.y + 7.dp.toPx()),
            Offset(c.x + 9.dp.toPx(), c.y - lh / 2f),
            Offset(c.x - lw - 9.dp.toPx(), c.y - lh / 2f),
        )
        val chosen = candidates.firstOrNull { pos ->
            val rect = Rect(pos.x - 2.dp.toPx(), pos.y - 1.dp.toPx(), pos.x + lw + 2.dp.toPx(), pos.y + lh + 1.dp.toPx())
            placed.none { rectsOverlap(it, rect) }
        } ?: return@forEach
        placed += Rect(chosen.x - 2.dp.toPx(), chosen.y - 1.dp.toPx(), chosen.x + lw + 2.dp.toPx(), chosen.y + lh + 1.dp.toPx())
        drawText(layout, topLeft = chosen)
    }

    // 当前城市图钉（橙红水滴形，白色描边 + 白点）。
    if (currentCity.lat.isFinite() && currentCity.lon.isFinite() && currentCity.lat != 0.0 && currentCity.lon != 0.0) {
        val c = projectOnMap(currentCity.lat, currentCity.lon, centerLat, centerLon, zoom)
        if (c.x in -30f..w + 30f && c.y in -30f..h + 30f) {
            val r = 9.dp.toPx()
            val tipY = c.y + 2.dp.toPx()
            val headCenter = Offset(c.x, tipY - r * 2.15f)
            val pinColor = Color(0xFFFF4D2E)
            drawOval(
                Color.Black.copy(alpha = 0.18f),
                topLeft = Offset(c.x - r * 0.78f, tipY - r * 0.22f),
                size = Size(r * 1.56f, r * 0.52f),
            )
            val tail = Path().apply {
                moveTo(c.x, tipY)
                lineTo(c.x - r * 0.74f, headCenter.y + r * 0.56f)
                lineTo(c.x + r * 0.74f, headCenter.y + r * 0.56f)
                close()
            }
            drawPath(tail, pinColor)
            drawCircle(Color.White, radius = r + 1.6.dp.toPx(), center = headCenter)
            drawCircle(pinColor, radius = r, center = headCenter)
            drawCircle(Color.White, radius = r * 0.34f, center = headCenter)
        }
    }
}

private fun DrawScope.drawPrecipOverlay(
    points: List<WeatherMapPoint>,
    projected: Map<WeatherMapPoint, Offset>,
    w: Float,
    h: Float,
) {
    points.forEach { p ->
        val amount = if (p.precipitation.isFinite()) p.precipitation else 0.0
        val rainCode = p.weatherCode in 51..67 || p.weatherCode in 80..86
        if (amount <= 0.05 && !rainCode) return@forEach
        val c = projected[p] ?: return@forEach
        if (c.x < -90f || c.y < -90f || c.x > w + 90f || c.y > h + 90f) return@forEach
        val intensity = when {
            amount >= 10.0 -> 1f
            amount >= 3.0 -> 0.72f
            amount >= 0.5 -> 0.45f
            rainCode && amount <= 0.05 -> 0.3f
            else -> 0.2f
        }
        val color = when {
            intensity >= 0.85f -> Color(0xFFFF6B4A)
            intensity >= 0.65f -> Color(0xFFFFD43B)
            intensity >= 0.4f -> Color(0xFF34D399)
            else -> Color(0xFF22D3EE)
        }
        val baseR = 34.dp.toPx() * (0.75f + intensity * 0.65f)
        val spots = listOf(
            Offset(0f, 0f) to 1f,
            Offset(baseR * 0.72f, -baseR * 0.18f) to 0.62f,
            Offset(-baseR * 0.62f, baseR * 0.12f) to 0.68f,
            Offset(baseR * 0.10f, baseR * 0.52f) to 0.55f,
            Offset(-baseR * 0.18f, -baseR * 0.48f) to 0.52f,
            Offset(baseR * 0.85f, baseR * 0.42f) to 0.42f,
        )
        spots.forEach { (off, spotScale) ->
            val blobCenter = c + off
            val radius = baseR * spotScale
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        color.copy(alpha = 0.86f),
                        color.copy(alpha = 0.52f),
                        color.copy(alpha = 0.0f),
                    ),
                    center = blobCenter,
                    radius = radius,
                ),
                radius = radius,
                center = blobCenter,
            )
        }
    }
}

private fun DrawScope.drawHeatOverlay(
    points: List<WeatherMapPoint>,
    projected: Map<WeatherMapPoint, Offset>,
    w: Float,
    h: Float,
    strength: Float,
    colorOf: (WeatherMapPoint) -> Color?,
) {
    val radius = 96.dp.toPx()
    points.forEach { p ->
        val c = projected[p] ?: return@forEach
        if (c.x < -radius || c.y < -radius || c.x > w + radius || c.y > h + radius) return@forEach
        val color = colorOf(p) ?: return@forEach
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    color.copy(alpha = strength),
                    color.copy(alpha = strength * 0.62f),
                    color.copy(alpha = 0.0f),
                ),
                center = c,
                radius = radius,
            ),
            radius = radius,
            center = c,
        )
    }
}

private fun DrawScope.drawCloudOverlay(
    points: List<WeatherMapPoint>,
    projected: Map<WeatherMapPoint, Offset>,
    w: Float,
    h: Float,
) {
    points.forEach { p ->
        val cover = p.cloudCover
        if (cover !in 1..100) return@forEach
        val c = projected[p] ?: return@forEach
        if (c.x < -170f || c.y < -170f || c.x > w + 170f || c.y > h + 170f) return@forEach
        val intensity = cover / 100f
        val radius = 88.dp.toPx() * (0.8f + intensity * 0.5f)
        val core = if (intensity > 0.75f) Color(0xFF94A3B8) else Color(0xFFE2E8F0)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    core.copy(alpha = 0.20f + intensity * 0.38f),
                    core.copy(alpha = 0.10f + intensity * 0.16f),
                    Color.Transparent,
                ),
                center = c,
                radius = radius,
            ),
            radius = radius,
            center = c,
        )
        val highlightCenter = c + Offset(-radius * 0.22f, -radius * 0.15f)
        val highlightRadius = radius * 0.55f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.20f + intensity * 0.45f), Color.Transparent),
                center = highlightCenter,
                radius = highlightRadius,
            ),
            radius = highlightRadius,
            center = highlightCenter,
        )
    }
}

private fun DrawScope.drawPressureOverlay(
    points: List<WeatherMapPoint>,
    projected: Map<WeatherMapPoint, Offset>,
    w: Float,
    h: Float,
    textMeasurer: TextMeasurer,
) {
    val baseColor = Color(0xFF1F2937)
    points.forEach { p ->
        val pressure = p.pressure
        if (!pressure.isFinite()) return@forEach
        val c = projected[p] ?: return@forEach
        if (c.x < -40f || c.y < -40f || c.x > w + 40f || c.y > h + 40f) return@forEach
        val r1 = 24.dp.toPx()
        drawCircle(baseColor.copy(alpha = 0.20f), radius = r1, center = c, style = Stroke(width = 1.1.dp.toPx()))
        drawCircle(baseColor.copy(alpha = 0.12f), radius = r1 * 1.7f, center = c, style = Stroke(width = 1.dp.toPx()))
        val layout = textMeasurer.measure(
            text = String.format(Locale.US, "%.0f", pressure),
            style = TextStyle(color = baseColor.copy(alpha = 0.72f), fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
        )
        drawText(layout, topLeft = Offset(c.x - layout.size.width / 2f, c.y + 12.dp.toPx()))
    }
}

private fun DrawScope.drawWindOverlay(
    points: List<WeatherMapPoint>,
    projected: Map<WeatherMapPoint, Offset>,
    w: Float,
    h: Float,
) {
    points.forEach { p ->
        if (!p.windSpeed.isFinite() || !p.windDirection.isFinite()) return@forEach
        val c = projected[p] ?: return@forEach
        if (c.x < -90f || c.y < -90f || c.x > w + 90f || c.y > h + 90f) return@forEach
        val speed = p.windSpeed.coerceIn(0.0, 120.0).toFloat()
        val angleRad = Math.toRadians(p.windDirection + 180.0)
        val dir = Offset(sin(angleRad).toFloat(), -cos(angleRad).toFloat())
        val perp = Offset(-dir.y, dir.x)
        val length = (22.dp.toPx() + speed * 0.9f).coerceAtMost(58.dp.toPx())
        val color = if (speed >= 28f) Color(0xFFF59E0B) else Color(0xFF0EA5E9)
        val alpha = 0.35f + (speed / 80f).coerceAtMost(0.45f)
        val laneOffsets = listOf(-14f, -5f, 4f, 13f)
        laneOffsets.forEachIndexed { index, offsetDp ->
            val start = c + perp * offsetDp.dp.toPx() + dir * (-length * 0.45f)
            val end = start + dir * length
            val bendSign = if (index % 2 == 0) 1f else -1f
            val control = (start + end) * 0.5f + perp * (bendSign * length * 0.12f)
            val path = Path().apply {
                moveTo(start.x, start.y)
                quadraticBezierTo(control.x, control.y, end.x, end.y)
            }
            drawPath(path, color = color.copy(alpha = alpha), style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

/** 真实瓦片下载：高德公开栅格瓦片优先，失败回退 OSM；内存 LRU + 磁盘缓存，离线时优先读磁盘。 */
private class WeatherTileStore(context: Context) {
    private val memory = LruCache<String, Bitmap>(48)
    private val diskDir = File(context.cacheDir, "weather_map_tiles").apply { runCatching { mkdirs() } }
    private val inFlight = ConcurrentHashMap.newKeySet<String>()

    fun clearMemory() {
        runCatching { memory.evictAll() }
    }

    suspend fun load(z: Int, x: Int, y: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        val key = "$z/$x/$y"
        memory.get(key)?.let { return@withContext it.asImageBitmap() }
        val file = File(diskDir, "${z}_${x}_${y}.png")
        if (file.isFile) {
            val disk = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
            if (disk != null) {
                memory.put(key, disk)
                return@withContext disk.asImageBitmap()
            }
        }
        if (!inFlight.add(key)) return@withContext null
        try {
            val fetched = fetchTile(z, x, y) ?: return@withContext null
            memory.put(key, fetched)
            runCatching {
                val tmp = File(diskDir, "${z}_${x}_${y}.png.tmp")
                tmp.outputStream().use { fetched.compress(Bitmap.CompressFormat.PNG, 90, it) }
                tmp.renameTo(file)
            }
            fetched.asImageBitmap()
        } finally {
            inFlight.remove(key)
        }
    }

    private fun fetchTile(z: Int, x: Int, y: Int): Bitmap? {
        val s = ((x + y) % 4 + 4) % 4 + 1
        val urls = listOf(
            "https://webrd0$s.is.autonavi.com/appmaptile?lang=zh_cn&size=1&scale=1&style=8&x=$x&y=$y&z=$z",
            "https://wprd0$s.is.autonavi.com/appmaptile?lang=zh_cn&size=1&scl=1&style=7&x=$x&y=$y&z=$z",
            "https://tile.openstreetmap.org/$z/$x/$y.png",
        )
        for (url in urls) {
            val bmp = runCatching { download(url) }.getOrNull()
            if (bmp != null && bmp.width > 0 && bmp.height > 0) return bmp
        }
        return null
    }

    private fun download(url: String): Bitmap? {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 4500
            readTimeout = 6000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) QingfengToolbox/2.6")
            setRequestProperty("Accept", "image/png,image/*;q=0.8,*/*;q=0.5")
            if (url.contains("autonavi.com")) {
                setRequestProperty("Referer", "https://www.amap.com/")
            }
        }
        return try {
            if (conn.responseCode != 200) return null
            conn.inputStream.use { BitmapFactory.decodeStream(it) }
        } finally {
            runCatching { conn.disconnect() }
        }
    }
}
