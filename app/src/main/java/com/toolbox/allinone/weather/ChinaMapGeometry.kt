package com.toolbox.allinone.weather

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import org.json.JSONObject
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 中国地图几何（公开行政区划底图，沿用项目内已有地图数据）。
 * 资产来自 DataV.GeoAtlas 100000_full，Albers 投影（标准纬线 25°N / 47°N，中央经线 105°E），
 * 画布 2290 × 1683；只使用 M / l / z 三种 SVG 路径命令，解析后交给 Compose Canvas 绘制。
 */
data class ChinaProvinceShape(
    val name: String,
    val label: Offset,
    val path: Path,
    val polygons: List<FloatArray>,
)

data class ChinaInset(
    val frame: FloatArray,
    val islands: Path,
    val dots: List<Offset>,
)

data class ChinaMapGeometry(
    val width: Float,
    val height: Float,
    val provinces: List<ChinaProvinceShape>,
    val inset: ChinaInset?,
) {
    /** 先按省界多边形命中，没命中时退回最近的省份标注点。 */
    fun provinceAt(x: Float, y: Float): ChinaProvinceShape? {
        provinces.firstOrNull { shape -> shape.polygons.any { pointInPolygon(x, y, it) } }?.let { return it }
        return provinces.minByOrNull { (it.label - Offset(x, y)).getDistanceSquared() }
            ?.takeIf { (it.label - Offset(x, y)).getDistance() < 150f }
    }

    companion object {
        internal fun pointInPolygon(px: Float, py: Float, poly: FloatArray): Boolean {
            if (poly.size < 6) return false
            var inside = false
            var j = poly.size - 2
            var i = 0
            while (i < poly.size) {
                val xi = poly[i]
                val yi = poly[i + 1]
                val xj = poly[j]
                val yj = poly[j + 1]
                if (((yi > py) != (yj > py)) && (px < (xj - xi) * (py - yi) / (yj - yi + 1e-6f) + xi)) {
                    inside = !inside
                }
                j = i
                i += 2
            }
            return inside
        }
    }
}

object ChinaMapLoader {
    private const val ASSET_NAME = "weather/china_map.json"
    @Volatile private var cached: ChinaMapGeometry? = null

    fun load(context: Context): ChinaMapGeometry? {
        cached?.let { return it }
        return synchronized(this) {
            cached ?: runCatching {
                val text = context.applicationContext.assets.open(ASSET_NAME)
                    .bufferedReader(Charsets.UTF_8).use { it.readText() }
                parse(text)
            }.getOrNull()?.also { cached = it }
        }
    }

    internal fun parse(jsonText: String): ChinaMapGeometry {
        val root = JSONObject(jsonText)
        val width = root.optDouble("width", 2290.0).toFloat()
        val height = root.optDouble("height", 1683.0).toFloat()
        val arr = root.optJSONArray("provinces") ?: throw IllegalStateException("china_map.json 缺少 provinces")
        val provinces = ArrayList<ChinaProvinceShape>(arr.length())
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val name = item.optString("name", "").trim()
            val labelArr = item.optJSONArray("label")
            val d = item.optString("path", "")
            if (name.isBlank() || labelArr == null || labelArr.length() < 2 || d.isBlank()) continue
            val (path, polygons) = parseSvgPath(d)
            provinces += ChinaProvinceShape(
                name = name,
                label = Offset(labelArr.optDouble(0).toFloat(), labelArr.optDouble(1).toFloat()),
                path = path,
                polygons = polygons,
            )
        }
        if (provinces.isEmpty()) throw IllegalStateException("china_map.json 没有可用省份路径")
        val insetObj = root.optJSONObject("inset")
        val inset = insetObj?.let { obj ->
            val frameArr = obj.optJSONArray("frame")
            val frame = FloatArray(4) { idx -> frameArr?.optDouble(idx, 0.0)?.toFloat() ?: 0f }
            val (islandPath, _) = parseSvgPath(obj.optString("islands", ""))
            val dotArr = obj.optJSONArray("dots")
            val dots = ArrayList<Offset>(dotArr?.length() ?: 0)
            if (dotArr != null) {
                for (di in 0 until dotArr.length()) {
                    val pair = dotArr.optJSONArray(di) ?: continue
                    if (pair.length() >= 2) {
                        dots += Offset(pair.optDouble(0).toFloat(), pair.optDouble(1).toFloat())
                    }
                }
            }
            ChinaInset(frame = frame, islands = islandPath, dots = dots)
        }
        return ChinaMapGeometry(width, height, provinces, inset)
    }

    /** 解析仅含 M / l / z（兼容 L / m / h / v / Z）的相对/绝对 SVG 路径。 */
    internal fun parseSvgPath(d: String): Pair<Path, List<FloatArray>> {
        val path = Path()
        val polygons = ArrayList<FloatArray>()
        var current: MutableList<Float>? = null
        var i = 0
        val len = d.length
        var cmd = ' '
        var cx = 0f
        var cy = 0f
        var sx = 0f
        var sy = 0f

        fun skipSeparators() {
            while (i < len && (d[i] == ' ' || d[i] == ',' || d[i] == '\n' || d[i] == '\r' || d[i] == '\t')) i++
        }
        fun readNumber(): Float {
            skipSeparators()
            val start = i
            if (i < len && (d[i] == '-' || d[i] == '+')) i++
            while (i < len && (d[i].isDigit() || d[i] == '.')) i++
            val raw = d.substring(start, i)
            return raw.toFloatOrNull() ?: 0f
        }

        while (true) {
            skipSeparators()
            if (i >= len) break
            val ch = d[i]
            if (ch.isLetter()) {
                cmd = ch
                i++
                if (cmd == 'z' || cmd == 'Z') {
                    path.close()
                    current?.let { if (it.size >= 6) { it.add(sx); it.add(sy); polygons.add(it.toFloatArray()) } }
                    current = null
                    cx = sx
                    cy = sy
                    cmd = ' '
                    continue
                }
            }
            when (cmd) {
                'M', 'm' -> {
                    val x = readNumber()
                    val y = readNumber()
                    if (cmd == 'm') { cx += x; cy += y } else { cx = x; cy = y }
                    sx = cx; sy = cy
                    current?.let { if (it.size >= 6) polygons.add(it.toFloatArray()) }
                    current = mutableListOf(cx, cy)
                    path.moveTo(cx, cy)
                    cmd = if (cmd == 'm') 'l' else 'L'
                }
                'L', 'l' -> {
                    val x = readNumber()
                    val y = readNumber()
                    if (cmd == 'l') { cx += x; cy += y } else { cx = x; cy = y }
                    current?.add(cx); current?.add(cy)
                    path.lineTo(cx, cy)
                }
                'H', 'h' -> {
                    val x = readNumber()
                    cx = if (cmd == 'h') cx + x else x
                    current?.add(cx); current?.add(cy)
                    path.lineTo(cx, cy)
                }
                'V', 'v' -> {
                    val y = readNumber()
                    cy = if (cmd == 'v') cy + y else y
                    current?.add(cx); current?.add(cy)
                    path.lineTo(cx, cy)
                }
                else -> {
                    // 未知命令：跳过当前字符避免死循环。
                    i++
                }
            }
        }
        current?.let { if (it.size >= 6) polygons.add(it.toFloatArray()) }
        return path to polygons
    }

    /**
     * WGS84 经纬度 → 地图坐标（2290 × 1683）。
     * 使用与底图一致的球面 Albers（25°N / 47°N，105°E），再用 34 个省会标注点拟合的仿射矩阵落到像素。
     */
    fun project(lat: Double, lon: Double): Offset {
        val phi1 = Math.toRadians(25.0)
        val phi2 = Math.toRadians(47.0)
        val lam0 = Math.toRadians(105.0)
        val n = 0.5 * (sin(phi1) + sin(phi2))
        val c = cos(phi1).pow(2) + 2.0 * n * sin(phi1)
        val phi = Math.toRadians(lat)
        val lam = Math.toRadians(lon) - lam0
        val rho = sqrt((c - 2.0 * n * sin(phi)).coerceAtLeast(0.0)) / n
        val ax = rho * sin(n * lam)
        val ay = -rho * cos(n * lam)
        val x = 2886.54973 * ax + 1.37177953 * ay + 1050.57221
        val y = 47.51978264 * ax - 2721.65697286 * ay - 2898.32085325
        return Offset(x.toFloat(), y.toFloat())
    }
}