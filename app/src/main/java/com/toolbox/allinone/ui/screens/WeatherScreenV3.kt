package com.toolbox.allinone.ui.screens

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import com.toolbox.allinone.feel.qfScrollProgress
import com.toolbox.allinone.feel.qfScrollProgressLine
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.toolbox.allinone.astronomy.AstronomyCalculator
import com.toolbox.allinone.astronomy.AstronomySnapshot
import com.toolbox.allinone.core.AppLogger
import com.toolbox.allinone.weather.*
import com.toolbox.allinone.ui.theme.QfStatePanel
import com.toolbox.allinone.ui.animation.QfLoadingPulse
import com.toolbox.allinone.widget.WidgetRefresh
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.PI
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator

@Composable
private fun animationsDisabled(): Boolean {
    val context = LocalContext.current
    return remember {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f) == 0f
    }
}

private fun weatherIcon(icon: Int): androidx.compose.ui.graphics.vector.ImageVector = when (icon) {
    0, 100 -> Icons.Default.WbSunny
    150 -> Icons.Default.DarkMode
    1, 101, 151, 2, 102, 103, 152, 153 -> Icons.Default.CloudQueue
    3, 104, 154 -> Icons.Default.Cloud
    45, 48, 500, 501, 502, 503, 504, 509, 510, 511, 512, 513, 514, 515 -> Icons.Default.BlurOn
    51, 53, 55, 300, 301, 305, 306, 307, 308, 309, 310, 311, 312, 61, 63, 65, 80, 81, 82, 302, 303, 304 -> Icons.Default.WaterDrop
    66, 67, 71, 73, 75, 77, 85, 86, 400, 401, 402, 403, 404, 405, 406, 407, 408, 409, 410, 456, 457 -> Icons.Default.AcUnit
    95, 96, 99 -> Icons.Default.Thunderstorm
    else -> Icons.Default.CloudQueue
}
private fun weatherIconKey(icon: Int): String = when (icon) {
    0, 100 -> "sunny"
    150 -> "moon"
    1, 101, 151, 2, 102, 103, 152, 153 -> "partly_cloudy"
    3, 104, 154 -> "cloudy"
    45, 48, 500, 501, 502, 503, 504, 509, 510, 511, 512, 513, 514, 515 -> "fog"
    51, 53, 55, 300, 301, 305, 306, 307, 308, 309, 310, 311, 312, 61, 63, 65, 80, 81, 82, 302, 303, 304 -> "rain"
    66, 67, 71, 73, 75, 77, 85, 86, 400, 401, 402, 403, 404, 405, 406, 407, 408, 409, 410, 456, 457 -> "snow"
    95, 96, 99 -> "storm"
    else -> "partly_cloudy"
}
/** 天气 kind → emoji（系统彩色 emoji，替代手绘/矢量图标） */
private fun weatherEmoji(kind: String): String = when (kind) {
    "sunny" -> "☀️"
    "moon" -> "🌙"
    "partly_cloudy" -> "⛅"
    "cloudy" -> "☁️"
    "rain" -> "🌧️"
    "snow" -> "❄️"
    "storm" -> "⛈️"
    "fog" -> "🌫️"
    else -> "☀️"
}
private fun qualityColor(aqi: Int): Color = when {
    aqi <= 50 -> Color(0xFF43A047)
    aqi <= 100 -> Color(0xFFF9A825)
    aqi <= 150 -> Color(0xFFFB8C00)
    aqi <= 200 -> Color(0xFFE53935)
    else -> Color(0xFF9C27B0)
}


// ================= 指标卡统一线性图标（24 网格 / 等比圆头描边 / 主题色光晕） =================
@Composable
private fun MetricGlyphV3(kind: String, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val ox = (size.width - 24f * u) / 2f
        val oy = (size.height - 24f * u) / 2f
        val tint = metricAccent(kind)
        fun o(x: Float, y: Float) = Offset(ox + x * u, oy + y * u)
        fun ln(x1: Float, y1: Float, x2: Float, y2: Float, w: Float = 2.1f, a: Float = 1f) =
            drawLine(tint.copy(alpha = a), o(x1, y1), o(x2, y2), strokeWidth = w * u, cap = StrokeCap.Round)
        fun ring(cx: Float, cy: Float, r: Float, w: Float = 2.1f, a: Float = 1f) =
            drawCircle(tint.copy(alpha = a), r * u, o(cx, cy), style = Stroke(w * u))
        fun dot(cx: Float, cy: Float, r: Float, a: Float = 1f) =
            drawCircle(tint.copy(alpha = a), r * u, o(cx, cy))
        fun stroke(path: Path, w: Float = 2.1f, a: Float = 1f) =
            drawPath(path, tint.copy(alpha = a), style = Stroke(w * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        fun fill(path: Path, a: Float = 1f) = drawPath(path, tint.copy(alpha = a))
        fun arc(cx: Float, cy: Float, r: Float, start: Float, sweep: Float, w: Float = 2.1f, a: Float = 1f) =
            drawArc(tint.copy(alpha = a), start, sweep, false, o(cx - r, cy - r), Size(r * 2 * u, r * 2 * u), style = Stroke(w * u, cap = StrokeCap.Round))

        when (kind) {
            "feels" -> {
                // 单轮廓温度计：管身与玻璃球用圆弧拼成一体 + 水银柱 + 两档刻度
                val thermo = Path().apply {
                    moveTo(o(9.7f, 14.7f).x, o(9.7f, 14.7f).y)
                    lineTo(o(9.7f, 5.1f).x, o(9.7f, 5.1f).y)
                    arcTo(androidx.compose.ui.geometry.Rect(o(9.7f, 2.8f), o(14.3f, 7.4f)), 180f, 180f, false)
                    lineTo(o(14.3f, 14.7f).x, o(14.3f, 14.7f).y)
                    arcTo(androidx.compose.ui.geometry.Rect(o(8.6f, 13.8f), o(15.4f, 20.6f)), -47.4f, 274.8f, false)
                    close()
                }
                stroke(thermo, w = 2.05f)
                ln(12f, 8.8f, 12f, 17.0f, w = 2.0f)
                dot(12f, 17.2f, 1.35f)
                ln(16.7f, 6.8f, 18.8f, 6.8f, w = 1.9f, a = .82f)
                ln(16.7f, 10.2f, 18.8f, 10.2f, w = 1.9f, a = .82f)
            }
            "humidity" -> {
                // 水滴单轮廓 + 内侧高光弧
                val drop = Path().apply {
                    moveTo(o(12f, 3.2f).x, o(12f, 3.2f).y)
                    cubicTo(o(12f, 3.2f).x, o(12f, 3.2f).y, o(18.6f, 9.8f).x, o(18.6f, 9.8f).y, o(18.6f, 14.4f).x, o(18.6f, 14.4f).y)
                    cubicTo(o(18.6f, 18.0f).x, o(18.6f, 18.0f).y, o(15.6f, 20.5f).x, o(15.6f, 20.5f).y, o(12f, 20.5f).x, o(12f, 20.5f).y)
                    cubicTo(o(8.4f, 20.5f).x, o(8.4f, 20.5f).y, o(5.4f, 18.0f).x, o(5.4f, 18.0f).y, o(5.4f, 14.4f).x, o(5.4f, 14.4f).y)
                    cubicTo(o(5.4f, 9.8f).x, o(5.4f, 9.8f).y, o(12f, 3.2f).x, o(12f, 3.2f).y, o(12f, 3.2f).x, o(12f, 3.2f).y)
                    close()
                }
                stroke(drop, w = 2.1f)
                val gloss = Path().apply {
                    moveTo(o(9.1f, 14.2f).x, o(9.1f, 14.2f).y)
                    cubicTo(o(9.1f, 15.6f).x, o(9.1f, 15.6f).y, o(9.9f, 16.8f).x, o(9.9f, 16.8f).y, o(11.0f, 17.4f).x, o(11.0f, 17.4f).y)
                }
                stroke(gloss, w = 1.7f, a = .72f)
            }
            "visibility" -> {
                // 杏仁眼轮廓 + 虹膜环 + 瞳孔实心点
                val eye = Path().apply {
                    moveTo(o(2.6f, 12f).x, o(2.6f, 12f).y)
                    cubicTo(o(5.2f, 7.4f).x, o(5.2f, 7.4f).y, o(8.4f, 5.4f).x, o(8.4f, 5.4f).y, o(12f, 5.4f).x, o(12f, 5.4f).y)
                    cubicTo(o(15.6f, 5.4f).x, o(15.6f, 5.4f).y, o(18.8f, 7.4f).x, o(18.8f, 7.4f).y, o(21.4f, 12f).x, o(21.4f, 12f).y)
                    cubicTo(o(18.8f, 16.6f).x, o(18.8f, 16.6f).y, o(15.6f, 18.6f).x, o(15.6f, 18.6f).y, o(12f, 18.6f).x, o(12f, 18.6f).y)
                    cubicTo(o(8.4f, 18.6f).x, o(8.4f, 18.6f).y, o(5.2f, 16.6f).x, o(5.2f, 16.6f).y, o(2.6f, 12f).x, o(2.6f, 12f).y)
                    close()
                }
                stroke(eye, w = 2.1f)
                ring(12f, 12f, 3.15f, w = 2.05f)
                dot(12f, 12f, 1.15f)
            }
            "pressure" -> {
                // 开口表盘弧 + 三处外刻度 + 指针 + 轴心点
                arc(12f, 12.3f, 8.0f, 140f, 260f, w = 2.1f)
                listOf(140f, 270f, 400f).forEach { deg ->
                    val a = Math.toRadians(deg.toDouble())
                    ln(
                        12f + cos(a.toFloat()) * 8.8f, 12.3f + sin(a.toFloat()) * 8.8f,
                        12f + cos(a.toFloat()) * 10.2f, 12.3f + sin(a.toFloat()) * 10.2f,
                        w = 1.9f, a = if (deg == 270f) .9f else .62f
                    )
                }
                ln(12f, 12.3f, 15.6f, 7.7f, w = 2.15f)
                dot(12f, 12.3f, 1.45f)
            }
            "wind" -> {
                // 经典风线：三条水平线 + 三处回卷（顶部小卷、中部大卷、底部下卷）
                ln(3.0f, 6.8f, 10.4f, 6.8f, w = 2.0f)
                arc(10.4f, 4.4f, 2.4f, 90f, 260f, w = 2.0f)
                ln(1.8f, 12.0f, 17.6f, 12.0f, w = 2.0f)
                arc(17.6f, 8.8f, 3.2f, 90f, 265f, w = 2.0f)
                ln(4.6f, 17.2f, 13.8f, 17.2f, w = 2.0f)
                arc(13.8f, 19.8f, 2.6f, -90f, 265f, w = 2.0f)
            }
            "uv" -> {
                // 八道等长日芒 + 日核圆环 + 淡填充
                drawCircle(tint.copy(alpha = .16f), 4.0f * u, o(12f, 12f))
                ring(12f, 12f, 4.0f, w = 2.15f)
                for (i in 0 until 8) {
                    val a = Math.toRadians((i * 45.0 - 90.0))
                    ln(
                        12f + cos(a.toFloat()) * 6.4f, 12f + sin(a.toFloat()) * 6.4f,
                        12f + cos(a.toFloat()) * 8.6f, 12f + sin(a.toFloat()) * 8.6f,
                        w = 2.05f
                    )
                }
            }
            "aqi" -> {
                // 线性圆环 + 叶片轮廓 + 叶脉
                ring(12f, 12f, 8.9f, w = 1.95f, a = .92f)
                val leaf = Path().apply {
                    moveTo(o(7.8f, 16.2f).x, o(7.8f, 16.2f).y)
                    cubicTo(o(7.2f, 11.8f).x, o(7.2f, 11.8f).y, o(10.2f, 8.3f).x, o(10.2f, 8.3f).y, o(16.0f, 8.0f).x, o(16.0f, 8.0f).y)
                    cubicTo(o(16.4f, 13.4f).x, o(16.4f, 13.4f).y, o(13.2f, 16.6f).x, o(13.2f, 16.6f).y, o(7.8f, 16.2f).x, o(7.8f, 16.2f).y)
                    close()
                }
                stroke(leaf, w = 1.9f)
                ln(9.2f, 14.8f, 13.8f, 10.2f, w = 1.7f, a = .85f)
            }
            "hourly" -> {
                // 极简时钟：圆环 + 两针 + 轴心点
                ring(12f, 12f, 8.7f, w = 2.1f)
                ln(12f, 12f, 12f, 7.1f, w = 2.1f)
                ln(12f, 12f, 15.8f, 13.9f, w = 2.1f)
                dot(12f, 12f, 1.25f)
            }
            "calendar" -> {
                // 线性日历：圆角框 + 双挂环 + 分隔线 + 三点日期
                drawRoundRect(
                    tint, o(3.8f, 5.2f), Size(16.4f * u, 15.4f * u),
                    androidx.compose.ui.geometry.CornerRadius(2.6f * u, 2.6f * u),
                    style = Stroke(2.05f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                ln(8.4f, 2.9f, 8.4f, 7.2f, w = 2.0f)
                ln(15.6f, 2.9f, 15.6f, 7.2f, w = 2.0f)
                ln(4.3f, 10.2f, 19.7f, 10.2f, w = 1.9f, a = .9f)
                dot(8.4f, 14.8f, 1.15f)
                dot(12f, 14.8f, 1.15f)
                dot(15.6f, 14.8f, 1.15f)
            }
            "map" -> {
                // 线性折叠地图 + 实心定位针（镂空圆孔）
                val mapShape = Path().apply {
                    moveTo(o(2.6f, 6.6f).x, o(2.6f, 6.6f).y)
                    lineTo(o(8.8f, 4.6f).x, o(8.8f, 4.6f).y)
                    lineTo(o(15.2f, 6.6f).x, o(15.2f, 6.6f).y)
                    lineTo(o(21.4f, 4.6f).x, o(21.4f, 4.6f).y)
                    lineTo(o(21.4f, 17.4f).x, o(21.4f, 17.4f).y)
                    lineTo(o(15.2f, 19.4f).x, o(15.2f, 19.4f).y)
                    lineTo(o(8.8f, 17.4f).x, o(8.8f, 17.4f).y)
                    lineTo(o(2.6f, 19.4f).x, o(2.6f, 19.4f).y)
                    close()
                }
                stroke(mapShape, w = 2.0f)
                ln(8.8f, 4.6f, 8.8f, 17.4f, w = 1.85f, a = .8f)
                ln(15.2f, 6.6f, 15.2f, 19.4f, w = 1.85f, a = .8f)
                val pin = Path().apply {
                    moveTo(o(12f, 15.8f).x, o(12f, 15.8f).y)
                    cubicTo(o(10.1f, 13.4f).x, o(10.1f, 13.4f).y, o(8.8f, 12.0f).x, o(8.8f, 12.0f).y, o(8.8f, 10.0f).x, o(8.8f, 10.0f).y)
                    cubicTo(o(8.8f, 7.5f).x, o(8.8f, 7.5f).y, o(10.1f, 6.1f).x, o(10.1f, 6.1f).y, o(12f, 6.1f).x, o(12f, 6.1f).y)
                    cubicTo(o(13.9f, 6.1f).x, o(13.9f, 6.1f).y, o(15.2f, 7.5f).x, o(15.2f, 7.5f).y, o(15.2f, 10.0f).x, o(15.2f, 10.0f).y)
                    cubicTo(o(15.2f, 12.0f).x, o(15.2f, 12.0f).y, o(13.9f, 13.4f).x, o(13.9f, 13.4f).y, o(12f, 15.8f).x, o(12f, 15.8f).y)
                    close()
                }
                val hole = Path().apply { addOval(androidx.compose.ui.geometry.Rect(o(10.9f, 8.9f), o(13.1f, 11.1f))) }
                fill(Path.combine(PathOperation.Difference, pin, hole))
            }
            "sunrise" -> {
                // 地平线 + 半日弧 + 五道扇形光芒
                ln(2.6f, 18.4f, 21.4f, 18.4f, w = 2.15f)
                arc(12f, 18.4f, 4.9f, 180f, 180f, w = 2.1f)
                listOf(-150f, -120f, -90f, -60f, -30f).forEach { angle ->
                    val a = Math.toRadians(angle.toDouble())
                    ln(
                        12f + cos(a.toFloat()) * 6.8f, 18.4f + sin(a.toFloat()) * 6.8f,
                        12f + cos(a.toFloat()) * 8.8f, 18.4f + sin(a.toFloat()) * 8.8f,
                        w = 2.0f
                    )
                }
            }
            "moon" -> {
                // 实心月牙 + 四角星芒 + 伴星点
                val outer = Path().apply { addOval(androidx.compose.ui.geometry.Rect(o(4.0f, 4.4f), o(19.2f, 19.6f))) }
                val cut = Path().apply { addOval(androidx.compose.ui.geometry.Rect(o(9.0f, 2.4f), o(21.8f, 15.2f))) }
                fill(Path.combine(PathOperation.Difference, outer, cut))
                val sx = 19.0f
                val sy = 5.0f
                val sr = 2.3f
                val sparkle = Path().apply {
                    moveTo(o(sx, sy - sr).x, o(sx, sy - sr).y)
                    cubicTo(o(sx + sr * .14f, sy - sr * .2f).x, o(sx + sr * .14f, sy - sr * .2f).y, o(sx + sr * .2f, sy - sr * .14f).x, o(sx + sr * .2f, sy - sr * .14f).y, o(sx + sr, sy).x, o(sx + sr, sy).y)
                    cubicTo(o(sx + sr * .2f, sy + sr * .14f).x, o(sx + sr * .2f, sy + sr * .14f).y, o(sx + sr * .14f, sy + sr * .2f).x, o(sx + sr * .14f, sy + sr * .2f).y, o(sx, sy + sr).x, o(sx, sy + sr).y)
                    cubicTo(o(sx - sr * .14f, sy + sr * .2f).x, o(sx - sr * .14f, sy + sr * .2f).y, o(sx - sr * .2f, sy + sr * .14f).x, o(sx - sr * .2f, sy + sr * .14f).y, o(sx - sr, sy).x, o(sx - sr, sy).y)
                    cubicTo(o(sx - sr * .2f, sy - sr * .14f).x, o(sx - sr * .2f, sy - sr * .14f).y, o(sx - sr * .14f, sy - sr * .2f).x, o(sx - sr * .14f, sy - sr * .2f).y, o(sx, sy - sr).x, o(sx, sy - sr).y)
                    close()
                }
                fill(sparkle)
                dot(20.4f, 10.6f, .85f, .7f)
            }
            "life" -> {
                // 叶片轮廓 + 主脉 + 叶柄
                val leaf = Path().apply {
                    moveTo(o(4.8f, 19.0f).x, o(4.8f, 19.0f).y)
                    cubicTo(o(4.2f, 12.6f).x, o(4.2f, 12.6f).y, o(8.6f, 6.4f).x, o(8.6f, 6.4f).y, o(19.0f, 5.0f).x, o(19.0f, 5.0f).y)
                    cubicTo(o(19.6f, 13.8f).x, o(19.6f, 13.8f).y, o(14.2f, 19.4f).x, o(14.2f, 19.4f).y, o(4.8f, 19.0f).x, o(4.8f, 19.0f).y)
                    close()
                }
                stroke(leaf, w = 2.1f)
                val vein = Path().apply {
                    moveTo(o(6.6f, 17.2f).x, o(6.6f, 17.2f).y)
                    cubicTo(o(9.0f, 13.6f).x, o(9.0f, 13.6f).y, o(12.0f, 10.8f).x, o(12.0f, 10.8f).y, o(16.6f, 7.8f).x, o(16.6f, 7.8f).y)
                }
                stroke(vein, w = 1.8f, a = .82f)
                ln(4.8f, 19.0f, 3.0f, 20.8f, w = 1.9f)
            }
            else -> {
                val star = Path().apply {
                    val sx = 12f; val sy = 12f; val sr = 8.5f
                    moveTo(o(sx, sy - sr).x, o(sx, sy - sr).y)
                    cubicTo(o(sx + sr * .16f, sy - sr * .22f).x, o(sx + sr * .16f, sy - sr * .22f).y, o(sx + sr * .22f, sy - sr * .16f).x, o(sx + sr * .22f, sy - sr * .16f).y, o(sx + sr, sy).x, o(sx + sr, sy).y)
                    cubicTo(o(sx + sr * .22f, sy + sr * .16f).x, o(sx + sr * .22f, sy + sr * .16f).y, o(sx + sr * .16f, sy + sr * .22f).x, o(sx + sr * .16f, sy + sr * .22f).y, o(sx, sy + sr).x, o(sx, sy + sr).y)
                    cubicTo(o(sx - sr * .16f, sy + sr * .22f).x, o(sx - sr * .16f, sy + sr * .22f).y, o(sx - sr * .22f, sy + sr * .16f).x, o(sx - sr * .22f, sy + sr * .16f).y, o(sx - sr, sy).x, o(sx - sr, sy).y)
                    cubicTo(o(sx - sr * .22f, sy - sr * .16f).x, o(sx - sr * .22f, sy - sr * .16f).y, o(sx - sr * .16f, sy - sr * .22f).x, o(sx - sr * .16f, sy - sr * .22f).y, o(sx, sy - sr).x, o(sx, sy - sr).y)
                    close()
                }
                fill(star)
            }
        }
    }
}

// ================= 手绘精致天气图标（统一视口 / 渐变立体 / 全尺寸可用） =================
@Composable
private fun WeatherGlyphV3(kind: String, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension
        val c = Offset(size.width / 2f, size.height / 2f)
        when (kind) {
            "sunny" -> drawSunGlyph(c, s * .30f, s)
            "moon" -> {
                val r = s * .30f
                drawCircle(
                    Brush.radialGradient(listOf(Color(0xFFB8CCFF).copy(alpha = .26f), Color.Transparent), center = c, radius = s * .52f),
                    s * .52f, c
                )
                // 月牙：布尔差集，避免依赖背景色遮挡
                val outer = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c.x - r, c.y - r, c.x + r, c.y + r)) }
                val cut = Path().apply {
                    addOval(androidx.compose.ui.geometry.Rect(c.x - r * .42f, c.y - r * 1.12f, c.x + r * 1.45f, c.y + r * .86f))
                }
                val crescent = Path.combine(PathOperation.Difference, outer, cut)
                drawPath(
                    crescent,
                    Brush.linearGradient(
                        listOf(Color.White, Color(0xFFF0F5FF), Color(0xFFC5D6F8)),
                        Offset(c.x - r, c.y - r), Offset(c.x + r, c.y + r)
                    )
                )
                drawCircle(Color.White.copy(alpha = .92f), s * .028f, Offset(c.x + s * .26f, c.y - s * .24f))
                drawCircle(Color.White.copy(alpha = .58f), s * .018f, Offset(c.x + s * .34f, c.y - s * .04f))
                drawCircle(Color.White.copy(alpha = .42f), s * .013f, Offset(c.x + s * .16f, c.y - s * .36f))
            }
            "partly_cloudy" -> {
                val sunC = Offset(c.x - s * .16f, c.y - s * .17f)
                drawSunGlyph(sunC, s * .16f, s, rays = true)
                drawSoftCloud(
                    center = Offset(c.x + s * .04f, c.y + s * .12f),
                    w = s * .64f,
                    topColor = Color.White,
                    bottomColor = Color(0xFFC3D7EA),
                    shadowColor = Color(0xFF0A2136).copy(alpha = .22f)
                )
            }
            "cloudy" -> {
                drawSoftCloud(
                    center = Offset(c.x + s * .06f, c.y + s * .02f),
                    w = s * .70f,
                    topColor = Color(0xFFAFC7DC),
                    bottomColor = Color(0xFF6E8CA7),
                    shadowColor = Color(0xFF061625).copy(alpha = .30f)
                )
                drawSoftCloud(
                    center = Offset(c.x - s * .04f, c.y - s * .03f),
                    w = s * .68f,
                    topColor = Color.White,
                    bottomColor = Color(0xFFBED3E6),
                    shadowColor = Color(0xFF0A2136).copy(alpha = .18f)
                )
            }
            "rain" -> {
                drawSoftCloud(
                    center = Offset(c.x, c.y - s * .11f),
                    w = s * .72f,
                    topColor = Color(0xFFE8F2FC),
                    bottomColor = Color(0xFF9BB6CF),
                    shadowColor = Color(0xFF071A2C).copy(alpha = .24f)
                )
                listOf(-.20f to .22f, .02f to .28f, .22f to .20f).forEachIndexed { i, (dx, dy) ->
                    val x0 = c.x + s * dx
                    val y0 = c.y + s * dy
                    drawLine(
                        Brush.verticalGradient(listOf(Color(0xFF8FD3FF), Color(0xFF2D8FE0))),
                        Offset(x0, y0), Offset(x0 - s * .035f, y0 + s * .15f),
                        strokeWidth = s * .055f, cap = StrokeCap.Round
                    )
                }
            }
            "snow" -> {
                drawSoftCloud(
                    center = Offset(c.x, c.y - s * .10f),
                    w = s * .72f,
                    topColor = Color(0xFFF2FAFF),
                    bottomColor = Color(0xFFB0CAE0),
                    shadowColor = Color(0xFF071A2C).copy(alpha = .20f)
                )
                listOf(-.20f to .25f, .01f to .31f, .22f to .24f).forEachIndexed { i, (dx, dy) ->
                    drawSnowflake(Offset(c.x + s * dx, c.y + s * dy), s * (if (i == 1) .085f else .070f))
                }
            }
            "storm" -> {
                drawSoftCloud(
                    center = Offset(c.x, c.y - s * .12f),
                    w = s * .72f,
                    topColor = Color(0xFF8CA1B6),
                    bottomColor = Color(0xFF42586E),
                    shadowColor = Color(0xFF030C15).copy(alpha = .35f)
                )
                val bx = c.x + s * .02f
                val by = c.y + s * .10f
                val bolt = Path().apply {
                    moveTo(bx + s * .04f, by)
                    lineTo(bx - s * .13f, by + s * .20f)
                    lineTo(bx - s * .02f, by + s * .20f)
                    lineTo(bx - s * .10f, by + s * .38f)
                    lineTo(bx + s * .15f, by + s * .14f)
                    lineTo(bx + s * .03f, by + s * .14f)
                    lineTo(bx + s * .10f, by)
                    close()
                }
                drawPath(bolt, Color(0xFFFFD166).copy(alpha = .28f), style = Stroke(s * .10f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(bolt, Brush.verticalGradient(listOf(Color(0xFFFFF7D6), Color(0xFFFFBE3B)), startY = by, endY = by + s * .38f))
            }
            "fog" -> {
                drawSoftCloud(
                    center = Offset(c.x, c.y - s * .12f),
                    w = s * .68f,
                    topColor = Color(0xFFE6F0F8),
                    bottomColor = Color(0xFFA8BFD2),
                    shadowColor = Color(0xFF071A2C).copy(alpha = .18f)
                )
                listOf(.18f to .80f, .30f to 1.0f, .42f to .72f).forEach { (dy, edge) ->
                    drawLine(
                        Brush.horizontalGradient(listOf(Color.White.copy(alpha = .22f), Color.White.copy(alpha = edge), Color.White.copy(alpha = .22f))),
                        Offset(c.x - s * .34f, c.y + s * dy),
                        Offset(c.x + s * .34f, c.y + s * dy),
                        strokeWidth = s * .048f, cap = StrokeCap.Round
                    )
                }
            }
            else -> drawSoftCloud(
                center = c, w = s * .70f,
                topColor = Color.White, bottomColor = Color(0xFFC3D7EA),
                shadowColor = Color(0xFF0A2136).copy(alpha = .20f)
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSunGlyph(
    center: Offset,
    coreRadius: Float,
    s: Float,
    rays: Boolean = true,
) {
    drawCircle(
        Brush.radialGradient(
            listOf(Color(0xFFFFD166).copy(alpha = .42f), Color(0xFFFFB300).copy(alpha = .12f), Color.Transparent),
            center = center, radius = coreRadius * 2.1f
        ),
        coreRadius * 2.1f, center
    )
    if (rays) {
        for (i in 0 until 8) {
            val a = i * (Math.PI / 4.0).toFloat()
            val r1 = coreRadius * 1.30f
            val r2 = coreRadius * (if (i % 2 == 0) 1.72f else 1.58f)
            drawLine(
                Brush.linearGradient(
                    listOf(Color(0xFFFFF3C4), Color(0xFFFFB300)),
                    Offset(center.x + cos(a) * r1, center.y + sin(a) * r1),
                    Offset(center.x + cos(a) * r2, center.y + sin(a) * r2)
                ),
                Offset(center.x + cos(a) * r1, center.y + sin(a) * r1),
                Offset(center.x + cos(a) * r2, center.y + sin(a) * r2),
                strokeWidth = s * .042f, cap = StrokeCap.Round
            )
        }
    }
    drawCircle(
        Brush.radialGradient(
            listOf(Color.White, Color(0xFFFFF3B0), Color(0xFFFFC94D), Color(0xFFFF9800)),
            center = Offset(center.x - coreRadius * .28f, center.y - coreRadius * .30f),
            radius = coreRadius * 1.45f
        ),
        coreRadius, center
    )
    drawArc(
        Color.White.copy(alpha = .72f), 200f, 100f, false,
        Offset(center.x - coreRadius * .72f, center.y - coreRadius * .72f),
        Size(coreRadius * 1.44f, coreRadius * 1.44f),
        style = Stroke(s * .028f, cap = StrokeCap.Round)
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSoftCloud(
    center: Offset,
    w: Float,
    topColor: Color,
    bottomColor: Color,
    shadowColor: Color,
) {
    val cx = center.x
    val cy = center.y
    val brush = Brush.verticalGradient(
        listOf(topColor, bottomColor),
        startY = cy - w * .34f, endY = cy + w * .30f
    )
    // 底部投影
    drawRoundRect(
        shadowColor,
        topLeft = Offset(cx - w * .42f, cy + w * .05f),
        size = Size(w * .84f, w * .23f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * .12f, w * .12f)
    )
    // 云体：三个圆 + 圆角底
    drawCircle(brush, w * .155f, Offset(cx - w * .24f, cy + w * .06f))
    drawCircle(brush, w * .225f, Offset(cx - w * .02f, cy - w * .10f))
    drawCircle(brush, w * .175f, Offset(cx + w * .23f, cy + w * .03f))
    drawRoundRect(
        brush,
        topLeft = Offset(cx - w * .40f, cy + w * .02f),
        size = Size(w * .80f, w * .24f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * .12f, w * .12f)
    )
    // 上缘受光高光
    drawCircle(Color.White.copy(alpha = .46f), w * .075f, Offset(cx - w * .09f, cy - w * .19f))
    drawArc(
        Color.White.copy(alpha = .48f), 196f, 100f, false,
        Offset(cx - w * .22f, cy - w * .30f), Size(w * .40f, w * .40f),
        style = Stroke(w * .022f, cap = StrokeCap.Round)
    )
    // 底部冷色反光
    drawRoundRect(
        Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF0B2236).copy(alpha = .22f))),
        topLeft = Offset(cx - w * .36f, cy + w * .13f),
        size = Size(w * .72f, w * .13f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * .07f, w * .07f)
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSnowflake(center: Offset, r: Float) {
    drawCircle(Color.White.copy(alpha = .22f), r * 1.15f, center)
    for (i in 0 until 3) {
        val a = i * (Math.PI / 3.0).toFloat()
        drawLine(
            Color.White,
            Offset(center.x - cos(a) * r, center.y - sin(a) * r),
            Offset(center.x + cos(a) * r, center.y + sin(a) * r),
            strokeWidth = r * .30f, cap = StrokeCap.Round
        )
    }
    drawCircle(Color.White, r * .22f, center)
}

/** 云朵：底部平底 + 多层圆，带浅描边 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawWeatherCloud(offset: Offset, body: Color, rim: Color, wg: Float) {
    val r = wg * .15f
    val or = rim.copy(alpha = .28f)
    // 阴影层（略下沉）
    drawCircle(or, r * .9f, Offset(offset.x + wg * .16f, offset.y + wg * .34f))
    // 主体多层圆
    drawCircle(body, r * .9f, Offset(offset.x + wg * .10f, offset.y + wg * .26f))
    drawCircle(body, r * 1.25f, Offset(offset.x + wg * .24f, offset.y + wg * .18f))
    drawCircle(body, r * 1.0f, Offset(offset.x + wg * .40f, offset.y + wg * .22f))
    drawCircle(body, r * .72f, Offset(offset.x + wg * .50f, offset.y + wg * .28f))
    // 底部平底
    drawRect(body, Offset(offset.x + wg * .08f, offset.y + wg * .26f), Size(wg * .48f, r * .72f))
    // 云朵整体细描边（上缘提亮）
    drawCircle(body, r * 1.25f, Offset(offset.x + wg * .24f, offset.y + wg * .18f), style = Stroke(wg * .02f))
}

// ================= 平滑曲线：Catmull-Rom 转贝塞尔 =================
private fun buildSmoothPathV3(pts: List<Offset>): Path {
    val path = Path()
    if (pts.size < 2) return path
    path.moveTo(pts[0].x, pts[0].y)
    for (i in 0 until pts.size - 1) {
        val p0 = pts[max(0, i - 1)]
        val p1 = pts[i]
        val p2 = pts[i + 1]
        val p3 = pts[min(pts.size - 1, i + 2)]
        val c1 = Offset(p1.x + (p2.x - p0.x) / 6f, p1.y + (p2.y - p0.y) / 6f)
        val c2 = Offset(p2.x - (p3.x - p1.x) / 6f, p2.y - (p3.y - p1.y) / 6f)
        path.cubicTo(c1.x, c1.y, c2.x, c2.y, p2.x, p2.y)
    }
    return path
}

private fun isNightCondition(condition: String): Boolean =
    condition.contains("夜") || condition.contains("月")
private fun isNightByIcon(icon: Int): Boolean = icon in setOf(
    150, 151, 152, 153, 154, 155, 300, 301, 302, 303, 304, 305, 306, 307, 308, 309, 310, 311, 312,
    400, 401, 402, 403, 404, 405, 406, 407, 408, 409, 410, 456, 457,
    500, 501, 502, 503, 504, 509, 510, 511, 512, 513, 514, 515
)
private fun parseHm(value: String): Int {
    if (value.length < 5) return 0
    val h = value.substring(0, 2).toIntOrNull() ?: return 0
    val m = value.substring(3, 5).toIntOrNull() ?: return 0
    return h * 60 + m
}
private fun lerpColor(a: Color, b: Color, t: Float): Color {
    val tt = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * tt,
        green = a.green + (b.green - a.green) * tt,
        blue = a.blue + (b.blue - a.blue) * tt,
        alpha = a.alpha + (b.alpha - a.alpha) * tt
    )
}
private fun skyGradient(progress: Float, isNight: Boolean, condition: String): List<Color> {
    if (isNight) {
        val deep = lerpColor(Color(0xFF070E1A), Color(0xFF0B1B30), progress)
        return listOf(deep, Color(0xFF102438), Color(0xFF1B3A55))
    }
    val text = condition.lowercase()
    return when {
        text.contains("雷") -> listOf(Color(0xFF1F2438), Color(0xFF3A3352), Color(0xFF5A4A66))
        text.contains("雨") -> listOf(Color(0xFF214866), Color(0xFF336985), Color(0xFF4E8499))
        text.contains("雪") -> listOf(Color(0xFF5B8BA5), Color(0xFF7AA9BC), Color(0xFF9AC5D5))
        text.contains("云") || text.contains("阴") || text.contains("雾") -> listOf(
            lerpColor(Color(0xFF173A55), Color(0xFF0E2A42), progress),
            Color(0xFF24506C),
            Color(0xFF3A6C87)
        )
        else -> listOf(
            lerpColor(Color(0xFF2E6FA8), Color(0xFF1A5280), progress),
            Color(0xFF5E9DC0),
            Color(0xFF8FBED2)
        )
    }
}

// ============ 背景天气动效层（自绘写实天气场景，不依赖位图素材） ============
private enum class BackdropKind { SUNNY, CLOUDY, RAIN, SNOW, STORM, FOG, NIGHT }
private fun backdropKind(icon: Int, condition: String, night: Boolean): BackdropKind {
    if (night && !condition.contains("雨") && !condition.contains("雪") && !condition.contains("雷")) return BackdropKind.NIGHT
    val text = condition.lowercase()
    return when {
        text.contains("雷") -> BackdropKind.STORM
        text.contains("雪") || text.contains("冰") || text.contains("霰") -> BackdropKind.SNOW
        text.contains("雨") -> BackdropKind.RAIN
        text.contains("雾") || text.contains("霾") || text.contains("沙") || text.contains("浮尘") -> BackdropKind.FOG
        text.contains("云") || text.contains("阴") -> BackdropKind.CLOUDY
        else -> BackdropKind.SUNNY
    }
}
private fun prand(i: Int): Float {
    // 简单确定性混合哈希（避免超大 Long 字面量溢出）
    var h = i * 374761393 + 668265263
    h = (h xor (h ushr 13)) * 1274126177
    h = h xor (h ushr 16)
    return ((h and 0x7FFFFFFF) % 100000) / 100000f
}
@Composable
private fun WeatherBackdropV3(kind: BackdropKind, noAnim: Boolean) {
    val transition = if (noAnim) null else rememberInfiniteTransition(label = "backdrop")
    val phaseAnim = if (transition == null) 0f else {
        val value by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(30000, easing = LinearEasing)), label = "phase")
        value
    }
    val flashAnim = if (transition == null) 0f else {
        val value by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(6400, easing = FastOutSlowInEasing)), label = "flash")
        value
    }
    val phase = phaseAnim
    val flash = flashAnim
    Crossfade(
        targetState = kind,
        animationSpec = tween(durationMillis = if (noAnim) 0 else 900),
        label = "weatherSceneCrossfade",
    ) { scene ->
        Canvas(Modifier.fillMaxSize()) {
            drawWeatherScene(scene, phase, flash)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawWeatherScene(
    kind: BackdropKind,
    phase: Float,
    flash: Float,
) {
    val w = size.width
    val h = size.height
    when (kind) {
        BackdropKind.SUNNY -> drawSunnyScene(w, h, phase)
        BackdropKind.CLOUDY -> drawCloudyScene(w, h, phase)
        BackdropKind.RAIN -> drawRainScene(w, h, phase)
        BackdropKind.SNOW -> drawSnowScene(w, h, phase)
        BackdropKind.STORM -> drawStormScene(w, h, phase, flash)
        BackdropKind.FOG -> drawFogScene(w, h, phase)
        BackdropKind.NIGHT -> drawNightScene(w, h, phase)
    }
    // 底部轻压暗，保证长列表卡片与白字在明亮天气下也清晰可读。
    drawRect(
        Brush.verticalGradient(
            listOf(Color.Transparent, Color(0xFF04101E).copy(alpha = .10f), Color(0xFF04101E).copy(alpha = .34f)),
            startY = h * .45f,
            endY = h,
        ),
        topLeft = Offset(0f, h * .45f),
        size = Size(w, h * .55f),
    )
}

/** 写实晴天：通透蓝天 + 右上方太阳/光晕 + 高空薄卷云 + 层叠远山与水面反光。 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSunnyScene(w: Float, h: Float, phase: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xFF0E3F77), Color(0xFF2470A8), Color(0xFF5EA6CE), Color(0xFFA9D2DF), Color(0xFFE7D8B7)),
            startY = 0f, endY = h,
        )
    )
    val sun = Offset(w * .78f, h * .15f)
    drawRect(
        Brush.radialGradient(
            listOf(Color(0xFFFFE6AB).copy(alpha = .58f), Color(0xFFFFD27A).copy(alpha = .22f), Color.Transparent),
            center = sun, radius = w * .88f,
        )
    )
    drawSunScene(sun, w * .068f, .95f, phase)
    // 高空卷云：细长半透，不遮太阳
    for (i in 0 until 5) {
        val speed = .010f + prand(i + 30) * .014f
        val cx = ((phase * speed + prand(i + 31)) % 1.5f - .25f) * w
        val cy = h * (.09f + prand(i + 32) * .22f)
        val cw = w * (.34f + prand(i + 33) * .30f)
        drawFeatheredCloud(cx, cy, cw, Color(0xFFF8FCFF), .13f + prand(i + 34) * .10f, sunlit = true)
    }
    drawGodRays(sun.x - w * .06f, 0f, w * .10f, .045f)
    // 地平线暖雾
    drawRect(
        Brush.verticalGradient(
            listOf(Color.Transparent, Color(0xFFFFE9CA).copy(alpha = .22f), Color.Transparent),
            startY = h * .55f, endY = h * .88f,
        ),
        topLeft = Offset(0f, h * .55f), size = Size(w, h * .33f),
    )
    drawRidgeLayer(h * .82f, h * .13f, 11, Color(0xFF447792).copy(alpha = .55f), Color(0xFF234C65).copy(alpha = .78f))
    drawRidgeLayer(h * .88f, h * .10f, 23, Color(0xFF25516D).copy(alpha = .74f), Color(0xFF123048).copy(alpha = .9f))
    // 前景水面与阳光倒影
    drawRect(
        Brush.verticalGradient(listOf(Color(0xFF0F3248).copy(alpha = .42f), Color(0xFF061521).copy(alpha = .85f)), startY = h * .88f, endY = h),
        topLeft = Offset(0f, h * .88f), size = Size(w, h * .12f),
    )
    for (i in 0 until 9) {
        val y = h * (.892f + i * .0115f)
        val half = w * (.14f - prand(i + 7) * .06f)
        drawLine(
            Color(0xFFFFE6AE).copy(alpha = .16f * (1f - i / 10f)),
            Offset(sun.x - half, y), Offset(sun.x + half, y),
            strokeWidth = h * .0024f, cap = StrokeCap.Round,
        )
    }
}

/** 写实多云/阴天：厚薄相间的云层 + 云后散射光 + 灰蓝远山与低雾。 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCloudyScene(w: Float, h: Float, phase: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xFF12283B), Color(0xFF294A62), Color(0xFF53788E), Color(0xFF8BA8B8), Color(0xFFBECDD3)),
            startY = 0f, endY = h,
        )
    )
    val glow = Offset(w * .72f, h * .18f)
    drawRect(
        Brush.radialGradient(
            listOf(Color(0xFFFFE8BE).copy(alpha = .32f), Color(0xFFFFD79B).copy(alpha = .10f), Color.Transparent),
            center = glow, radius = w * .58f,
        )
    )
    drawSunScene(glow, w * .038f, .26f, phase)
    for (i in 0 until 8) {
        val speed = .006f + prand(i + 50) * .012f
        val cx = ((phase * speed + prand(i + 51)) % 1.5f - .25f) * w
        val cy = h * (.04f + prand(i + 52) * .30f)
        val cw = w * (.52f + prand(i + 53) * .42f)
        val tone = lerpColor(Color(0xFFE2EBEF), Color(0xFF667F92), prand(i + 54))
        drawFeatheredCloud(cx, cy, cw, tone, .26f + prand(i + 55) * .16f, sunlit = i % 2 == 0)
    }
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, Color(0xFFBCCBD1).copy(alpha = .24f)), startY = h * .45f, endY = h * .80f),
        topLeft = Offset(0f, h * .45f), size = Size(w, h * .35f),
    )
    drawRidgeLayer(h * .81f, h * .12f, 31, Color(0xFF3F6478).copy(alpha = .52f), Color(0xFF223E51).copy(alpha = .78f))
    drawHorizonMist(w, h, h * .81f, Color(0xFFA8BEC9), .30f)
    drawRidgeLayer(h * .88f, h * .09f, 41, Color(0xFF29495C).copy(alpha = .78f), Color(0xFF10293B).copy(alpha = .92f))
}

/** 写实雨天：压顶雨云 + 远处雨幕 + 不同景深雨丝 + 地面水花。 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRainScene(w: Float, h: Float, phase: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xFF0C1F2F), Color(0xFF1D3D52), Color(0xFF365D74), Color(0xFF567F93)),
            startY = 0f, endY = h,
        )
    )
    drawRainDeck(w, h, phase, storm = false)
    drawHorizonMist(w, h, h * .80f, Color(0xFF7FA3B8), .26f)
    drawRidgeLayer(h * .82f, h * .11f, 37, Color(0xFF24475D).copy(alpha = .62f), Color(0xFF102B3E).copy(alpha = .86f))
    drawRidgeLayer(h * .89f, h * .08f, 47, Color(0xFF18364B).copy(alpha = .80f), Color(0xFF071A28).copy(alpha = .94f))
    drawRainCurtains(w, h, phase, Color(0xFFC0E0F2))
    drawRainStreaks(w, h, phase, Color(0xFFD2ECFF), count = 76, storm = false)
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF071B2A).copy(alpha = .40f)), startY = h * .70f, endY = h),
        topLeft = Offset(0f, h * .70f), size = Size(w, h * .30f),
    )
}

/** 写实雪天：冷青灰天空 + 灰白雪云 + 覆雪远山 + 多景深飘雪。 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSnowScene(w: Float, h: Float, phase: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xFF375E7C), Color(0xFF6E96AE), Color(0xFFB2CDDA), Color(0xFFE7F1F5)),
            startY = 0f, endY = h,
        )
    )
    val glow = Offset(w * .70f, h * .16f)
    drawRect(
        Brush.radialGradient(
            listOf(Color(0xFFF2FAFF).copy(alpha = .45f), Color(0xFFCDE4F0).copy(alpha = .15f), Color.Transparent),
            center = glow, radius = w * .65f,
        )
    )
    for (i in 0 until 6) {
        val speed = .006f + prand(i + 60) * .012f
        val cx = ((phase * speed + prand(i + 61)) % 1.5f - .25f) * w
        val cy = h * (.04f + prand(i + 62) * .24f)
        val cw = w * (.50f + prand(i + 63) * .38f)
        drawFeatheredCloud(cx, cy, cw, Color(0xFFEAF3F8), .22f + prand(i + 64) * .12f, sunlit = true)
    }
    drawRidgeLayer(h * .80f, h * .13f, 53, Color(0xFF8EAFBF).copy(alpha = .58f), Color(0xFF587B92).copy(alpha = .80f))
    drawHorizonMist(w, h, h * .81f, Color(0xFFE4F0F5), .34f)
    drawRidgeLayer(h * .87f, h * .10f, 61, Color(0xFFDCEAF1).copy(alpha = .74f), Color(0xFF6F8FA4).copy(alpha = .90f))
    // 近景雪地
    drawRect(
        Brush.verticalGradient(listOf(Color(0xFFF2F8FB).copy(alpha = .46f), Color(0xFFB5CDDA).copy(alpha = .42f)), startY = h * .88f, endY = h),
        topLeft = Offset(0f, h * .88f), size = Size(w, h * .12f),
    )
    drawSnowFlakes(w, h, phase, count = 84)
}

/** 写实雷暴：紫黑积雨云 + 冷雨幕 + 分支闪电与整屏闪光。 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStormScene(w: Float, h: Float, phase: Float, flash: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xFF050B15), Color(0xFF11192B), Color(0xFF23223A), Color(0xFF3A3046)),
            startY = 0f, endY = h,
        )
    )
    drawRainDeck(w, h, phase, storm = true)
    // 闪电先照亮云层下缘
    if (flash > .84f) {
        val strength = ((flash - .84f) / .16f).coerceIn(0f, 1f)
        drawRect(
            Brush.radialGradient(
                listOf(Color(0xFFBDD7FF).copy(alpha = .34f * strength), Color(0xFF6E8FD1).copy(alpha = .12f * strength), Color.Transparent),
                center = Offset(w * .36f, h * .20f), radius = w * .78f,
            )
        )
    }
    drawRidgeLayer(h * .84f, h * .12f, 67, Color(0xFF0E1B2B).copy(alpha = .82f), Color(0xFF040B14).copy(alpha = .96f))
    drawRainCurtains(w, h, phase, Color(0xFF88A7CC))
    drawRainStreaks(w, h, phase, Color(0xFFBED8F5), count = 86, storm = true)
    drawLightning(w, h, flash)
}

/** 写实雾天：低对比灰蓝天空 + 层叠雾带 + 若隐若现的远山。 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFogScene(w: Float, h: Float, phase: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xFF415767), Color(0xFF687E8C), Color(0xFF98A9B1), Color(0xFFC5CFD2)),
            startY = 0f, endY = h,
        )
    )
    val glow = Offset(w * .68f, h * .17f)
    drawRect(
        Brush.radialGradient(
            listOf(Color(0xFFF8FBF4).copy(alpha = .32f), Color(0xFFDCE5E1).copy(alpha = .10f), Color.Transparent),
            center = glow, radius = w * .62f,
        )
    )
    drawRidgeLayer(h * .78f, h * .12f, 73, Color(0xFF7D949F).copy(alpha = .30f), Color(0xFF5A747F).copy(alpha = .42f))
    drawFogBands(w, h, phase, Color(0xFFE8F0F1), 6, .24f)
    drawRidgeLayer(h * .86f, h * .10f, 83, Color(0xFF5A747F).copy(alpha = .44f), Color(0xFF3D5864).copy(alpha = .62f))
    drawFogBands(w, h, phase, Color(0xFFDCE8EA), 7, .32f)
}

/** 写实晴夜：深蓝星空 + 右上柔和月光 + 暗色薄云 + 远处山脊与零星灯火。 */
// 背景不再重复绘制月亮：月面与月相留给顶部月相盘，这里只画月光辉光、星芒与夜色山脊。
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawNightScene(w: Float, h: Float, phase: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xFF020811), Color(0xFF061527), Color(0xFF0E2740), Color(0xFF1B3E58)),
            startY = 0f, endY = h,
        )
    )
    drawStarField(phase, w, h)
    val moonGlow = Offset(w * .78f, h * .16f)
    drawRect(
        Brush.radialGradient(
            listOf(Color(0xFFC7DEFF).copy(alpha = .24f), Color(0xFF8EB9E6).copy(alpha = .09f), Color.Transparent),
            center = moonGlow, radius = w * .66f,
        )
    )
    for (i in 0 until 6) {
        val x = w * (.08f + prand(i + 910) * .84f)
        val y = h * (.08f + prand(i + 911) * .45f)
        val len = 3f + prand(i + 912) * 6f
        val a = .22f + .18f * (0.5f + 0.5f * sin(phase * 6.28318f * 1.7f + i))
        drawLine(Color.White.copy(alpha = a), Offset(x - len, y), Offset(x + len, y), 1.2f, cap = StrokeCap.Round)
        drawLine(Color.White.copy(alpha = a), Offset(x, y - len), Offset(x, y + len), 1.2f, cap = StrokeCap.Round)
    }
    for (i in 0 until 6) {
        val speed = .005f + prand(i + 600) * .012f
        val cx = ((phase * speed + prand(i + 601)) % 1.5f - .25f) * w
        val cy = h * (.12f + prand(i + 602) * .42f)
        val cw = w * (.42f + prand(i + 603) * .34f)
        drawFeatheredCloud(cx, cy, cw, Color(0xFF2C4C69), .16f + prand(i + 604) * .10f, sunlit = false)
    }
    drawHorizonMist(w, h, h * .82f, Color(0xFF284960), .26f)
    drawRidgeLayer(h * .83f, h * .12f, 61, Color(0xFF0C2336).copy(alpha = .90f), Color(0xFF04101B).copy(alpha = .98f))
    drawRidgeLayer(h * .90f, h * .09f, 71, Color(0xFF071827).copy(alpha = .94f), Color(0xFF020A12))
    // 山脚零星暖色灯火，增加真实夜景层次
    for (i in 0 until 14) {
        val x = w * (.08f + prand(i + 720) * .84f)
        val y = h * (.86f + prand(i + 721) * .10f)
        val r = 1.0f + prand(i + 722) * 1.4f
        drawCircle(Color(0xFFFFCE78).copy(alpha = .16f), r * 3.2f, Offset(x, y))
        drawCircle(Color(0xFFFFD98E).copy(alpha = .58f), r, Offset(x, y))
    }
}

/** 柔化羽化云：多个径向渐变云团叠出真实体积感与柔和边缘。 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFeatheredCloud(
    cx: Float, cy: Float, w: Float, color: Color, coreAlpha: Float, sunlit: Boolean,
) {
    val h = w * .32f
    val a = coreAlpha.coerceIn(0f, .85f)
    drawOval(
        brush = Brush.radialGradient(
            listOf(color.copy(alpha = a * .70f), color.copy(alpha = a * .30f), Color.Transparent),
            center = Offset(cx, cy + h * .10f), radius = w * .56f,
        ),
        topLeft = Offset(cx - w * .54f, cy - h * .34f), size = Size(w * 1.08f, h * 1.18f),
    )
    val puffs = listOf(
        Triple(-.28f, .06f, .21f), Triple(-.09f, -.10f, .30f), Triple(.13f, -.03f, .25f),
        Triple(.30f, .09f, .19f), Triple(.02f, .12f, .27f),
    )
    puffs.forEach { (dx, dy, r) ->
        val c = Offset(cx + w * dx, cy + h * dy)
        val rad = w * r
        val topColor = if (sunlit) Color.White.copy(alpha = (a * 1.25f).coerceAtMost(.8f)) else color.copy(alpha = a)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(topColor, color.copy(alpha = a * .62f), color.copy(alpha = a * .22f), Color.Transparent),
                center = Offset(c.x, c.y - rad * .16f), radius = rad,
            ),
            radius = rad, center = c,
        )
    }
    drawOval(
        color = Color(0xFF03101C).copy(alpha = a * .16f),
        topLeft = Offset(cx - w * .40f, cy + h * .16f), size = Size(w * .80f, h * .22f),
    )
}

/** 山脊层：平滑贝塞尔山体 + 纵向渐变，越远越淡。 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRidgeLayer(
    baseY: Float, amp: Float, seed: Int, topColor: Color, bottomColor: Color,
) {
    val w = size.width
    val h = size.height
    val path = Path()
    path.moveTo(0f, h)
    var px = 0f
    var py = baseY - amp * .25f
    path.lineTo(px, py)
    val steps = 12
    for (i in 1..steps) {
        val nx = w * i / steps
        val peak = (sin(i * 0.9f + seed * 1.7f) + 1f) / 2f
        val ny = baseY - amp * (0.30f + peak * .70f) + (prand(seed * 17 + i) - .5f) * amp * .22f
        path.cubicTo(px + (nx - px) * .38f, py, px + (nx - px) * .68f, ny, nx, ny)
        px = nx; py = ny
    }
    path.lineTo(w, h)
    path.close()
    drawPath(path, Brush.verticalGradient(listOf(topColor, bottomColor), startY = baseY - amp, endY = h))
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawHorizonMist(
    w: Float, h: Float, centerY: Float, color: Color, alpha: Float,
) {
    val band = h * .11f
    drawRect(
        Brush.verticalGradient(
            listOf(Color.Transparent, color.copy(alpha = alpha), Color.Transparent),
            startY = centerY - band, endY = centerY + band,
        ),
        topLeft = Offset(0f, centerY - band), size = Size(w, band * 2f),
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRainDeck(
    w: Float, h: Float, phase: Float, storm: Boolean,
) {
    val tint = if (storm) Color(0xFF252B40) else Color(0xFF3B5268)
    drawRect(
        Brush.verticalGradient(
            listOf(tint.copy(alpha = .84f), tint.copy(alpha = .38f), Color.Transparent),
            startY = 0f, endY = h * .54f,
        ),
        topLeft = Offset.Zero, size = Size(w, h * .54f),
    )
    for (i in 0 until 9) {
        val speed = .006f + prand(i + 110) * .016f
        val cx = ((phase * speed + prand(i + 111)) % 1.5f - .25f) * w
        val cy = h * (.03f + prand(i + 112) * .28f)
        val cw = w * (.48f + prand(i + 113) * .42f)
        val tone = lerpColor(tint, Color(0xFF93A8BA), prand(i + 114) * (if (storm) .20f else .52f))
        drawFeatheredCloud(cx, cy, cw, tone, if (storm) .32f else .26f, sunlit = false)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRainCurtains(
    w: Float, h: Float, phase: Float, color: Color,
) {
    for (i in 0 until 7) {
        val x = ((phase * (.05f + prand(i + 80) * .04f) + prand(i + 81)) % 1.4f - .2f) * w
        val slant = w * .10f
        val path = Path().apply {
            moveTo(x, 0f); lineTo(x + w * .08f, 0f)
            lineTo(x - w * .03f + slant, h * .92f); lineTo(x - w * .11f + slant, h * .92f)
            close()
        }
        drawPath(
            path,
            Brush.verticalGradient(
                listOf(color.copy(alpha = .16f), color.copy(alpha = .05f), Color.Transparent),
                startY = 0f, endY = h * .92f,
            ),
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRainStreaks(
    w: Float, h: Float, phase: Float, color: Color, count: Int, storm: Boolean,
) {
    val slant = if (storm) .28f else .20f
    for (i in 0 until count) {
        val near = i % 4 == 0
        val speed = (if (storm) 2.2f else 1.7f) + prand(i + 100) * (if (storm) 1.8f else 1.4f)
        val x = ((phase * speed + prand(i + 200)) % 1.35f - .18f) * w
        val y = ((phase * speed + prand(i + 300)) % 1.25f - .12f) * h
        val len = (if (near) 28f else 12f) + prand(i + 201) * (if (near) 30f else 22f)
        val alpha = if (near) .24f + prand(i + 400) * .18f else .09f + prand(i + 400) * .13f
        drawLine(
            color.copy(alpha = alpha),
            Offset(x, y), Offset(x - len * slant, y + len),
            strokeWidth = if (near) 2.0f else 1.1f, cap = StrokeCap.Round,
        )
        if (near && y > h * .72f) {
            drawArc(
                Color.White.copy(alpha = .10f), 185f, 170f, false,
                Offset(x - 6f, h * .82f - 2f), Size(12f, 5f), style = Stroke(1.1f),
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSnowFlakes(
    w: Float, h: Float, phase: Float, count: Int,
) {
    for (i in 0 until count) {
        val near = i % 5 == 0
        val speed = .30f + prand(i + 700) * (if (near) .55f else .40f)
        val x = ((phase * speed * .55f + prand(i + 200)) % 1.25f - .12f) * w
        val y = ((phase * speed + prand(i + 300)) % 1.25f - .12f) * h
        val sway = sin((phase * 6.28318f + prand(i + 500) * 6.28318f)) * (if (near) 8f else 4f)
        val r = if (near) 2.6f + prand(i + 600) * 2.2f else 1.2f + prand(i + 600) * 1.5f
        val alpha = if (near) .30f + prand(i + 400) * .22f else .50f + prand(i + 400) * .32f
        val c = Offset(x + sway, y)
        if (near) {
            drawCircle(
                Brush.radialGradient(listOf(Color.White.copy(alpha = alpha * .45f), Color.Transparent), center = c, radius = r * 2.8f),
                r * 2.8f, c,
            )
        }
        drawCircle(Color.White.copy(alpha = alpha), r, c)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFogBands(
    w: Float, h: Float, phase: Float, color: Color, layers: Int, baseAlpha: Float,
) {
    for (i in 0 until layers) {
        val speed = .012f + prand(i + 20) * .028f
        val x = ((phase * speed + prand(i + 21)) % 1.5f - .25f) * w
        val y = h * (.42f + prand(i + 22) * .50f)
        val bw = w * (.68f + prand(i + 23) * .50f)
        val a = baseAlpha * (.55f + prand(i + 24) * .55f)
        drawOval(
            Brush.radialGradient(
                listOf(color.copy(alpha = a), color.copy(alpha = a * .35f), Color.Transparent),
                center = Offset(x, y), radius = bw * .5f,
            ),
            topLeft = Offset(x - bw * .5f, y - bw * .105f), size = Size(bw, bw * .21f),
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLightning(w: Float, h: Float, flash: Float) {
    if (flash <= .84f) return
    val strength = ((flash - .84f) / .16f).coerceIn(0f, 1f)
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xFFD6E6FF).copy(alpha = .26f * strength), Color(0xFF91B4F0).copy(alpha = .08f * strength), Color.Transparent),
            startY = 0f, endY = h * .66f,
        ),
        topLeft = Offset.Zero, size = Size(w, h * .66f),
    )
    val lx = w * .36f
    val main = Path().apply {
        moveTo(lx, h * .04f)
        lineTo(lx - w * .055f, h * .22f)
        lineTo(lx + w * .015f, h * .24f)
        lineTo(lx - w * .032f, h * .43f)
        lineTo(lx + w * .060f, h * .19f)
        lineTo(lx + w * .004f, h * .21f)
        lineTo(lx + w * .040f, h * .04f)
        close()
    }
    drawPath(
        main, Color(0xFFBFD9FF).copy(alpha = .34f * strength),
        style = Stroke(w * .026f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawPath(main, Color(0xFFF4F9FF).copy(alpha = .96f * strength))
    drawLine(
        Color(0xFFDDEBFF).copy(alpha = .78f * strength),
        Offset(lx - w * .022f, h * .235f), Offset(lx - w * .095f, h * .315f),
        strokeWidth = w * .009f, cap = StrokeCap.Round,
    )
    drawLine(
        Color(0xFFDDEBFF).copy(alpha = .68f * strength),
        Offset(lx - w * .03f, h * .24f), Offset(lx - w * .070f, h * .385f),
        strokeWidth = w * .0065f, cap = StrokeCap.Round,
    )
}

private fun satelliteCloudAlpha(kind: BackdropKind): Float = when (kind) {
    BackdropKind.SUNNY -> 0.24f
    BackdropKind.CLOUDY -> 0.42f
    BackdropKind.RAIN -> 0.40f
    BackdropKind.STORM -> 0.46f
    BackdropKind.SNOW -> 0.44f
    BackdropKind.NIGHT -> 0.30f
    BackdropKind.FOG -> 0.22f
}

/** 按天气类型给真实云图叠一层很轻的色调，让晴/阴/雨/雪/雷暴的云背景气质不同。 */
private fun satelliteCloudTint(kind: BackdropKind): Color = when (kind) {
    BackdropKind.SUNNY -> Color(0xFFFFD69C).copy(alpha = 0.045f)
    BackdropKind.CLOUDY -> Color(0xFF4C8DB4).copy(alpha = 0.05f)
    BackdropKind.RAIN -> Color(0xFF2C6486).copy(alpha = 0.10f)
    BackdropKind.STORM -> Color(0xFF23284D).copy(alpha = 0.18f)
    BackdropKind.SNOW -> Color(0xFFC4E8FF).copy(alpha = 0.07f)
    BackdropKind.NIGHT -> Color(0xFF0E2A4A).copy(alpha = 0.16f)
    BackdropKind.FOG -> Color(0xFFBCCDD2).copy(alpha = 0.18f)
}

/** 把真实卫星云图以 Screen 叠加铺满背景，带轻微横向漂移；两帧之间由外层控制透明度叠化。 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSatelliteCloudFrame(
    image: ImageBitmap,
    phase: Float,
    alpha: Float,
) {
    if (alpha <= 0.001f) return
    val scale = 1.12f
    val dw = (size.width * scale).roundToInt().coerceAtLeast(1)
    val dh = (size.height * scale).roundToInt().coerceAtLeast(1)
    val drift = ((phase - 0.5f) * size.width * 0.045f).roundToInt()
    val dx = ((size.width - dw) / 2f).roundToInt() - drift
    val dy = ((size.height - dh) / 2f).roundToInt()
    drawImage(
        image = image,
        dstOffset = IntOffset(dx, dy),
        dstSize = IntSize(dw, dh),
        alpha = alpha,
        blendMode = BlendMode.Screen,
        filterQuality = FilterQuality.Low
    )
}

private fun calculateMoonPhase(timeMs: Long): Float {
    val synodicMonth = 29.530588853
    val knownNewMoon = 947182440000L // 2000-01-06 18:14 UTC
    val days = (timeMs - knownNewMoon).toDouble() / 86_400_000.0
    val cycle = days / synodicMonth
    return (((cycle % 1.0) + 1.0) % 1.0).toFloat()
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSunScene(
    center: Offset,
    radius: Float,
    intensity: Float,
    phase: Float,
) {
    drawCircle(
        brush = Brush.radialGradient(listOf(Color(0xFFFFE7A3).copy(alpha = 0.22f * intensity), Color.Transparent)),
        radius = radius * 3.2f,
        center = center,
    )
    for (i in 0 until 14) {
        val a = i * (2f * PI.toFloat() / 14f) + phase * 0.7f
        val inner = radius * 1.35f
        val outer = radius * (2.0f + if (i % 2 == 0) 0.35f else 0f)
        drawLine(
            Color(0xFFFFF4C2).copy(alpha = 0.22f * intensity),
            Offset(center.x + cos(a) * inner, center.y + sin(a) * inner),
            Offset(center.x + cos(a) * outer, center.y + sin(a) * outer),
            strokeWidth = radius * 0.10f,
            cap = StrokeCap.Round,
        )
    }
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF8DC), Color(0xFFFFC94D), Color(0xFFFF9800))), radius, center)
    drawCircle(Color.White.copy(alpha = 0.30f * intensity), radius * 0.28f, Offset(center.x - radius * 0.30f, center.y - radius * 0.30f))
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMoonScene(center: Offset, radius: Float, phase: Float) {
    drawCircle(
        brush = Brush.radialGradient(listOf(Color(0xFFEFFFFF).copy(alpha = 0.16f), Color.Transparent)),
        radius = radius * 2.7f,
        center = center,
    )
    drawCircle(Color(0xFFF4F8FF), radius, center)
    // 相位遮罩：用天空色近似月影，形成弦月/盈凸月等阶段。
    val waxing = phase < 0.5f
    val shadowOffset = (0.95f - (phase % 0.5f) * 4f).coerceIn(-0.95f, 0.95f) * radius
    drawCircle(Color(0xFF0B1B30).copy(alpha = 0.94f), radius * 0.93f, Offset(center.x + if (waxing) shadowOffset else -shadowOffset, center.y))
    listOf(
        Offset(-0.26f, -0.16f) to 0.09f,
        Offset(0.18f, -0.25f) to 0.06f,
        Offset(0.24f, 0.20f) to 0.11f,
        Offset(-0.12f, 0.27f) to 0.05f,
    ).forEach { (o, r) ->
        drawCircle(Color(0xFFC9D3DE).copy(alpha = 0.28f), radius * r, Offset(center.x + o.x * radius, center.y + o.y * radius))
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStarField(phase: Float, w: Float, h: Float) {
    for (i in 0 until 38) {
        val twinkle = 0.35f + 0.35f * (0.5f + 0.5f * sin(phase * 2f * PI.toFloat() * (1f + prand(i) * 2f) + i))
        val x = prand(i + 900) * w
        val y = (0.05f + prand(i + 1000) * 0.72f) * h
        val r = 0.8f + prand(i + 1100) * 1.5f
        drawCircle(Color.White.copy(alpha = twinkle), r, Offset(x, y))
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMovingCloudLayers(phase: Float, w: Float, h: Float, light: Boolean) {
    for (i in 0 until 5) {
        val speed = 0.045f + prand(i) * 0.055f
        val x = ((phase * speed + prand(i + 20)) % 1.6f - 0.30f) * w
        val y = h * (0.05f + prand(i + 40) * 0.52f)
        val width = w * (0.34f + prand(i + 60) * 0.25f)
        val alpha = if (light) 0.08f + prand(i + 80) * 0.08f else 0.10f + prand(i + 80) * 0.10f
        drawAdvancedCloud(x, y, width, Color.White.copy(alpha = alpha), sunlit = light)
    }
    for (i in 0 until 4) {
        val speed = 0.12f + prand(i + 300) * 0.08f
        val x = ((phase * speed + prand(i + 320)) % 1.5f - 0.25f) * w
        val y = h * (0.24f + prand(i + 340) * 0.54f)
        val width = w * (0.42f + prand(i + 360) * 0.18f)
        drawAdvancedCloud(x, y, width, Color(0xFF8097AA).copy(alpha = 0.06f + prand(i + 380) * 0.07f), sunlit = false)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRainCloudLayers(phase: Float, storm: Boolean = false) {
    val tint = if (storm) Color(0xFF65778B) else Color(0xFF8FA3B8)
    drawAdvancedCloud(size.width * (0.48f + sin(phase * 2f * PI.toFloat()) * 0.02f), size.height * 0.045f, size.width * 0.72f, tint.copy(alpha = 0.18f), sunlit = false)
    drawAdvancedCloud(size.width * 0.20f, size.height * 0.15f, size.width * 0.46f, tint.copy(alpha = 0.12f), sunlit = false)
    drawAdvancedCloud(size.width * 0.82f, size.height * 0.19f, size.width * 0.42f, tint.copy(alpha = 0.10f), sunlit = false)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCloud(cx: Float, cy: Float, w: Float, color: Color) {
    drawAdvancedCloud(cx, cy, w, color, sunlit = false)
}

/**
 * 高级云：多层圆叠加 + 径向渐变柔化边缘 + 顶部受光（亮面）+ 底部微压暗（体积感）。
 * sunlit=true 时顶部叠加暖白光晕，适合晴天/白天云。
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawAdvancedCloud(cx: Float, cy: Float, w: Float, color: Color, sunlit: Boolean) {
    val h = w * 0.34f
    val baseAlpha = color.alpha
    // 底层：柔化边缘的径向渐变云座（比纯圆更自然）
    drawCircle(
        brush = Brush.radialGradient(
            listOf(color.copy(alpha = baseAlpha * 0.95f), color.copy(alpha = 0f)),
            center = Offset(cx, cy + h * 0.10f),
            radius = w * 0.34f
        ),
        radius = w * 0.34f,
        center = Offset(cx, cy + h * 0.10f)
    )
    // 主体：三大团（左/中/右），中团最大
    drawCircle(color.copy(alpha = baseAlpha), h * 0.52f, Offset(cx - w * 0.27f, cy + h * 0.14f))
    drawCircle(color.copy(alpha = baseAlpha), h * 0.72f, Offset(cx, cy))
    drawCircle(color.copy(alpha = baseAlpha), h * 0.52f, Offset(cx + w * 0.27f, cy + h * 0.12f))
    // 顶部亮面：受光弧（微暖白）
    if (sunlit) {
        drawArc(
            brush = Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.40f * baseAlpha), Color.White.copy(alpha = 0f)),
                center = Offset(cx - w * 0.10f, cy - h * 0.20f),
                radius = w * 0.30f
            ),
            startAngle = 180f, sweepAngle = 130f, useCenter = false,
            topLeft = Offset(cx - w * 0.30f, cy - h * 0.46f),
            size = androidx.compose.ui.geometry.Size(w * 0.60f, h * 0.80f),
            style = Stroke(w * 0.05f, cap = StrokeCap.Round)
        )
    } else {
        // 阴天：顶部淡白光（压低对比，更柔和）
        drawArc(
            color = Color.White.copy(alpha = 0.16f * baseAlpha),
            startAngle = 195f, sweepAngle = 110f, useCenter = false,
            topLeft = Offset(cx - w * 0.28f, cy - h * 0.42f),
            size = androidx.compose.ui.geometry.Size(w * 0.56f, h * 0.70f),
            style = Stroke(w * 0.045f, cap = StrokeCap.Round)
        )
    }
    // 底部微微压暗（云底更实，体积感）
    drawCircle(color.copy(alpha = baseAlpha * 0.55f), h * 0.46f, Offset(cx - w * 0.16f, cy + h * 0.30f))
    drawCircle(color.copy(alpha = baseAlpha * 0.48f), h * 0.40f, Offset(cx + w * 0.16f, cy + h * 0.28f))
    // 云底平扫（淡色条，压平云底让云更像贴在天上）
    drawRoundRect(
        color.copy(alpha = baseAlpha * 0.60f),
        topLeft = Offset(cx - w * 0.34f, cy + h * 0.22f),
        size = androidx.compose.ui.geometry.Size(w * 0.68f, h * 0.38f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.06f, w * 0.06f)
    )
}

/**
 * 高级云隙光：从云顶向下发散的光柱（晴天/多云氛围神器）。
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGodRays(
    topX: Float, topY: Float, spread: Float, alpha: Float
) {
    for (i in 0 until 3) {
        val slant = (i - 1) * spread * 0.5f
        drawLine(
            brush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = alpha), Color.White.copy(alpha = 0f))
            ),
            start = Offset(topX, topY),
            end = Offset(topX + slant, topY + size.height * (0.55f + i * 0.12f)),
            strokeWidth = size.width * (0.012f + i * 0.010f),
            cap = StrokeCap.Round
        )
    }
}
private fun weatherTip(current: CurrentWeather, daily: List<DailyForecast>): String = when {
    current.condition.contains("雨") -> "降雨期间路滑，请注意出行安全"
    daily.firstOrNull()?.pop != null && daily.first().pop >= 60 -> "今日降水概率较高，外出带伞"
    current.uvIndex >= 7 -> "紫外线较强，外出注意防晒"
    current.humidity >= 75 -> "空气湿润，体感可能偏闷"
    current.feelsLike - current.temp >= 3 -> "体感温度偏高，注意补水"
    else -> "微风轻拂，注意防护，保持舒适"
}
private fun feelText(delta: Int) = when { delta >= 4 -> "偏热"; delta <= -3 -> "偏凉"; else -> "较舒适" }
private fun humidityText(value: Int) = when { value < 35 -> "偏干"; value > 75 -> "偏湿"; else -> "适中" }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterialApi::class)
@Composable
fun WeatherScreenV3(previewData: WeatherData? = null, previewStartItemIndex: Int = 0) {
    WeatherScreenV3Content(previewData, previewStartItemIndex)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterialApi::class)
@Composable
private fun WeatherScreenV3Content(previewData: WeatherData? = null, previewStartItemIndex: Int = 0) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val uriHandler = LocalUriHandler.current
    val statusBarDp = remember {
        val rid = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        val px = if (rid > 0) context.resources.getDimensionPixelSize(rid) else 0
        with(density) { px.toDp() }
    }
    val prefs = remember { context.getSharedPreferences("weather_preferences", Context.MODE_PRIVATE) }
    val appPrefs = remember { context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val initialCity = remember {
        previewData?.city ?: CityInfo(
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
    var apiSettings by remember {
        mutableStateOf(if (previewData != null) WeatherProviderSettings(provider = "caiyun") else WeatherProviderSettingsStore.load(context))
    }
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
    // 【P1-6】缓存读取异步化：保持 data 可变（后续刷新赋值），用 LaunchedEffect 在 IO 加载缓存
    var data by remember { mutableStateOf(previewData ?: WeatherData(city = initialCity)) }
    var showingCachedWeather by remember { mutableStateOf(false) }
    var cachedWeatherAt by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        if (previewData == null) {
            val cached = WeatherCache.loadAsync(context)
            if (cached != null) {
                data = cached
                showingCachedWeather = cached.current.isValid
                cachedWeatherAt = WeatherCache.cacheTime(context)
            }
        }
    }
    var city by remember { mutableStateOf(initialCity) }
    // 【功能】收藏城市列表 + 温度单位偏好的一次性恢复
    var savedCities by remember { mutableStateOf(SavedCities.list(context)) }
    LaunchedEffect(Unit) { WeatherUnits.init(context) }
    var loading by remember { mutableStateOf(previewData == null) }
    var error by remember { mutableStateOf("") }
    var citySheet by remember { mutableStateOf(false) }
    var settingsSheet by remember { mutableStateOf(false) }
    var showWeatherMapFull by remember { mutableStateOf(false) }
    var locating by remember { mutableStateOf(false) }
    var needLocPermission by remember { mutableStateOf(false) }
    var needEnableLocation by remember { mutableStateOf(false) }
    var showLocationDialog by remember { mutableStateOf(false) }
    var locationEntryCheckRunning by remember { mutableStateOf(false) }
    var weatherRefreshInFlight by remember { mutableStateOf(false) }
    var lastLocationEntryCheckAt by remember { mutableStateOf(0L) }
    var expandedDays by remember { mutableStateOf(false) }

    fun saveCity(value: CityInfo) {
        prefs.edit().putString("city_name", value.name).putString("city_province", value.province)
            .putString("city_adcode", value.adcode).putString("city_lat", value.lat.toString())
            .putString("city_lon", value.lon.toString()).putString("city_district", value.district)
            .putString("city_town", value.town).putBoolean("city_location", value.isLocation).apply()
    }

    fun doRefresh(target: CityInfo) {
        scope.launch {
            // 避免首屏 ON_RESUME、权限回调和系统设置返回在短时间内重复发起相同请求。
            if (weatherRefreshInFlight) return@launch
            weatherRefreshInFlight = true
            loading = true
            error = ""
            prefs.edit().putLong("last_refresh_attempt_at", System.currentTimeMillis()).apply()
            try {
                if (target.name.isBlank() && (target.lat == 0.0 || target.lon == 0.0)) {
                    error = "请先定位或选择城市"
                    return@launch
                }
                val result = service.loadAll(target)
                data = result
                showingCachedWeather = false
                cachedWeatherAt = 0L
                city = target
                saveCity(target)
                prefs.edit().putLong("last_refresh_at", System.currentTimeMillis()).apply()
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
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                AppLogger.e(context, "Weather", "load failed city=${target.name}", failure)
                error = failure.message?.ifBlank { null } ?: "天气数据加载失败"
                showingCachedWeather = data.current.isValid
                cachedWeatherAt = WeatherCache.cacheTime(context)
            } finally {
                loading = false
                weatherRefreshInFlight = false
            }
        }
    }

    fun refresh(target: CityInfo = city, forceRelocate: Boolean = false) {
        // 手动刷新秒出：直接拉数据，不强制先定位（定位慢会卡刷新）
        if (forceRelocate || (target == city && city.isLocation)) {
            scope.launch {
                locating = true
                loading = true; error = ""
                runCatching { PreciseLocationResolver.resolve(context) }.onSuccess { located ->
                    if (located != null) {
                        needEnableLocation = false
                        needLocPermission = false
                        doRefresh(located)
                    } else { doRefresh(target) }
                }.onFailure { e ->
                    error = e.message ?: "定位失败"
                    doRefresh(target)
                }
                locating = false
            }
            return
        }
        scope.launch { doRefresh(target) }
    }

    fun hasWeatherLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun isSystemLocationEnabled(): Boolean = runCatching {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? android.location.LocationManager
            ?: return@runCatching false
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            manager.isLocationEnabled
        } else {
            manager.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) ||
                manager.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER)
        }
    }.getOrDefault(false)

    fun hasUsableCity(value: CityInfo): Boolean =
        value.name.isNotBlank() || (value.lat != 0.0 && value.lon != 0.0)

    fun openSystemLocationSettings() {
        // 从设置页返回时必须重新检查，不能被刚才的首检防抖窗口跳过。
        lastLocationEntryCheckAt = 0L
        runCatching { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
    }

    fun openWeatherAppSettings() {
        lastLocationEntryCheckAt = 0L
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    this.data = Uri.fromParts("package", context.packageName, null)
                }
            )
        }
    }

    /**
     * 天气页每次重新进入/从系统设置返回时都执行：先检查应用权限，再检查系统定位开关，
     * 两项都正常才获取位置并刷新。此处不使用“缓存未过期就跳过”的旧判断，避免首进后
     * 授权状态变化未触发第二次刷新。
     */
    fun checkWeatherLocationOnEntry(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (locationEntryCheckRunning || weatherRefreshInFlight) return
        if (!force && now - lastLocationEntryCheckAt < 1_500L) return
        lastLocationEntryCheckAt = now

        scope.launch {
            if (locationEntryCheckRunning || weatherRefreshInFlight) return@launch
            locationEntryCheckRunning = true
            try {
                if (!hasWeatherLocationPermission()) {
                    loading = false
                    locating = false
                    needLocPermission = true
                    needEnableLocation = false
                    showLocationDialog = true
                    error = "尚未授予天气定位权限。授权后会自动获取当前位置并刷新天气，也可以手动选择城市。"
                    return@launch
                }

                if (!isSystemLocationEnabled()) {
                    loading = false
                    locating = false
                    needLocPermission = false
                    needEnableLocation = true
                    showLocationDialog = true
                    error = "系统定位服务当前处于关闭状态。打开系统定位后会自动获取当前位置并刷新天气。"
                    return@launch
                }

                needLocPermission = false
                needEnableLocation = false
                showLocationDialog = false
                error = ""
                locating = true
                // 有缓存时保留页面，不用整页 loading 遮盖旧天气；无缓存时显示加载态。
                loading = !data.current.isValid

                var located = try {
                    PreciseLocationResolver.resolve(context)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (failure: Throwable) {
                    AppLogger.e(context, "Weather", "entry location resolve failed", failure)
                    null
                }
                // 刚授予权限时系统定位服务可能尚未完成首次初始化；在本次进入流程内重试，
                // 避免用户必须退出天气页再进一次才能拿到首个定位结果。
                if (located == null && hasWeatherLocationPermission() && isSystemLocationEnabled()) {
                    delay(1_200L)
                    located = runCatching { PreciseLocationResolver.resolve(context) }
                        .onFailure { failure ->
                            if (failure !is kotlinx.coroutines.CancellationException) {
                                AppLogger.e(context, "Weather", "entry location retry failed", failure)
                            }
                        }.getOrNull()
                }

                if (located != null) {
                    doRefresh(located)
                } else {
                    // 首次定位可能暂时没有 GPS/network fix；不能因此丢掉首次天气请求。
                    // 先用用户已选城市或缓存坐标拉取天气，定位仍可在下次进入时重试。
                    val cachedCity = WeatherCache.loadAsync(context)?.city
                    val fallbackCity = city.takeIf(::hasUsableCity) ?: cachedCity?.takeIf(::hasUsableCity)
                    if (fallbackCity != null) {
                        doRefresh(fallbackCity)
                    } else {
                        loading = false
                        error = "系统定位已开启，但暂时没有返回当前位置。请稍后重试，或手动搜索城市。"
                    }
                }
            } finally {
                locating = false
                locationEntryCheckRunning = false
            }
        }
    }

    // 顶部定位按钮和每次进入天气页使用同一条授权/定位/刷新链路。
    fun locatePrecisely() = checkWeatherLocationOnEntry(force = true)

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true || hasWeatherLocationPermission()
        if (granted) {
            prefs.edit().putInt("weather_location_permission_request_count", 0).apply()
            needLocPermission = false
            // 权限回调与 ON_RESUME 可能紧邻发生；强制走一次检查，内部会拦截并发重复任务。
            checkWeatherLocationOnEntry(force = true)
        } else {
            needLocPermission = true
            needEnableLocation = false
            showLocationDialog = true
            loading = false
            error = "定位权限未授权。可以在应用权限设置中开启，或继续手动选择城市。"
        }
    }

    fun requestWeatherLocationPermission() {
        val requestCount = prefs.getInt("weather_location_permission_request_count", 0)
        if (requestCount >= 2) {
            // 多次拒绝后系统可能不再显示权限弹窗，直接提供应用设置入口。
            openWeatherAppSettings()
        } else {
            prefs.edit().putInt("weather_location_permission_request_count", requestCount + 1).apply()
            locationPermissionLauncher.launch(arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ))
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val latestLocationEntryCheck = rememberUpdatedState(newValue = { force: Boolean ->
        checkWeatherLocationOnEntry(force)
    })
    DisposableEffect(lifecycleOwner) {
        if (previewData != null) {
            onDispose { }
        } else {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    latestLocationEntryCheck.value(false)
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            // 某些导航场景下页面首次组合时生命周期已经 RESUMED，补做一次首检。
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                latestLocationEntryCheck.value(false)
            }
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
    }

    if (citySheet) {
        CitySearchSheet(onDismiss = { citySheet = false }, onCitySelected = { citySheet = false; refresh(it) })
        return
    }
    if (settingsSheet) {
        WeatherSettingsSheet(
            settings = apiSettings,
            testCity = city.takeIf { it.lat != 0.0 || it.lon != 0.0 } ?: data.city,
            onTestConnection = { updated, target ->
                val probe = WeatherService(
                    updated.activeKey, updated.provider, updated.customUrl,
                    updated.customKeyParam, updated.customKeyHeader, updated.qweatherHost
                )
                probe.testConnection(target)
            },
            onDismiss = { settingsSheet = false },
            onSave = { updated ->
                apiSettings = WeatherProviderSettingsStore.save(
                    context, updated.provider, updated.qweatherKey, updated.customKey,
                    updated.customUrl, updated.customKeyParam, updated.customKeyHeader, updated.qweatherHost,
                    updated.weatherApiKey
                )
                service.setApiKey(apiSettings.activeKey)
                service.configureProvider(apiSettings.provider, apiSettings.customUrl, apiSettings.customKeyParam, apiSettings.customKeyHeader, apiSettings.qweatherHost)
                settingsSheet = false
                refresh()
            }
        )
        return
    }

    val daily0 = data.daily.firstOrNull()
    val effectiveUv = if (data.current.uvIndex > 0) data.current.uvIndex else (daily0?.uvIndex ?: 0)
    val astronomy = remember(city.lat, city.lon, city.name) {
        if (city.lat == 0.0 && city.lon == 0.0) null
        else runCatching {
            AstronomyCalculator.compute(
                latitude = city.lat,
                longitude = city.lon,
                locationName = city.name.ifBlank { "当前城市" },
            )
        }.getOrNull()
    }
    // 国内公共天气接口不返回日出日落，经纬度本地天文计算作为可靠兜底。
    val effectiveSunrise = data.current.sunrise.takeIf { it.isNotBlank() && it != "06:00" }
        ?: daily0?.sunrise?.takeIf { it.isNotBlank() }
        ?: astronomy?.sunrise?.takeIf { it.isNotBlank() }
        ?: data.current.sunrise
    val effectiveSunset = data.current.sunset.takeIf { it.isNotBlank() && it != "18:00" }
        ?: daily0?.sunset?.takeIf { it.isNotBlank() }
        ?: astronomy?.sunset?.takeIf { it.isNotBlank() }
        ?: data.current.sunset
    val now = Calendar.getInstance()
    val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
    val sunProgress = remember(effectiveSunrise, effectiveSunset) {
        val rise = parseHm(effectiveSunrise)
        val set = parseHm(effectiveSunset)
        if (set > rise) ((nowMin - rise).toFloat() / (set - rise)).coerceIn(0f, 1f) else 0.5f
    }
    val night = isNightByIcon(data.current.icon) || isNightCondition(data.current.condition) || nowMin < parseHm(effectiveSunrise) || nowMin > parseHm(effectiveSunset)
    val sky = skyGradient(sunProgress, night, data.current.condition)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = previewStartItemIndex.coerceAtLeast(0))
    // 仅在用户向上滚动到列表末尾时触发刷新；不启用顶部下拉刷新手势。
    LaunchedEffect(listState) {
        if (previewData != null) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo }
            .collect { info ->
                if (!loading && info.totalItemsCount > 0) {
                    val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                    if (lastVisible >= info.totalItemsCount - 2) {
                        // 【P2-2】底部自动刷新加 60s 静默窗口：快速滑动不连续触发网络+定位
                        val lastAttempt = prefs.getLong("last_refresh_attempt_at", 0L)
                        if (System.currentTimeMillis() - lastAttempt >= 60_000L) {
                            refresh()
                        }
                    }
                }
            }
    }
    val noAnim = animationsDisabled()

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(sky))
    ) {
        WeatherBackdropV3(
            kind = if (data.current.isValid) backdropKind(data.current.icon, data.current.condition, night) else BackdropKind.CLOUDY,
            noAnim = noAnim || !data.current.isValid,
        )
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = statusBarDp + 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                WeatherHeroV3(
                    city = city,
                    current = data.current,
                    daily0 = daily0,
                    sunProgress = sunProgress,
                    night = night,
                    loading = loading,
                    noAnim = noAnim,
                    onCity = { citySheet = true },
                    onLocate = { locatePrecisely() },
                    onOpenFullMap = { showWeatherMapFull = true },
                    onSettings = { settingsSheet = true },
                    locating = locating
                )
            }
            // 【功能】收藏城市快速切换条（当前城市高亮；点收藏城市即切换；× 移除；＋ 收藏当前）
            item {
                SavedCityChips(
                    current = city,
                    saved = savedCities,
                    onSelect = { target ->
                        saveCity(target)
                        refresh(target)
                    },
                    onRemove = { name ->
                        SavedCities.remove(context, name)
                        savedCities = SavedCities.list(context)
                    },
                    onAddCurrent = {
                        if (SavedCities.add(context, city)) {
                            savedCities = SavedCities.list(context)
                        }
                    }
                )
            }
            if (showingCachedWeather && data.current.isValid) item {
                val cachedText = if (cachedWeatherAt > 0L) SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(cachedWeatherAt)) else "时间未知"
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = .10f)),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = .16f)),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.History, contentDescription = null, tint = Color.White.copy(.78f))
                        Spacer(Modifier.width(9.dp))
                        Column(Modifier.weight(1f)) {
                            Text("当前显示上次成功天气", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("本地缓存时间：$cachedText。网络刷新成功后将自动更新。", color = Color.White.copy(.68f), fontSize = 11.sp)
                        }
                        TextButton(onClick = { refresh() }) { Text("重试", color = Color.White) }
                    }
                }
            }
            item {
                WeatherTipGlassCard(
                    tip = if (data.current.isValid) weatherTip(data.current, data.daily) else "暂时没有有效的实时天气数据，请检查网络或 API 配置后重试。",
                    loading = loading,
                    onRefresh = { refresh() }
                )
            }
            item {
                WeatherMapCardV3(
                    currentCity = city,
                    onPickCity = { target ->
                        saveCity(target)
                        refresh(target)
                    },
                )
            }
            item {
                HourlyTrendCardV3(data.hourly, data.current.temp, noAnim)
            }
            item {
                DailyForecastCardV3(
                    days = if (expandedDays) data.daily.take(15) else data.daily.take(7),
                    expanded = expandedDays,
                    onExpand = { expandedDays = !expandedDays },
                    noAnim = noAnim
                )
            }
            if (data.current.isValid) item {
                val feelsC = data.current.feelsLike
                val humidityPct = data.current.humidity.coerceIn(0, 100)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    EnvMetricCardV3(
                        title = "体感",
                        value = "${WeatherUnits.value(feelsC)}",
                        unit = WeatherUnits.unitLabel(),
                        status = feelText(feelsC - data.current.temp),
                        iconKind = "feels",
                        progress = ((feelsC + 10f) / 50f).coerceIn(0f, 1f),
                        bandStart = 28f / 50f,
                        bandEnd = 36f / 50f,
                        rangeHint = "舒适 ${WeatherUnits.value(18)}–${WeatherUnits.value(26)}°",
                        modifier = Modifier.weight(1f).height(124.dp)
                    )
                    EnvMetricCardV3(
                        title = "湿度",
                        value = "$humidityPct",
                        unit = "%",
                        status = humidityText(humidityPct),
                        iconKind = "humidity",
                        progress = humidityPct / 100f,
                        bandStart = 0.40f,
                        bandEnd = 0.65f,
                        rangeHint = "舒适 40–65%",
                        modifier = Modifier.weight(1f).height(124.dp)
                    )
                }
            }
            if (data.current.isValid) item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    WindCardV3(data.current, Modifier.weight(1f).height(168.dp))
                    PressureCardV3(data.current.pressure, Modifier.weight(1f).height(168.dp))
                }
            }
            if (data.current.isValid) item {
                val visibilityKm = data.current.visibility.coerceAtLeast(0.0)
                val visibilityStatus = when {
                    visibilityKm >= 20.0 -> "通透"
                    visibilityKm >= 10.0 -> "良好"
                    visibilityKm >= 5.0 -> "一般"
                    else -> "较差"
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    EnvMetricCardV3(
                        title = "能见度",
                        value = String.format(Locale.getDefault(), "%.1f", visibilityKm),
                        unit = "km",
                        status = visibilityStatus,
                        iconKind = "visibility",
                        progress = (visibilityKm / 30f).toFloat().coerceIn(0f, 1f),
                        bandStart = 10f / 30f,
                        bandEnd = 1f,
                        rangeHint = "0–30 km",
                        modifier = Modifier.weight(1f).height(124.dp)
                    )
                    UvCardV3(effectiveUv, Modifier.weight(1f).height(124.dp))
                }
            }
            item {
                AirQualityCardV3(
                    data.airQuality,
                    apiSettings.provider,
                    "空气质量" in data.diagnostics.unavailableSections,
                    "空气质量" in data.diagnostics.degradedSections,
                )
            }
            item {
                SunriseSunsetCardV3(effectiveSunrise, effectiveSunset, sunProgress, night, astronomy)
            }
            item {
                MoonPhaseCardV3(noAnim, astronomy)
            }
            item {
                LifeIndexGridV3(
                    data.indices,
                    unsupportedBySource = "生活指数" in data.diagnostics.unavailableSections,
                    requestFailed = "生活指数" in data.diagnostics.degradedSections,
                )
            }
            if (data.diagnostics.fallbackUsed || data.diagnostics.degradedSections.isNotEmpty() || data.diagnostics.unavailableSections.isNotEmpty()) item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = .08f)),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = .13f)),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(if (data.diagnostics.fallbackUsed) "天气数据已启用备用源" else "数据源能力与请求状态", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        if (data.diagnostics.degradedSections.isNotEmpty()) {
                            Text("请求降级：${data.diagnostics.degradedSections.joinToString("、")}", color = Color.White.copy(.82f), fontSize = 11.sp)
                            if (data.diagnostics.safeMessage.isNotBlank()) Text("诊断：${data.diagnostics.safeMessage}", color = Color.White.copy(.62f), fontSize = 10.sp)
                        }
                        if (data.diagnostics.unavailableSections.isNotEmpty()) {
                            Text("当前数据源未提供：${data.diagnostics.unavailableSections.joinToString("、")}", color = Color.White.copy(.68f), fontSize = 10.sp)
                        }
                    }
                }
            }
            // 【功能】多条预警全部展示（原先只显示第一条会吞掉并发预警），按严重程度降序、最多 4 条
            if (data.alerts.isNotEmpty()) {
                items(data.alerts.sortedByDescending { it.severity }.take(4)) { alert ->
                    AlertCardV3(alert)
                }
            } else if (!loading && (data.current.isValid || error.isNotBlank())) {
                item {
                    if (data.alertsAvailable) {
                        QfStatePanel(
                            title = "当前暂无天气预警",
                            message = "预警接口已正常响应，当前没有需要关注的预警。",
                            icon = Icons.Default.CheckCircle,
                        )
                    } else if ("官方天气预警" in data.diagnostics.unavailableSections) {
                        QfStatePanel(
                            title = "当前数据源未提供预警",
                            message = "此服务尚未接入官方天气预警数据，不能据此判断是否存在预警。可切换到已支持预警的服务。",
                            icon = Icons.Default.Info,
                        )
                    } else {
                        QfStatePanel(
                            title = "天气预警数据暂不可用",
                            message = "当前无法确认是否存在天气预警；其他天气信息仍可单独查看。",
                            icon = Icons.Default.CloudOff,
                            actionLabel = "重试",
                            onAction = { refresh() },
                        )
                    }
                }
            }
            if (error.isNotBlank()) item {
                QfStatePanel(
                    title = when { needLocPermission -> "需要定位权限"; needEnableLocation -> "系统定位服务未开启"; else -> "天气数据暂时不可用" },
                    message = if (data.current.isValid) "$error\n当前保留的是上次成功获取的天气数据，并非最新实时结果。" else error,
                    icon = if (needLocPermission || needEnableLocation) Icons.Default.LocationOn else Icons.Default.CloudOff,
                    actionLabel = when { needLocPermission -> "申请定位权限"; needEnableLocation -> "打开系统定位"; else -> "重新加载" },
                    onAction = {
                        if (needLocPermission) {
                            requestWeatherLocationPermission()
                        } else if (needEnableLocation) {
                            openSystemLocationSettings()
                        } else {
                            refresh()
                        }
                    },
                    error = true
                )
            }
            item {
                val refreshedAt = prefs.getLong("last_refresh_at", 0L)
                val timeText = if (refreshedAt > 0L) SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(refreshedAt)) else "暂无"
                val providerId = apiSettings.provider
                val providerLabel = data.diagnostics.sourceLabel.ifBlank { WeatherProviderSettingsStore.displayName(providerId) }
                Text(
                    "实际数据源：$providerLabel · 最近更新 $timeText · 上滑至底部刷新",
                    color = Color.White.copy(.72f), fontSize = 10.sp,
                    modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
                )
                if (providerLabel.contains("Open-Meteo")) {
                    Text(
                        "Weather data by Open-Meteo.com",
                        color = Color.White.copy(.68f), fontSize = 10.sp,
                        modifier = Modifier.fillMaxWidth().clickable { runCatching { uriHandler.openUri("https://open-meteo.com/") } },
                        textAlign = TextAlign.Center,
                    )
                }
                if (providerLabel.contains("MET Norway")) {
                    Text(
                        "Weather data from MET Norway (CC BY 4.0) · 逐日/日出日落与 AQI 由 Open-Meteo 补足",
                        color = Color.White.copy(.68f), fontSize = 10.sp,
                        modifier = Modifier.fillMaxWidth().clickable { runCatching { uriHandler.openUri("https://www.met.no/en/") } },
                        textAlign = TextAlign.Center,
                    )
                }
                if (providerId == "caiyun") {
                    Text(
                        "天气数据：国内天气接口",
                        color = Color.White.copy(.68f), fontSize = 10.sp,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                }
                if (providerLabel.contains("Visual Crossing")) {
                    Text(
                        "Weather data by Visual Crossing",
                        color = Color.White.copy(.68f), fontSize = 10.sp,
                        modifier = Modifier.fillMaxWidth().clickable { runCatching { uriHandler.openUri("https://www.visualcrossing.com/") } },
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        // 顶部渐隐遮罩：滚动时内容从顶部淡出。纯背景 Box 不挂 pointerInput，避免拦截下方 Hero 按钮的触摸。
        Box(
            Modifier
                .fillMaxWidth()
                .height(72.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(sky.first().copy(alpha = 0.88f), Color.Transparent)
                    )
                )
        )
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(4.dp)
                .zIndex(1f)
                .qfScrollProgressLine(
                    progress = { listState.qfScrollProgress() },
                    color = Color.White.copy(alpha = 0.92f),
                    trackColor = Color.White.copy(alpha = 0.14f),
                )
        )
        if (showWeatherMapFull) {
            WeatherMapFullScreenV3(
                currentCity = city,
                onPickCity = { target ->
                    showWeatherMapFull = false
                    saveCity(target)
                    refresh(target)
                },
                onDismiss = { showWeatherMapFull = false },
                modifier = Modifier.fillMaxSize().zIndex(2f),
            )
        }
        }
    }

    if (showLocationDialog) {
        AlertDialog(
            onDismissRequest = { showLocationDialog = false },
            icon = { Icon(Icons.Default.LocationOn, null, tint = MaterialTheme.colorScheme.primary) },
            title = {
                Text(when {
                    needLocPermission -> "天气定位授权"
                    needEnableLocation -> "请开启系统定位服务"
                    else -> "定位暂不可用"
                })
            },
            text = {
                Text(when {
                    needLocPermission -> "定位权限用于解析当前城市及县/乡镇附近天气。你可以只授予大致位置，也可以拒绝后手动搜索城市；天气功能不会因拒绝授权而被锁定。"
                    needEnableLocation -> "系统定位服务当前处于关闭状态。开启后才能自动获取当前位置；你也可以不授权，继续手动选择城市查看天气。"
                    else -> "暂时无法取得当前位置，你仍可通过城市搜索使用天气功能。"
                })
            },
            confirmButton = {
                Button(onClick = {
                    showLocationDialog = false
                    if (needLocPermission) {
                        requestWeatherLocationPermission()
                    } else if (needEnableLocation) {
                        openSystemLocationSettings()
                    } else {
                        citySheet = true
                    }
                }) {
                    Text(when {
                        needLocPermission && prefs.getInt("weather_location_permission_request_count", 0) >= 2 -> "前往应用设置"
                        needLocPermission -> "去授权"
                        needEnableLocation -> "打开定位"
                        else -> "搜索城市"
                    })
                }
            },
            dismissButton = {
                TextButton(onClick = { showLocationDialog = false; citySheet = true }) { Text("手动选择城市") }
            }
        )
    }
}

// ================= Hero 区 =================
@Composable
private fun HeroCircleAction(onClick: () -> Unit, enabled: Boolean = true, content: @Composable () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = .10f))
            .border(1.dp, Color.White.copy(alpha = .16f), CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun HeroInfoPill(label: String, value: String) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .clip(shape)
            .background(Color.White.copy(alpha = .10f))
            .border(1.dp, Color.White.copy(alpha = .14f), shape)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.White.copy(.58f), fontSize = 10.sp)
        Spacer(Modifier.width(6.dp))
        Text(value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun WeatherHeroV3(
    city: CityInfo,
    current: CurrentWeather,
    daily0: DailyForecast?,
    sunProgress: Float,
    night: Boolean,
    loading: Boolean,
    noAnim: Boolean,
    onCity: () -> Unit,
    onLocate: () -> Unit,
    onOpenFullMap: () -> Unit,
    onSettings: () -> Unit,
    locating: Boolean
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        // 顶部城市行
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 0.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HeroCircleAction(onClick = onCity) {
                Icon(Icons.Default.LocationOn, "城市", tint = Color.White, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f).clickable(onClick = onCity)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        city.name.ifBlank { "当前位置" },
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.2.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(3.dp))
                    Icon(Icons.Default.KeyboardArrowDown, null, tint = Color.White.copy(.72f), modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.height(1.dp))
                Text(
                    if (city.isLocation) listOf(city.district, city.town).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "已定位到当前区域" }
                    else "县 / 区 / 乡镇 · 本地天气",
                    color = Color.White.copy(.66f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(6.dp))
            HeroCircleAction(enabled = !locating, onClick = onLocate) {
                Icon(Icons.Default.MyLocation, "精确定位", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(7.dp))
            HeroCircleAction(onClick = { WeatherUnits.toggle(context) }) {
                Text("°${WeatherUnits.unitMark()}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(7.dp))
            HeroCircleAction(onClick = onOpenFullMap) {
                Icon(Icons.Default.Map, "全屏地图", tint = Color.White, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(7.dp))
            HeroCircleAction(onClick = onSettings) {
                Icon(Icons.Default.MoreVert, "更多", tint = Color.White, modifier = Modifier.size(19.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        // 主天气图标：手绘渐变天气符号 + 舞台光环
        Box(Modifier.fillMaxWidth().height(156.dp), contentAlignment = Alignment.Center) {
            val glyphKey = if (current.isValid) weatherIconKey(current.icon) else "cloudy"
            val glowColor = when {
                !current.isValid -> Color(0xFF8A98AD)
                current.condition.contains("雨") -> Color(0xFF5FA8C9)
                current.condition.contains("雪") -> Color(0xFFA9D3E6)
                night -> Color(0xFF6B8FBF)
                else -> Color(0xFFFFD166)
            }
            Canvas(Modifier.size(204.dp)) {
                val c = center
                val maxR = size.minDimension / 2f
                drawCircle(
                    Brush.radialGradient(
                        listOf(glowColor.copy(alpha = .42f), glowColor.copy(alpha = .14f), Color.Transparent),
                        center = c, radius = maxR
                    ),
                    maxR, c
                )
                drawCircle(Color.White.copy(alpha = .10f), maxR * .72f, c, style = Stroke(1.2.dp.toPx()))
                drawCircle(Color.White.copy(alpha = .06f), maxR * .88f, c, style = Stroke(1.dp.toPx()))
                // 细碎星点
                drawCircle(Color.White.copy(alpha = .55f), 2.dp.toPx(), Offset(size.width * .20f, size.height * .30f))
                drawCircle(Color.White.copy(alpha = .34f), 1.4.dp.toPx(), Offset(size.width * .82f, size.height * .38f))
                drawCircle(Color.White.copy(alpha = .40f), 1.6.dp.toPx(), Offset(size.width * .72f, size.height * .18f))
            }
            WeatherGlyphV3(glyphKey, Modifier.size(142.dp))
        }
        // 主温度
        Crossfade(targetState = if (current.isValid) WeatherUnits.value(current.temp) else "--", label = "heroTemp") { tempValue ->
            Text(
                if (current.isValid) "$tempValue°" else "--°",
                color = Color.White,
                fontSize = 100.sp,
                lineHeight = 100.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-3).sp
            )
        }
        Text(
            if (current.isValid) current.condition.ifBlank { "天气待同步" } else "暂无有效实况",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp
        )
        Spacer(Modifier.height(12.dp))
        if (current.isValid) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                HeroInfoPill("体感", "${WeatherUnits.value(current.feelsLike)}°")
                HeroInfoPill("最高", "${WeatherUnits.value(daily0?.tempMax ?: current.temp)}°")
                HeroInfoPill("最低", "${WeatherUnits.value(daily0?.tempMin ?: current.temp)}°")
            }
            Spacer(Modifier.height(14.dp))
            TemperatureRangeBar(
                min = daily0?.tempMin ?: current.temp - 5,
                max = daily0?.tempMax ?: current.temp + 5,
                now = current.temp,
                modifier = Modifier.fillMaxWidth(0.72f).height(14.dp)
            )
        } else {
            Text(
                "天气服务恢复后会自动显示实时温度",
                color = Color.White.copy(.78f),
                fontSize = 12.sp,
                letterSpacing = 0.2.sp
            )
        }
        if (loading) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                QfLoadingPulse(Modifier.size(10.dp))
                LinearProgressIndicator(Modifier.width(90.dp), color = Color.White.copy(.8f), trackColor = Color.White.copy(.15f))
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

// 今日温度区间条：低温蓝 → 高温橙，当前温度圆点
@Composable
private fun TemperatureRangeBar(min: Int, max: Int, now: Int, modifier: Modifier = Modifier) {
    val span = (max - min).coerceAtLeast(1)
    val pos = ((now - min).toFloat() / span).coerceIn(0f, 1f)
    Canvas(modifier = modifier) {
        val trackH = size.height * .38f
        val cy = size.height / 2f
        val radius = androidx.compose.ui.geometry.CornerRadius(trackH / 2f, trackH / 2f)
        drawRoundRect(
            color = Color.White.copy(alpha = .10f),
            topLeft = Offset(0f, cy - trackH / 2f),
            size = Size(size.width, trackH),
            cornerRadius = radius
        )
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(Color(0xFF7EC8FF), Color(0xFFFFB55C))),
            topLeft = Offset(0f, cy - trackH / 2f),
            size = Size(size.width, trackH),
            cornerRadius = radius
        )
        val cx = size.width * pos
        drawCircle(Color.White.copy(alpha = .26f), trackH * 1.48f, Offset(cx, cy))
        drawCircle(Color.White, trackH * 1.10f, Offset(cx, cy))
        drawCircle(Color(0xFF1B4E72), trackH * .62f, Offset(cx, cy))
    }
}

// ================= 实时提示卡（玻璃） =================
@Composable
private fun WeatherTipGlassCard(tip: String, loading: Boolean, onRefresh: () -> Unit) {
    val accent = when {
        tip.contains("雨") -> Color(0xFF64B5F6)
        tip.contains("雪") -> Color(0xFFB3E5FC)
        else -> Color(0xFFFFC857)
    }
    val shape = RoundedCornerShape(22.dp)
    val pillShape = RoundedCornerShape(50)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .drawBehind {
                drawRect(
                    Brush.linearGradient(
                        listOf(accent.copy(alpha = .16f), Color(0xFF0E2A40).copy(alpha = .86f), Color(0xFF0A2033).copy(alpha = .90f))
                    )
                )
            }
            .border(1.dp, Color.White.copy(alpha = .14f), shape)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AccentHaloBadge(accent, 36.dp) {
                MetricGlyphV3(if (tip.contains("雨")) "humidity" else "uv", Modifier.size(28.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(tip, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(accent))
                    Spacer(Modifier.width(4.dp))
                    Text("本地天气 · ${if (loading) "更新中" else "数据正常"}", color = Color.White.copy(.54f), fontSize = 9.sp)
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .clip(pillShape)
                    .background(Color.White.copy(alpha = .12f))
                    .border(1.dp, Color.White.copy(alpha = .18f), pillShape)
                    .clickable(enabled = !loading, onClick = onRefresh)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(if (loading) "更新中" else "刷新", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ================= 24 小时趋势卡 =================
@Composable
private fun HourlyTrendCardV3(items: List<HourlyForecast>, currentTemp: Int, noAnim: Boolean) {
    WeatherSectionV3("24 小时预报", "左右滑动 · 温度 / 降水 / 风力", iconKind = "hourly") {
        val shown = items.take(24)
        if (shown.isEmpty()) {
            Text("暂无逐小时数据", color = Color.White.copy(.7f), modifier = Modifier.padding(16.dp))
            return@WeatherSectionV3
        }
        val density = LocalDensity.current
        val itemW = with(density) { 62.dp.toPx() }                 // 每格宽度（px）
        val totalW = 62.dp * shown.size                             // 内容总宽（dp）
        val scrollState = rememberScrollState()
        // 屏幕中央指针在内容坐标系中的位置 → 计算所指时间序号（四舍五入到最近格）
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
            val boxW = with(density) { maxWidth.toPx() }
            // 指针中心 = 可视框中心；内容从滚动框左缘开始（无 padding，贴边滚动）
            val contentX = scrollState.value + boxW / 2f
            // 以格子中心为基准：contentX = (i+0.5)*itemW 时应归到第 i 格
            val idx = ((contentX - itemW * 0.5f) / itemW).roundToInt().coerceIn(0, shown.size - 1)
            val pointerItem = shown[idx]

            // 可横滑内容：曲线 + 时间格同 ScrollState 联动
            Box(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState)
            ) {
                Column {
                    // 温度曲线（固定宽 = 总格宽，点位与逐格中心对齐）
                    if (shown.size >= 2) {
                        TemperatureLineChartV3(shown, currentTemp, noAnim, itemW)
                    }
                    // 时间格行
                    Row(Modifier.width(totalW), horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                        shown.forEachIndexed { index, item ->
                            Column(Modifier.width(62.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    if (index == 0) "现在" else "${item.hour}:00",
                                    color = if (index == 0) Color.White else Color.White.copy(.72f),
                                    fontSize = 10.sp,
                                    fontWeight = if (index == 0) FontWeight.Bold else FontWeight.Normal
                                )
                                Spacer(Modifier.height(3.dp))
                                Box(Modifier.height(28.dp), contentAlignment = Alignment.Center) {
                                    WeatherGlyphV3(weatherIconKey(item.icon), Modifier.size(26.dp))
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(WeatherUnits.temp(item.temp), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                // 降水概率柱状条
                                Box(Modifier.width(26.dp).height(14.dp)) {
                                    Canvas(Modifier.fillMaxSize()) {
                                        val h = size.height
                                        drawRoundRect(
                                            color = Color.White.copy(.12f),
                                            topLeft = Offset(0f, (h - 4f) / 2),
                                            size = Size(size.width, 4f),
                                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f, 2f)
                                        )
                                        val filled = (item.pop / 100f).coerceIn(0f, 1f)
                                        if (filled > 0f) {
                                            drawRoundRect(
                                                color = if (item.pop >= 40) Color(0xFF64B5F6) else Color.White.copy(.18f),
                                                topLeft = Offset(0f, (h - 4f) / 2),
                                                size = Size(size.width * filled, 4f),
                                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f, 2f)
                                            )
                                        }
                                    }
                                }
                                Text("${item.pop}%", color = if (item.pop >= 40) Color(0xFF64B5F6) else Color.White.copy(.55f), fontSize = 9.sp)
                                Text(item.windScale.ifBlank { WeatherService.speedToScale(item.windSpeed) }, color = Color.White.copy(.55f), fontSize = 9.sp)
                            }
                        }
                    }
                }
            }

            // 中央固定指针层：贯穿曲线+时间格的竖线 + 顶部温度气泡（不随内容滚动）
            // 用 matchParentSize 严格对齐内容高度，避免在 LazyColumn item 里被拉成整屏
            Box(Modifier.matchParentSize(), contentAlignment = Alignment.TopCenter) {
                // 指示竖线（半透明白，亮橙描边）
                Canvas(Modifier.fillMaxSize()) {
                    val lineBottom = 130.dp.toPx().coerceAtMost(size.height)
                    drawLine(
                        Color(0xFFFFC76B).copy(alpha = 0.55f),
                        Offset(size.width / 2f, 2f),
                        Offset(size.width / 2f, lineBottom),
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                // 温度气泡（指针顶端）
                Surface(
                    color = Color(0xFFFFC76B),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = .50f)),
                    modifier = Modifier.padding(top = 5.dp).shadow(5.dp, RoundedCornerShape(12.dp))
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            WeatherUnits.temp(pointerItem.temp),
                            color = Color(0xFF102738),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1
                        )
                        Text(
                            if (idx == 0) "现在" else "${pointerItem.hour}:00",
                            color = Color(0xFF102738).copy(alpha = 0.72f),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

// 曲线 + 面积填充 + 温度标签 + 绘制动画（高级版：网格/降水柱/发光线/极值标注/时间刻度）
@Composable
private fun TemperatureLineChartV3(items: List<HourlyForecast>, currentTemp: Int, noAnim: Boolean, itemWpx: Float) {
    val drawProgress = if (noAnim) 1f else {
        var p by remember { mutableStateOf(0f) }
        LaunchedEffect(items) {
            p = 0f
            delay(50)
            p = 1f
        }
        val animated by animateFloatAsState(
            targetValue = p,
            animationSpec = tween(900, easing = FastOutSlowInEasing),
            label = "tempLineDraw"
        )
        animated
    }
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // 图表固定宽度 = 每格宽度 × 数据点数，保证与下方时间格逐列对齐
    val chartWdp = with(density) { (itemWpx * items.size).toDp() }
    Canvas(Modifier.width(chartWdp).height(128.dp)) {
        val topPad = size.height * 0.10f
        val bottomPad = size.height * 0.18f
        val chartH = size.height - topPad - bottomPad
        val maxT = items.maxOf { it.temp }.coerceAtLeast(currentTemp + 1).toFloat()
        val minT = items.minOf { it.temp }.coerceAtMost(currentTemp - 1).toFloat()
        val span = max(1f, maxT - minT)
        val pts = items.mapIndexed { i, it ->
            Offset(
                (i + 0.5f) * itemWpx,
                topPad + chartH - ((it.temp - minT) / span) * chartH
            )
        }
        // 1. 网格：三条水平虚线 + 左右温度刻度
        for (g in 0 until 3) {
            val gy = topPad + chartH * g / 2f
            var dx = 0f
            while (dx < size.width) {
                drawLine(
                    Color.White.copy(alpha = 0.07f),
                    Offset(dx, gy), Offset(dx + 8f, gy),
                    strokeWidth = 1f
                )
                dx += 14f
            }
            // 温度刻度（左内边距，按实际字形尺寸布局避免裁切）
            val tLabel = (maxT - span * g / 2f).toInt()
            val labelLayout = textMeasurer.measure(
                text = "$tLabel°",
                style = TextStyle(color = Color.White.copy(alpha = 0.48f), fontSize = 9.sp, fontWeight = FontWeight.Medium)
            )
            drawText(
                labelLayout,
                topLeft = Offset(10.dp.toPx(), gy - labelLayout.size.height / 2f)
            )
        }
        // 1.5 垂直时间虚线（每 3 小时一条淡线，增强时间层次感）
        items.forEachIndexed { i, _ ->
            if (i % 3 == 0) {
                val vx = pts[i].x.coerceIn(0f, size.width)
                drawLine(Color.White.copy(alpha = 0.05f), Offset(vx, topPad), Offset(vx, topPad + chartH), strokeWidth = 1f)
            }
        }
        // 当前温度水平参考虚线（横穿图表，右侧标注当前温度）
        val curT = currentTemp.toFloat()
        val curY = topPad + chartH - ((curT - minT) / span).coerceIn(0f, 1f) * chartH
        var cx0 = 0f
        while (cx0 < size.width) {
            drawLine(Color.White.copy(alpha = 0.18f), Offset(cx0, curY), Offset(min(cx0 + 5f, size.width), curY), strokeWidth = 1f)
            cx0 += 12f
        }
        val curLayout = textMeasurer.measure(
            text = "当前 ${WeatherUnits.value(currentTemp)}°",
            style = TextStyle(color = Color(0xFFFFD180).copy(alpha = 0.9f), fontSize = 9.sp, fontWeight = FontWeight.Medium)
        )
        drawText(
            curLayout,
            topLeft = Offset((size.width - curLayout.size.width - 8.dp.toPx()).coerceAtLeast(0f), (curY - curLayout.size.height - 2.dp.toPx()).coerceAtLeast(0f))
        )
        // 2. 降水柱状条（底部区域，蓝色渐变，从底向上）
        val rainTop = topPad + chartH * 1.12f
        val rainH = bottomPad * 0.62f
        items.forEachIndexed { i, it ->
            if (it.pop > 0) {
                val x = pts[i].x
                val bh = (it.pop / 100f).coerceIn(0f, 1f) * rainH
                val col = if (it.pop >= 40) Color(0xFF64B5F6) else Color(0xFF64B5F6).copy(alpha = 0.35f)
                drawRoundRect(
                    col.copy(alpha = 0.85f * drawProgress),
                    topLeft = Offset(x - 2.5f, rainTop + rainH - bh),
                    size = Size(5f, bh),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.5f, 2.5f)
                )
            }
        }
        // 降水区域分隔虚线
        drawLine(Color.White.copy(alpha = 0.06f), Offset(0f, rainTop + rainH), Offset(size.width, rainTop + rainH), strokeWidth = 1f)
        // 3. 温度面积渐变填充（多段，模拟光感）
        val smoothBase = buildSmoothPathV3(pts)
        val areaPath = Path().apply {
            addPath(smoothBase)
            lineTo(pts.last().x, topPad + chartH)
            lineTo(pts.first().x, topPad + chartH)
            close()
        }
        drawPath(
            areaPath,
            brush = Brush.verticalGradient(
                listOf(Color(0xFFFFA726).copy(alpha = 0.26f * drawProgress), Color(0xFF7EC8FF).copy(alpha = 0.08f * drawProgress))
            ),
        )
        // 4. 温度平滑线（冷暖渐变 + 发光：三层描边）——低温蓝 → 高温橙
        val count = (pts.size * drawProgress).toInt().coerceAtLeast(1)
        val linePath = buildSmoothPathV3(pts.take(count))
        // 外层辉光（柔和的橙蓝双色混合光晕）
        drawPath(linePath, Color(0xFFFFA726).copy(alpha = .10f), style = Stroke(width = 13f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(linePath, Color(0xFF64B5F6).copy(alpha = .10f), style = Stroke(width = 13f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // 中发光
        drawPath(linePath, Color(0xFFFFA726).copy(alpha = .28f), style = Stroke(width = 8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // 主线条：按温度分段着色（分成 2 段，低温段蓝、高温段橙，视觉上体现温度高低）
        if (pts.size >= 2) {
            val mid = pts.size / 2
            val cool = buildSmoothPathV3(pts.take(mid + 1))
            val warm = buildSmoothPathV3(pts.drop(mid))
            drawPath(cool, Color(0xFF64B5F6), style = Stroke(width = 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(warm, Color(0xFFFFD180), style = Stroke(width = 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        } else {
            drawPath(linePath, Color(0xFFFFD180), style = Stroke(width = 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        // 5. 数据点
        val safePts = pts.map { p ->
            Offset(
                p.x.coerceIn(0f, size.width),
                p.y.coerceIn(0f, size.height)
            )
        }
        safePts.forEachIndexed { i, p ->
            val isFirst = i == 0
            if (isFirst) {
                // 垂直白虚线引导（从点到底部，穿透降水区）
                val dashGap = 5f
                var dy = p.y + 8f
                while (dy < size.height) {
                    drawLine(Color.White.copy(alpha = .30f), Offset(p.x, dy), Offset(p.x, min(dy + 4f, size.height)), strokeWidth = 1.5f)
                    dy += dashGap * 2f
                }
                // 橙光环 + 白点
                drawCircle(Color(0xFFFFA726).copy(alpha = .30f), radius = 11f, center = p)
                drawCircle(Color(0xFFFFA726), radius = 8f, center = p)
                drawCircle(Color.White, radius = 4f, center = p)
            } else {
                drawCircle(Color.White.copy(alpha = 0.88f), radius = 3.5f, center = p)
            }
        }
        // 6. 极值标注：最高温 / 最低温 小标签
        if (safePts.isNotEmpty()) {
            val maxIdx = safePts.indices.maxByOrNull { items[it].temp } ?: 0
            val minIdx = safePts.indices.minByOrNull { items[it].temp } ?: 0
            val maxP = safePts[maxIdx]
            val minP = safePts[minIdx]
            val maxLayout = textMeasurer.measure(
                text = "${WeatherUnits.value(items[maxIdx].temp)}°",
                style = TextStyle(color = Color(0xFFFFD180), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            )
            val maxLabelX = (maxP.x + 2.dp.toPx()).coerceIn(0f, (size.width - maxLayout.size.width).coerceAtLeast(0f))
            drawText(maxLayout, topLeft = Offset(maxLabelX, (maxP.y - maxLayout.size.height - 2.dp.toPx()).coerceAtLeast(0f)))
            val minLayout = textMeasurer.measure(
                text = "${WeatherUnits.value(items[minIdx].temp)}°",
                style = TextStyle(color = Color(0xFF7EC8FF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            )
            val minLabelX = (minP.x + 2.dp.toPx()).coerceIn(0f, (size.width - minLayout.size.width).coerceAtLeast(0f))
            drawText(minLayout, topLeft = Offset(minLabelX, minP.y + 3.dp.toPx()))
        }
    }
}

// ================= 未来 7 天卡 =================
@Composable
private fun DailyForecastCardV3(days: List<DailyForecast>, expanded: Boolean, onExpand: () -> Unit, noAnim: Boolean) {
    WeatherSectionV3("未来天气", if (expanded) "已展开 15 天" else "未来 7 天", iconKind = "calendar") {
        Column {
            val allMin = (days.minOfOrNull { it.tempMin } ?: 0)
            val allMax = (days.maxOfOrNull { it.tempMax } ?: 1)
            val spanAll = (allMax - allMin).coerceAtLeast(1)
            days.forEachIndexed { index, day ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (index == 0) Color.White.copy(alpha = .055f) else Color.Transparent)
                        .padding(horizontal = 8.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.width(54.dp)) {
                        Text(
                            day.weekDay.ifBlank { if (index == 0) "今天" else "第${index + 1}天" },
                            color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp
                        )
                        Text(day.date.takeLast(5), color = Color.White.copy(.45f), fontSize = 9.sp)
                    }
                    Box(Modifier.width(40.dp).height(32.dp), contentAlignment = Alignment.Center) {
                        WeatherGlyphV3(weatherIconKey(day.iconDay), Modifier.size(28.dp))
                    }
                    Text(
                        day.conditionDay.ifBlank { "天气" },
                        color = Color.White.copy(.82f), fontSize = 11.sp,
                        modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    // 温度区间条
                    val tMin = day.tempMin
                    val tMax = day.tempMax
                    Box(Modifier.width(56.dp).height(6.dp)) {
                        Canvas(Modifier.fillMaxSize()) {
                            val x1 = ((tMin - allMin).toFloat() / spanAll).coerceIn(0f, 1f) * size.width
                            val x2 = ((tMax - allMin).toFloat() / spanAll).coerceIn(0f, 1f) * size.width
                            drawRoundRect(
                                color = Color.White.copy(alpha = .09f),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2, size.height / 2)
                            )
                            drawRoundRect(
                                brush = Brush.horizontalGradient(listOf(Color(0xFF7EC8FF), Color(0xFFFFB55C))),
                                topLeft = Offset(x1, 0f),
                                size = Size((x2 - x1).coerceAtLeast(4f), size.height),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2, size.height / 2)
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "${WeatherUnits.value(day.tempMin)}° / ${WeatherUnits.value(day.tempMax)}°",
                        color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp
                    )
                    Spacer(Modifier.width(6.dp))
                    val rainy = day.pop >= 40
                    Box(
                        Modifier
                            .width(36.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (rainy) Color(0xFF4FC3F7).copy(alpha = .20f) else Color.White.copy(alpha = .06f))
                            .padding(vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "${day.pop}%",
                            color = if (rainy) Color(0xFF8ED6FF) else Color.White.copy(.48f),
                            fontSize = 9.sp,
                            fontWeight = if (rainy) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
                if (index < days.lastIndex) {
                    Box(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp)
                            .background(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(.09f), Color.Transparent)))
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = .07f))
                    .border(1.dp, Color.White.copy(alpha = .10f), RoundedCornerShape(50))
                    .clickable(onClick = onExpand)
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (expanded) "收起预报" else "展开 15 天预报",
                    color = Color(0xFF9BD8FF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

// ================= 天气页统一设计语言：配色 / 图标徽章 / 玻璃卡片 =================
private fun metricAccent(kind: String): Color = when (kind) {
    "feels" -> Color(0xFFFF8A65)
    "humidity" -> Color(0xFF4FC3F7)
    "visibility" -> Color(0xFF9AA7FF)
    "wind" -> Color(0xFF4FD6B0)
    "pressure" -> Color(0xFFFFC857)
    "uv" -> Color(0xFFFFB74D)
    "aqi" -> Color(0xFFB388FF)
    "hourly" -> Color(0xFF62C8FF)
    "calendar" -> Color(0xFF5AD8BC)
    "map" -> Color(0xFF64B5F6)
    "sunrise" -> Color(0xFFFFB36B)
    "moon" -> Color(0xFFA8BCFF)
    "life" -> Color(0xFF6FE0A8)
    else -> Color(0xFF81D4FA)
}

@Composable
private fun AccentHaloBadge(
    accent: Color,
    size: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .size(size)
            .drawBehind {
                // 无边框柔光晕：只留一层主题色径向氛围光，让线性图标直接浮在卡片上
                val r = this.size.minDimension * .72f
                drawCircle(
                    Brush.radialGradient(
                        listOf(accent.copy(alpha = .24f), accent.copy(alpha = .09f), Color.Transparent),
                        center = center,
                        radius = r
                    ),
                    radius = r,
                    center = center
                )
            },
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun AccentGlyphBadge(kind: String, size: androidx.compose.ui.unit.Dp = 34.dp, modifier: Modifier = Modifier) {
    AccentHaloBadge(metricAccent(kind), size, modifier) {
        MetricGlyphV3(kind, Modifier.size(size * 0.78f))
    }
}

@Composable
private fun WeatherCardContainerV3(
    modifier: Modifier = Modifier,
    accent: Color = Color(0xFF64B5F6),
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .drawBehind {
                drawRect(Color(0xFF0F2A40))
                drawRect(
                    Brush.linearGradient(
                        listOf(Color(0xFF1D4562).copy(alpha = .90f), Color(0xFF0A2033).copy(alpha = .96f)),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        listOf(accent.copy(alpha = .14f), Color.Transparent),
                        center = Offset(size.width * .10f, 0f),
                        radius = size.width * .72f
                    )
                )
                drawRect(
                    Brush.linearGradient(
                        listOf(Color.White.copy(alpha = .42f), Color.Transparent),
                        start = Offset(size.width * .20f, 0f),
                        end = Offset(size.width * .55f, 0f)
                    ),
                    topLeft = Offset.Zero,
                    size = Size(size.width, 1.5f)
                )
            }
            .border(
                1.dp,
                Brush.linearGradient(
                    listOf(Color.White.copy(alpha = .22f), Color.White.copy(alpha = .07f), accent.copy(alpha = .22f))
                ),
                shape
            )
    ) {
        content()
    }
}

@Composable
private fun WeatherTileCardV3(
    accent: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier
            .clip(shape)
            .drawBehind {
                drawRect(Color(0xFF102B41))
                drawRect(
                    Brush.linearGradient(
                        listOf(Color(0xFF1D4663).copy(alpha = .88f), Color(0xFF0B2235).copy(alpha = .94f)),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        listOf(accent.copy(alpha = .16f), Color.Transparent),
                        center = Offset(size.width * .15f, 0f),
                        radius = size.width * .85f
                    )
                )
                drawRect(
                    Brush.linearGradient(
                        listOf(Color.White.copy(alpha = .34f), Color.Transparent),
                        start = Offset(size.width * .18f, 0f),
                        end = Offset(size.width * .58f, 0f)
                    ),
                    topLeft = Offset.Zero,
                    size = Size(size.width, 1.5f)
                )
            }
            .border(1.dp, Color.White.copy(alpha = .13f), shape)
    ) {
        content()
    }
}

// ================= 通用分区卡（玻璃） =================
@Composable
internal fun WeatherSectionV3(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    iconKind: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val accent = metricAccent(iconKind ?: "default")
    WeatherCardContainerV3(modifier, accent) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (iconKind != null) {
                    AccentGlyphBadge(iconKind, 34.dp)
                    Spacer(Modifier.width(10.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(2.dp))
                    Text(subtitle, color = Color.White.copy(.55f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (trailing != null) {
                    Spacer(Modifier.width(8.dp))
                    trailing()
                }
            }
            content()
        }
    }
}

// ================= 数据指标通用组件：状态胶囊 + 刻度条 =================
@Composable
private fun MetricStatusPill(text: String, accent: Color, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = .13f))
            .border(1.dp, accent.copy(alpha = .30f), RoundedCornerShape(50))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(3.5.dp).clip(CircleShape).background(accent))
        Spacer(Modifier.width(4.dp))
        Text(text, color = accent, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun MetricScaleBar(
    progress: Float,
    accent: Color,
    modifier: Modifier = Modifier,
    bandStart: Float? = null,
    bandEnd: Float? = null,
    showMarker: Boolean = true,
) {
    Canvas(modifier) {
        val h = size.height
        val r = androidx.compose.ui.geometry.CornerRadius(h / 2f, h / 2f)
        drawRoundRect(Color.White.copy(alpha = .08f), cornerRadius = r)
        if (bandStart != null && bandEnd != null && bandEnd > bandStart) {
            val x0 = size.width * bandStart.coerceIn(0f, 1f)
            val x1 = size.width * bandEnd.coerceIn(0f, 1f)
            drawRoundRect(
                accent.copy(alpha = .15f),
                topLeft = Offset(x0, 0f),
                size = Size((x1 - x0).coerceAtLeast(h), h),
                cornerRadius = r
            )
        }
        val frac = progress.coerceIn(0f, 1f)
        if (frac > 0f) {
            val fillW = (size.width * frac).coerceAtLeast(h)
            drawRoundRect(
                Brush.horizontalGradient(listOf(accent.copy(alpha = .45f), accent)),
                size = Size(fillW, h),
                cornerRadius = r
            )
            if (showMarker) {
                val cx = fillW.coerceIn(h / 2f, size.width - h / 2f)
                drawCircle(accent.copy(alpha = .24f), h * 1.45f, Offset(cx, h / 2f))
                drawCircle(Color.White, h * .46f, Offset(cx, h / 2f))
                drawCircle(accent, h * .24f, Offset(cx, h / 2f))
            }
        }
    }
}

// ================= 环境指标卡（数据仪表风，体感/湿度/能见度） =================
@Composable
private fun EnvMetricCardV3(
    title: String,
    value: String,
    unit: String,
    status: String,
    iconKind: String,
    progress: Float,
    rangeHint: String,
    modifier: Modifier = Modifier,
    bandStart: Float? = null,
    bandEnd: Float? = null,
) {
    val accent = metricAccent(iconKind)
    WeatherTileCardV3(accent, modifier) {
        Column(Modifier.fillMaxSize().padding(horizontal = 13.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AccentGlyphBadge(iconKind, 28.dp)
                Spacer(Modifier.width(8.dp))
                Text(title, color = Color.White.copy(.78f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    value,
                    color = Color.White,
                    fontSize = 27.sp,
                    lineHeight = 29.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-1).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    unit,
                    color = accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 4.dp),
                    maxLines = 1
                )
            }
            Spacer(Modifier.height(5.dp))
            MetricScaleBar(
                progress = progress,
                accent = accent,
                modifier = Modifier.fillMaxWidth().height(6.dp),
                bandStart = bandStart,
                bandEnd = bandEnd
            )
            Spacer(Modifier.height(5.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MetricStatusPill(status, accent)
                Spacer(Modifier.weight(1f))
                Text(rangeHint, color = Color.White.copy(.40f), fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** 中文/英文风向字符串 → 角度（0=北, 90=东, 180=南, 270=西；支持组合方位） */
private fun windDirToDeg(dir: String): Float {
    val d = dir.trim().replace("风", "")
    if (d.isEmpty()) return 0f
    return when {
        d.contains("东北") || d.equals("NE", true) || d.equals("NNE", true) || d.equals("ENE", true) -> 45f
        d.contains("东南") || d.equals("SE", true) || d.equals("SSE", true) || d.equals("ESE", true) -> 135f
        d.contains("西南") || d.equals("SW", true) || d.equals("SSW", true) || d.equals("WSW", true) -> 225f
        d.contains("西北") || d.equals("NW", true) || d.equals("NNW", true) || d.equals("WNW", true) -> 315f
        d.contains("东") -> 90f
        d.contains("南") -> 180f
        d.contains("西") -> 270f
        d.contains("北") -> 0f
        else -> 0f
    }
}

// ================= 风向风力卡 =================
/** 把“3级 / 1-2级 / 12级+”解析成 0..12 的蒲福风级；文本缺失时按 km/h 估算 */
private fun windScaleFrom(text: String, speedKmh: Double): Int {
    val nums = Regex("\\d+").findAll(text).mapNotNull { it.value.toIntOrNull() }.toList()
    if (nums.isNotEmpty()) return nums.last().coerceIn(0, 12)
    if (!speedKmh.isFinite() || speedKmh <= 0.0) return 0
    return when {
        speedKmh < 1 -> 0
        speedKmh < 6 -> 2
        speedKmh < 12 -> 3
        speedKmh < 20 -> 4
        speedKmh < 29 -> 5
        speedKmh < 39 -> 6
        speedKmh < 50 -> 7
        speedKmh < 62 -> 8
        speedKmh < 75 -> 9
        speedKmh < 89 -> 10
        speedKmh < 103 -> 11
        else -> 12
    }
}

private fun windForceName(scale: Int): String = when (scale) {
    0 -> "无风"; 1 -> "软风"; 2 -> "轻风"; 3 -> "微风"; 4 -> "和风"
    5 -> "清劲风"; 6 -> "强风"; 7 -> "疾风"; 8 -> "大风"; 9 -> "烈风"
    10 -> "狂风"; 11 -> "暴风"; else -> "飓风"
}

@Composable
private fun WindCardV3(current: CurrentWeather, modifier: Modifier = Modifier) {
    val accent = metricAccent("wind")
    val speedLabel = WeatherUnits.windSpeedLabel(current.windSpeed)
    val dirName = current.windDir.ifBlank { "北风" }
    val directionText = dirName + if (speedLabel.isBlank()) "" else " · $speedLabel"
    val scale = windScaleFrom(current.windScale, current.windSpeed)
    val pillText = current.windScale.ifBlank { "${scale}级" }
    val levelAccent = when {
        scale >= 8 -> Color(0xFFFF9F6B)
        scale >= 6 -> Color(0xFFFFD166)
        else -> accent
    }
    val targetDeg = windDirToDeg(dirName)
    val pointerAngle = remember { Animatable(targetDeg) }
    LaunchedEffect(targetDeg) {
        var t = targetDeg
        val cur = pointerAngle.value
        var delta = (t - cur) % 360f
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        t = cur + delta
        pointerAngle.animateTo(
            t,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
        )
    }
    WeatherTileCardV3(accent, modifier) {
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AccentGlyphBadge("wind", 28.dp)
                Spacer(Modifier.width(7.dp))
                Column(Modifier.weight(1f)) {
                    Text("风向风力", color = Color.White.copy(.80f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(directionText, color = accent, fontSize = 9.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                MetricStatusPill(pillText, levelAccent)
            }
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                WindCompassV3(pointerAngle.value, Modifier.size(98.dp))
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(windForceName(scale), color = Color.White.copy(.52f), fontSize = 8.5.sp, maxLines = 1)
                Spacer(Modifier.width(7.dp))
                WindForceBarV3(scale, accent, Modifier.weight(1f).height(5.dp))
                Spacer(Modifier.width(7.dp))
                Text("0–12", color = accent.copy(alpha = .82f), fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

/** 风向罗盘：细刻度环 + 玻璃表盘 + 双色叶片指针 + 指向高亮弧（0=北，顺时针） */
@Composable
private fun WindCompassV3(angleDeg: Float, modifier: Modifier = Modifier) {
    val textMeasurer = rememberTextMeasurer()
    val accent = metricAccent("wind")
    val ice = Color(0xFFEFFFFA)
    Canvas(modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val unit = size.minDimension
        val r = unit * 0.295f
        val aRad = Math.toRadians((angleDeg - 90f).toDouble())
        val dir = Offset(cos(aRad.toFloat()), sin(aRad.toFloat()))
        val perp = Offset(-dir.y, dir.x)

        // 背光
        drawCircle(
            Brush.radialGradient(listOf(accent.copy(alpha = .22f), Color.Transparent), center = c, radius = r * 1.9f),
            r * 1.9f, c
        )
        // 外圈虚线轨
        for (i in 0 until 24) {
            val a = Math.toRadians((i * 15.0 - 90.0).toDouble())
            val rr = r * 1.12f
            drawCircle(
                Color.White.copy(alpha = if (i % 6 == 0) .24f else .10f),
                if (i % 6 == 0) 1.1.dp.toPx() else .8.dp.toPx(),
                Offset(c.x + cos(a.toFloat()) * rr, c.y + sin(a.toFloat()) * rr)
            )
        }
        // 玻璃表盘
        drawCircle(
            Brush.radialGradient(
                listOf(Color(0xFF1D4C68).copy(alpha = .82f), Color(0xFF0A2337).copy(alpha = .94f)),
                center = Offset(c.x - r * .32f, c.y - r * .42f),
                radius = r * 1.7f
            ),
            r, c
        )
        drawCircle(Color.White.copy(alpha = .20f), r, c, style = Stroke(1.3.dp.toPx()))
        drawArc(
            Color.White.copy(alpha = .22f), 202f, 136f, false,
            Offset(c.x - r * .975f, c.y - r * .975f), Size(r * 1.95f, r * 1.95f),
            style = Stroke(1.dp.toPx(), cap = StrokeCap.Round)
        )
        // 48 根细刻度
        for (i in 0 until 48) {
            val a = Math.toRadians((i * 7.5 - 90.0).toDouble())
            val cardinal = i % 12 == 0
            val mid = i % 6 == 0
            val from = r * .84f
            val len = when {
                cardinal -> r * .16f
                mid -> r * .105f
                else -> r * .062f
            }
            val p1 = Offset(c.x + cos(a.toFloat()) * from, c.y + sin(a.toFloat()) * from)
            val p2 = Offset(c.x + cos(a.toFloat()) * (from + len), c.y + sin(a.toFloat()) * (from + len))
            drawLine(
                Color.White.copy(alpha = when { cardinal -> .62f; mid -> .36f; else -> .16f }),
                p1, p2,
                strokeWidth = when { cardinal -> 1.5.dp.toPx(); mid -> 1.dp.toPx(); else -> .7.dp.toPx() },
                cap = StrokeCap.Round
            )
        }
        // 指针指向处的外环高亮弧
        drawArc(
            accent.copy(alpha = .16f), angleDeg - 90f - 21f, 42f, false,
            Offset(c.x - r, c.y - r), Size(r * 2, r * 2),
            style = Stroke(5.dp.toPx(), cap = StrokeCap.Round)
        )
        drawArc(
            Brush.linearGradient(
                listOf(accent.copy(alpha = .35f), Color(0xFFFFF6D8), accent.copy(alpha = .95f), accent.copy(alpha = .35f)),
                start = Offset(c.x - dir.x * r - perp.x * r, c.y - dir.y * r - perp.y * r),
                end = Offset(c.x + dir.x * r + perp.x * r, c.y + dir.y * r + perp.y * r)
            ),
            angleDeg - 90f - 21f, 42f, false,
            Offset(c.x - r, c.y - r), Size(r * 2, r * 2),
            style = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
        )
        // 四个方位字
        listOf("北" to 0f, "东" to 90f, "南" to 180f, "西" to 270f).forEach { (label, deg) ->
            val a = Math.toRadians((deg - 90f).toDouble())
            val isNorth = label == "北"
            val layout = textMeasurer.measure(
                label,
                style = TextStyle(
                    color = if (isNorth) accent else Color.White.copy(alpha = .62f),
                    fontSize = if (isNorth) 9.8.sp else 8.4.sp,
                    fontWeight = if (isNorth) FontWeight.Bold else FontWeight.Medium
                )
            )
            val lr = r * 1.40f
            drawText(
                layout,
                topLeft = Offset(
                    c.x + cos(a.toFloat()) * lr - layout.size.width / 2f,
                    c.y + sin(a.toFloat()) * lr - layout.size.height / 2f
                )
            )
        }
        // 指针：浅色主叶片指向来风方位，深色尾翼平衡
        val tip = Offset(c.x + dir.x * r * .80f, c.y + dir.y * r * .80f)
        val tailTip = Offset(c.x - dir.x * r * .50f, c.y - dir.y * r * .50f)
        val shR = Offset(c.x + dir.x * r * .10f + perp.x * r * .14f, c.y + dir.y * r * .10f + perp.y * r * .14f)
        val shL = Offset(c.x + dir.x * r * .10f - perp.x * r * .14f, c.y + dir.y * r * .10f - perp.y * r * .14f)
        val tailR = Offset(c.x + dir.x * r * .06f + perp.x * r * .115f, c.y + dir.y * r * .06f + perp.y * r * .115f)
        val tailL = Offset(c.x + dir.x * r * .06f - perp.x * r * .115f, c.y + dir.y * r * .06f - perp.y * r * .115f)
        val pointer = Path().apply {
            moveTo(tip.x, tip.y)
            cubicTo(
                c.x + dir.x * r * .64f + perp.x * r * .05f, c.y + dir.y * r * .64f + perp.y * r * .05f,
                c.x + dir.x * r * .34f + perp.x * r * .13f, c.y + dir.y * r * .34f + perp.y * r * .13f,
                shR.x, shR.y
            )
            lineTo(shL.x, shL.y)
            cubicTo(
                c.x + dir.x * r * .34f - perp.x * r * .13f, c.y + dir.y * r * .34f - perp.y * r * .13f,
                c.x + dir.x * r * .64f - perp.x * r * .05f, c.y + dir.y * r * .64f - perp.y * r * .05f,
                tip.x, tip.y
            )
            close()
        }
        val tail = Path().apply {
            moveTo(tailTip.x, tailTip.y)
            lineTo(tailR.x, tailR.y)
            lineTo(tailL.x, tailL.y)
            close()
        }
        // 投影
        val shadowShift = Offset(0f, 1.6.dp.toPx())
        val pointerShadow = Path().apply { addPath(pointer); translate(shadowShift) }
        val tailShadow = Path().apply { addPath(tail); translate(shadowShift) }
        drawPath(tailShadow, Color.Black.copy(alpha = .26f))
        drawPath(pointerShadow, Color.Black.copy(alpha = .30f))
        // 尾翼
        drawPath(tail, Color(0xFF123B50).copy(alpha = .96f))
        drawPath(tail, accent.copy(alpha = .72f), style = Stroke(1.1.dp.toPx(), join = StrokeJoin.Round))
        // 主指针
        drawPath(
            pointer,
            Brush.linearGradient(
                listOf(Color.White, ice, accent, Color(0xFF17997A)),
                start = tip,
                end = Offset(c.x - dir.x * r * .12f, c.y - dir.y * r * .12f)
            )
        )
        drawLine(
            Color.White.copy(alpha = .55f),
            Offset(c.x + dir.x * r * .18f, c.y + dir.y * r * .18f),
            Offset(c.x + dir.x * r * .72f, c.y + dir.y * r * .72f),
            strokeWidth = .7.dp.toPx(),
            cap = StrokeCap.Round
        )
        // 中心轴
        drawCircle(accent.copy(alpha = .26f), r * .28f, c)
        drawCircle(Color(0xFF0A2436), r * .165f, c)
        drawCircle(accent.copy(alpha = .82f), r * .165f, c, style = Stroke(1.2.dp.toPx()))
        drawCircle(ice, r * .062f, c)
    }
}

/** 蒲福风级分段条：0..12 共 13 格，随等级由青转琥珀/橙红 */
@Composable
private fun WindForceBarV3(scale: Int, accent: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val n = 13
        val gap = 2.dp.toPx()
        val segW = (size.width - gap * (n - 1)) / n
        val h = size.height
        val cr = androidx.compose.ui.geometry.CornerRadius(h / 2f, h / 2f)
        for (i in 0 until n) {
            val active = i <= scale
            val color = when {
                !active -> Color.White.copy(alpha = .10f)
                i >= 10 -> Color(0xFFFF7E6B)
                i >= 8 -> Color(0xFFFFA45C)
                i >= 6 -> Color(0xFFFFD166)
                i >= 4 -> Color(0xFF7CE3C3)
                else -> accent
            }
            drawRoundRect(
                color,
                topLeft = Offset(i * (segW + gap), 0f),
                size = Size(segW, h),
                cornerRadius = cr
            )
        }
    }
}

// ================= 紫外线卡 =================
@Composable
private fun UvScaleBar(index: Int, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val h = size.height
        val r = androidx.compose.ui.geometry.CornerRadius(h / 2f, h / 2f)
        drawRoundRect(Color.White.copy(alpha = .09f), cornerRadius = r)
        // 低饱和分段底轨：绿 → 黄 → 橙 → 红 → 紫
        drawRoundRect(
            Brush.horizontalGradient(
                listOf(
                    Color(0xFF66E0A3).copy(alpha = .34f),
                    Color(0xFFFFD166).copy(alpha = .34f),
                    Color(0xFFFF9F43).copy(alpha = .34f),
                    Color(0xFFFF6B6B).copy(alpha = .34f),
                    Color(0xFFB388FF).copy(alpha = .34f)
                )
            ),
            cornerRadius = r
        )
        // 阈值分隔刻度（3/6/8）
        listOf(3f / 11f, 6f / 11f, 8f / 11f).forEach { f ->
            drawLine(
                Color(0xFF0A2033).copy(alpha = .60f),
                Offset(size.width * f, 0f),
                Offset(size.width * f, h),
                strokeWidth = 1.5.dp.toPx()
            )
        }
        val frac = (index / 11f).coerceIn(0f, 1f).coerceAtLeast(0.018f)
        val fillW = (size.width * frac).coerceAtLeast(h)
        drawRoundRect(
            Brush.horizontalGradient(
                listOf(Color(0xFF66E0A3), Color(0xFFFFD166), Color(0xFFFF9F43), Color(0xFFFF6B6B)),
                startX = 0f,
                endX = size.width
            ),
            size = Size(fillW, h),
            cornerRadius = r
        )
        val cx = fillW.coerceIn(h / 2f, size.width - h / 2f)
        drawCircle(Color(0xFFFFD166).copy(alpha = .28f), h * 1.45f, Offset(cx, h / 2f))
        drawCircle(Color.White.copy(alpha = .96f), h * .52f, Offset(cx, h / 2f))
    }
}

@Composable
private fun UvCardV3(index: Int, modifier: Modifier = Modifier) {
    val accent = metricAccent("uv")
    val label = when { index >= 8 -> "极强"; index >= 6 -> "很强"; index >= 3 -> "中等"; else -> "较弱" }
    val levelColor = when {
        index >= 8 -> Color(0xFFFF7A6B)
        index >= 6 -> Color(0xFFFF9F43)
        index >= 3 -> Color(0xFFFFD166)
        else -> Color(0xFF66E0A3)
    }
    WeatherTileCardV3(accent, modifier) {
        Column(Modifier.fillMaxSize().padding(horizontal = 13.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AccentGlyphBadge("uv", 28.dp)
                Spacer(Modifier.width(8.dp))
                Text("紫外线", color = Color.White.copy(.78f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Spacer(Modifier.weight(1f))
                MetricStatusPill(label, levelColor)
            }
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "$index",
                    color = Color.White,
                    fontSize = 27.sp,
                    lineHeight = 29.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-1).sp,
                    maxLines = 1
                )
                Spacer(Modifier.width(4.dp))
                Text("UV", color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 4.dp), maxLines = 1)
            }
            Spacer(Modifier.height(6.dp))
            UvScaleBar(index, Modifier.fillMaxWidth().height(7.dp))
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("今日紫外线指数", color = Color.White.copy(.42f), fontSize = 8.5.sp, maxLines = 1)
                Spacer(Modifier.weight(1f))
                Text("0–11", color = Color.White.copy(.42f), fontSize = 8.5.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun PressureCardV3(pressure: Int, modifier: Modifier = Modifier) {
    val accent = metricAccent("pressure")
    val safePressure = pressure.coerceAtLeast(0)
    val status = when {
        safePressure <= 0 -> "—"
        safePressure < 970 -> "偏低"
        safePressure > 1030 -> "偏高"
        else -> "正常"
    }
    WeatherTileCardV3(accent, modifier) {
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AccentGlyphBadge("pressure", 28.dp)
                Spacer(Modifier.width(7.dp))
                Text("气压", color = Color.White.copy(.80f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Spacer(Modifier.weight(1f))
                MetricStatusPill(status, accent)
            }
            Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                GaugeV3(safePressure, Modifier.size(78.dp))
                Spacer(Modifier.width(5.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "$safePressure",
                        color = Color.White,
                        fontSize = 22.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.8).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text("hPa", color = accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Spacer(Modifier.height(5.dp))
                    Box(Modifier.width(24.dp).height(2.dp).clip(RoundedCornerShape(50)).background(accent.copy(alpha = .42f)))
                    Spacer(Modifier.height(5.dp))
                    Text("当前气压", color = Color.White.copy(.44f), fontSize = 8.5.sp, maxLines = 1)
                }
            }
        }
    }
}
@Composable
private fun GaugeV3(value: Int, modifier: Modifier = Modifier) {
    val targetProgress = com.toolbox.allinone.ui.animation.safeProgress((value - 970f) / 90f)
    val ptrProgress = remember { Animatable(targetProgress) }
    LaunchedEffect(targetProgress) {
        ptrProgress.animateTo(targetProgress, animationSpec = tween(1200, easing = FastOutSlowInEasing))
    }
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height / 2)
        val rad = size.minDimension * 0.37f
        val strokeW = rad * 0.18f
        // 外圈刻度
        for (i in 0 until 13) {
            val a0 = Math.toRadians((135 + i * 22.5).toDouble())
            val r1 = rad * 1.04f
            val r2 = if (i % 3 == 0) rad * 1.16f else rad * 1.10f
            drawLine(
                Color.White.copy(if (i % 3 == 0) 0.42f else 0.20f),
                Offset(c.x + cos(a0.toFloat()) * r1, c.y + sin(a0.toFloat()) * r1),
                Offset(c.x + cos(a0.toFloat()) * r2, c.y + sin(a0.toFloat()) * r2),
                strokeWidth = if (i % 3 == 0) rad * .07f else rad * .035f,
                cap = StrokeCap.Round
            )
        }
        // 底轨
        drawArc(Color.White.copy(.10f), 135f, 270f, false, Offset(c.x - rad, c.y - rad), Size(rad * 2, rad * 2), style = Stroke(strokeW, cap = StrokeCap.Round))
        val progress = ptrProgress.value.coerceIn(0f, 1f)
        // 进度弧：蓝 → 青 → 琥珀渐变 + 外发光
        if (progress > 0.002f) {
            val startPt = Offset(c.x - rad, c.y + rad)
            val endPt = Offset(c.x + rad, c.y - rad)
            val sweep = 270f * progress
            drawArc(
                Color(0xFF4FC3F7).copy(alpha = .14f), 135f, sweep, false,
                Offset(c.x - rad, c.y - rad), Size(rad * 2, rad * 2),
                style = Stroke(strokeW * 2.1f, cap = StrokeCap.Round)
            )
            drawArc(
                Brush.linearGradient(listOf(Color(0xFF4FC3F7), Color(0xFF4DD0E1), Color(0xFFFFD166), Color(0xFFFFB74D)), startPt, endPt),
                135f, sweep, false,
                Offset(c.x - rad, c.y - rad), Size(rad * 2, rad * 2),
                style = Stroke(strokeW, cap = StrokeCap.Round)
            )
        }
        // 指针
        val a = Math.toRadians((135 + 270 * progress).toDouble())
        val pe = Offset(c.x + cos(a.toFloat()) * (rad * 0.78f), c.y + sin(a.toFloat()) * (rad * 0.78f))
        val pTail = Offset(c.x - cos(a.toFloat()) * (rad * 0.22f), c.y - sin(a.toFloat()) * (rad * 0.22f))
        drawLine(Color.White.copy(alpha = .20f), pTail, pe, strokeWidth = strokeW * .85f, cap = StrokeCap.Round)
        drawLine(Brush.linearGradient(listOf(Color.White, Color(0xFFB3E5FC)), pTail, pe), pTail, pe, strokeWidth = strokeW * .42f, cap = StrokeCap.Round)
        drawCircle(Color.White, rad * 0.15f, c)
        drawCircle(Color(0xFFFFC857).copy(alpha = .96f), rad * 0.085f, c)
        drawCircle(Color.White, rad * 0.038f, c)
    }
}

// ================= 空气质量卡 =================
@Composable
private fun AirQualityCardV3(
    aqi: AirQuality?,
    provider: String,
    unsupportedBySource: Boolean = false,
    requestFailed: Boolean = false,
) {
    WeatherSectionV3("空气质量", "AQI · PM2.5 · PM10 · SO₂", iconKind = "aqi") {
        if (aqi == null) {
            val status = when {
                unsupportedBySource -> "当前数据源未提供空气质量数据"
                requestFailed -> "空气质量接口请求失败，暂时无法验证 AQI"
                else -> "暂无可验证的 AQI 数据"
            }
            Text(status, color = Color.White.copy(.7f), modifier = Modifier.padding(14.dp))
            return@WeatherSectionV3
        }
        val accent = qualityColor(aqi.aqi)
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(106.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 9.dp.toPx()
                    val inset = stroke / 2f + 2.dp.toPx()
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    drawCircle(accent.copy(alpha = .10f), radius = size.minDimension * .36f)
                    drawArc(
                        Color.White.copy(.09f), -90f, 360f, false,
                        topLeft = Offset(inset, inset), size = arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Round)
                    )
                    val fraction = (aqi.aqi.coerceIn(0, 300) / 300f).coerceAtLeast(0.03f)
                    // 完整品质光环 + 低值也清晰可见的亮环
                    drawArc(
                        accent.copy(alpha = .22f), -90f, 360f, false,
                        topLeft = Offset(inset, inset), size = arcSize,
                        style = Stroke(stroke * 1.8f, cap = StrokeCap.Round)
                    )
                    drawArc(
                        Brush.sweepGradient(
                            listOf(accent.copy(alpha = .62f), accent.copy(alpha = .95f), Color.White.copy(alpha = .78f), accent.copy(alpha = .70f), accent.copy(alpha = .62f)),
                            center = center
                        ),
                        -90f, 360f, false,
                        topLeft = Offset(inset, inset), size = arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Round)
                    )
                    drawArc(
                        Color.White.copy(alpha = .82f), -90f, (360f * fraction).coerceAtLeast(10f), false,
                        topLeft = Offset(inset, inset), size = arcSize,
                        style = Stroke(stroke * .42f, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${aqi.aqi}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 32.sp)
                    Spacer(Modifier.height(4.dp))
                    Box(
                        Modifier.clip(RoundedCornerShape(50))
                            .background(accent.copy(alpha = .20f))
                            .border(1.dp, accent.copy(alpha = .42f), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(aqi.category, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(Modifier.fillMaxWidth().padding(start = 2.dp, end = 2.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("主要污染物", color = Color.White.copy(.52f), fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.weight(1f))
                    Text("μg/m³", color = Color.White.copy(.32f), fontSize = 8.5.sp)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PollutantV3("PM2.5", aqi.pm25, Color(0xFF6FD3FF), 150f, Modifier.weight(1f))
                    PollutantV3("PM10", aqi.pm10, Color(0xFF6FE0C0), 200f, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PollutantV3("SO₂", aqi.so2, Color(0xFFFFD166), 100f, Modifier.weight(1f))
                    PollutantV3("O₃", aqi.o3, Color(0xFFB8A1FF), 200f, Modifier.weight(1f))
                }
            }
        }
    }
}
@Composable
private fun PollutantV3(name: String, value: Double, accent: Color, maxValue: Float, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(13.dp)
    Column(
        modifier
            .clip(shape)
            .background(Color(0xFF0A2135).copy(alpha = .55f))
            .border(1.dp, accent.copy(alpha = .18f), shape)
            .padding(horizontal = 9.dp, vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(4.dp).clip(CircleShape).background(accent))
            Spacer(Modifier.width(4.dp))
            Text(name, color = Color.White.copy(.58f), fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${value.toInt()}", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, lineHeight = 17.sp, maxLines = 1)
            Spacer(Modifier.width(2.dp))
            Text("μg/m³", color = Color.White.copy(.36f), fontSize = 7.5.sp, modifier = Modifier.padding(bottom = 1.5.dp), maxLines = 1)
        }
        Spacer(Modifier.height(3.dp))
        MetricScaleBar(
            progress = (value / maxValue.toDouble()).toFloat().coerceIn(0f, 1f),
            accent = accent,
            modifier = Modifier.fillMaxWidth().height(3.dp),
            showMarker = false
        )
    }
}

// ================= 日出日落卡（真实太阳位置） =================
@Composable
private fun SunriseSunsetCardV3(
    sunrise: String,
    sunset: String,
    progress: Float,
    night: Boolean,
    astro: AstronomySnapshot?,
) {
    WeatherSectionV3("日出日落", if (astro != null) "今日光照 · 日月天象" else "今日光照", iconKind = "sunrise") {
        Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
            Canvas(Modifier.fillMaxWidth().height(86.dp)) {
                val w = size.width
                val h = size.height
                val cx = w / 2f
                val cy = h * 0.82f
                val radius = min(w * .43f, h * .68f)
                val arcTopLeft = Offset(cx - radius, cy - radius)
                val arcSize = Size(radius * 2f, radius * 2f)
                // 轨道底弧 + 全天渐变弧
                drawArc(
                    Color.White.copy(.10f), 180f, 180f, false, arcTopLeft, arcSize,
                    style = Stroke(8.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF64B5F6), Color(0xFFFFD166), Color(0xFFFF8A65)),
                        startX = cx - radius, endX = cx + radius
                    ),
                    180f, 180f, false, arcTopLeft, arcSize,
                    style = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                )
                // 地平线虚线
                val dash = 6.dp.toPx()
                var dx = 0f
                while (dx < w) {
                    drawLine(Color.White.copy(.15f), Offset(dx, cy), Offset(min(dx + dash, w), cy), strokeWidth = 1.dp.toPx())
                    dx += dash * 2f
                }
                // 太阳/月亮标记
                val angle = 180f * (1f - progress.coerceIn(0f, 1f))
                val rad = Math.toRadians(angle.toDouble())
                val sx = cx + cos(rad).toFloat() * radius
                val sy = cy - sin(rad).toFloat() * radius
                val sunColor = if (night) Color(0xFFCDEBFF) else Color(0xFFFFD166)
                val pos = Offset(sx, sy)
                drawCircle(
                    Brush.radialGradient(listOf(sunColor.copy(alpha = .48f), Color.Transparent), center = pos, radius = 19.dp.toPx()),
                    19.dp.toPx(), pos
                )
                drawCircle(sunColor.copy(alpha = .24f), 11.dp.toPx(), pos)
                drawCircle(sunColor, 6.5.dp.toPx(), pos)
                drawCircle(Color.White.copy(.88f), 2.4.dp.toPx(), pos)
                // 两端端点
                drawCircle(Color(0xFFFFD166).copy(.80f), 3.dp.toPx(), Offset(cx - radius, cy))
                drawCircle(Color(0xFFFF8A65).copy(.80f), 3.dp.toPx(), Offset(cx + radius, cy))
            }
            Spacer(Modifier.height(2.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SunriseTimeTile("日出", sunrise, Color(0xFFFFC857), Modifier.weight(1f))
                SunriseTimeTile("日落", sunset, Color(0xFFFF8A80), Modifier.weight(1f))
            }
            if (astro != null) {
                Spacer(Modifier.height(9.dp))
                Row(Modifier.fillMaxWidth()) {
                    Text("太阳方位 ${astro.sunAzimuth}° ${astro.sunDirection}", color = Color.White.copy(.72f), fontSize = 11.sp)
                    Spacer(Modifier.weight(1f))
                    Text("高度 ${"%.1f".format(astro.sunAltitude)}°", color = Color.White.copy(.62f), fontSize = 11.sp)
                }
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth()) {
                    Text("民用晨光 ${astro.civilDawn ?: "--"}", color = Color.White.copy(.55f), fontSize = 10.sp)
                    Spacer(Modifier.weight(1f))
                    Text("民用昏影 ${astro.civilDusk ?: "--"}", color = Color.White.copy(.55f), fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun SunriseTimeTile(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .clip(shape)
            .background(Color.White.copy(alpha = .055f))
            .border(1.dp, Color.White.copy(alpha = .08f), shape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(accent))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White.copy(.58f), fontSize = 10.sp)
        Spacer(Modifier.weight(1f))
        Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

// ================= 月相卡（本地真实月相计算） =================
// 已知朔望月基准：2000-01-06 18:14 UTC 为新月，平均朔望月 29.530588853 天
@Composable
private fun MoonPhaseCardV3(noAnim: Boolean, astro: AstronomySnapshot?) {
    WeatherSectionV3("月相", if (astro != null) "今晚月相 · 日月天象" else "今晚月相", iconKind = "moon") {
        val age = remember { moonAgeDays() }
        val phase = (age % 29.530588853).toFloat()
        val names = listOf("新月", "娥眉月", "上弦月", "盈凸月", "满月", "亏凸月", "下弦月", "残月")
        val name = astro?.moonPhaseName ?: names[((phase / 29.530588853f) * 8).toInt().coerceIn(0, 7)]
        val accent = metricAccent("moon")
        Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MoonDisc(phase, Modifier.size(88.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                    Spacer(Modifier.height(5.dp))
                    Box(
                        Modifier.clip(RoundedCornerShape(50))
                            .background(accent.copy(alpha = .18f))
                            .border(1.dp, accent.copy(alpha = .36f), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            if (astro != null) "照亮 ${astro.moonIlluminationPercent}%" + (if (astro.moonTrend.isNotBlank()) " · ${astro.moonTrend}" else "") else "月龄 ${phase.toInt()} 天 · 本地计算",
                            color = accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (astro != null) {
                        Spacer(Modifier.height(6.dp))
                        Text("月升 ${astro.moonrise ?: "--"} · 月落 ${astro.moonset ?: "--"}", color = Color.White.copy(.58f), fontSize = 10.sp)
                    }
                }
            }
            if (astro != null) {
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MoonStatTile("月升", astro.moonrise ?: "--", Modifier.weight(1f))
                    MoonStatTile("月落", astro.moonset ?: "--", Modifier.weight(1f))
                    MoonStatTile("高度", "${"%.1f".format(astro.moonAltitude)}°", Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "方位 ${astro.moonAzimuth}° ${astro.moonDirection} · 月龄 ${phase.toInt()} 天 · 本地计算",
                    color = Color.White.copy(.60f), fontSize = 10.sp
                )
                if (astro.upcomingPhases.isNotEmpty()) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        "后续月相：" + astro.upcomingPhases.joinToString(" · ") { "${it.name} ${it.time}" },
                        color = Color.White.copy(.52f), fontSize = 10.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "按当前城市与时间本地计算，月相与日月方位仅作天文参考。",
                    color = Color.White.copy(.42f), fontSize = 9.sp
                )
            }
        }
    }
}

@Composable
private fun MoonStatTile(label: String, value: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(13.dp)
    Column(
        modifier
            .clip(shape)
            .background(Color.White.copy(alpha = .055f))
            .border(1.dp, Color.White.copy(alpha = .075f), shape)
            .padding(horizontal = 9.dp, vertical = 7.dp)
    ) {
        Text(label, color = Color.White.copy(.46f), fontSize = 9.sp, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
    }
}
private fun moonAgeDays(): Double {
    val now = System.currentTimeMillis()
    val base = java.util.Calendar.getInstance().apply {
        set(2000, java.util.Calendar.JANUARY, 6, 18, 14, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis
    val days = (now - base) / 86400000.0
    return days % 29.530588853
}
@Composable
private fun MoonDisc(phase: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val r = size.minDimension * 0.32f
        val c = Offset(size.width / 2f, size.height / 2f)
        // 月晕
        drawCircle(
            Brush.radialGradient(listOf(Color(0xFF9FB6FF).copy(alpha = .34f), Color.Transparent), center = c, radius = r * 1.55f),
            r * 1.55f, c
        )
        // 暗面
        drawCircle(
            Brush.radialGradient(
                listOf(Color(0xFF34506F), Color(0xFF172D45)),
                center = Offset(c.x - r * .25f, c.y - r * .25f), radius = r * 1.5f
            ),
            r, c
        )
        drawCircle(Color.White.copy(.16f), r, c, style = Stroke(1.dp.toPx()))
        // 真实明暗边界：外弧 + 椭圆晨昏线
        val lit = (0.5f * (1f - cos((2.0 * PI * phase / 29.530588853).toFloat()))).coerceIn(0f, 1f)
        val waxing = phase < 14.765f
        val litPath = Path()
        val outerRect = androidx.compose.ui.geometry.Rect(c.x - r, c.y - r, c.x + r, c.y + r)
        litPath.moveTo(c.x, c.y - r)
        if (waxing) litPath.arcTo(outerRect, -90f, 180f, false)
        else litPath.arcTo(outerRect, -90f, -180f, false)
        val rx = r * kotlin.math.abs(2f * lit - 1f)
        val termRect = androidx.compose.ui.geometry.Rect(c.x - rx, c.y - r, c.x + rx, c.y + r)
        if (waxing) {
            if (lit <= .5f) litPath.arcTo(termRect, 90f, -180f, false)
            else litPath.arcTo(termRect, 90f, 180f, false)
        } else {
            if (lit <= .5f) litPath.arcTo(termRect, 90f, 180f, false)
            else litPath.arcTo(termRect, 90f, -180f, false)
        }
        litPath.close()
        if (lit > 0.008f) {
            drawPath(
                litPath,
                Brush.radialGradient(
                    listOf(Color.White, Color(0xFFF0F5FF), Color(0xFFC3D6F3)),
                    center = Offset(c.x - r * .20f, c.y - r * .24f), radius = r * 1.35f
                )
            )
        }
        // 月面环形山（仅在亮面较宽时显示）
        if (lit > .35f) {
            val side = if (waxing) 1f else -1f
            drawCircle(Color(0xFF6F89AA).copy(.18f), r * .13f, Offset(c.x + side * r * .26f, c.y - r * .18f))
            drawCircle(Color(0xFF6F89AA).copy(.12f), r * .08f, Offset(c.x + side * r * .08f, c.y + r * .26f))
            drawCircle(Color(0xFF6F89AA).copy(.10f), r * .06f, Offset(c.x + side * r * .34f, c.y + r * .16f))
        }
        // 暗面外缘细亮边
        drawArc(
            color = Color.White.copy(.28f),
            startAngle = if (waxing) -70f else 110f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(c.x - r, c.y - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(1.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

// ================= 生活指数线性图标（与指标卡同一套 24 网格 / 圆头描边语言） =================
@Composable
private fun LifeIconV3(name: String, modifier: Modifier = Modifier) {
    val tint = lifeAccent(name)
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val ox = (size.width - 24f * u) / 2f
        val oy = (size.height - 24f * u) / 2f
        fun o(x: Float, y: Float) = Offset(ox + x * u, oy + y * u)
        fun ln(x1: Float, y1: Float, x2: Float, y2: Float, w: Float = 2.0f, a: Float = 1f) =
            drawLine(tint.copy(alpha = a), o(x1, y1), o(x2, y2), strokeWidth = w * u, cap = StrokeCap.Round)
        fun ring(cx: Float, cy: Float, r: Float, w: Float = 2.0f) =
            drawCircle(tint, r * u, o(cx, cy), style = Stroke(w * u))
        fun dot(cx: Float, cy: Float, r: Float, a: Float = 1f) = drawCircle(tint.copy(alpha = a), r * u, o(cx, cy))
        fun stroke(path: Path, w: Float = 2.0f, a: Float = 1f) =
            drawPath(path, tint.copy(alpha = a), style = Stroke(w * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        fun arc(cx: Float, cy: Float, r: Float, start: Float, sweep: Float, w: Float = 2.0f) =
            drawArc(tint, start, sweep, false, o(cx - r, cy - r), Size(r * 2 * u, r * 2 * u), style = Stroke(w * u, cap = StrokeCap.Round))

        when {
            name.contains("穿衣") -> {
                // 短袖 T 恤轮廓 + 弧形领口
                val shirt = Path().apply {
                    moveTo(o(9.0f, 4.2f).x, o(9.0f, 4.2f).y)
                    lineTo(o(4.6f, 6.0f).x, o(4.6f, 6.0f).y)
                    lineTo(o(2.6f, 10.0f).x, o(2.6f, 10.0f).y)
                    lineTo(o(5.9f, 11.8f).x, o(5.9f, 11.8f).y)
                    lineTo(o(7.4f, 9.4f).x, o(7.4f, 9.4f).y)
                    lineTo(o(7.4f, 20.2f).x, o(7.4f, 20.2f).y)
                    lineTo(o(16.6f, 20.2f).x, o(16.6f, 20.2f).y)
                    lineTo(o(16.6f, 9.4f).x, o(16.6f, 9.4f).y)
                    lineTo(o(18.1f, 11.8f).x, o(18.1f, 11.8f).y)
                    lineTo(o(21.4f, 10.0f).x, o(21.4f, 10.0f).y)
                    lineTo(o(19.4f, 6.0f).x, o(19.4f, 6.0f).y)
                    lineTo(o(15.0f, 4.2f).x, o(15.0f, 4.2f).y)
                    cubicTo(o(14.2f, 6.6f).x, o(14.2f, 6.6f).y, o(9.8f, 6.6f).x, o(9.8f, 6.6f).y, o(9.0f, 4.2f).x, o(9.0f, 4.2f).y)
                    close()
                }
                stroke(shirt, w = 2.0f)
            }
            name.contains("防晒") || name.contains("紫外") -> {
                // 伞面半圆 + 三瓣波浪边 + 伞柄弯钩
                arc(12f, 11.2f, 8.2f, 180f, 180f, w = 2.05f)
                listOf(6.533f, 12f, 17.467f).forEach { cx -> arc(cx, 11.2f, 2.733f, 0f, 180f, w = 1.9f) }
                ln(12f, 11.2f, 12f, 19.2f, w = 2.0f)
                arc(10.4f, 19.2f, 1.6f, 0f, 180f, w = 2.0f)
            }
            name.contains("旅游") -> {
                // 两座山峰 + 太阳圆环
                val mountain = Path().apply {
                    moveTo(o(2.6f, 19.0f).x, o(2.6f, 19.0f).y)
                    lineTo(o(9.0f, 8.6f).x, o(9.0f, 8.6f).y)
                    lineTo(o(13.4f, 15.4f).x, o(13.4f, 15.4f).y)
                    lineTo(o(16.2f, 11.4f).x, o(16.2f, 11.4f).y)
                    lineTo(o(21.4f, 19.0f).x, o(21.4f, 19.0f).y)
                    close()
                }
                stroke(mountain, w = 2.0f)
                ring(17.0f, 5.6f, 2.2f, w = 1.95f)
            }
            name.contains("运动") -> {
                // 跑步者：圆头 + 前倾躯干 + 摆臂 + 跨步双腿
                ring(15.2f, 4.6f, 2.2f, w = 2.0f)
                ln(13.6f, 8.2f, 10.6f, 13.2f, w = 2.1f)
                val frontArm = Path().apply {
                    moveTo(o(13.2f, 9.4f).x, o(13.2f, 9.4f).y)
                    lineTo(o(16.6f, 11.4f).x, o(16.6f, 11.4f).y)
                    lineTo(o(18.6f, 9.2f).x, o(18.6f, 9.2f).y)
                }
                stroke(frontArm, w = 1.95f)
                val backArm = Path().apply {
                    moveTo(o(12.2f, 9.2f).x, o(12.2f, 9.2f).y)
                    lineTo(o(8.6f, 8.4f).x, o(8.6f, 8.4f).y)
                    lineTo(o(6.2f, 10.6f).x, o(6.2f, 10.6f).y)
                }
                stroke(backArm, w = 1.95f)
                val frontLeg = Path().apply {
                    moveTo(o(10.6f, 13.2f).x, o(10.6f, 13.2f).y)
                    lineTo(o(14.2f, 16.2f).x, o(14.2f, 16.2f).y)
                    lineTo(o(13.2f, 20.4f).x, o(13.2f, 20.4f).y)
                }
                stroke(frontLeg, w = 2.05f)
                val backLeg = Path().apply {
                    moveTo(o(10.6f, 13.2f).x, o(10.6f, 13.2f).y)
                    lineTo(o(7.4f, 16.4f).x, o(7.4f, 16.4f).y)
                    lineTo(o(4.0f, 17.4f).x, o(4.0f, 17.4f).y)
                }
                stroke(backLeg, w = 2.05f)
            }
            name.contains("钓鱼") -> {
                // 鱼身轮廓 + 尾鳍 + 鱼眼
                val fish = Path().apply {
                    moveTo(o(2.8f, 12.0f).x, o(2.8f, 12.0f).y)
                    cubicTo(o(5.8f, 7.4f).x, o(5.8f, 7.4f).y, o(13.0f, 7.2f).x, o(13.0f, 7.2f).y, o(16.6f, 12.0f).x, o(16.6f, 12.0f).y)
                    cubicTo(o(13.0f, 16.8f).x, o(13.0f, 16.8f).y, o(5.8f, 16.6f).x, o(5.8f, 16.6f).y, o(2.8f, 12.0f).x, o(2.8f, 12.0f).y)
                    close()
                }
                stroke(fish, w = 2.0f)
                val tail = Path().apply {
                    moveTo(o(16.6f, 12.0f).x, o(16.6f, 12.0f).y)
                    lineTo(o(21.4f, 8.4f).x, o(21.4f, 8.4f).y)
                    lineTo(o(21.4f, 15.6f).x, o(21.4f, 15.6f).y)
                    close()
                }
                stroke(tail, w = 2.0f)
                dot(7.0f, 11.2f, .95f)
            }
            name.contains("洗车") -> {
                // 正面小车：圆角车身 + 车顶 + 双车灯 + 中网 + 顶部水珠
                drawRoundRect(
                    tint, o(3.0f, 8.8f), Size(18.0f * u, 8.6f * u),
                    androidx.compose.ui.geometry.CornerRadius(2.8f * u, 2.8f * u),
                    style = Stroke(2.0f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                val roof = Path().apply {
                    moveTo(o(6.4f, 8.8f).x, o(6.4f, 8.8f).y)
                    lineTo(o(8.3f, 5.2f).x, o(8.3f, 5.2f).y)
                    lineTo(o(15.7f, 5.2f).x, o(15.7f, 5.2f).y)
                    lineTo(o(17.6f, 8.8f).x, o(17.6f, 8.8f).y)
                }
                stroke(roof, w = 2.0f)
                dot(6.9f, 13.1f, 1.05f)
                dot(17.1f, 13.1f, 1.05f)
                ln(10.2f, 13.2f, 13.8f, 13.2f, w = 1.9f, a = .85f)
                dot(3.6f, 3.8f, .85f, .72f)
                dot(20.4f, 4.2f, .8f, .72f)
            }
            name.contains("过敏") -> {
                // 喷嚏脸：圆脸 + 点眼 + 张嘴 + 右侧飞沫
                ring(10.6f, 12.4f, 8.0f, w = 2.0f)
                dot(7.9f, 10.6f, 1.05f)
                dot(13.3f, 10.6f, 1.05f)
                drawOval(tint, o(9.4f, 14.0f), Size(2.4f * u, 3.1f * u), style = Stroke(1.9f * u))
                dot(20.4f, 7.2f, .9f)
                dot(21.6f, 11.0f, .75f)
                dot(20.8f, 14.4f, .8f)
            }
            name.contains("感冒") -> {
                // 温度计单轮廓 + 水银 + 右上十字
                val thermo = Path().apply {
                    moveTo(o(9.7f, 14.7f).x, o(9.7f, 14.7f).y)
                    lineTo(o(9.7f, 5.1f).x, o(9.7f, 5.1f).y)
                    arcTo(androidx.compose.ui.geometry.Rect(o(9.7f, 2.8f), o(14.3f, 7.4f)), 180f, 180f, false)
                    lineTo(o(14.3f, 14.7f).x, o(14.3f, 14.7f).y)
                    arcTo(androidx.compose.ui.geometry.Rect(o(8.6f, 13.8f), o(15.4f, 20.6f)), -47.4f, 274.8f, false)
                    close()
                }
                stroke(thermo, w = 2.0f)
                ln(12f, 8.8f, 12f, 17.0f, w = 1.95f)
                dot(12f, 17.2f, 1.3f)
                ln(17.6f, 5.4f, 21.0f, 5.4f, w = 1.9f)
                ln(19.3f, 3.7f, 19.3f, 7.1f, w = 1.9f)
            }
            name.contains("舒适") -> {
                // 微笑圆脸：圆环 + 点眼 + 上扬嘴角弧
                ring(12f, 12f, 8.8f, w = 2.0f)
                dot(8.6f, 10.2f, 1.1f)
                dot(15.4f, 10.2f, 1.1f)
                arc(12f, 12.4f, 4.4f, 25f, 130f, w = 2.05f)
            }
            else -> {
                // 兜底：四角星芒
                val sx = 12f; val sy = 12f; val sr = 8.6f
                val star = Path().apply {
                    moveTo(o(sx, sy - sr).x, o(sx, sy - sr).y)
                    cubicTo(o(sx + sr * .16f, sy - sr * .22f).x, o(sx + sr * .16f, sy - sr * .22f).y, o(sx + sr * .22f, sy - sr * .16f).x, o(sx + sr * .22f, sy - sr * .16f).y, o(sx + sr, sy).x, o(sx + sr, sy).y)
                    cubicTo(o(sx + sr * .22f, sy + sr * .16f).x, o(sx + sr * .22f, sy + sr * .16f).y, o(sx + sr * .16f, sy + sr * .22f).x, o(sx + sr * .16f, sy + sr * .22f).y, o(sx, sy + sr).x, o(sx, sy + sr).y)
                    cubicTo(o(sx - sr * .16f, sy + sr * .22f).x, o(sx - sr * .16f, sy + sr * .22f).y, o(sx - sr * .22f, sy + sr * .16f).x, o(sx - sr * .22f, sy + sr * .16f).y, o(sx - sr, sy).x, o(sx - sr, sy).y)
                    cubicTo(o(sx - sr * .22f, sy - sr * .16f).x, o(sx - sr * .22f, sy - sr * .16f).y, o(sx - sr * .16f, sy - sr * .22f).x, o(sx - sr * .16f, sy - sr * .22f).y, o(sx, sy - sr).x, o(sx, sy - sr).y)
                    close()
                }
                drawPath(star, tint)
            }
        }
    }
}

// ================= 生活指数卡 =================
private fun lifeAccent(name: String): Color = when {
    name.contains("防晒") || name.contains("紫外") -> Color(0xFFFFC857)
    name.contains("穿衣") -> Color(0xFF62C8FF)
    name.contains("洗车") -> Color(0xFF5AD8E0)
    name.contains("舒适") -> Color(0xFF6FE0A8)
    name.contains("感冒") || name.contains("过敏") -> Color(0xFFFF8A80)
    name.contains("运动") -> Color(0xFFFFA26B)
    name.contains("旅游") -> Color(0xFF64D6A8)
    name.contains("钓鱼") -> Color(0xFF7FB8FF)
    else -> Color(0xFF86D7FF)
}

@Composable
private fun LifeIndexGridV3(
    items: List<LifeIndex>,
    unsupportedBySource: Boolean = false,
    requestFailed: Boolean = false,
) {
    val subtitle = when {
        items.isNotEmpty() -> "服务商返回的生活建议"
        unsupportedBySource -> "当前数据源未提供生活指数"
        requestFailed -> "生活指数接口请求失败"
        else -> "暂无可验证的生活指数"
    }
    WeatherSectionV3("生活指数", subtitle, iconKind = "life") {
        if (items.isEmpty()) {
            val message = when {
                unsupportedBySource -> "当前数据源没有生活指数接口，不会借用其他来源或填充默认建议。"
                requestFailed -> "生活指数请求未成功；恢复连接后可重新加载。"
                else -> "暂无可验证的生活指数数据，不显示默认的“适宜”建议。"
            }
            Text(message, color = Color.White.copy(.68f), fontSize = 11.sp, modifier = Modifier.padding(14.dp))
        } else Column(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items.take(8).chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (row.size == 1) {
                        LifeIndexTileV3(row.first(), Modifier.fillMaxWidth(), wide = true)
                    } else {
                        row.forEach { index -> LifeIndexTileV3(index, Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun LifeIndexTileV3(item: LifeIndex, modifier: Modifier = Modifier, wide: Boolean = false) {
    val accent = lifeAccent(item.name)
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier
            .clip(shape)
            .background(Color.White.copy(alpha = .055f))
            .border(1.dp, Color.White.copy(alpha = .08f), shape)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AccentHaloBadge(accent, 36.dp) {
            LifeIconV3(item.name, Modifier.size(26.dp))
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(item.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(1.dp))
            Text(item.category.ifBlank { "—" }, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (wide) {
            val trailing = if (item.description.isNotBlank() && item.description != item.category) item.description else "生活建议"
            Spacer(Modifier.width(8.dp))
            Text(trailing, color = Color.White.copy(.46f), fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End)
        }
    }
}

// ================= 预警卡（红色强调，置顶） =================
@Composable
private fun WarningGlyphV3(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val ox = (size.width - 24f * u) / 2f
        val oy = (size.height - 24f * u) / 2f
        fun o(x: Float, y: Float) = Offset(ox + x * u, oy + y * u)
        val triangle = Path().apply {
            moveTo(o(12f, 3.4f).x, o(12f, 3.4f).y)
            lineTo(o(21.2f, 19.4f).x, o(21.2f, 19.4f).y)
            lineTo(o(2.8f, 19.4f).x, o(2.8f, 19.4f).y)
            close()
        }
        drawPath(triangle, tint, style = Stroke(2.1f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(tint, o(12f, 9.4f), o(12f, 14.4f), strokeWidth = 2.2f * u, cap = StrokeCap.Round)
        drawCircle(tint, 1.15f * u, o(12f, 16.9f))
    }
}

@Composable
private fun AlertCardV3(alert: WeatherAlert) {
    val accent = when {
        alert.level.contains("红") -> Color(0xFFFF5C5C)
        alert.level.contains("橙") -> Color(0xFFFF9F43)
        alert.level.contains("黄") -> Color(0xFFFFD54F)
        else -> Color(0xFF6FC3FF)
    }
    val shape = RoundedCornerShape(22.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .drawBehind {
                drawRect(Color(0xFF10293F))
                drawRect(
                    Brush.horizontalGradient(
                        listOf(accent.copy(alpha = .30f), Color(0xFF102A40).copy(alpha = .88f), Color(0xFF0B2033).copy(alpha = .92f))
                    )
                )
                drawRect(
                    Brush.linearGradient(listOf(Color.White.copy(alpha = .38f), Color.Transparent)),
                    size = Size(size.width * .5f, 1.5f)
                )
            }
            .border(1.dp, accent.copy(alpha = .45f), shape)
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.Top) {
            AccentHaloBadge(accent, 36.dp) {
                WarningGlyphV3(accent, Modifier.size(28.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "天气预警" + if (alert.type.isNotBlank()) " · ${alert.type}" else "",
                        color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                        modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(accent.copy(alpha = .22f))
                            .border(1.dp, accent.copy(alpha = .45f), RoundedCornerShape(50))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(alert.level.ifBlank { "提示" }, color = accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (alert.title.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(alert.title, color = Color.White.copy(.62f), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(4.dp))
                Text(alert.content, color = Color.White.copy(.86f), fontSize = 12.sp, lineHeight = 17.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

// ================= 收藏城市快速切换 =================

/** 收藏城市 chips 行：当前城市高亮不可点；点收藏城市即切换；× 移除；＋ 收藏当前城市。 */
@Composable
private fun SavedCityChips(
    current: CityInfo,
    saved: List<SavedCities.Saved>,
    onSelect: (CityInfo) -> Unit,
    onRemove: (String) -> Unit,
    onAddCurrent: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CityChip(label = current.name.ifBlank { "当前位置" }, selected = true, onClick = null, onRemove = null)
        saved.filter { it.name != current.name }.forEach { s ->
            CityChip(
                label = s.name,
                selected = false,
                onClick = { onSelect(s.toCityInfo()) },
                onRemove = { onRemove(s.name) },
            )
        }
        CityChip(label = "＋ 收藏", selected = false, onClick = onAddCurrent, onRemove = null)
    }
}

@Composable
private fun CityChip(
    label: String,
    selected: Boolean,
    onClick: (() -> Unit)?,
    onRemove: (() -> Unit)?,
) {
    val container = if (selected) Color(0xFF9BD8FF).copy(alpha = 0.20f) else Color.White.copy(alpha = 0.07f)
    val edge = if (selected) Color(0xFF9BD8FF).copy(alpha = 0.52f) else Color.White.copy(alpha = 0.12f)
    Card(
        shape = RoundedCornerShape(50),
        colors = CardDefaults.cardColors(containerColor = container),
        border = BorderStroke(1.dp, edge),
        modifier = Modifier
            .height(44.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Row(
            Modifier.padding(start = 13.dp, end = if (onRemove != null) 0.dp else 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.80f),
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (onRemove != null) {
                Box(
                    Modifier.size(44.dp).clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Close,
                        "移除收藏",
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
