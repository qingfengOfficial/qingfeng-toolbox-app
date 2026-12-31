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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.weather.CityInfo
import com.toolbox.allinone.weather.WeatherMapPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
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
 */
@Composable
internal fun WeatherRealTileMap(
    points: List<WeatherMapPoint>,
    layer: MapLayer,
    selectedProvince: String?,
    activePoint: WeatherMapPoint?,
    currentCity: CityInfo,
    onSelectProvince: (String) -> Unit,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    onMapTap: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val tileStore = remember(context) { WeatherTileStore(context.applicationContext) }
    val scope = rememberCoroutineScope()
    val tiles = remember { mutableStateMapOf<TileKey, ImageBitmap>() }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var centerLat by remember { mutableStateOf(MAP_DEFAULT_LAT) }
    var centerLon by remember { mutableStateOf(MAP_DEFAULT_LON) }
    var zoom by remember { mutableStateOf(3.05f) }
    var initialized by remember { mutableStateOf(false) }
    val requested = remember { mutableSetOf<TileKey>() }
    // 交互式地图的 pointerInput 只启动一次；天气刷新后 points / 回调变化必须通过 State 读取最新值。
    val latestPoints by rememberUpdatedState(points)
    val latestOnMapTap by rememberUpdatedState(onMapTap)
    val latestOnSelectProvince by rememberUpdatedState(onSelectProvince)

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

    LaunchedEffect(boxSize, tileStore) {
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
                    zoom = fitChinaZoom(size.width, size.height)
                }
            }
            .then(gestureModifier),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas
            drawRect(Color(0xFF0C2437))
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
                        )
                    } else {
                        drawRect(Color(0xFF143550), topLeft = Offset(px.toFloat(), py.toFloat()), size = Size(tilePx.toFloat(), tilePx.toFloat()))
                        drawRect(
                            Color.White.copy(alpha = 0.05f),
                            topLeft = Offset(px.toFloat(), py.toFloat()),
                            size = Size(tilePx.toFloat(), tilePx.toFloat()),
                            style = Stroke(width = 1f),
                        )
                    }
                }
            }
            // 轻微暗角，让白底路网上的天气点位/文字更清楚。
            drawRect(
                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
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
                drawCircle(Color(0xFF061522).copy(alpha = 0.35f), radius = (if (selected) 6.5.dp.toPx() else 4.8.dp.toPx()), center = Offset(x, y + 1.5.dp.toPx()))
                drawCircle(color.copy(alpha = 0.96f), radius = if (selected) 5.4.dp.toPx() else 4.0.dp.toPx(), center = Offset(x, y))
                drawCircle(Color.White.copy(alpha = if (selected) 0.98f else 0.78f), radius = if (selected) 5.4.dp.toPx() else 4.0.dp.toPx(), center = Offset(x, y), style = Stroke(width = if (selected) 2.0.dp.toPx() else 1.2.dp.toPx()))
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

        // 真实地图来源署名（按工信部/OSM 要求保留）。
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

        if (interactive) {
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
                    zoom = fitChinaZoom(boxSize.width, boxSize.height)
                    centerLat = MAP_DEFAULT_LAT
                    centerLon = MAP_DEFAULT_LON
                }
            }
        }

        if (tiles.isEmpty()) {
            Text(
                "正在加载真实地图瓦片…",
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 11.sp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF081C2B).copy(alpha = 0.78f))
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

/** 真实瓦片下载：高德公开栅格瓦片优先，失败回退 OSM；内存 LRU + 磁盘缓存，离线时优先读磁盘。 */
private class WeatherTileStore(context: Context) {
    private val memory = LruCache<String, Bitmap>(48)
    private val diskDir = File(context.cacheDir, "weather_map_tiles").apply { runCatching { mkdirs() } }
    private val inFlight = ConcurrentHashMap.newKeySet<String>()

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