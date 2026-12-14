package com.toolbox.allinone.media

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer

/**
 * 音乐视觉增强层（Round29）：封面取色 + 氛围光晕 + 加载微光 + 歌词渐隐。
 *
 * 设计目标：颜色"跟着封面走"而不是跟着歌名 hash 走——主色/辅色从真实专辑封面采样，
 * 切歌时由调用方用 animateColorAsState 平滑过渡，背景、唱片、进度条随之换色。
 * 全部零第三方依赖（Bitmap 手动采样，不用 androidx.palette）。
 */
object MusicCoverPalette {

    private const val MAX_CACHED = 48

    /** key（coverUrl/uri）→ (主色, 辅色)。进程级缓存，按访问序淘汰。 */
    private val cache = object : LinkedHashMap<String, Pair<Color, Color>>(MAX_CACHED, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pair<Color, Color>>?): Boolean =
            size > MAX_CACHED
    }

    /**
     * 从封面 Bitmap 采样主色/辅色。采样失败返回 null（调用方回退到固定配色）。
     * 24×24 降采样 + 15° 色相桶聚合：按"饱和度×亮度"加权，避免大面积灰暗背景色抢走主色。
     */
    fun extract(bitmap: Bitmap, key: String): Pair<Color, Color>? {
        if (key.isNotBlank()) {
            synchronized(cache) { cache[key] }?.let { return it }
        }
        val pair = runCatching { sample(bitmap) }.getOrNull() ?: return null
        if (key.isNotBlank()) synchronized(cache) { cache[key] = pair }
        return pair
    }

    private class Bucket {
        var count = 0
        var score = 0f
        var r = 0f
        var g = 0f
        var b = 0f
    }

    private fun sample(bitmap: Bitmap): Pair<Color, Color>? {
        val w = 24.coerceAtMost(bitmap.width)
        val h = 24.coerceAtMost(bitmap.height)
        if (w < 4 || h < 4) return null
        val scaled = if (bitmap.width == w && bitmap.height == h) bitmap
        else Bitmap.createScaledBitmap(bitmap, w, h, true)
        val pixels = IntArray(w * h)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)
        if (scaled !== bitmap) scaled.recycle()

        val hsv = FloatArray(3)
        val buckets = Array(24) { Bucket() }
        for (pixel in pixels) {
            android.graphics.Color.colorToHSV(pixel, hsv)
            val value = hsv[2]
            val sat = hsv[1]
            if (value < 0.16f || sat < 0.10f) continue          // 过暗 / 无彩色：不参与取色
            if (value > 0.94f && sat < 0.18f) continue          // 过曝白
            val idx = (hsv[0] / 15f).toInt().coerceIn(0, 23)
            val bucket = buckets[idx]
            bucket.count++
            bucket.score += sat * value
            bucket.r += android.graphics.Color.red(pixel)
            bucket.g += android.graphics.Color.green(pixel)
            bucket.b += android.graphics.Color.blue(pixel)
        }
        val ranked = buckets.filter { it.count >= 4 }.sortedByDescending { it.score }
        if (ranked.isEmpty()) return null

        val primaryBucket = ranked[0]
        val primaryIdx = buckets.indexOf(primaryBucket)
        val primary = toVisibleColor(primaryBucket)
        // 辅色：与主色色相相差 ≥60° 的最高分桶（补色/对比色）；没有就主色色相 +42°
        val secondary = ranked.firstOrNull { hueDistance(buckets.indexOf(it), primaryIdx) >= 4 }
            ?.let { toVisibleColor(it) }
            ?: hsvColor((bucketHue(primaryBucket, primaryIdx) + 42f) % 360f, 0.52f, 0.82f)
        return primary to secondary
    }

    /** 桶均色 → 可视区间颜色（太暗的主色做背景会发闷，提亮提饱和） */
    private fun toVisibleColor(bucket: Bucket): Color {
        val n = bucket.count.coerceAtLeast(1)
        val hsv = FloatArray(3)
        android.graphics.Color.RGBToHSV(
            (bucket.r / n).toInt().coerceIn(0, 255),
            (bucket.g / n).toInt().coerceIn(0, 255),
            (bucket.b / n).toInt().coerceIn(0, 255),
            hsv,
        )
        return hsvColor(hsv[0], hsv[1].coerceIn(0.34f, 0.92f), hsv[2].coerceIn(0.46f, 0.88f))
    }

    private fun bucketHue(bucket: Bucket, index: Int): Float = index * 15f + 7.5f

    /** 色相桶距离（桶数），24 桶环形 */
    private fun hueDistance(a: Int, b: Int): Int {
        val d = kotlin.math.abs(a - b)
        return kotlin.math.min(d, 24 - d)
    }

    private fun hsvColor(hue: Float, sat: Float, value: Float): Color =
        Color(android.graphics.Color.HSVToColor(floatArrayOf(hue.coerceIn(0f, 360f), sat, value)))
}

/**
 * 封面主色光晕：径向渐变从颜色衰减到透明，垫在唱片/封面后方营造"发光"氛围。
 * 必须放在 .clip(...) 之前，光晕才不会被裁进圆形里。
 */
fun Modifier.musicGlow(color: Color, glowAlpha: Float = 0.30f): Modifier = this.drawBehind {
    val radius = size.maxDimension * 0.85f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = glowAlpha), color.copy(alpha = 0f)),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}

/**
 * 加载微光：一束斜向高光扫过（只在 active=true 时运行，覆盖物淡出后动画随组合销毁，不常驻耗电）。
 * 用在封面/缩略图占位上，替代死板的纯色底。
 */
fun Modifier.shimmer(active: Boolean = true): Modifier = composed {
    if (!active) {
        this
    } else {
        val transition = rememberInfiniteTransition(label = "shimmer")
        val progress by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1_100, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "shimmerX",
        )
        drawWithContent {
            drawContent()
            val w = size.width
            val h = size.height
            val sweep = w * 0.55f
            val x = progress * (w + sweep * 2f) - sweep
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.16f),
                        Color.Transparent,
                    ),
                    start = Offset(x, 0f),
                    end = Offset(x + sweep, h),
                ),
            )
        }
    }
}

/**
 * 垂直渐隐遮罩：上下边缘淡出（歌词列表"景深"感），不依赖背景色。
 * 原理：离屏合成后用 DstIn 混合 alpha 渐变，只影响绘制不影响触摸。
 */
fun Modifier.verticalFadeMask(top: Float = 0.10f, bottom: Float = 0.16f): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Transparent,
                    top to Color.Black,
                    (1f - bottom) to Color.Black,
                    1f to Color.Transparent,
                ),
                blendMode = BlendMode.DstIn,
            )
        }
