package com.toolbox.allinone.ui.screens

import com.toolbox.allinone.ui.theme.QfSurface
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.sqrt

// ── Compass color palette ──────────────────────────────────────────
private object CompassColors {
    val North = Color(0xFFEC4899)          // pink-red for north needle
    val South = Color(0x669E9E9E)          // translucent grey for south
    val DialRing = Color(0x26FFFFFF)       // faint outer ring
    val TickMajor = Color(0x99FFFFFF)      // 30° ticks
    val TickMinor = Color(0x1AFFFFFF)      // 5° ticks
    val CrossHair = Color(0x14FFFFFF)      // level-crosshair
    val LevelOk = Color(0xFF4CAF50)        // green when flat
    val LevelWarn = Color(0xFFFF9800)      // amber when tilted
    val CenterDot = Color(0xFFE91E63)      // center pip
}

// ── Data holder for sensor readings ────────────────────────────────
@Immutable
private data class CompassData(
    val azimuth: Float = 0f,
    val pitch: Float = 0f,
    val roll: Float = 0f,
    val magneticField: Float = 0f,
    val accuracy: Int = 0,
)

// ── Smoothly animated azimuth (handles 359→0 wrap) ────────────────
@Composable
private fun animatedAzimuth(raw: Float): Float {
    // keep a "unwrapped" angle so the animation doesn't spin the wrong way
    var prev by remember { mutableFloatStateOf(raw) }
    var unwrapped by remember { mutableFloatStateOf(raw) }
    val delta = raw - prev
    unwrapped += when {
        delta > 180f -> delta - 360f
        delta < -180f -> delta + 360f
        else -> delta
    }
    prev = raw
    val anim by animateFloatAsState(targetValue = unwrapped, animationTween(), label = "az")
    return (anim % 360f + 360f) % 360f
}

private fun <T> animationTween() = tween<T>(durationMillis = 120)

// ── Main composable ───────────────────────────────────────────────
@Composable
fun CompassScreen() {
    val context = LocalContext.current

    var data by remember { mutableStateOf(CompassData()) }
    var hasSensor by remember { mutableStateOf(true) }
    // 传感器是否已产生有效数据（用于区分“注册成功但没数据”和“正常”）
    var sensorReady by remember { mutableStateOf(false) }
    // 最近一次传感器回调时间戳（用于无数据超时检测）
    var lastSensorAt by remember { mutableLongStateOf(0L) }

    // Register sensors
    DisposableEffect(Unit) {
        val sm = context.getSystemService(SensorManager::class.java)
        val acc = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val mag = sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        val gravity = FloatArray(3)
        val geo = FloatArray(3)
        val rot = FloatArray(9)
        val orient = FloatArray(3)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                lastSensorAt = System.currentTimeMillis()
                when (e.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> System.arraycopy(e.values, 0, gravity, 0, 3)
                    Sensor.TYPE_MAGNETIC_FIELD -> System.arraycopy(e.values, 0, geo, 0, 3)
                }
                if (SensorManager.getRotationMatrix(rot, null, gravity, geo)) {
                    SensorManager.getOrientation(rot, orient)
                    val az = ((Math.toDegrees(orient[0].toDouble()).toFloat()) + 360f) % 360f
                    val mf = sqrt(
                        geo[0] * geo[0] + geo[1] * geo[1] + geo[2] * geo[2]
                    )
                    data = CompassData(
                        azimuth = az,
                        pitch = Math.toDegrees(orient[1].toDouble()).toFloat(),
                        roll = Math.toDegrees(orient[2].toDouble()).toFloat(),
                        magneticField = mf,
                        accuracy = data.accuracy,
                    )
                    sensorReady = true
                } else {
                    // getRotationMatrix 失败（重力/磁场未配对）→ 用磁力计直接兜底算方位
                    val mf = sqrt(geo[0] * geo[0] + geo[1] * geo[1] + geo[2] * geo[2])
                    if (mf > 3f) {
                        val az = (Math.toDegrees(Math.atan2(geo[0].toDouble(), geo[1].toDouble())).toFloat() + 360f) % 360f
                        data = CompassData(
                            azimuth = az,
                            pitch = data.pitch,
                            roll = data.roll,
                            magneticField = mf,
                            accuracy = data.accuracy,
                        )
                        sensorReady = true
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, acc: Int) {
                data = data.copy(accuracy = acc)
            }
        }

        if (sm != null && acc != null && mag != null) {
            // registerListener 返回 Boolean：false 表示注册失败（传感器繁忙/不可用）
            val okAcc = runCatching { sm.registerListener(listener, acc, SensorManager.SENSOR_DELAY_UI) }.getOrDefault(false)
            val okMag = runCatching { sm.registerListener(listener, mag, SensorManager.SENSOR_DELAY_UI) }.getOrDefault(false)
            if (!okAcc || !okMag) {
                hasSensor = false
                runCatching { sm.unregisterListener(listener) }
            }
        } else {
            hasSensor = false
        }
        onDispose { runCatching { sm?.unregisterListener(listener) } }
    }

    // Derived values
    val smoothAz = animatedAzimuth(data.azimuth)
    val bearingCn = remember(data.azimuth) {
        val d = arrayOf("北", "东北", "东", "东南", "南", "西南", "西", "西北")
        d[Math.round(data.azimuth / 45f) % 8]
    }
    val bearingEn = remember(data.azimuth) {
        val d = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        d[Math.round(data.azimuth / 45f) % 8]
    }
    val needsCalibration = data.accuracy in 0 until SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM
    val isLevel = abs(data.pitch) < 3f && abs(data.roll) < 3f

    // ── Layout ─────────────────────────────────────────────────────
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        // Title
        item {
            Spacer(Modifier.height(12.dp))
            Text(
                "指南针",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(10.dp))
        }

        // Calibration warning
        if (needsCalibration) {
            item {
                CalibrationBanner()
                Spacer(Modifier.height(10.dp))
            }
        }

        // No-sensor fallback
        if (!hasSensor) {
            item { NoSensorCard(); return@item }
        }

        // 传感器注册成功但还没数据（或数据长时间没更新）→ 引导等待
        if (!sensorReady) {
            item {
                WaitingSensorCard()
                Spacer(Modifier.height(10.dp))
            }
        }

        // ── Compass dial ───────────────────────────────────────────
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CompassDial(azimuth = smoothAz)

                    Spacer(Modifier.height(20.dp))

                    // Big degree readout
                    Text(
                        "${data.azimuth.toInt()}°",
                        fontSize = 56.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                    )
                    Text(
                        "$bearingCn ($bearingEn)",
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // ── Data cards grid ────────────────────────────────────────
        item {
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfoChip("方位角", "${data.azimuth.toInt()}°", Modifier.weight(1f), Icons.Default.Explore)
                InfoChip("俯仰角", "%.1f°".format(data.pitch), Modifier.weight(1f), Icons.Default.Straighten)
                InfoChip("横滚角", "%.1f°".format(data.roll), Modifier.weight(1f), Icons.Default.Height)
            }
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfoChip("磁场", "%.1f μT".format(data.magneticField), Modifier.weight(1f), Icons.Default.Sensors)
                InfoChip("方向", bearingCn, Modifier.weight(1f), Icons.Default.Navigation)
                InfoChip(
                    "精度",
                    when (data.accuracy) {
                        SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> "高"
                        SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> "中"
                        SensorManager.SENSOR_STATUS_ACCURACY_LOW -> "低"
                        else -> "未知"
                    },
                    Modifier.weight(1f),
                    Icons.Default.Analytics
                )
            }
        }

        // ── Level (horizon) tool ───────────────────────────────────
        item {
            Spacer(Modifier.height(14.dp))
            LevelCard(pitch = data.pitch, roll = data.roll, isLevel = isLevel)
        }

        // ── Tips ───────────────────────────────────────────────────
        item {
            Spacer(Modifier.height(14.dp))
            TipsCard()
        }
    }
}

// ── Compass dial (rotating disc + fixed needle) ───────────────────
@Composable
private fun CompassDial(azimuth: Float) {
    val outline = MaterialTheme.colorScheme.outline

    Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) {
        // Rotating layer: ticks & cardinal labels rotate with the phone
        Canvas(
            Modifier
                .fillMaxSize()
                .rotate(-azimuth),       // counter-rotate so "N" stays under the red needle
        ) {
            val cx = size.width / 2
            val cy = size.height / 2
            val r = size.minDimension / 2 - 14f

            // Outer ring
            drawCircle(
                CompassColors.DialRing,
                radius = r,
                center = Offset(cx, cy),
                style = Stroke(2.5f),
            )

            // Degree ticks
            for (deg in 0 until 360 step 5) {
                val rad = Math.toRadians((deg - 90).toDouble())
                val isCardinal = deg % 90 == 0
                val isMajor = deg % 30 == 0
                val inner = when {
                    isCardinal -> r - 30f
                    isMajor -> r - 20f
                    else -> r - 12f
                }
                val color = when {
                    isCardinal -> CompassColors.North
                    isMajor -> CompassColors.TickMajor
                    else -> CompassColors.TickMinor
                }
                val w = when {
                    isCardinal -> 3f
                    isMajor -> 2f
                    else -> 1f
                }
                drawLine(
                    color,
                    Offset(cx + inner * cosF(rad), cy + inner * sinF(rad)),
                    Offset(cx + r * cosF(rad), cy + r * sinF(rad)),
                    strokeWidth = w,
                )
            }

            // Cardinal letters (N / E / S / W)
            val paint = android.graphics.Paint().apply {
                color = android.graphics.Color.WHITE
                textSize = 28f
                textAlign = android.graphics.Paint.Align.CENTER
                isAntiAlias = true
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            }
            val labels = listOf(0 to "N", 90 to "E", 180 to "S", 270 to "W")
            for ((deg, lbl) in labels) {
                val rad = Math.toRadians((deg - 90).toDouble())
                val lr = r - 42f
                if (lbl == "N") paint.color = CompassColors.North.toArgb() else paint.color =
                    android.graphics.Color.argb(200, 255, 255, 255)
                drawContext.canvas.nativeCanvas.drawText(
                    lbl,
                    cx + lr * cosF(rad),
                    cy + lr * sinF(rad) + 10f,   // +10 baseline offset
                    paint,
                )
            }

            // Inner decorative rings
            drawCircle(CompassColors.DialRing.copy(alpha = 0.3f), r - 52f, Offset(cx, cy))
            drawCircle(CompassColors.DialRing.copy(alpha = 0.15f), r - 70f, Offset(cx, cy))
        }

        // Fixed needle (always points up = north)
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2
            val cy = size.height / 2
            val needleLen = size.minDimension / 2 - 50f

            // North (pink-red)
            drawLine(
                CompassColors.North,
                Offset(cx, cy),
                Offset(cx, cy - needleLen),
                strokeWidth = 4.5f,
                cap = StrokeCap.Round,
            )
            // South (grey)
            drawLine(
                CompassColors.South,
                Offset(cx, cy),
                Offset(cx, cy + needleLen * 0.6f),
                strokeWidth = 3.5f,
                cap = StrokeCap.Round,
            )
            // Centre pip
            drawCircle(CompassColors.CenterDot, 7f, Offset(cx, cy))
            drawCircle(Color.White, 3.5f, Offset(cx, cy))
        }
    }
}

// ── Level / horizon tool card ─────────────────────────────────────
@Composable
private fun LevelCard(pitch: Float, roll: Float, isLevel: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "水平仪",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(14.dp))

            // Circular level indicator
            Box(
                modifier = Modifier
                    .size(160.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                // Crosshairs
                Canvas(Modifier.fillMaxSize()) {
                    val c = CompassColors.CrossHair
                    drawLine(c, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), strokeWidth = 1f)
                    drawLine(c, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), strokeWidth = 1f)
                    // Concentric reference circles
                    for (frac in listOf(0.25f, 0.5f, 0.75f)) {
                        drawCircle(c, radius = size.minDimension / 2 * frac, style = Stroke(1f))
                    }
                }

                // Bubble / ball
                val maxOff = 60f
                val bx = (roll / 90f * maxOff).coerceIn(-maxOff, maxOff)
                val by = (pitch / 90f * maxOff).coerceIn(-maxOff, maxOff)
                Box(
                    modifier = Modifier
                        .offset(x = bx.dp, y = by.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(if (isLevel) CompassColors.LevelOk else CompassColors.LevelWarn),
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                if (isLevel) "水平" else "未水平",
                color = if (isLevel) CompassColors.LevelOk else CompassColors.LevelWarn,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "X: %.1f°   Y: %.1f°".format(roll, pitch),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}

// ── Calibration banner ────────────────────────────────────────────
@Composable
private fun CalibrationBanner() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        ),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    "传感器精度较低",
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                    "请按 ∞ 字形缓慢晃动手机进行校准",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f),
                )
            }
        }
    }
}

// ── Waiting sensor data card ─────────────────────────────────────
@Composable
private fun WaitingSensorCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Default.Sensors,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    "正在等待传感器数据…",
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    "请保持手机水平并缓慢晃动，让磁力计与加速度计完成配对",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                )
            }
        }
    }
}

// ── No-sensor fallback ────────────────────────────────────────────
@Composable
private fun NoSensorCard() {
    QfSurface(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                Icons.Default.SensorsOff,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.error,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "设备不支持磁力计传感器",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error,
            )
            Text(
                "指南针功能需要磁力计和加速度计",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ── Usage tips ────────────────────────────────────────────────────
@Composable
private fun TipsCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "使用提示",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            val tips = listOf(
                "• 保持手机水平放置以获得准确方位",
                "• 远离磁场干扰（电器、金属物体）",
                "• 精度低时按 ∞ 字形晃动手机校准",
                "• 红色指针 / N 标记始终指向北方",
                "• 水平仪可用于检测桌面是否平整",
            )
            for (t in tips) {
                Text(
                    t,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 20.sp,
                )
            }
        }
    }
}

// ── Info chip (small data card) ───────────────────────────────────
@Composable
private fun InfoChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    QfSurface(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                icon?.let {
                    Icon(it, contentDescription = label, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(4.dp))
                }
                Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(4.dp))
            Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }
    }
}

// ── Helpers ───────────────────────────────────────────────────────
private fun cosF(rad: Double) = Math.cos(rad).toFloat()
private fun sinF(rad: Double) = Math.sin(rad).toFloat()
private fun Color.toArgb(): Int = android.graphics.Color.argb(
    (alpha * 255).toInt(),
    (red * 255).toInt(),
    (green * 255).toInt(),
    (blue * 255).toInt(),
)
