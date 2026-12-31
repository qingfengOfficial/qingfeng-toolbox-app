package com.toolbox.allinone.weather

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.roundToInt

/**
 * 天气页实时卫星云图背景（真实观测数据，非程序化贴图）。
 *
 * 数据使用 NASA GIBS 公开 WMS 服务提供的葵花卫星（Himawari AHI）13 波段洁净红外云图，
 * 10 分钟一帧、免 Key、全球覆盖。运行时按当前城市经纬度裁出竖屏区域，取最近两个时次
 * 做循环叠化，并根据天气状况调整云层强度；网络不可用时返回空列表，由天气页回退到
 * 原有的程序化云层。
 */
object SatelliteCloudRepository {
    private const val WMS_BASE = "https://gibs.earthdata.nasa.gov/wms/epsg4326/best/wms.cgi"
    private const val LAYER = "Himawari_AHI_Band13_Clean_Infrared"
    private const val FRAME_W = 600
    private const val FRAME_H = 1200
    private const val STEP_MS = 10 * 60 * 1000L

    data class CloudFrame(val timestampMs: Long, val bitmap: Bitmap)
    private data class CacheEntry(val atMs: Long, val frames: List<CloudFrame>)

    private val cache = HashMap<String, CacheEntry>()

    /**
     * 获取城市上空的最近两帧真实卫星云图；失败返回空列表，不抛出异常。
     * 15 分钟内重复进入同一城市直接读内存缓存。
     */
    suspend fun fetchFrames(
        lat: Double,
        lon: Double,
        nowMs: Long = System.currentTimeMillis(),
    ): List<CloudFrame> = withContext(Dispatchers.IO) {
        if (!lat.isFinite() || !lon.isFinite() || lat !in -70.0..70.0 || lon !in -180.0..180.0) {
            return@withContext emptyList()
        }
        val key = String.format(Locale.ROOT, "%.2f,%.2f", lat, lon)
        val hit = synchronized(cache) { cache[key] }
        if (hit != null && nowMs - hit.atMs in 0 until 15 * 60 * 1000L) {
            return@withContext hit.frames
        }
        val frames = runCatching { fetchLatest(lat, lon, nowMs) }.getOrDefault(emptyList())
        if (frames.isNotEmpty()) {
            synchronized(cache) {
                if (cache.size >= 8) cache.clear()
                cache[key] = CacheEntry(nowMs, frames)
            }
        }
        frames
    }

    private fun fetchLatest(lat: Double, lon: Double, nowMs: Long): List<CloudFrame> {
        val bbox = buildBbox(lat, lon)
        val aligned = (nowMs / STEP_MS) * STEP_MS
        // GIBS 葵花卫星产品通常有约 40–70 分钟处理延迟：从 30 分钟前开始向前探测，最多 9 个时次。
        var ts = aligned - 30 * 60 * 1000L
        var newest: Bitmap? = null
        var newestTs = 0L
        for (attempt in 0 until 9) {
            val bmp = fetchImage(bbox, ts)
            if (bmp != null && hasCloudContent(bmp)) {
                newest = bmp
                newestTs = ts
                break
            }
            ts -= STEP_MS
        }
        if (newest == null) return emptyList()
        val frames = mutableListOf<CloudFrame>()
        frames.add(CloudFrame(newestTs, styleCloudBitmap(newest)))
        newest.recycle()
        val prev = fetchImage(bbox, newestTs - STEP_MS)?.takeIf { hasCloudContent(it) }
        if (prev != null) {
            frames.add(CloudFrame(newestTs - STEP_MS, styleCloudBitmap(prev)))
            prev.recycle()
        }
        return frames
    }

    /** 以城市为中心裁出竖屏 1:2 区域；中纬度约 ±8° 纬度、±4.5° 经度。 */
    private fun buildBbox(lat: Double, lon: Double): String {
        val latHalf = 8.0
        val cosLat = cos(Math.toRadians(lat)).coerceAtLeast(0.25)
        val lonHalf = latHalf * (FRAME_W.toDouble() / FRAME_H.toDouble()) / cosLat
        val latMin = (lat - latHalf).coerceAtLeast(-85.0)
        val latMax = (lat + latHalf).coerceAtMost(85.0)
        val lonMin = (lon - lonHalf).coerceAtLeast(-180.0)
        val lonMax = (lon + lonHalf).coerceAtMost(180.0)
        return String.format(Locale.ROOT, "%.4f,%.4f,%.4f,%.4f", lonMin, latMin, lonMax, latMax)
    }

    private fun formatUtc(ms: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(ms))
    }

    private fun fetchImage(bbox: String, timestampMs: Long): Bitmap? {
        val url = "$WMS_BASE?SERVICE=WMS&REQUEST=GetMap&VERSION=1.1.1" +
            "&LAYERS=$LAYER&STYLES=&FORMAT=image/png&TRANSPARENT=true" +
            "&HEIGHT=$FRAME_H&WIDTH=$FRAME_W&SRS=EPSG:4326&BBOX=$bbox&TIME=${formatUtc(timestampMs)}"
        val conn = (URL(url).openConnection() as? HttpURLConnection) ?: return null
        return try {
            conn.connectTimeout = 6000
            conn.readTimeout = 12000
            conn.setRequestProperty("User-Agent", "QFToolbox/WeatherCloudBackground")
            if (conn.responseCode != 200) return null
            val bytes = conn.inputStream.use { it.readBytes() }
            // 无该时次数据时服务端会返回约 1KB 的空白 PNG，直接跳过解码。
            if (bytes.size < 6000) return null
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }

    private fun hasCloudContent(bmp: Bitmap): Boolean {
        val stepX = (bmp.width / 8).coerceAtLeast(1)
        val stepY = (bmp.height / 8).coerceAtLeast(1)
        var bright = 0
        var total = 0
        var y = stepY / 2
        while (y < bmp.height) {
            var x = stepX / 2
            while (x < bmp.width) {
                val p = bmp.getPixel(x, y)
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                if ((r + g + b) / 3 > 60) bright++
                total++
                x += stepX
            }
            y += stepY
        }
        return total > 0 && bright * 4 >= total
    }

    /**
     * 把原始红外观测图转为透明云层：灰度亮部 → 柔白云，冷云顶（蓝/青色）→ 冰蓝高光；
     * 暗部（晴空/地表）转为透明，便于叠加在深蓝天空之上。
     */
    fun styleCloudBitmap(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        for (i in pixels.indices) {
            val p = pixels[i]
            val r = ((p shr 16) and 0xFF) / 255f
            val g = ((p shr 8) and 0xFF) / 255f
            val b = (p and 0xFF) / 255f
            val lum = 0.299f * r + 0.587f * g + 0.114f * b
            val cold = ((b - r) / 0.50f).coerceIn(0f, 1f)
            val t = ((lum - 0.26f) / 0.52f).coerceIn(0f, 1f)
            val mask = t * t * (3f - 2f * t)
            val density = (mask * 0.82f + cold * 0.55f).coerceIn(0f, 1f)
            val cr = ((0.78f + (0.46f - 0.78f) * cold) * 255f).roundToInt().coerceIn(0, 255)
            val cg = ((0.88f + (0.82f - 0.88f) * cold) * 255f).roundToInt().coerceIn(0, 255)
            val cb = 255
            val ca = (density * 0.92f * 255f).roundToInt().coerceIn(0, 255)
            pixels[i] = (ca shl 24) or (cr shl 16) or (cg shl 8) or cb
        }
        blurPixels(pixels, w, h, 4)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }
    /** 可分离滑动窗口盒式模糊，柔化卫星图像素块，让云层作为背景更柔和。 */
    private fun blurPixels(pixels: IntArray, w: Int, h: Int, radius: Int) {
        if (radius <= 0 || w <= 1 || h <= 1) return
        val tmp = IntArray(w * h)
        val win = radius * 2 + 1
        // 横向
        for (y in 0 until h) {
            val row = y * w
            var sa = 0; var sr = 0; var sg = 0; var sb = 0
            for (i in -radius..radius) {
                val p = pixels[row + i.coerceIn(0, w - 1)]
                sa += (p ushr 24) and 0xFF; sr += (p shr 16) and 0xFF
                sg += (p shr 8) and 0xFF; sb += p and 0xFF
            }
            for (x in 0 until w) {
                tmp[row + x] = ((sa / win) shl 24) or ((sr / win) shl 16) or ((sg / win) shl 8) or (sb / win)
                val outP = pixels[row + (x - radius).coerceIn(0, w - 1)]
                val inP = pixels[row + (x + radius + 1).coerceIn(0, w - 1)]
                sa += ((inP ushr 24) and 0xFF) - ((outP ushr 24) and 0xFF)
                sr += ((inP shr 16) and 0xFF) - ((outP shr 16) and 0xFF)
                sg += ((inP shr 8) and 0xFF) - ((outP shr 8) and 0xFF)
                sb += (inP and 0xFF) - (outP and 0xFF)
            }
        }
        // 纵向
        for (x in 0 until w) {
            var sa = 0; var sr = 0; var sg = 0; var sb = 0
            for (i in -radius..radius) {
                val p = tmp[i.coerceIn(0, h - 1) * w + x]
                sa += (p ushr 24) and 0xFF; sr += (p shr 16) and 0xFF
                sg += (p shr 8) and 0xFF; sb += p and 0xFF
            }
            for (y in 0 until h) {
                pixels[y * w + x] = ((sa / win) shl 24) or ((sr / win) shl 16) or ((sg / win) shl 8) or (sb / win)
                val outP = tmp[(y - radius).coerceIn(0, h - 1) * w + x]
                val inP = tmp[(y + radius + 1).coerceIn(0, h - 1) * w + x]
                sa += ((inP ushr 24) and 0xFF) - ((outP ushr 24) and 0xFF)
                sr += ((inP shr 16) and 0xFF) - ((outP shr 16) and 0xFF)
                sg += ((inP shr 8) and 0xFF) - ((outP shr 8) and 0xFF)
                sb += (inP and 0xFF) - (outP and 0xFF)
            }
        }
    }
}
