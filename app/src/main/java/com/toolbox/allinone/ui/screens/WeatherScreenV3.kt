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
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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


// ================= 指标卡精致图标（体感/湿度/能见度/气压/风/UV/AQI） =================
@Composable
private fun MetricGlyphV3(kind: String, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val c = center
        when (kind) {
            "feels" -> {
                // 温度计：玻璃管渐变 + 红色水银柱 + 高光
                val tube = Color(0xFFFF7043)
                // 玻璃管外壁（半透明）
                drawRoundRect(Color.White.copy(alpha = .30f), Offset(w * .40f, h * .10f), Size(w * .20f, h * .60f), androidx.compose.ui.geometry.CornerRadius(w * .10f, w * .10f), style = Stroke(w * .04f))
                // 水银柱（红橙渐变）
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color(0xFFFFAB91), Color(0xFFFF5722))),
                    Offset(w * .44f, h * .32f), Size(w * .12f, h * .42f),
                    androidx.compose.ui.geometry.CornerRadius(w * .06f, w * .06f)
                )
                // 圆头（渐变 + 高光）
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFCCBC), Color(0xFFFF7043))), w * .18f, Offset(w * .50f, h * .72f))
                drawCircle(Color.White.copy(alpha = .55f), w * .05f, Offset(w * .44f, h * .68f))
                // 玻璃管高光（左侧竖白线）
                drawLine(Color.White.copy(alpha = .35f), Offset(w * .42f, h * .16f), Offset(w * .42f, h * .60f), strokeWidth = w * .025f, cap = StrokeCap.Round)
            }
            "humidity" -> {
                // 水滴：渐变蓝 + 高光 + 底部反光
                val drop = Path().apply {
                    moveTo(w * .50f, h * .08f)
                    cubicTo(w * .84f, h * .46f, w * .76f, h * .88f, w * .50f, h * .88f)
                    cubicTo(w * .24f, h * .88f, w * .16f, h * .46f, w * .50f, h * .08f)
                    close()
                }
                drawPath(drop, Brush.verticalGradient(listOf(Color(0xFFB3E5FC), Color(0xFF0288D1))))
                // 高光
                drawCircle(Color.White.copy(alpha = .6f), w * .10f, Offset(w * .38f, h * .34f))
                // 底部反光弧
                drawArc(Color.White.copy(alpha = .28f), 20f, 140f, false, Offset(w * .30f, h * .62f), Size(w * .44f, w * .44f), style = Stroke(w * .03f, cap = StrokeCap.Round))
            }
            "visibility" -> {
                // 眼睛：椭圆 + 渐变虹膜 + 瞳孔高光 + 上睫毛
                // 上睫毛（两道）
                drawLine(Color.White.copy(alpha = .8f), Offset(w * .22f, h * .18f), Offset(w * .34f, h * .28f), strokeWidth = w * .05f, cap = StrokeCap.Round)
                drawLine(Color.White.copy(alpha = .8f), Offset(w * .78f, h * .18f), Offset(w * .66f, h * .28f), strokeWidth = w * .05f, cap = StrokeCap.Round)
                // 眼白（椭圆描边）
                drawOval(Color.White.copy(alpha = .92f), Offset(w * .06f, h * .30f), Size(w * .88f, h * .42f), style = Stroke(w * .05f))
                // 虹膜（径向渐变）
                drawOval(Brush.radialGradient(listOf(Color(0xFF81D4FA), Color(0xFF0277BD))), Offset(w * .18f, h * .36f), Size(w * .64f, h * .32f))
                // 瞳孔
                drawCircle(Color(0xFF0D2538), w * .13f, Offset(w * .50f, h * .51f))
                // 瞳孔高光（两点）
                drawCircle(Color.White.copy(alpha = .9f), w * .045f, Offset(w * .56f, h * .44f))
                drawCircle(Color.White.copy(alpha = .5f), w * .028f, Offset(w * .44f, h * .58f))
            }
            "pressure" -> {
                // 气压表：渐变刻度弧 + 发光指针 + 中心圆
                // 底弧（暗）
                drawArc(Color.White.copy(.20f), 135f, 270f, false, Offset(w * .14f, h * .16f), Size(w * .72f, w * .72f), style = Stroke(w * .09f, cap = StrokeCap.Round))
                // 量程弧（蓝青渐变）
                drawArc(
                    Brush.sweepGradient(listOf(Color(0xFF4FC3F7), Color(0xFF29B6F6), Color(0xFF0288D1))),
                    135f, 200f, false, Offset(w * .14f, h * .16f), Size(w * .72f, w * .72f),
                    style = Stroke(w * .09f, cap = StrokeCap.Round)
                )
                // 指针（渐变 + 发光）
                drawLine(Brush.linearGradient(listOf(Color.White, Color(0xFFFFB74D))), Offset(w * .50f, h * .58f), Offset(w * .72f, h * .36f), strokeWidth = w * .08f, cap = StrokeCap.Round)
                drawLine(Color(0xFFFFB74D).copy(alpha = .3f), Offset(w * .50f, h * .58f), Offset(w * .72f, h * .36f), strokeWidth = w * .16f, cap = StrokeCap.Round)
                // 中心圆（渐变 + 高光）
                drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFFB3D9F2))), w * .09f, Offset(w * .50f, h * .58f))
                drawCircle(Color.White.copy(alpha = .7f), w * .03f, Offset(w * .47f, h * .55f))
            }
            "wind" -> {
                // 风：三道渐变弧线 + 尾点
                val wind = Color(0xFF81C784)
                drawArc(Brush.linearGradient(listOf(Color(0xFFA5D6A7), Color(0xFF66BB6A))), 200f, 120f, false, Offset(w * .10f, h * .20f), Size(w * .80f, h * .70f), style = Stroke(w * .08f, cap = StrokeCap.Round))
                drawArc(Color(0xFF81C784).copy(alpha = .8f), 190f, 90f, false, Offset(w * .22f, h * .34f), Size(w * .56f, h * .46f), style = Stroke(w * .07f, cap = StrokeCap.Round))
                // 弧线端点圆点（精致收尾）
                drawCircle(Color(0xFF66BB6A), w * .055f, Offset(w * .88f, h * .28f))
                drawCircle(Color.White.copy(alpha = .6f), w * .025f, Offset(w * .86f, h * .26f))
            }
            "uv" -> {
                // 紫外线：渐变太阳 + 三道光 + 光晕
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF176), Color(0xFFFFB300), Color(0xFFF57C00))), w * .20f, Offset(w * .50f, h * .50f))
                // 光晕
                drawCircle(Color(0xFFFFB300).copy(alpha = .22f), w * .30f, Offset(w * .50f, h * .50f), style = Stroke(w * .03f))
                // 高光
                drawCircle(Color.White.copy(alpha = .6f), w * .06f, Offset(w * .44f, h * .44f))
                for (i in 0 until 4) {
                    val a = (Math.PI * (0.5 + i * 0.25)).toFloat()
                    drawLine(
                        Brush.linearGradient(listOf(Color(0xFFFFCA28), Color(0xFFFF9800))),
                        Offset(w * .50f + cos(a) * w * .30f, h * .50f + sin(a) * w * .30f),
                        Offset(w * .50f + cos(a) * w * .44f, h * .50f + sin(a) * w * .44f),
                        strokeWidth = w * .06f, cap = StrokeCap.Round
                    )
                }
            }
            "aqi" -> {
                // 空气质量：渐变圆环 + 中心圆点 + 光泽
                val ring = Color(0xFF9C27B0)
                // 底环
                drawArc(Color.White.copy(.18f), -90f, 360f, false, Offset(w * .10f, h * .10f), Size(w * .80f, w * .80f), style = Stroke(w * .07f, cap = StrokeCap.Round))
                // 紫粉渐变主环
                drawArc(
                    Brush.sweepGradient(listOf(Color(0xFFCE93D8), Color(0xFFAB47BC), Color(0xFF7B1FA2))),
                    -90f, 360f, false, Offset(w * .10f, h * .10f), Size(w * .80f, w * .80f),
                    style = Stroke(w * .07f, cap = StrokeCap.Round)
                )
                // 中心圆（渐变 + 高光）
                drawCircle(Brush.radialGradient(listOf(Color(0xFFCE93D8), Color(0xFF7B1FA2))), w * .13f, c)
                drawCircle(Color.White.copy(.6f), w * .045f, Offset(c.x - w * .04f, c.y - w * .04f))
            }
            else -> drawCircle(Color.White.copy(.8f), w * .20f, c)
        }
    }
}

// ================= 手绘精致天气图标（多彩渐变，替代 Material 单色图标） =================
@Composable
private fun WeatherGlyphV3(kind: String, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val c = center
        when (kind) {
            "sunny" -> {
                // 三层光晕：外圈淡金 → 中圈暖橙（纵深层次）
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFD166).copy(alpha = .32f), Color.Transparent)), w * .62f, c)
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFB300).copy(alpha = .22f), Color.Transparent)), w * .50f, c)
                // 16 道光芒（长短交替，圆头渐变）
                for (i in 0 until 16) {
                    val a = i * (Math.PI / 8.0).toFloat()
                    val long = i % 3 == 0
                    val r1 = w * .32f
                    val r2 = w * (if (long) .54f else .46f)
                    val grad = Brush.linearGradient(
                        listOf(Color(0xFFFFF8DC), Color(0xFFFFB300), Color(0xFFFF9800)),
                        start = Offset(c.x + cos(a) * r1, c.y + sin(a) * r1),
                        end = Offset(c.x + cos(a) * r2, c.y + sin(a) * r2)
                    )
                    drawLine(grad, Offset(c.x + cos(a) * r1, c.y + sin(a) * r1), Offset(c.x + cos(a) * r2, c.y + sin(a) * r2), strokeWidth = w * (if (long) .055f else .034f), cap = StrokeCap.Round)
                }
                // 太阳本体：亮白核心 → 金黄 → 橙边（四层径向渐变）
                drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFFFFF3B0), Color(0xFFFFC94D), Color(0xFFFF9800))), w * .32f, c)
                // 右上主高光（弧形擦过）
                drawArc(Color.White.copy(alpha = .65f), 205f, 110f, false, Offset(c.x - w * .15f, c.y - w * .15f), Size(w * .30f, w * .30f), style = Stroke(w * .035f, cap = StrokeCap.Round))
                // 内圈光晕描边
                drawCircle(Color(0xFFFFF3B0).copy(alpha = .5f), w * .32f, c, style = Stroke(w * .03f))
            }
            "cloudy" -> {
                // 立体云：亮部（上缘受光）+ 灰底 + 阴影 + 双高光
                val baseY = h * .32f
                val r = w * .15f
                // 底部投影（略下沉，立体感）
                drawCircle(Color(0xFF2E4A63).copy(alpha = .25f), r * .95f, Offset(w * .22f, baseY + r * .36f))
                drawCircle(Color(0xFF2E4A63).copy(alpha = .25f), r * 1.2f, Offset(w * .36f, baseY + r * .36f))
                drawCircle(Color(0xFF2E4A63).copy(alpha = .22f), r * 1.05f, Offset(w * .48f, baseY + r * .36f))
                drawRoundRect(Color(0xFF2E4A63).copy(alpha = .20f), Offset(w * .10f, baseY + r * .32f), Size(w * .52f, r * .5f), androidx.compose.ui.geometry.CornerRadius(w * .06f, w * .06f))
                // 云体下层（灰蓝调，背光部）
                val lower = Color(0xFFC7D6E4)
                val upper = Color(0xFFF4F9FE)
                drawCircle(lower, r * .95f, Offset(w * .13f, baseY + r * .24f))
                drawCircle(lower, r * 1.3f, Offset(w * .27f, baseY + r * .10f))
                drawCircle(lower, r * 1.1f, Offset(w * .42f, baseY + r * .16f))
                drawCircle(lower, r * .80f, Offset(w * .52f, baseY + r * .24f))
                drawRoundRect(lower, Offset(w * .08f, baseY + r * .26f), Size(w * .50f, r * .72f), androidx.compose.ui.geometry.CornerRadius(w * .07f, w * .07f))
                // 云体上层（受光部，亮白渐变）——只画上半圆，形成受光立体
                drawCircle(upper, r * .88f, Offset(w * .13f, baseY + r * .16f))
                drawCircle(upper, r * 1.24f, Offset(w * .27f, baseY + r * .02f))
                drawCircle(upper, r * 1.04f, Offset(w * .42f, baseY + r * .08f))
                drawCircle(upper, r * .72f, Offset(w * .52f, baseY + r * .16f))
                drawRoundRect(upper, Offset(w * .08f, baseY + r * .18f), Size(w * .50f, r * .34f), androidx.compose.ui.geometry.CornerRadius(w * .06f, w * .06f))
                // 左上强高光（受光最强处）
                drawCircle(Color.White.copy(alpha = .95f), r * .30f, Offset(w * .20f, baseY - r * .12f))
                // 弧线高光（像被斜光擦过）
                drawArc(Color.White.copy(alpha = .80f), 170f, 110f, false, Offset(w * .15f, baseY - r * .42f), Size(w * .40f, w * .40f), style = Stroke(w * .028f, cap = StrokeCap.Round))
            }
            "moon" -> {
                val mc = Offset(w * .52f, h * .40f)
                // 外圈月晕（柔和光）
                drawCircle(Brush.radialGradient(listOf(Color(0xFFD6E8F7).copy(alpha = .22f), Color.Transparent)), w * .55f, mc)
                // 月亮本体：亮银 → 米白
                drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFFF0F4F8), Color(0xFFC9D8E7))), w * .26f, mc)
                // 缺口用深蓝偏移圆遮罩（弦月）
                drawCircle(Color(0xFF0B1B30), w * .24f, Offset(mc.x + w * .105f, mc.y - h * .01f))
                // 月面环形山（暗纹）
                drawCircle(Color(0xFFB7C6D5).copy(alpha = .28f), w * .045f, Offset(mc.x - w * .09f, mc.y - h * .06f))
                drawCircle(Color(0xFFB7C6D5).copy(alpha = .20f), w * .030f, Offset(mc.x - w * .01f, mc.y + h * .09f))
                drawCircle(Color(0xFFB7C6D5).copy(alpha = .15f), w * .022f, Offset(mc.x - w * .12f, mc.y + h * .03f))
                // 月亮边缘光晕描边
                drawCircle(Color(0xFFEFFFFF).copy(alpha = .30f), w * .48f, mc, style = Stroke(w * .012f))
                // 星光点缀
                drawCircle(Color.White.copy(alpha = .8f), w * .018f, Offset(w * .14f, h * .16f))
                drawCircle(Color.White.copy(alpha = .6f), w * .014f, Offset(w * .82f, h * .14f))
                drawCircle(Color.White.copy(alpha = .5f), w * .012f, Offset(w * .88f, h * .48f))
                drawCircle(Color.White.copy(alpha = .45f), w * .010f, Offset(w * .10f, h * .58f))
            }
            "partly_cloudy" -> {
                // 太阳（左上）+ 强光晕 + 受光立体云（压住太阳右下）
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFD166).copy(alpha = .35f), Color.Transparent)), w * .38f, Offset(w * .32f, h * .30f))
                drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFFFFF3C4), Color(0xFFFFD166))), w * .17f, Offset(w * .34f, h * .32f))
                drawCircle(Color(0xFFFFE082).copy(alpha = .9f), w * .17f, Offset(w * .34f, h * .32f), style = Stroke(w * .03f))
                // 太阳光芒（4 道短光）
                for (i in 0 until 4) {
                    val a = (Math.PI * (0.25 + i * 0.5)).toFloat()
                    drawLine(
                        Brush.linearGradient(listOf(Color(0xFFFFF3C4), Color(0xFFFFB300))),
                        Offset(w * .34f + cos(a) * w * .24f, h * .32f + sin(a) * w * .24f),
                        Offset(w * .34f + cos(a) * w * .34f, h * .32f + sin(a) * w * .34f),
                        strokeWidth = w * .035f, cap = StrokeCap.Round
                    )
                }
                // 受光云：上层亮白 + 下层灰蓝
                val cloudBody = Color(0xFFF2F6FA)
                val cloudShade = Color(0xFFC3D0DC)
                drawCircle(cloudShade, w * .09f, Offset(w * .22f, h * .58f))
                drawCircle(cloudShade, w * .13f, Offset(w * .35f, h * .54f))
                drawCircle(cloudShade, w * .10f, Offset(w * .48f, h * .58f))
                drawRoundRect(cloudShade, Offset(w * .12f, h * .55f), Size(w * .42f, w * .10f), androidx.compose.ui.geometry.CornerRadius(w * .05f, w * .05f))
                drawCircle(Color.White, w * .08f, Offset(w * .24f, h * .52f))
                drawCircle(Color.White, w * .115f, Offset(w * .36f, h * .49f))
                drawCircle(Color.White, w * .085f, Offset(w * .47f, h * .53f))
                // 云上缘高光
                drawArc(Color.White.copy(alpha = .9f), 180f, 100f, false, Offset(w * .18f, h * .40f), Size(w * .42f, w * .42f), style = Stroke(w * .025f, cap = StrokeCap.Round))
            }
            "rain" -> {
                // 深灰蓝雨云（立体）
                drawWeatherCloud(Offset(0f, h * .06f), body = Color(0xFFA9BDCE), rim = Color(0xFF5D7386), wg = w)
                val cloudBottom = h * .06f + w * .36f
                for (i in 0 until 5) {
                    val dx = w * (.12f + i * .17f)
                    val dy = cloudBottom + h * .04f + (i % 2) * h * .05f
                    // 蓝色渐变水滴（圆头 + 尖尾 + 高光）
                    val dp = Path().apply {
                        moveTo(dx, dy)
                        cubicTo(dx + w * .075f, dy + h * .10f, dx + w * .048f, dy + h * .18f, dx, dy + h * .20f)
                        cubicTo(dx - w * .048f, dy + h * .18f, dx - w * .075f, dy + h * .10f, dx, dy)
                        close()
                    }
                    drawPath(dp, Brush.verticalGradient(listOf(Color(0xFF64B5F6), Color(0xFF1E88E5))))
                    // 水滴单点高光
                    drawCircle(Color.White.copy(alpha = .65f), w * .018f, Offset(dx - w * .016f, dy + h * .045f))
                }
                // 两条细雨丝（动态感）
                drawLine(Color(0xFF90CAF9).copy(alpha = .5f), Offset(w * .22f, cloudBottom - h * .06f), Offset(w * .16f, cloudBottom + h * .05f), strokeWidth = w * .012f, cap = StrokeCap.Round)
                drawLine(Color(0xFF90CAF9).copy(alpha = .4f), Offset(w * .78f, cloudBottom - h * .04f), Offset(w * .73f, cloudBottom + h * .06f), strokeWidth = w * .010f, cap = StrokeCap.Round)
            }
            "snow" -> {
                drawWeatherCloud(Offset(0f, h * .04f), body = Color(0xFFD6E3EE), rim = Color(0xFF8FA6BA), wg = w)
                // 雪花：中心光晕 + 六角分支 + 分叉（精致）
                val flake = Color.White.copy(alpha = .98f)
                for (i in 0 until 5) {
                    val dx = w * (.14f + i * .19f)
                    val dy = h * (.60f + (i % 2) * .11f)
                    // 中心光晕
                    drawCircle(Color.White.copy(alpha = .30f), w * .055f, Offset(dx, dy))
                    drawCircle(flake, w * .032f, Offset(dx, dy))
                    for (k in 0 until 6) {
                        val a = k * (Math.PI / 3.0).toFloat()
                        val r2 = w * .095f
                        // 主干带渐变（从中心亮到尖端淡）
                        drawLine(
                            Brush.linearGradient(listOf(Color.White, Color(0xFFDFF1FF))),
                            Offset(dx + cos(a) * w * .032f, dy + sin(a) * w * .032f),
                            Offset(dx + cos(a) * r2, dy + sin(a) * r2),
                            strokeWidth = w * .022f, cap = StrokeCap.Round
                        )
                        // 分支（双重）
                        drawLine(flake.copy(alpha = .75f), Offset(dx + cos(a) * r2 * .72f, dy + sin(a) * r2 * .72f), Offset(dx + cos(a + .18f) * r2 * 1.08f, dy + sin(a + .18f) * r2 * 1.08f), strokeWidth = w * .015f, cap = StrokeCap.Round)
                        drawLine(flake.copy(alpha = .55f), Offset(dx + cos(a) * r2 * .72f, dy + sin(a) * r2 * .72f), Offset(dx + cos(a - .18f) * r2 * 1.08f, dy + sin(a - .18f) * r2 * 1.08f), strokeWidth = w * .012f, cap = StrokeCap.Round)
                    }
                }
            }
            "storm" -> {
                drawWeatherCloud(Offset(0f, h * .04f), body = Color(0xFF5D6E80), rim = Color(0xFF2E3E4E), wg = w)
                // 闪电：发光外描边 + 渐变主体 + 尖端高光
                val bolt = Color(0xFFFFE082)
                val bx = w * .52f
                val by = h * .46f
                val lp = Path().apply {
                    moveTo(bx, by)
                    lineTo(bx - w * .17f, by + h * .22f)
                    lineTo(bx - w * .06f, by + h * .22f)
                    lineTo(bx - w * .13f, by + h * .42f)
                    lineTo(bx + w * .15f, by + h * .16f)
                    lineTo(bx + w * .04f, by + h * .16f)
                    lineTo(bx + w * .13f, by)
                    close()
                }
                // 外层辉光（大范围柔和）
                drawPath(lp, Color(0xFFFFE082).copy(alpha = .18f), style = Stroke(w * .12f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                // 中发光描边
                drawPath(lp, Color(0xFFFFE082).copy(alpha = .50f), style = Stroke(w * .07f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                // 渐变主体（亮白 → 金黄）
                drawPath(lp, Brush.linearGradient(listOf(Color(0xFFFFF8E1), Color(0xFFFFD54F), Color(0xFFFFB300)), start = Offset(bx, by), end = Offset(bx, by + h * .42f)))
            }
            "fog" -> {
                drawWeatherCloud(Offset(0f, h * .10f), body = Color(0xFFC7D5E0), rim = Color(0xFF7E95A8), wg = w)
                // 雾带：渐变线条（左淡→中浓→右淡）+ 粗细变化
                for (i in 0 until 3) {
                    val ly = h * (.58f + i * .15f)
                    val thick = w * (.042f + i * .008f)
                    drawLine(
                        Brush.horizontalGradient(listOf(Color.White.copy(alpha = .30f), Color.White.copy(alpha = .85f), Color.White.copy(alpha = .30f))),
                        Offset(w * .04f, ly),
                        Offset(w * .96f, ly),
                        strokeWidth = thick, cap = StrokeCap.Round
                    )
                }
                // 额外一条高光雾带
                drawLine(
                    Brush.horizontalGradient(listOf(Color.White.copy(alpha = .25f), Color.White.copy(alpha = .95f), Color.White.copy(alpha = .25f))),
                    Offset(w * .06f, h * .46f),
                    Offset(w * .94f, h * .46f),
                    strokeWidth = w * .05f, cap = StrokeCap.Round
                )
            }
            else -> drawWeatherCloud(Offset(0f, h * .10f), body = Color(0xFFEAEFF5), rim = Color(0xFFB9C7D4), wg = w)
        }
    }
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
            lerpColor(Color(0xFF365B74), Color(0xFF27465A), progress),
            Color(0xFF5A7B8D),
            Color(0xFF7894A3)
        )
        else -> listOf(
            lerpColor(Color(0xFF2E6FA8), Color(0xFF1A5280), progress),
            Color(0xFF5E9DC0),
            Color(0xFF8FBED2)
        )
    }
}

// ============ 背景天气动效层 ============
private enum class BackdropKind { SUNNY, CLOUDY, RAIN, SNOW, STORM, NIGHT }
private fun backdropKind(icon: Int, condition: String, night: Boolean): BackdropKind {
    if (night && !condition.contains("雨") && !condition.contains("雪") && !condition.contains("雷")) return BackdropKind.NIGHT
    val text = condition.lowercase()
    return when {
        text.contains("雷") -> BackdropKind.STORM
        text.contains("雪") || text.contains("冰") || text.contains("霰") -> BackdropKind.SNOW
        text.contains("雨") -> BackdropKind.RAIN
        text.contains("云") || text.contains("阴") || text.contains("雾") -> BackdropKind.CLOUDY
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
        val value by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(24000, easing = LinearEasing)), label = "phase")
        value
    }
    val flashAnim = if (transition == null) 0f else {
        val value by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(5200, easing = FastOutSlowInEasing)), label = "flash")
        value
    }
    val phase = phaseAnim
    val flash = flashAnim
    val nowMs = remember { System.currentTimeMillis() }
    val moonPhase = remember(nowMs / 86_400_000L) { calculateMoonPhase(nowMs) }

    Canvas(Modifier.fillMaxSize()) {
        when (kind) {
            BackdropKind.SUNNY -> {
                // 太阳本体 + 环形光晕 + 受光云层，形成更接近天气 App 的“天空景深”。
                drawSunScene(
                    center = Offset(size.width * 0.80f, size.height * 0.15f),
                    radius = size.width * 0.075f,
                    intensity = 0.95f,
                    phase = phase,
                )
                drawMovingCloudLayers(phase, size.width, size.height, light = true)
                drawGodRays(size.width * 0.73f, size.height * 0.02f, size.width * 0.10f, 0.06f)
            }
            BackdropKind.CLOUDY -> {
                // 多层风向不同的云带，速度分层，模拟“云图”而不是单个卡通云。
                drawMovingCloudLayers(phase, size.width, size.height, light = false)
                drawSunScene(
                    center = Offset(size.width * 0.76f, size.height * 0.16f),
                    radius = size.width * 0.055f,
                    intensity = 0.38f,
                    phase = phase,
                )
                drawGodRays(size.width * 0.32f, size.height * 0.02f, size.width * 0.10f, 0.035f)
            }
            BackdropKind.RAIN -> {
                drawRainCloudLayers(phase)
                for (i in 0 until 52) {
                    val len = 14f + prand(i) * 26f
                    val speed = 1.8f + prand(i + 100) * 1.45f
                    val x = ((phase * speed + prand(i + 200)) % 1.3f - 0.15f) * size.width
                    val y = ((phase * speed + prand(i + 300)) % 1.25f - 0.12f) * size.height
                    val slant = 0.18f
                    drawLine(
                        Color(0xFFE8F7FF).copy(alpha = 0.12f + prand(i + 400) * 0.16f),
                        Offset(x, y), Offset(x - len * slant, y + len),
                        strokeWidth = 1.4f + prand(i + 500) * 0.8f,
                        cap = StrokeCap.Round
                    )
                    val splashY = size.height * (0.78f + prand(i + 600) * 0.18f)
                    if (y > size.height * 0.70f) {
                        drawArc(
                            Color.White.copy(alpha = 0.08f),
                            185f, 170f, false,
                            Offset(x - 6f, splashY - 3f),
                            Size(12f, 5f),
                            style = Stroke(1.2f)
                        )
                    }
                }
                drawAdvancedCloud(size.width * 0.50f, size.height * 0.05f, size.width * 0.72f, Color(0xFF879DB0).copy(alpha = 0.20f), sunlit = false)
                drawAdvancedCloud(size.width * 0.26f, size.height * 0.16f, size.width * 0.48f, Color(0xFF7F95A8).copy(alpha = 0.13f), sunlit = false)
            }
            BackdropKind.SNOW -> {
                drawAdvancedCloud(size.width * 0.50f, size.height * 0.04f, size.width * 0.76f, Color(0xFFB8CBD8).copy(alpha = 0.15f), sunlit = false)
                for (i in 0 until 36) {
                    val speed = 0.45f + prand(i) * 0.55f
                    val x = ((phase * speed * 0.55f + prand(i + 200)) % 1.25f - 0.12f) * size.width
                    val y = ((phase * speed + prand(i + 300)) % 1.25f - 0.12f) * size.height
                    val sway = sin((phase * 6.28318f + prand(i + 500) * 6.28318f)) * (4f + prand(i + 800) * 6f)
                    val radius = 1.8f + prand(i + 600) * 2.4f
                    drawCircle(Color.White.copy(alpha = 0.45f + prand(i + 400) * 0.40f), radius, Offset(x + sway, y))
                }
            }
            BackdropKind.STORM -> {
                drawRainCloudLayers(phase, storm = true)
                for (i in 0 until 56) {
                    val len = 18f + prand(i) * 24f
                    val speed = 2.2f + prand(i + 100) * 1.55f
                    val x = ((phase * speed + prand(i + 200)) % 1.3f - 0.15f) * size.width
                    val y = ((phase * speed + prand(i + 300)) % 1.2f - 0.10f) * size.height
                    drawLine(Color.White.copy(alpha = 0.10f + prand(i + 400) * 0.16f), Offset(x, y), Offset(x - len * 0.24f, y + len), 1.8f, cap = StrokeCap.Round)
                }
                val f = flash
                if (f > 0.86f) {
                    val alpha = ((f - 0.86f) / 0.14f).coerceIn(0f, 1f)
                    val lx = size.width * (0.28f + prand(7) * 0.44f)
                    val bolt = Path().apply {
                        moveTo(lx, size.height * 0.08f)
                        lineTo(lx - 18f, size.height * 0.27f)
                        lineTo(lx + 4f, size.height * 0.25f)
                        lineTo(lx - 7f, size.height * 0.48f)
                        lineTo(lx + 26f, size.height * 0.22f)
                        lineTo(lx + 6f, size.height * 0.24f)
                        lineTo(lx + 18f, size.height * 0.08f)
                        close()
                    }
                    drawPath(bolt, Color(0xFFFFE082).copy(alpha = alpha * 0.35f))
                    drawPath(bolt, Color(0xFFFFE082).copy(alpha = alpha))
                }
            }
            BackdropKind.NIGHT -> {
                // 星点、月相、月面坑纹 + 低速云层，夜间画面不再只是“深色背景”。
                drawStarField(phase, size.width, size.height)
                drawMoonScene(Offset(size.width * 0.78f, size.height * 0.17f), size.width * 0.065f, moonPhase)
                for (i in 0 until 6) {
                    val speed = 0.035f + prand(i) * 0.065f
                    val x = ((phase * speed + prand(i + 20)) % 1.5f - 0.25f) * size.width
                    val y = size.height * (0.07f + prand(i + 40) * 0.62f)
                    val w = size.width * (0.28f + prand(i + 60) * 0.24f)
                    drawAdvancedCloud(x, y, w, Color(0xFF172B40).copy(alpha = 0.12f + prand(i + 80) * 0.09f), sunlit = false)
                }
                drawAdvancedCloud(size.width * 0.25f, size.height * 0.72f, size.width * 0.55f, Color(0xFF0E1E30).copy(alpha = 0.18f), sunlit = false)
                drawAdvancedCloud(size.width * 0.85f, size.height * 0.80f, size.width * 0.48f, Color(0xFF0E1E30).copy(alpha = 0.14f), sunlit = false)
            }
        }
    }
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
fun WeatherScreenV3() {
    WeatherScreenV3Content()
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterialApi::class)
@Composable
private fun WeatherScreenV3Content() {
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
    // 【P1-6】缓存读取异步化：保持 data 可变（后续刷新赋值），用 LaunchedEffect 在 IO 加载缓存
    var data by remember { mutableStateOf(WeatherData(city = initialCity)) }
    var showingCachedWeather by remember { mutableStateOf(false) }
    var cachedWeatherAt by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        val cached = WeatherCache.loadAsync(context)
        if (cached != null) {
            data = cached
            showingCachedWeather = cached.current.isValid
            cachedWeatherAt = WeatherCache.cacheTime(context)
        }
    }
    var city by remember { mutableStateOf(initialCity) }
    // 【功能】收藏城市列表 + 温度单位偏好的一次性恢复
    var savedCities by remember { mutableStateOf(SavedCities.list(context)) }
    LaunchedEffect(Unit) { WeatherUnits.init(context) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var citySheet by remember { mutableStateOf(false) }
    var settingsSheet by remember { mutableStateOf(false) }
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
    val effectiveSunrise = if (data.current.sunrise.isNotBlank() && data.current.sunrise != "06:00") data.current.sunrise
        else (daily0?.sunrise ?: data.current.sunrise)
    val effectiveSunset = if (data.current.sunset.isNotBlank() && data.current.sunset != "18:00") data.current.sunset
        else (daily0?.sunset ?: data.current.sunset)
    val now = Calendar.getInstance()
    val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
    val sunProgress = remember(effectiveSunrise, effectiveSunset) {
        val rise = parseHm(effectiveSunrise)
        val set = parseHm(effectiveSunset)
        if (set > rise) ((nowMin - rise).toFloat() / (set - rise)).coerceIn(0f, 1f) else 0.5f
    }
    val night = isNightByIcon(data.current.icon) || isNightCondition(data.current.condition) || nowMin < parseHm(effectiveSunrise) || nowMin > parseHm(effectiveSunset)
    val sky = skyGradient(sunProgress, night, data.current.condition)
    val listState = rememberLazyListState()
    // 仅在用户向上滚动到列表末尾时触发刷新；不启用顶部下拉刷新手势。
    LaunchedEffect(listState) {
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
            .safeDrawingPadding()
    ) {
        WeatherBackdropV3(
            kind = if (data.current.isValid) backdropKind(data.current.icon, data.current.condition, night) else BackdropKind.CLOUDY,
            noAnim = noAnim || !data.current.isValid,
        )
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
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    EnvMetricCardV3("体感", WeatherUnits.temp(data.current.feelsLike), feelText(data.current.feelsLike - data.current.temp), "feels", Modifier.weight(1f))
                    EnvMetricCardV3("湿度", "${data.current.humidity}%", humidityText(data.current.humidity), "humidity", Modifier.weight(1f))
                }
            }
            if (data.current.isValid) item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    WindCardV3(data.current, Modifier.weight(1f))
                    PressureCardV3(data.current.pressure, Modifier.weight(1f))
                }
            }
            if (data.current.isValid) item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    EnvMetricCardV3("能见度", "${data.current.visibility.coerceAtLeast(0.0).let { String.format(Locale.getDefault(), "%.1f", it) }} km", "视野", "visibility", Modifier.weight(1f))
                    UvCardV3(effectiveUv, Modifier.weight(1f))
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
                SunriseSunsetCardV3(effectiveSunrise, effectiveSunset, sunProgress, night)
            }
            item {
                MoonPhaseCardV3(noAnim)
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
                val providerId = prefs.getString("provider", "auto") ?: "auto"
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
        // 顶部渐隐遮罩：滚动时内容从顶部淡出（不拦截触摸）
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
                .pointerInput(Unit) {}
        )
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
    onSettings: () -> Unit,
    locating: Boolean
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        // 顶部城市行（透明，无卡片）
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onCity) { Icon(Icons.Default.LocationOn, "城市", tint = Color.White) }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        city.name.ifBlank { "当前位置" },
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.2.sp
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Default.KeyboardArrowDown, null, tint = Color.White.copy(.72f), modifier = Modifier.size(17.dp))
                }
                Text(
                    if (city.isLocation) listOf(city.district, city.town).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "已定位到当前区域" }
                    else "县 / 区 / 乡镇 · 本地天气",
                    color = Color.White.copy(.72f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(enabled = !locating, onClick = onLocate) { Icon(Icons.Default.MyLocation, "精确定位", tint = Color.White) }
            // 【功能】温度单位一键切换 °C/°F（本地换算，数据层保持摄氏度不动）
            IconButton(onClick = { WeatherUnits.toggle(context) }) {
                Text(
                    "°${WeatherUnits.unitMark()}",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            IconButton(onClick = onSettings) { Icon(Icons.Default.MoreVert, "更多", tint = Color.White) }
        }
        Spacer(Modifier.height(14.dp))
        // 主天气图标（精致手绘）+ 太阳光晕（随天气状态）
        Box(Modifier.fillMaxWidth().height(96.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(160.dp)) {
                val glowColor = when {
                    !current.isValid -> Color(0xFF8A98AD)
                    current.condition.contains("雨") -> Color(0xFF5FA8C9)
                    current.condition.contains("雪") -> Color(0xFFA9D3E6)
                    night -> Color(0xFF6B8FBF)
                    else -> Color(0xFFFFD166)
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(glowColor.copy(alpha = 0.40f), Color.Transparent),
                        center = center,
                        radius = size.width / 2
                    ),
                    radius = size.width / 2
                )
            }
            // 主天气 emoji 图标（系统彩色 emoji）
            Text(
                if (current.isValid) weatherEmoji(weatherIconKey(current.icon)) else "…",
                fontSize = 76.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        // 主温度（单位切换/温度变化时数字淡入淡出过渡）
        Crossfade(targetState = if (current.isValid) WeatherUnits.value(current.temp) else "--", label = "heroTemp") { tempValue ->
            Text(
                if (current.isValid) "$tempValue°" else "--°",
                color = Color.White,
                fontSize = 96.sp,
                lineHeight = 96.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-3).sp
            )
        }
        Text(
            if (current.isValid) current.condition.ifBlank { "天气待同步" } else "暂无有效实况",
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.5.sp
        )
        Text(
            if (current.isValid) "体感 ${WeatherUnits.value(current.feelsLike)}° · 最高 ${WeatherUnits.value(daily0?.tempMax ?: current.temp)}° · 最低 ${WeatherUnits.value(daily0?.tempMin ?: current.temp)}°"
            else "天气服务恢复后会自动显示实时温度",
            color = Color.White.copy(.82f),
            fontSize = 12.sp,
            letterSpacing = 0.2.sp
        )
        Spacer(Modifier.height(12.dp))
        // 今日温度区间条
        if (current.isValid) TemperatureRangeBar(
            min = daily0?.tempMin ?: current.temp - 5,
            max = daily0?.tempMax ?: current.temp + 5,
            now = current.temp,
            modifier = Modifier.fillMaxWidth(0.62f).height(4.dp)
        )
        Spacer(Modifier.height(10.dp))
        // 加载指示
        if (loading) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                QfLoadingPulse(Modifier.size(10.dp))
                LinearProgressIndicator(Modifier.width(90.dp), color = Color.White.copy(.8f), trackColor = Color.White.copy(.15f))
            }
        }
    }
}

// 今日温度区间条：低温蓝 → 高温橙，当前温度圆点
@Composable
private fun TemperatureRangeBar(min: Int, max: Int, now: Int, modifier: Modifier = Modifier) {
    val span = (max - min).coerceAtLeast(1)
    val pos = ((now - min).toFloat() / span).coerceIn(0f, 1f)
    Canvas(modifier = modifier) {
        val h = size.height
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(Color(0xFF7EC8FF), Color(0xFFFFB55C))),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2, h / 2)
        )
        val cx = size.width * pos
        drawCircle(Color.White, radius = h * 1.7f, center = Offset(cx, h / 2))
        drawCircle(Color(0xFF1E5C86), radius = h * 0.9f, center = Offset(cx, h / 2))
    }
}

// ================= 实时提示卡（玻璃） =================
@Composable
private fun WeatherTipGlassCard(tip: String, loading: Boolean, onRefresh: () -> Unit) {
    GlassWeatherCardV3 {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (tip.contains("雨")) Icons.Default.WaterDrop else Icons.Default.WbSunny, null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(tip, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("本地天气 · ${if (loading) "更新中" else "数据正常"}", color = Color.White.copy(.56f), fontSize = 9.sp)
            }
            TextButton(enabled = !loading, onClick = onRefresh) { Text("刷新", color = Color.White) }
        }
    }
}

@Composable
private fun GlassWeatherCardV3(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth()) {
        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White.copy(.10f)),
            border = BorderStroke(1.dp, Color.White.copy(.14f))
        ) {
            // 上边缘亮边（玻璃立体感来自亮边，不用投影）
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.18f)))
            Box(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) { content() }
        }
    }
}

// ================= 24 小时趋势卡 =================
@Composable
private fun HourlyTrendCardV3(items: List<HourlyForecast>, currentTemp: Int, noAnim: Boolean) {
    WeatherSectionV3("24 小时预报", "温度 · 降水 · 风力") {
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
        BoxWithConstraints(Modifier.fillMaxWidth()) {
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
                                Text(if (index == 0) "现在" else "${item.hour}:00", color = Color.White.copy(.8f), fontSize = 10.sp)
                                Text(weatherEmoji(weatherIconKey(item.icon)), fontSize = 16.sp)
                                Text(WeatherUnits.temp(item.temp), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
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
                    drawLine(
                        Color(0xFFFFB74D).copy(alpha = 0.55f),
                        Offset(size.width / 2f, 2f),
                        Offset(size.width / 2f, size.height - 2f),
                        strokeWidth = 1.5f,
                        cap = StrokeCap.Round
                    )
                }
                // 温度气泡（指针顶端）
                Surface(
                    color = Color(0xFFFFB74D),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.padding(top = 6.dp).shadow(4.dp, RoundedCornerShape(10.dp))
                ) {
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            WeatherUnits.temp(pointerItem.temp),
                            color = Color(0xFF1B1B1B),
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1
                        )
                        Text(
                            if (idx == 0) "现在" else "${pointerItem.hour}:00",
                            color = Color(0xFF1B1B1B).copy(alpha = 0.75f),
                            fontSize = 9.sp,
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
            // 温度刻度（最左）
            val tLabel = (maxT - span * g / 2f).toInt()
            drawText(
                textMeasurer,
                "$tLabel°",
                topLeft = Offset(0f, gy - 7f),
                style = TextStyle(color = Color.White.copy(alpha = 0.42f), fontSize = 9.sp),
                size = Size(size.width.coerceAtLeast(1f), 18f),
                maxLines = 1,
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
        drawText(
            textMeasurer,
            "当前 ${WeatherUnits.value(currentTemp)}°",
            topLeft = Offset((size.width - 64f).coerceAtLeast(0f), (curY - 15f).coerceAtLeast(0f)),
            style = TextStyle(color = Color(0xFFFFD180).copy(alpha = 0.9f), fontSize = 9.sp),
            size = Size(64f, 14f),
            maxLines = 1,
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
            val maxLabelX = (maxP.x + 6f).coerceIn(0f, (size.width - 30f).coerceAtLeast(0f))
            drawText(
                textMeasurer,
                "${WeatherUnits.value(items[maxIdx].temp)}°",
                topLeft = Offset(maxLabelX, maxP.y - 18f),
                style = TextStyle(color = Color(0xFFFFD180), fontSize = 10.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                size = Size(30f, 16f),
                maxLines = 1,
            )
            val minLabelX = (minP.x + 6f).coerceIn(0f, (size.width - 30f).coerceAtLeast(0f))
            drawText(
                textMeasurer,
                "${WeatherUnits.value(items[minIdx].temp)}°",
                topLeft = Offset(minLabelX, minP.y + 4f),
                style = TextStyle(color = Color(0xFF7EC8FF), fontSize = 10.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                size = Size(30f, 16f),
                maxLines = 1,
            )
        }
        // 7. 底部时间刻度（0/6/12/18 小时）
        val marks = listOf(0, 6, 12, 18)
        marks.forEach { h ->
            if (items.size <= 1) return@forEach
            val idx = (h * (items.size - 1) / 24f).toInt().coerceIn(0, items.lastIndex)
            val mx = pts[idx].x.coerceIn(0f, size.width)
            drawLine(Color.White.copy(alpha = 0.10f), Offset(mx, topPad + chartH + 3f), Offset(mx, topPad + chartH + 7f), strokeWidth = 1.5f)
            drawText(
                textMeasurer,
                "${items[idx].hour}:00",
                topLeft = Offset((mx - 16f).coerceIn(0f, (size.width - 40f).coerceAtLeast(0f)), topPad + chartH + 9f),
                style = TextStyle(color = Color.White.copy(alpha = 0.42f), fontSize = 9.sp),
                size = Size(40f, 14f),
                maxLines = 1,
            )
        }
    }
}

// ================= 未来 7 天卡 =================
@Composable
private fun DailyForecastCardV3(days: List<DailyForecast>, expanded: Boolean, onExpand: () -> Unit, noAnim: Boolean) {
    WeatherSectionV3("未来天气", if (expanded) "已展开 15 天" else "未来 7 天") {
        Column {
            days.forEachIndexed { index, day ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.width(58.dp)) {
                        Text(day.weekDay.ifBlank { if (index == 0) "今天" else "第${index + 1}天" }, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        Text(day.date.takeLast(5), color = Color.White.copy(.5f), fontSize = 9.sp)
                    }
                    Text(weatherEmoji(weatherIconKey(day.iconDay)), fontSize = 22.sp, modifier = Modifier.width(44.dp), textAlign = TextAlign.Center)
                    Text(day.conditionDay.ifBlank { "天气" }, color = Color.White.copy(.82f), fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    // 温度区间条
                    val tMin = day.tempMin
                    val tMax = day.tempMax
                    val allMin = (days.minOfOrNull { it.tempMin } ?: tMin).coerceAtMost(tMin)
                    val allMax = (days.maxOfOrNull { it.tempMax } ?: tMax).coerceAtLeast(tMax)
                    val spanAll = (allMax - allMin).coerceAtLeast(1)
                    Box(Modifier.width(64.dp).height(6.dp)) {
                        Canvas(Modifier.fillMaxSize()) {
                            val x1 = ((tMin - allMin).toFloat() / spanAll).coerceIn(0f, 1f) * size.width
                            val x2 = ((tMax - allMin).toFloat() / spanAll).coerceIn(0f, 1f) * size.width
                            drawRoundRect(
                                brush = Brush.horizontalGradient(listOf(Color(0xFF7EC8FF), Color(0xFFFFB55C))),
                                topLeft = Offset(x1, 0f),
                                size = Size((x2 - x1).coerceAtLeast(2f), size.height),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2, size.height / 2)
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("${WeatherUnits.value(day.tempMin)}° / ${WeatherUnits.value(day.tempMax)}°", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Spacer(Modifier.width(8.dp))
                    Text("${day.pop}%", color = if (day.pop >= 40) Color(0xFF64B5F6) else Color.White.copy(.55f), fontSize = 10.sp, modifier = Modifier.width(30.dp), textAlign = TextAlign.End)
                }
                if (index < days.lastIndex) HorizontalDivider(color = Color.White.copy(.08f))
            }
            TextButton(onClick = onExpand, modifier = Modifier.fillMaxWidth()) { Text(if (expanded) "收起" else "查看更多天气") }
        }
    }
}

// ================= 通用分区卡（玻璃） =================
@Composable
private fun WeatherSectionV3(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    iconKind: String? = null,
    content: @Composable () -> Unit
) {
    Box(modifier.fillMaxWidth()) {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0E2537).copy(.66f)),
            border = BorderStroke(1.dp, Color.White.copy(.12f))
        ) {
            Column {
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.14f)))
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (iconKind != null) {
                        Box(
                            Modifier.size(26.dp).clip(RoundedCornerShape(9.dp)).background(Color.White.copy(.10f)),
                            contentAlignment = Alignment.Center
                        ) {
                            MetricGlyphV3(iconKind, Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(subtitle, color = Color.White.copy(.52f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                content()
            }
        }
    }
}

// ================= 环境指标卡（轻量单层，体感/湿度/能见度） =================
@Composable
private fun EnvMetricCardV3(title: String, value: String, subtitle: String, iconKind: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth()) {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0E2537).copy(0.62f)),
            border = BorderStroke(1.dp, Color.White.copy(.12f))
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // 图标小圆底
                    Box(
                        Modifier.size(26.dp).clip(RoundedCornerShape(9.dp)).background(Color.White.copy(.10f)),
                        contentAlignment = Alignment.Center
                    ) {
                        MetricGlyphV3(iconKind, Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(title, color = Color.White.copy(.62f), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.height(10.dp))
                Text(value, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
                Text(subtitle, color = Color.White.copy(.52f), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
@Composable
private fun WindCardV3(current: CurrentWeather, modifier: Modifier = Modifier) {
    WeatherSectionV3("风向风力", current.windScale.ifBlank { "3级" }, modifier, iconKind = "wind") {
        Box(Modifier.fillMaxWidth().height(132.dp), contentAlignment = Alignment.Center) {
            // 风向角度动画：沿最短路径平滑旋转（避免 350°→10° 逆转一整圈）
            val targetDeg = windDirToDeg(current.windDir)
            val arrowAngle = remember { Animatable(windDirToDeg(current.windDir)) }
            LaunchedEffect(targetDeg) {
                var t = targetDeg
                val cur = arrowAngle.value
                var delta = (t - cur) % 360f
                if (delta > 180f) delta -= 360f
                if (delta < -180f) delta += 360f
                t = cur + delta
                arrowAngle.animateTo(
                    t,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
                )
            }
            val textMeasurer = rememberTextMeasurer()
            Canvas(Modifier.size(96.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val rOuter = size.minDimension * 0.44f
                // 1. 外圈主环（柔和白）
                drawCircle(Color.White.copy(.16f), rOuter, Offset(cx, cy), style = Stroke(1.5f))
                // 2. 内圈刻度环（8 向放射短线）
                for (i in 0 until 8) {
                    val a0 = Math.toRadians((i * 45 - 90).toDouble())
                    val r1 = if (i % 2 == 0) rOuter * 0.78f else rOuter * 0.86f
                    val r2 = rOuter * 0.92f
                    drawLine(
                        Color.White.copy(if (i % 2 == 0) 0.38f else 0.22f),
                        Offset(cx + cos(a0.toFloat()) * r1, cy + sin(a0.toFloat()) * r1),
                        Offset(cx + cos(a0.toFloat()) * r2, cy + sin(a0.toFloat()) * r2),
                        strokeWidth = if (i % 2 == 0) 2.5f else 1.5f,
                        cap = StrokeCap.Round
                    )
                }
                // 3. 方向文字：北/东/南/西（沿刻度环外侧，北向橙色高亮，其余淡白）
                // Canvas 角度 0°=右(东) 90°=下(南) 180°=左(西) 270°=上(北)，直接转弧度不再减 90
                val dirs = listOf("北" to 270f, "东" to 0f, "南" to 90f, "西" to 180f)
                dirs.forEach { (label, angleDeg) ->
                    val a = Math.toRadians(angleDeg.toDouble())
                    val lx = cx + cos(a.toFloat()) * (rOuter * 1.18f)
                    val ly = cy + sin(a.toFloat()) * (rOuter * 1.18f)
                    val isNorth = label == "北"
                    val layout = textMeasurer.measure(
                        text = label,
                        style = TextStyle(
                            color = if (isNorth) Color(0xFFFFB74D) else Color.White.copy(alpha = 0.62f),
                            fontSize = if (isNorth) 11.sp else 10.sp,
                            fontWeight = if (isNorth) FontWeight.Bold else FontWeight.Normal
                        )
                    )
                    drawText(layout, topLeft = Offset(lx - layout.size.width / 2f, ly - layout.size.height / 2f))
                }
                // 4. 方向箭头：渐变尾羽 + 圆头（带光泽），角度由动画驱动
                val rad = Math.toRadians((arrowAngle.value - 90).toDouble())
                val dirVec = Offset(cos(rad.toFloat()), sin(rad.toFloat()))
                val tip = Offset(cx + dirVec.x * (rOuter * 0.82f), cy + dirVec.y * (rOuter * 0.82f))
                val tail = Offset(cx - dirVec.x * (rOuter * 0.55f), cy - dirVec.y * (rOuter * 0.55f))
                // 箭头主体（细长菱形，渐变橙）
                val arrow = Path().apply {
                    moveTo(tip.x, tip.y)
                    lineTo(tail.x + dirVec.y * (rOuter * 0.16f), tail.y - dirVec.x * (rOuter * 0.16f))
                    lineTo(tail.x, tail.y)
                    lineTo(tail.x - dirVec.y * (rOuter * 0.16f), tail.y + dirVec.x * (rOuter * 0.16f))
                    close()
                }
                drawPath(arrow, Brush.linearGradient(listOf(Color(0xFFFFD180), Color(0xFFFF8F00)), tail, tip))
                // 箭头头部白色小三角（高光）
                drawPath(Path().apply {
                    moveTo(tip.x, tip.y)
                    lineTo(tip.x - dirVec.x * (rOuter * 0.18f) + dirVec.y * (rOuter * 0.10f), tip.y - dirVec.y * (rOuter * 0.18f) - dirVec.x * (rOuter * 0.10f))
                    lineTo(tip.x - dirVec.x * (rOuter * 0.18f) - dirVec.y * (rOuter * 0.10f), tip.y - dirVec.y * (rOuter * 0.18f) + dirVec.x * (rOuter * 0.10f))
                    close()
                }, Color.White.copy(.5f))
                // 5. 中心轴承：外环 + 白芯
                drawCircle(Color.White.copy(.20f), rOuter * 0.10f, Offset(cx, cy))
                drawCircle(Color.White, rOuter * 0.05f, Offset(cx, cy))
                // 6. 微弱外光晕
                drawCircle(Color(0xFFFFB74D).copy(.08f), rOuter * 1.06f, Offset(cx, cy))
            }
            // 方向 + 风力文本（底部）
            Text(
                if (current.windDir.isBlank()) "北风" else current.windDir,
                color = Color(0xFFFFD180), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)
            )
        }
    }
}

// ================= 紫外线卡 =================
@Composable
private fun UvCardV3(index: Int, modifier: Modifier = Modifier) {
    WeatherSectionV3("紫外线", when { index >= 8 -> "极强"; index >= 6 -> "很强"; index >= 3 -> "中等"; else -> "较弱" }, modifier, iconKind = "uv") {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text("UV $index", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                { (index / 11f).coerceIn(0f, 1f) },
                Modifier.fillMaxWidth(),
                color = Color(0xFFFFCA28),
                trackColor = Color.White.copy(.10f)
            )
        }
    }
}

@Composable
private fun PressureCardV3(pressure: Int, modifier: Modifier = Modifier) {
    WeatherSectionV3("气压", "趋势", modifier, iconKind = "pressure") {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            GaugeV3(pressure)
            Spacer(Modifier.width(10.dp))
            Column {
                Text("${pressure.coerceAtLeast(0)} hPa", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text("当前气压", color = Color.White.copy(.55f), fontSize = 10.sp)
            }
        }
    }
}
@Composable
private fun GaugeV3(value: Int) {
    // 指针旋转动画：新气压值 → 平滑过渡到对应角度（弹簧/缓动）
    val targetProgress = com.toolbox.allinone.ui.animation.safeProgress((value - 970f) / 90f)
    val ptrProgress = remember { Animatable(targetProgress) }
    LaunchedEffect(targetProgress) {
        ptrProgress.animateTo(targetProgress, animationSpec = tween(1200, easing = FastOutSlowInEasing))
    }
    Canvas(Modifier.size(84.dp)) {
        val c = Offset(size.width / 2, size.height / 2)
        val rad = size.minDimension * 0.42f
        // 1. 外圈刻度环（13 段刻度，与进度弧同区间：135° 左下 → 405° 右下，过顶部）
        for (i in 0 until 13) {
            val a0 = Math.toRadians((135 + i * 22.5).toDouble())
            val r1 = rad * 1.02f
            val r2 = if (i % 3 == 0) rad * 1.12f else rad * 1.08f
            drawLine(
                Color.White.copy(if (i % 3 == 0) 0.35f else 0.18f),
                Offset(c.x + cos(a0.toFloat()) * r1, c.y + sin(a0.toFloat()) * r1),
                Offset(c.x + cos(a0.toFloat()) * r2, c.y + sin(a0.toFloat()) * r2),
                strokeWidth = if (i % 3 == 0) 2.5f else 1.2f,
                cap = StrokeCap.Round
            )
        }
        // 2. 底座弧（整弧）
        drawArc(Color.White.copy(.10f), 135f, 270f, false, Offset(c.x - rad, c.y - rad), Size(rad * 2, rad * 2), style = Stroke(9f, cap = StrokeCap.Round))
        // 3. 进度弧：分段渐变（低压蓝 → 中压青 → 高压橙）——progress 由动画驱动
        val progress = ptrProgress.value
        val segColors = listOf(Color(0xFF29B6F6), Color(0xFF4DD0E1), Color(0xFFFFB300))
        val segLen = 0.5f // 每段占弧长的比例
        var segStart = 0f
        for (seg in 0 until 3) {
            val segFrom = segStart
            val segTo = min(1f, segStart + segLen * (0.39f / 0.5f + seg * 0.06f))
            val drawFrom = max(segFrom, 0f) * 270f
            val drawTo = (min(progress, segTo) - segFrom).coerceAtLeast(0f) * 270f
            if (progress >= segFrom) {
                drawArc(
                    segColors[seg].copy(alpha = if (progress >= segTo) 0.95f else 0.85f),
                    135f + drawFrom,
                    drawTo,
                    false,
                    Offset(c.x - rad, c.y - rad),
                    Size(rad * 2, rad * 2),
                    style = Stroke(9f, cap = StrokeCap.Round)
                )
            }
            segStart = segTo
        }
        // 4. 指针（渐变 + 圆头 + 中心轴承），与刻度/进度弧同一坐标系：135°(左下限) → 405°(右下限)
        val a = Math.toRadians((135 + 270 * progress).toDouble())
        val pe = Offset(c.x + cos(a.toFloat()) * (rad * 0.78f), c.y + sin(a.toFloat()) * (rad * 0.78f))
        val pTail = Offset(c.x - cos(a.toFloat()) * (rad * 0.18f), c.y - sin(a.toFloat()) * (rad * 0.18f))
        drawLine(
            Brush.linearGradient(listOf(Color.White, Color(0xFF90CAF9)), pTail, pe),
            pTail, pe, strokeWidth = 4f, cap = StrokeCap.Round
        )
        drawCircle(Color.White, rad * 0.14f, c)
        drawCircle(Color(0xFF64B5F6), rad * 0.08f, c)
        drawCircle(Color.White, rad * 0.035f, c)
        // 5. 微弱内发光
        drawCircle(Color(0xFF64B5F6).copy(.06f), rad * 1.25f, c)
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
            val unsupported = unsupportedBySource
            val status = when {
                unsupported -> "当前数据源未提供空气质量数据"
                requestFailed -> "空气质量接口请求失败，暂时无法验证 AQI"
                else -> "暂无可验证的 AQI 数据"
            }
            Text(status, color = Color.White.copy(.7f), modifier = Modifier.padding(14.dp))
            return@WeatherSectionV3
        }
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(94.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    drawArc(Color.White.copy(.10f), -90f, 360f, false, style = Stroke(9f))
                    drawArc(qualityColor(aqi.aqi), -90f, 360f * (aqi.aqi.coerceIn(0, 300) / 300f), false, style = Stroke(9f, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${aqi.aqi}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                    Text(aqi.category, color = qualityColor(aqi.aqi), fontSize = 10.sp)
                }
            }
            Spacer(Modifier.width(16.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                PollutantV3("PM2.5", aqi.pm25)
                PollutantV3("PM10", aqi.pm10)
                PollutantV3("SO₂", aqi.so2)
                PollutantV3("O₃", aqi.o3)
            }
        }
    }
}
@Composable
private fun PollutantV3(name: String, value: Double) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("${value.toInt()}", color = Color.White, fontWeight = FontWeight.Bold)
        Text(name, color = Color.White.copy(.52f), fontSize = 10.sp)
    }
}

// ================= 日出日落卡（真实太阳位置） =================
@Composable
private fun SunriseSunsetCardV3(sunrise: String, sunset: String, progress: Float, night: Boolean) {
    WeatherSectionV3("日出日落", "今日光照") {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            // 弧线 + 太阳/月亮位置
            Canvas(Modifier.fillMaxWidth().height(72.dp)) {
                val w = size.width
                val h = size.height
                val cx = w / 2
                val cy = h * 0.72f
                val radius = min(w, h * 1.6f) * 0.42f
                drawArc(
                    color = Color.White.copy(.14f),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(cx - radius, cy - radius),
                    size = Size(radius * 2, radius * 2),
                    style = Stroke(3f, cap = StrokeCap.Round)
                )
                // 太阳位置
                val angle = 180f * (1f - progress) // 180°(日出) → 0°(日落)
                val rad = Math.toRadians(angle.toDouble())
                val sx = cx + cos(rad).toFloat() * radius
                val sy = cy - sin(rad).toFloat() * radius
                val sunColor = if (night) Color(0xFFCDEBFF) else Color(0xFFFFC107)
                drawCircle(sunColor, 7f, Offset(sx, sy))
                // 日出/日落端点
                drawCircle(Color.White.copy(.5f), 3f, Offset(cx - radius, cy))
                drawCircle(Color.White.copy(.5f), 3f, Offset(cx + radius, cy))
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth()) {
                Text("日出 $sunrise", color = Color.White, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                Text("日落 $sunset", color = Color.White.copy(.7f), fontSize = 12.sp)
            }
        }
    }
}

// ================= 月相卡（本地真实月相计算） =================
// 已知朔望月基准：2000-01-06 18:14 UTC 为新月，平均朔望月 29.530588853 天
@Composable
private fun MoonPhaseCardV3(noAnim: Boolean) {
    WeatherSectionV3("月相", "今晚月相") {
        val age = remember { moonAgeDays() }
        val phase = (age % 29.530588853).toFloat()
        val names = listOf("新月", "娥眉月", "上弦月", "盈凸月", "满月", "亏凸月", "下弦月", "残月")
        val name = names[((phase / 29.530588853f) * 8).toInt().coerceIn(0, 7)]
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            MoonDisc(phase, Modifier.size(52.dp))
            Spacer(Modifier.width(14.dp))
            Column {
                Text(name, color = Color.White, fontWeight = FontWeight.Bold)
                Text("月龄 ${phase.toInt()} 天 · 本地计算", color = Color.White.copy(.55f), fontSize = 10.sp)
            }
        }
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
        val r = size.minDimension / 2
        val c = Offset(size.width / 2, size.height / 2)
        drawCircle(Color(0xFF16283B), radius = r)
        drawCircle(Color.White.copy(.18f), radius = r, style = Stroke(1f))
        // 月相明暗：lit 比例 = 0.5 * (1 - cos(2π * phase))
        val lit = 0.5f * (1f - cos((2.0 * PI * phase / 29.530588853).toFloat()))
        // 简化月相盘：右半亮 / 左半亮按相位切换
        val waxing = phase < 14.765
        drawArc(
            color = Color(0xFFF2F6FA),
            startAngle = if (waxing) -90f else 90f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(c.x - r, c.y - r),
            size = Size(r * 2, r * 2)
        )
        // 用阴影覆盖未照亮部分
        drawCircle(
            color = Color(0xFF16283B),
            radius = r,
            center = Offset(c.x + if (waxing) -r * (1f - lit) else r * (1f - lit), c.y),
            style = Stroke(r * 2f)
        )
    }
}

// ================= 生活指数手绘图标（穿衣/防晒/旅游/运动/钓鱼/洗车/过敏/感冒） =================
@Composable
private fun LifeIconV3(name: String, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val c = center
        when (name) {
            "穿衣" -> {
                // 衣架：金属杆 + 渐变衣物 + 领口高光
                drawLine(Color(0xFFCFD8DC), Offset(w * .18f, h * .16f), Offset(w * .18f, h * .78f), strokeWidth = w * .045f, cap = StrokeCap.Round)
                drawLine(Color(0xFFCFD8DC), Offset(w * .18f, h * .16f), Offset(w * .84f, h * .16f), strokeWidth = w * .045f, cap = StrokeCap.Round)
                drawCircle(Color(0xFFCFD8DC), w * .03f, Offset(w * .84f, h * .16f))
                // 衣服：渐变蓝 + 双肩 + 下摆弧
                val shirt = Path().apply {
                    moveTo(w * .30f, h * .24f)
                    cubicTo(w * .38f, h * .30f, w * .62f, h * .30f, w * .70f, h * .24f)
                    lineTo(w * .74f, h * .42f)
                    cubicTo(w * .68f, h * .48f, w * .56f, h * .48f, w * .50f, h * .44f)
                    cubicTo(w * .44f, h * .48f, w * .32f, h * .48f, w * .26f, h * .42f)
                    close()
                }
                drawPath(shirt, Brush.linearGradient(listOf(Color(0xFF81D4FA), Color(0xFF29B6F6)), Offset(w * .30f, h * .24f), Offset(w * .70f, h * .48f)))
                // 领口 V 型 + 高光
                drawLine(Color.White.copy(.8f), Offset(w * .38f, h * .30f), Offset(w * .50f, h * .42f), strokeWidth = w * .03f, cap = StrokeCap.Round)
                drawLine(Color.White.copy(.8f), Offset(w * .62f, h * .30f), Offset(w * .50f, h * .42f), strokeWidth = w * .03f, cap = StrokeCap.Round)
                // 下摆波浪高光
                drawArc(Color.White.copy(.45f), 0f, 180f, false, Offset(w * .30f, h * .40f), Size(w * .40f, w * .16f), style = Stroke(w * .025f, cap = StrokeCap.Round))
            }
            "防晒" -> {
                // 伞面：橙红渐变 + 伞骨 + 手柄 + 高光
                val canopy = Path().apply {
                    moveTo(w * .10f, h * .30f)
                    cubicTo(w * .30f, h * .12f, w * .70f, h * .12f, w * .90f, h * .30f)
                    lineTo(w * .90f, h * .34f)
                    cubicTo(w * .70f, h * .22f, w * .30f, h * .22f, w * .10f, h * .34f)
                    close()
                }
                drawPath(canopy, Brush.verticalGradient(listOf(Color(0xFFFFD54F), Color(0xFFFF8F00))))
                // 伞骨
                for (i in 0 until 3) {
                    val x = w * (.28f + i * .22f)
                    drawLine(Color.White.copy(.6f), Offset(x, h * .22f), Offset(x, h * .32f), strokeWidth = w * .02f, cap = StrokeCap.Round)
                }
                // 伞尖 + 伞柄
                drawCircle(Color(0xFFFFB300), w * .035f, Offset(w * .50f, h * .18f))
                drawLine(Color(0xFF8D6E63), Offset(w * .50f, h * .34f), Offset(w * .50f, h * .82f), strokeWidth = w * .05f, cap = StrokeCap.Round)
                drawArc(Color(0xFF8D6E63), 20f, 140f, false, Offset(w * .44f, h * .78f), Size(w * .12f, w * .12f), style = Stroke(w * .045f, cap = StrokeCap.Round))
                // 伞面高光弧
                drawArc(Color.White.copy(.7f), 180f, 120f, false, Offset(w * .16f, h * .14f), Size(w * .30f, w * .22f), style = Stroke(w * .025f, cap = StrokeCap.Round))
            }
            "旅游" -> {
                // 远山：双层山峦渐变 + 太阳光晕 + 小路
                val far = Path().apply {
                    moveTo(w * .06f, h * .80f); lineTo(w * .34f, h * .30f); lineTo(w * .58f, h * .66f); lineTo(w * .76f, h * .44f); lineTo(w * .94f, h * .80f); close()
                }
                drawPath(far, Brush.verticalGradient(listOf(Color(0xFFA5D6A7), Color(0xFF66BB6A))))
                val near = Path().apply {
                    moveTo(w * .00f, h * .84f); lineTo(w * .24f, h * .56f); lineTo(w * .42f, h * .74f); lineTo(w * .62f, h * .60f); lineTo(w * .82f, h * .78f); lineTo(w * .94f, h * .72f); lineTo(w * .94f, h * .92f); lineTo(w * .00f, h * .92f); close()
                }
                drawPath(near, Brush.verticalGradient(listOf(Color(0xFF66BB6A), Color(0xFF2E7D32))))
                // 太阳：光晕 + 球体
                drawCircle(Color(0xFFFFF176).copy(.35f), w * .14f, Offset(w * .80f, h * .22f))
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF9C4), Color(0xFFFFB300))), w * .09f, Offset(w * .80f, h * .22f))
                // 山间小路（蜿蜒）
                val trail = Path().apply {
                    moveTo(w * .18f, h * .92f); cubicTo(w * .28f, h * .74f, w * .38f, h * .76f, w * .46f, h * .68f); cubicTo(w * .54f, h * .60f, w * .62f, h * .64f, w * .72f, h * .56f)
                }
                drawPath(trail, Color.White.copy(.8f), style = Stroke(w * .035f, cap = StrokeCap.Round))
            }
            "运动" -> {
                // 跑步者：动态姿势 + 速度线 + 渐变
                val runner = Color(0xFFFF8A65)
                // 头（带光泽）
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFAB91), Color(0xFFFF7043))), w * .13f, Offset(w * .32f, h * .20f))
                // 躯干（前倾）
                drawLine(runner, Offset(w * .32f, h * .34f), Offset(w * .50f, h * .52f), strokeWidth = w * .075f, cap = StrokeCap.Round)
                // 前臂（摆动）
                drawLine(runner, Offset(w * .50f, h * .52f), Offset(w * .62f, h * .40f), strokeWidth = w * .06f, cap = StrokeCap.Round)
                // 后臂
                drawLine(runner, Offset(w * .32f, h * .34f), Offset(w * .20f, h * .44f), strokeWidth = w * .06f, cap = StrokeCap.Round)
                // 前腿（跨步）
                drawLine(runner, Offset(w * .50f, h * .52f), Offset(w * .70f, h * .78f), strokeWidth = w * .07f, cap = StrokeCap.Round)
                // 后腿（蹬地）
                drawLine(runner, Offset(w * .50f, h * .52f), Offset(w * .34f, h * .82f), strokeWidth = w * .07f, cap = StrokeCap.Round)
                // 跑鞋
                drawCircle(Color(0xFFFFE082), w * .04f, Offset(w * .72f, h * .80f))
                drawCircle(Color(0xFFFFE082), w * .04f, Offset(w * .33f, h * .84f))
                // 速度线（动感）
                for (i in 0 until 3) {
                    val sx = w * (.06f + i * .06f)
                    val sy = h * (.18f + i * .20f)
                    drawLine(Color.White.copy(.6f - i * .12f), Offset(sx, sy), Offset(sx + w * .12f, sy), strokeWidth = w * .03f, cap = StrokeCap.Round)
                }
            }
            "钓鱼" -> {
                // 鱼：蓝渐变 + 鳞片高光 + 鳍 + 鱼竿
                val fish = Path().apply {
                    moveTo(w * .14f, h * .52f)
                    cubicTo(w * .22f, h * .30f, w * .58f, h * .28f, w * .72f, h * .48f)
                    cubicTo(w * .86f, h * .42f, w * .92f, h * .52f, w * .82f, h * .58f)
                    cubicTo(w * .70f, h * .62f, w * .56f, h * .64f, w * .44f, h * .62f)
                    cubicTo(w * .30f, h * .66f, w * .18f, h * .60f, w * .14f, h * .52f)
                    close()
                }
                drawPath(fish, Brush.linearGradient(listOf(Color(0xFF4FC3F7), Color(0xFF0288D1)), Offset(w * .14f, h * .30f), Offset(w * .80f, h * .62f)))
                // 鱼眼 + 高光
                drawCircle(Color.White, w * .06f, Offset(w * .42f, h * .46f))
                drawCircle(Color(0xFF0D2538), w * .03f, Offset(w * .44f, h * .46f))
                // 鱼尾
                drawPath(Path().apply {
                    moveTo(w * .82f, h * .48f); lineTo(w * .94f, h * .40f); lineTo(w * .90f, h * .56f); close()
                }, Color(0xFF0288D1))
                // 鱼竿（弯曲）
                drawPath(Path().apply {
                    moveTo(w * .10f, h * .84f); cubicTo(w * .40f, h * .72f, w * .62f, h * .30f, w * .86f, h * .22f)
                }, Color(0xFF8D6E63), style = Stroke(w * .04f, cap = StrokeCap.Round))
                // 鱼线 + 水波
                drawLine(Color.White.copy(.7f), Offset(w * .86f, h * .22f), Offset(w * .78f, h * .44f), strokeWidth = w * .02f, cap = StrokeCap.Round)
                drawArc(Color.White.copy(.5f), 180f, 120f, false, Offset(w * .10f, h * .72f), Size(w * .30f, w * .10f), style = Stroke(w * .02f, cap = StrokeCap.Round))
            }
            "洗车" -> {
                // 车体：渐变 + 车窗 + 轮子 + 泡沫 + 水滴
                val body = Path().apply {
                    moveTo(w * .14f, h * .42f)
                    lineTo(w * .22f, h * .30f); cubicTo(w * .34f, h * .22f, w * .66f, h * .22f, w * .78f, h * .30f)
                    lineTo(w * .88f, h * .42f); lineTo(w * .88f, h * .68f); lineTo(w * .14f, h * .68f); close()
                }
                drawPath(body, Brush.linearGradient(listOf(Color(0xFF90A4AE), Color(0xFF546E7A)), Offset(w * .14f, h * .22f), Offset(w * .88f, h * .68f)))
                // 车窗（深色玻璃）
                val window = Path().apply {
                    moveTo(w * .28f, h * .32f); cubicTo(w * .36f, h * .26f, w * .54f, h * .26f, w * .62f, h * .32f); lineTo(w * .56f, h * .42f); lineTo(w * .34f, h * .42f); close()
                }
                drawPath(window, Brush.verticalGradient(listOf(Color(0xFFB0BEC5), Color(0xFF78909C))))
                drawLine(Color.White.copy(.4f), Offset(w * .30f, h * .34f), Offset(w * .58f, h * .34f), strokeWidth = w * .02f, cap = StrokeCap.Round)
                // 轮子 + 轮毂
                drawCircle(Color(0xFF263238), w * .09f, Offset(w * .28f, h * .66f))
                drawCircle(Color(0xFF90A4AE), w * .045f, Offset(w * .28f, h * .66f))
                drawCircle(Color(0xFF263238), w * .09f, Offset(w * .74f, h * .66f))
                drawCircle(Color(0xFF90A4AE), w * .045f, Offset(w * .74f, h * .66f))
                // 泡沫（泡泡）
                for (i in 0 until 3) {
                    val fx = w * (.30f + i * .20f)
                    drawCircle(Color.White.copy(.8f), w * .05f, Offset(fx, h * .16f))
                    drawCircle(Color.White.copy(.5f), w * .03f, Offset(fx + w * .04f, h * .10f))
                }
                // 水滴
                drawCircle(Color(0xFF4FC3F7), w * .045f, Offset(w * .46f, h * .78f))
                drawCircle(Color(0xFF4FC3F7), w * .035f, Offset(w * .56f, h * .84f))
            }
            "过敏" -> {
                // 喷嚏脸：橙黄渐变 + 红鼻 + 泪水 + 喷雾点
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFD54F), Color(0xFFFF8F00)), c, w * .22f), w * .22f, c)
                // 眼睛
                drawCircle(Color.White, w * .04f, Offset(c.x - w * .09f, c.y - w * .05f))
                drawCircle(Color.White, w * .04f, Offset(c.x + w * .09f, c.y - w * .05f))
                drawCircle(Color(0xFF263238), w * .02f, Offset(c.x - w * .09f, c.y - w * .05f))
                drawCircle(Color(0xFF263238), w * .02f, Offset(c.x + w * .09f, c.y - w * .05f))
                // 红鼻
                drawOval(Color(0xFFE53935), Offset(c.x - w * .025f, c.y + w * .02f), Size(w * .05f, w * .04f))
                // 嘴（喷嚏张）
                drawArc(Color(0xFF263238), 0f, 180f, false, Offset(c.x - w * .06f, c.y + w * .06f), Size(w * .12f, w * .08f), style = Stroke(w * .025f, cap = StrokeCap.Round))
                // 喷雾点（右上方）
                for (i in 0 until 4) {
                    val a = (Math.PI * (0.5 + i * 0.18)).toFloat()
                    val px = c.x + w * .26f + cos(a) * w * (.04f + i * .02f)
                    val py = c.y - w * .20f + sin(a) * w * (.04f + i * .02f)
                    drawCircle(Color(0xFF81D4FA).copy(.8f), w * .025f, Offset(px, py))
                }
            }
            "感冒" -> {
                // 温度计 + 药丸（精致）
                // 温度计管（渐变白）+ 水银
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFECEFF1), Color(0xFFCFD8DC))), Offset(w * .28f, h * .14f), Size(w * .12f, w * .40f), androidx.compose.ui.geometry.CornerRadius(w * .06f, w * .06f))
                drawLine(Color(0xFFFF5252), Offset(w * .34f, h * .24f), Offset(w * .34f, h * .52f), strokeWidth = w * .05f, cap = StrokeCap.Round)
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFF8A80), Color(0xFFD32F2F))), w * .075f, Offset(w * .34f, h * .56f))
                drawCircle(Color.White.copy(.6f), w * .02f, Offset(w * .32f, h * .54f))
                // 药丸（双色 + 高光）
                drawOval(Color(0xFF4FC3F7), Offset(w * .50f, h * .46f), Size(w * .40f, w * .16f))
                drawOval(Color(0xFFF06292), Offset(w * .50f, h * .60f), Size(w * .40f, w * .16f))
                drawLine(Color.White.copy(.5f), Offset(w * .54f, h * .50f), Offset(w * .74f, h * .50f), strokeWidth = w * .025f, cap = StrokeCap.Round)
                drawLine(Color.White.copy(.5f), Offset(w * .54f, h * .64f), Offset(w * .74f, h * .64f), strokeWidth = w * .025f, cap = StrokeCap.Round)
            }
            else -> {
                // 兜底：渐变圆
                drawCircle(Brush.radialGradient(listOf(Color(0xFF90A4AE), Color(0xFF546E7A)), c, w * .22f), w * .20f, c)
            }
        }
    }
}

// ================= 生活指数卡 =================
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
    WeatherSectionV3("生活指数", subtitle) {
        if (items.isEmpty()) {
            val message = when {
                unsupportedBySource -> "当前数据源没有生活指数接口，不会借用其他来源或填充默认建议。"
                requestFailed -> "生活指数请求未成功；恢复连接后可重新加载。"
                else -> "暂无可验证的生活指数数据，不显示默认的“适宜”建议。"
            }
            Text(message, color = Color.White.copy(.68f), fontSize = 11.sp, modifier = Modifier.padding(14.dp))
        } else Column(Modifier.padding(10.dp)) {
            items.take(8).chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { index ->
                        val name = index.name
                        val desc = index.category
                        Surface(
                            Modifier.weight(1f).padding(3.dp),
                            color = Color.White.copy(.06f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(.08f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    LifeIconV3(name, Modifier.size(18.dp))
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(desc, color = Color.White.copy(.55f), fontSize = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ================= 预警卡（红色强调，置顶） =================
@Composable
private fun AlertCardV3(alert: WeatherAlert) {
    val accent = when {
        alert.level.contains("红") -> Color(0xFFFF5252)
        alert.level.contains("橙") -> Color(0xFFFF9800)
        alert.level.contains("黄") -> Color(0xFFFFD54F)
        else -> Color(0xFF64B5F6)
    }
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.14f)),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.38f))
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.WarningAmber, null, tint = accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("天气预警", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.weight(1f))
                Text(alert.level.ifBlank { alert.type }, color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(4.dp))
            Text(alert.content, color = Color.White.copy(.84f), fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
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
    val container = if (selected) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.10f)
    val edge = if (selected) Color.White.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.14f)
    Card(
        shape = RoundedCornerShape(50),
        colors = CardDefaults.cardColors(containerColor = container),
        border = BorderStroke(1.dp, edge),
        modifier = Modifier
            .height(32.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Row(
            Modifier.padding(start = 12.dp, end = if (onRemove != null) 6.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                color = Color.White.copy(alpha = if (selected) 0.96f else 0.78f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(88.dp),
            )
            if (onRemove != null) {
                Spacer(Modifier.width(2.dp))
                Icon(
                    Icons.Default.Close,
                    "移除收藏",
                    tint = Color.White.copy(alpha = 0.55f),
                    modifier = Modifier
                        .size(14.dp)
                        .clickable(onClick = onRemove),
                )
            }
        }
    }
}
