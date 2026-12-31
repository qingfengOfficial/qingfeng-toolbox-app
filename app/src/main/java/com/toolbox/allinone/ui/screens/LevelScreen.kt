package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.theme.QfSurface
import com.toolbox.allinone.ui.theme.QfTopAppBar

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfSlider as Slider
import com.toolbox.allinone.ui.theme.QfSlider
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.min
import kotlin.math.sqrt
import ui.feice.mochi.list.MochiListCard


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LevelScreen(navController: NavController) {
    val context = LocalContext.current
    var rawX by remember { mutableFloatStateOf(0f) }
    var rawY by remember { mutableFloatStateOf(0f) }
    var biasX by remember { mutableFloatStateOf(0f) }
    var biasY by remember { mutableFloatStateOf(0f) }
    var hasSensor by remember { mutableStateOf(true) }
    var sensorReady by remember { mutableStateOf(false) }
    var accuracyLabel by remember { mutableStateOf("等待数据") }

    DisposableEffect(Unit) {
        val sm = context.getSystemService(SensorManager::class.java)
        val acc = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        var listener: SensorEventListener? = null
        if (sm != null && acc != null) {
            val gravity = FloatArray(3)
            var primed = false
            var lastUpdate = 0L
            val l = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
                    val now = System.currentTimeMillis()
                    if (now - lastUpdate < 25L) return
                    lastUpdate = now
                    val v = event.values
                    if (!primed) {
                        System.arraycopy(v, 0, gravity, 0, 3)
                        primed = true
                    } else {
                        for (i in 0..2) gravity[i] += (v[i] - gravity[i]) * 0.16f
                    }
                    val gx = gravity[0]
                    val gy = gravity[1]
                    val gz = gravity[2]
                    if (sqrt(gx * gx + gy * gy + gz * gz) < 1f) return
                    val xAngle = Math.toDegrees(
                        atan2(gx.toDouble(), sqrt((gy * gy + gz * gz).toDouble()).coerceAtLeast(0.0001))
                    ).toFloat()
                    val yAngle = Math.toDegrees(
                        atan2(gy.toDouble(), sqrt((gx * gx + gz * gz).toDouble()).coerceAtLeast(0.0001))
                    ).toFloat()
                    rawX = xAngle
                    rawY = yAngle
                    if (!sensorReady) {
                        sensorReady = true
                        accuracyLabel = "实时采样"
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                    accuracyLabel = when (accuracy) {
                        SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> "精度高"
                        SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> "精度中"
                        SensorManager.SENSOR_STATUS_ACCURACY_LOW -> "精度低"
                        else -> "精度不可靠"
                    }
                }
            }
            val ok = runCatching { sm.registerListener(l, acc, SensorManager.SENSOR_DELAY_UI) }.getOrDefault(false)
            if (ok) {
                listener = l
            } else {
                hasSensor = false
            }
        } else {
            hasSensor = false
        }
        onDispose {
            listener?.let { runCatching { sm?.unregisterListener(it) } }
        }
    }

    val angleX = rawX - biasX
    val angleY = rawY - biasY
    val hasReading = !hasSensor || sensorReady
    val isLevel = hasReading && abs(angleX) < 1f && abs(angleY) < 1f
    val totalTilt = sqrt(angleX * angleX + angleY * angleY)
    val statusColor = when {
        !hasReading -> MaterialTheme.colorScheme.onSurfaceVariant
        isLevel -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.error
    }
    val statusTitle = when {
        !hasReading -> "等待数据"
        isLevel -> "水平"
        else -> "倾斜"
    }

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("水平仪") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, "返回")
                    }
                },
                actions = {
                    TextButton(onClick = {
                        biasX = rawX
                        biasY = rawY
                        if (!hasSensor) {
                            rawX = 0f
                            rawY = 0f
                        }
                    }) { Text("校准归零") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            QfSurface(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (isLevel) Icons.Default.CheckCircle else Icons.Default.ScreenRotation,
                            contentDescription = statusTitle,
                            tint = statusColor,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            statusTitle,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusColor
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "综合倾斜 ${"%.2f".format(totalTilt)}°",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))

                    val ringColor = MaterialTheme.colorScheme.outline
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.18f)
                    ) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val radius = min(size.width, size.height) * 0.44f
                        drawCircle(ringColor.copy(alpha = 0.65f), radius, center, style = Stroke(2.5.dp.toPx()))
                        drawCircle(ringColor.copy(alpha = 0.35f), radius * 0.66f, center, style = Stroke(1.5.dp.toPx()))
                        drawCircle(ringColor.copy(alpha = 0.35f), radius * 0.33f, center, style = Stroke(1.5.dp.toPx()))
                        drawLine(
                            ringColor.copy(alpha = 0.55f),
                            Offset(center.x - radius, center.y),
                            Offset(center.x + radius, center.y),
                            strokeWidth = 1.5.dp.toPx()
                        )
                        drawLine(
                            ringColor.copy(alpha = 0.55f),
                            Offset(center.x, center.y - radius),
                            Offset(center.x, center.y + radius),
                            strokeWidth = 1.5.dp.toPx()
                        )
                        drawCircle(
                            statusColor.copy(alpha = 0.35f),
                            radius * 0.12f,
                            center,
                            style = Stroke(2.dp.toPx())
                        )
                        val nx = (angleX / 15f).coerceIn(-1f, 1f)
                        val ny = (angleY / 15f).coerceIn(-1f, 1f)
                        val bubble = Offset(
                            center.x + nx * radius * 0.74f,
                            center.y - ny * radius * 0.74f
                        )
                        drawCircle(statusColor.copy(alpha = 0.22f), radius * 0.20f, bubble)
                        drawCircle(statusColor, radius * 0.15f, bubble)
                        drawCircle(
                            Color.White.copy(alpha = 0.6f),
                            radius * 0.045f,
                            Offset(bubble.x - radius * 0.05f, bubble.y - radius * 0.05f)
                        )
                    }
                    Text(
                        if (hasSensor) {
                            if (sensorReady) "实时读取加速度传感器 · $accuracyLabel"
                            else "正在等待传感器数据…"
                        } else {
                            "未检测到加速度传感器，可用下方滑块手动模拟"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AngleTile("X 轴倾角", angleX, Modifier.weight(1f))
                AngleTile("Y 轴倾角", angleY, Modifier.weight(1f))
            }

            if (!hasSensor) {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("手动模拟", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("X 轴倾斜", style = MaterialTheme.typography.labelLarge)
                        QfSlider(
                            value = rawX,
                            onValueChange = { rawX = it; biasX = 0f },
                            valueRange = -45f..45f,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Y 轴倾斜", style = MaterialTheme.typography.labelLarge)
                        QfSlider(
                            value = rawY,
                            onValueChange = { rawY = it; biasY = 0f },
                            valueRange = -45f..45f,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            MochiListCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("使用说明", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "把手机平放在桌面或被测表面上，气泡接近中心且倾角小于 1° 时判定为水平。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "桌面不完全水平时，可先把手机放在该表面，再点右上角「校准归零」把当前角度设为基准。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = {
                            biasX = rawX
                            biasY = rawY
                        }) { Text("校准归零") }
                        TextButton(onClick = {
                            biasX = 0f
                            biasY = 0f
                            if (!hasSensor) {
                                rawX = 0f
                                rawY = 0f
                            }
                        }) { Text("恢复默认") }
                    }
                }
            }
        }
    }
}

@Composable
private fun AngleTile(label: String, value: Float, modifier: Modifier = Modifier) {
    MochiListCard(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(
                "%+.1f°".format(value),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = if (abs(value) < 1f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}