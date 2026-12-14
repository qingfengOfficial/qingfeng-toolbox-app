package com.toolbox.allinone.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Paint as AndroidPaint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Straighten
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Scaffold
import com.toolbox.allinone.ui.theme.QfSlider as Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.NativeSurfaceCard
import com.toolbox.allinone.ui.theme.QfCapabilityPanel
import com.toolbox.allinone.ui.theme.QfSectionHeader
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sqrt

private enum class PhoneLabMode(
    val label: String,
    val hint: String,
) {
    RULER("屏幕尺子", "用系统 DPI 画毫米刻度，可用银行卡校准"),
    SOUND("分贝仪", "读取麦克风 RMS 并换算相对声压级"),
    SCREEN("屏幕检测", "纯色、灰阶与触摸网格，检查坏点和触控盲区"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneLabScreen(navController: NavController) {
    var modeName by rememberSaveable { mutableStateOf(PhoneLabMode.RULER.name) }
    val mode = remember(modeName) {
        PhoneLabMode.values().firstOrNull { it.name == modeName } ?: PhoneLabMode.RULER
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("手机检测", fontWeight = FontWeight.Bold)
                        Text("尺子 · 分贝仪 · 屏幕检测", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                FeatureHero(
                    title = "把手机变成测量工具",
                    subtitle = "尺子、分贝仪和屏幕检测都在本机运行；不录音上传，不读取无关内容。",
                    icon = Icons.Default.Straighten,
                    eyebrow = "手机与检测",
                )
            }
            item {
                QfCapabilityPanel(
                    listOf("毫米刻度", "银行卡校准", "RMS 分贝", "峰值/平均", "纯色/灰阶", "触摸网格"),
                    status = "本地传感器与屏幕",
                )
            }
            item { QfSectionHeader("检测工具", "先选工具，再按页面说明操作") }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PhoneLabMode.values().forEach { item ->
                        FilterChip(
                            selected = mode == item,
                            onClick = { modeName = item.name },
                            label = { Text(item.label) },
                            leadingIcon = {
                                Icon(
                                    when (item) {
                                        PhoneLabMode.RULER -> Icons.Default.Straighten
                                        PhoneLabMode.SOUND -> Icons.Default.Mic
                                        PhoneLabMode.SCREEN -> Icons.Default.ScreenRotation
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                        )
                    }
                }
            }
            item {
                Text(mode.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            when (mode) {
                PhoneLabMode.RULER -> item { RulerPanel() }
                PhoneLabMode.SOUND -> item { SoundMeterPanel() }
                PhoneLabMode.SCREEN -> item { ScreenTestPanel() }
            }
        }
    }
}

@Composable
private fun RulerPanel() {
    val context = LocalContext.current
    val density = LocalDensity.current
    val metrics = context.resources.displayMetrics
    val systemXdpi = metrics.xdpi.takeIf { it in 80f..1200f } ?: metrics.densityDpi.toFloat()
    val systemYdpi = metrics.ydpi.takeIf { it in 80f..1200f } ?: metrics.densityDpi.toFloat()
    var calibration by rememberSaveable { mutableFloatStateOf(1f) }
    val mmX = systemXdpi / 25.4f * calibration
    val mmY = systemYdpi / 25.4f * calibration
    val cardWidthDp = with(density) { (85.6f * mmX).toDp() }

    NativeSurfaceCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("横向尺", fontWeight = FontWeight.SemiBold)
            Text("短刻度 1 mm，长刻度 1 cm；刻度从左侧 0 开始。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val widthPx = with(density) { maxWidth.toPx() }
                Canvas(Modifier.fillMaxWidth().height(92.dp)) {
                    drawRulerHorizontal(widthPx, mmX)
                }
            }
            Text("纵向尺", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
            Canvas(Modifier.width(92.dp).height(320.dp)) {
                drawRulerVertical(mmY)
            }
            Text("校准", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
            Text(
                "把一张银行卡（标准宽 85.6 mm）横放在上方尺子旁，调整校准，直到 0–85.6 mm 的刻度与卡宽一致。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("校准系数", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(8.dp))
                Text("${(calibration * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            Slider(value = calibration, onValueChange = { calibration = it }, valueRange = 0.80f..1.20f)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { calibration = 1f }, modifier = Modifier.weight(1f)) { Text("恢复系统 DPI") }
                OutlinedButton(onClick = { calibration = (calibration - 0.005f).coerceAtLeast(0.80f) }, modifier = Modifier.weight(1f)) { Text("刻度偏大？") }
            }
            Text(
                "系统报告：${systemXdpi.roundToInt()} xdpi / ${systemYdpi.roundToInt()} ydpi；当前银行卡宽约 ${cardWidthDp.value.roundToInt()} dp。不同机型的 DPI 可能不准，所以必须用实物校准。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text("屏幕尺子只适合粗略测量，不替代卷尺或专业量具。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRulerHorizontal(widthPx: Float, mmPx: Float) {
    if (mmPx <= 0.2f) return
    val lineColor = Color(0xFF546E7A)
    val textColor = Color(0xFF37474F)
    val textPaint = AndroidPaint().apply {
        isAntiAlias = true
        color = textColor.toArgb()
        textSize = 10.sp.toPx()
    }
    val baseline = size.height - 1f
    drawLine(lineColor, Offset(0f, baseline), Offset(widthPx.coerceAtMost(size.width), baseline), strokeWidth = 1.5f)
    val maxMm = (widthPx / mmPx).roundToInt().coerceAtMost(400)
    for (mm in 0..maxMm) {
        val x = mm * mmPx
        if (x > size.width) break
        val tick = when {
            mm % 10 == 0 -> 34f
            mm % 5 == 0 -> 24f
            else -> 13f
        }
        drawLine(lineColor, Offset(x, baseline), Offset(x, baseline - tick), strokeWidth = if (mm % 10 == 0) 1.6f else 1f)
        if (mm % 10 == 0) {
            drawContext.canvas.nativeCanvas.drawText("${mm / 10}", x + 2f, baseline - 38f, textPaint)
        }
    }
    drawContext.canvas.nativeCanvas.drawText("cm", 2f, 16f, textPaint)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRulerVertical(mmPx: Float) {
    if (mmPx <= 0.2f) return
    val lineColor = Color(0xFF546E7A)
    val textColor = Color(0xFF37474F)
    val textPaint = AndroidPaint().apply {
        isAntiAlias = true
        color = textColor.toArgb()
        textSize = 10.sp.toPx()
    }
    val left = 1f
    drawLine(lineColor, Offset(left, 0f), Offset(left, size.height), strokeWidth = 1.5f)
    val maxMm = (size.height / mmPx).roundToInt().coerceAtMost(500)
    for (mm in 0..maxMm) {
        val y = mm * mmPx
        if (y > size.height) break
        val tick = when {
            mm % 10 == 0 -> 30f
            mm % 5 == 0 -> 21f
            else -> 11f
        }
        drawLine(lineColor, Offset(left, y), Offset(left + tick, y), strokeWidth = if (mm % 10 == 0) 1.6f else 1f)
        if (mm % 10 == 0) {
            drawContext.canvas.nativeCanvas.drawText("${mm / 10}", left + 34f, y + 4f, textPaint)
        }
    }
    drawContext.canvas.nativeCanvas.drawText("cm", left + 34f, 12f, textPaint)
}

@Composable
private fun SoundMeterPanel() {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(hasMicPermission(context)) }
    var running by remember { mutableStateOf(false) }
    var db by remember { mutableFloatStateOf(0f) }
    var peak by remember { mutableFloatStateOf(0f) }
    var average by remember { mutableFloatStateOf(0f) }
    var samples by remember { mutableIntStateOf(0) }
    var calibration by rememberSaveable { mutableFloatStateOf(94f) }
    var resetToken by remember { mutableIntStateOf(0) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var initializing by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        if (!ok) errorText = "需要麦克风权限才能读取环境声压；不会保存录音。"
    }

    LaunchedEffect(running, granted, resetToken) {
        if (!running || !granted) return@LaunchedEffect
        errorText = null
        initializing = true
        val sampleRate = 44_100
        val minBuffer = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        var record: AudioRecord? = null
        try {
            val bufferSize = if (minBuffer > 0) maxOf(minBuffer, 4096) else 8192
            val recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize,
            )
            record = recorder
            if (recorder.state != AudioRecord.STATE_INITIALIZED) throw IllegalStateException("麦克风初始化失败，可能被其他应用占用")
            recorder.startRecording()
            if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) throw IllegalStateException("麦克风没有开始录音")
            val buffer = ShortArray(2048)
            var localPeak = 0.0
            var sum = 0.0
            var count = 0
            while (isActive && running) {
                val read = recorder.read(buffer, 0, buffer.size)
                if (read <= 0) {
                    if (read == AudioRecord.ERROR_INVALID_OPERATION || read == AudioRecord.ERROR_BAD_VALUE) {
                        errorText = "读取麦克风失败（错误码 $read）"
                        break
                    }
                    delay(30)
                    continue
                }
                var square = 0.0
                for (i in 0 until read) {
                    val v = buffer[i] / 32768.0
                    square += v * v
                }
                val rms = sqrt(square / read)
                val current = (20.0 * log10(rms.coerceAtLeast(1e-7)) + calibration).coerceIn(0.0, 140.0)
                localPeak = maxOf(localPeak, current)
                sum += current
                count++
                db = current.toFloat()
                peak = localPeak.toFloat()
                average = (sum / count).toFloat()
                samples = count
                delay(55L)
            }
        } catch (t: Throwable) {
            errorText = "分贝仪启动失败：${t.message ?: t.javaClass.simpleName}"
        } finally {
            initializing = false
            runCatching { record?.stop() }
            runCatching { record?.release() }
        }
    }

    val color = when {
        db >= 95f -> MaterialTheme.colorScheme.error
        db >= 80f -> Color(0xFFEF6C00)
        db >= 60f -> Color(0xFF2E7D32)
        else -> MaterialTheme.colorScheme.primary
    }

    NativeSurfaceCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("当前声压级", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(if (running) db.roundToInt().toString() else "—", fontSize = 52.sp, fontWeight = FontWeight.Bold, color = color)
                        Text(" dB", style = MaterialTheme.typography.titleMedium, color = color, modifier = Modifier.padding(bottom = 8.dp))
                    }
                }
                if (initializing) CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.dp)
            }
            Box(Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                Box(
                    Modifier.fillMaxHeight().fillMaxWidth(fraction = ((db - 30f) / 90f).coerceIn(0.02f, 1f))
                        .clip(RoundedCornerShape(8.dp)).background(color),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                StatBox("峰值", if (peak > 0f) "${peak.roundToInt()} dB" else "—", Modifier.weight(1f))
                StatBox("平均", if (samples > 0) "${average.roundToInt()} dB" else "—", Modifier.weight(1f))
                StatBox("采样", if (samples > 0) "$samples 次" else "—", Modifier.weight(1f))
            }
            if (!granted) {
                Text("分贝仪需要麦克风权限。只读取实时振幅，不保存音频。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                Button(onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }, modifier = Modifier.fillMaxWidth()) {
                    Text("授予麦克风权限")
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { running = !running },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(if (running) "停止测量" else "开始测量")
                    }
                    OutlinedButton(
                        onClick = {
                            peak = 0f
                            average = 0f
                            samples = 0
                            resetToken++
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("清零统计") }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("校准偏移", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(8.dp))
                Text("${calibration.roundToInt()} dB", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            Slider(value = calibration, onValueChange = { calibration = it }, valueRange = 70f..110f)
            Text(
                "算法：20·log10(RMS) + 校准偏移。手机麦克风没有声压计校准，读数只用于相对比较，不能作为噪音执法或健康诊断依据。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            errorText?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            if (!running) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

private fun hasMicPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

@Composable
private fun StatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

private enum class ScreenTestKind(val label: String) {
    COLOR("纯色轮播"),
    GRAY("灰阶"),
    GRID("触摸网格"),
}

private val screenTestColors = listOf(
    "白色" to Color.White,
    "黑色" to Color.Black,
    "红色" to Color(0xFFE53935),
    "绿色" to Color(0xFF43A047),
    "蓝色" to Color(0xFF1E88E5),
    "青色" to Color(0xFF00ACC1),
    "品红" to Color(0xFFD81B60),
    "黄色" to Color(0xFFFDD835),
)

private val screenGrayColors = listOf(
    "0%" to Color.Black,
    "10%" to Color(0xFF1A1A1A),
    "25%" to Color(0xFF404040),
    "50%" to Color(0xFF808080),
    "75%" to Color(0xFFBFBFBF),
    "90%" to Color(0xFFE6E6E6),
    "100%" to Color.White,
)

@Composable
private fun ScreenTestPanel() {
    var kindName by rememberSaveable { mutableStateOf(ScreenTestKind.COLOR.name) }
    val kind = remember(kindName) {
        ScreenTestKind.values().firstOrNull { it.name == kindName } ?: ScreenTestKind.COLOR
    }
    var active by remember { mutableStateOf(false) }

    NativeSurfaceCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("测试模式", fontWeight = FontWeight.SemiBold)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            ) {
                ScreenTestKind.values().forEach { item ->
                    FilterChip(
                        selected = kind == item,
                        onClick = { kindName = item.name },
                        label = { Text(item.label) },
                    )
                }
            }
            Text(
                when (kind) {
                    ScreenTestKind.COLOR -> "全屏轮播 8 种纯色，轻触切换下一色；用于检查坏点、漏光和偏色。"
                    ScreenTestKind.GRAY -> "全屏轮播 7 级灰阶，观察暗部层次与色带。"
                    ScreenTestKind.GRID -> "全屏画出 8×16 触摸网格，点过的格子会亮起；用来找触控盲区。"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = { active = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.GridOn, null)
                Spacer(Modifier.width(6.dp))
                Text("进入全屏检测")
            }
            Text("全屏页会隐藏普通界面；点右上角“退出”返回。屏幕检测不会修改系统设置。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    if (active) {
        ScreenTestOverlay(kind = kind, onClose = { active = false })
    }
}

@Composable
private fun ScreenTestOverlay(kind: ScreenTestKind, onClose: () -> Unit) {
    var colorIndex by remember { mutableIntStateOf(0) }
    val colors = if (kind == ScreenTestKind.GRAY) screenGrayColors else screenTestColors
    var touched by remember { mutableStateOf(setOf<Int>()) }
    val current = colors[colorIndex.coerceIn(0, colors.lastIndex)]

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (kind == ScreenTestKind.GRID) Color.Black else current.second)
                .pointerInput(kind, colors.size) {
                    detectTapGestures { offset ->
                        if (kind == ScreenTestKind.GRID) {
                            val columns = 8
                            val rows = 16
                            val column = ((offset.x / size.width) * columns).toInt().coerceIn(0, columns - 1)
                            val row = ((offset.y / size.height) * rows).toInt().coerceIn(0, rows - 1)
                            val index = row * columns + column
                            touched = if (index in touched) touched - index else touched + index
                        } else {
                            colorIndex = (colorIndex + 1) % colors.size
                        }
                    }
                },
        ) {
            if (kind == ScreenTestKind.GRID) {
                Canvas(Modifier.fillMaxSize()) {
                    val columns = 8
                    val rows = 16
                    val cellW = size.width / columns
                    val cellH = size.height / rows
                    touched.forEach { index ->
                        val column = index % columns
                        val row = index / columns
                        drawRect(
                            color = Color(0xFF4FC3F7).copy(alpha = 0.55f),
                            topLeft = Offset(column * cellW, row * cellH),
                            size = Size(cellW, cellH),
                        )
                    }
                    for (column in 0..columns) {
                        drawLine(Color.White.copy(alpha = 0.5f), Offset(column * cellW, 0f), Offset(column * cellW, size.height), 1f)
                    }
                    for (row in 0..rows) {
                        drawLine(Color.White.copy(alpha = 0.5f), Offset(0f, row * cellH), Offset(size.width, row * cellH), 1f)
                    }
                }
            }
            Row(
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (kind == ScreenTestKind.GRID) "触摸网格 · 已点亮 ${touched.size}/128" else "${current.first} · 轻触切换",
                    color = if (kind == ScreenTestKind.GRID || current.first == "黑色") Color.White else Color.Black,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onClose) {
                    Text(
                        "退出",
                        color = if (kind == ScreenTestKind.GRID || current.first == "黑色") Color.White else Color.Black,
                    )
                }
            }
        }
    }
}
