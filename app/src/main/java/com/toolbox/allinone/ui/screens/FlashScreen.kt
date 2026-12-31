package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.theme.QfSurface
import com.toolbox.allinone.ui.theme.QfTopAppBar

import android.app.Activity
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material3.*
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.toolbox.allinone.ui.theme.QfSlider as Slider
import com.toolbox.allinone.ui.theme.QfSlider
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.basic.MochiChip



private val flashModeNames = listOf("常亮", "SOS 求救", "爆闪")

private val sosSteps: List<Pair<Boolean, Long>> = buildList {
    val dot = 180L
    val dash = 540L
    val gap = 160L
    val letterGap = 420L
    val messageGap = 1000L
    fun pulse(onMs: Long) {
        add(true to onMs)
        add(false to gap)
    }
    repeat(3) { pulse(dot) }
    add(false to letterGap)
    repeat(3) { pulse(dash) }
    add(false to letterGap)
    repeat(3) { pulse(dot) }
    add(false to messageGap)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlashScreen(navController: NavController) {
    val context = LocalContext.current
    val view = LocalView.current
    val cameraManager = remember {
        context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    }
    val flashId = remember(cameraManager) {
        runCatching {
            val cm = cameraManager ?: return@runCatching null
            cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }
    val hasFlash = flashId != null
    var isOn by remember { mutableStateOf(false) }
    var mode by remember { mutableIntStateOf(0) }
    var strobeMs by remember { mutableFloatStateOf(180f) }
    var error by remember { mutableStateOf<String?>(null) }
    var screenLight by remember { mutableStateOf(false) }
    val currentStrobeMs by rememberUpdatedState(strobeMs)

    fun setTorch(on: Boolean): Boolean {
        val id = flashId ?: return false
        return runCatching {
            cameraManager?.setTorchMode(id, on)
            true
        }.getOrElse { e ->
            if (on) {
                error = "闪光灯不可用：${e.message ?: "可能正被相机占用"}"
                isOn = false
            }
            false
        }
    }

    LaunchedEffect(isOn, mode, flashId, screenLight) {
        if (flashId == null || screenLight) return@LaunchedEffect
        if (!isOn) {
            runCatching { cameraManager?.setTorchMode(flashId, false) }
            return@LaunchedEffect
        }
        try {
            when (mode) {
                0 -> {
                    setTorch(true)
                    awaitCancellation()
                }
                1 -> {
                    while (isActive) {
                        for ((on, duration) in sosSteps) {
                            if (!isActive) break
                            setTorch(on)
                            delay(duration)
                        }
                    }
                }
                else -> {
                    while (isActive) {
                        val half = (currentStrobeMs / 2f).toLong().coerceAtLeast(20L)
                        setTorch(true)
                        delay(half)
                        setTorch(false)
                        delay(half)
                    }
                }
            }
        } finally {
            runCatching { cameraManager?.setTorchMode(flashId, false) }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { flashId?.let { cameraManager?.setTorchMode(it, false) } }
        }
    }

    DisposableEffect(screenLight) {
        val window = (context as? Activity)?.window
        val originalBrightness = window?.attributes?.screenBrightness ?: -1f
        if (screenLight) {
            view.keepScreenOn = true
            window?.let { w ->
                val lp = w.attributes
                lp.screenBrightness = 1f
                w.attributes = lp
            }
        }
        onDispose {
            view.keepScreenOn = false
            window?.let { w ->
                val lp = w.attributes
                lp.screenBrightness = originalBrightness
                w.attributes = lp
            }
        }
    }

    val statusTitle = when {
        !hasFlash -> "无闪光灯"
        !isOn -> "已关闭"
        mode == 0 -> "已开启"
        mode == 1 -> "SOS 发送中"
        else -> "爆闪中"
    }
    val statusHint = when {
        !hasFlash -> "此设备没有可用闪光灯，可以使用下方屏幕白光照明。"
        !isOn -> "点击下方按钮开启；可在常亮、SOS 与爆闪间切换。"
        mode == 0 -> "手电筒保持常亮，离开页面会自动关闭。"
        mode == 1 -> "按三短、三长、三短的国际求救节奏循环闪烁。"
        else -> "按设定周期快速频闪，适合应急提示或补光。"
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                QfTopAppBar(
                    title = { Text("手电筒") },
                    navigationIcon = {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(Icons.Default.ArrowBack, "返回")
                        }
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (hasFlash) {
                    IconButton(
                        onClick = {
                            error = null
                            isOn = !isOn
                        },
                        modifier = Modifier
                            .size(156.dp)
                            .clip(CircleShape)
                            .background(
                                if (isOn) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                    ) {
                        Icon(
                            if (isOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                            contentDescription = if (isOn) "关闭" else "开启",
                            modifier = Modifier.size(76.dp),
                            tint = if (isOn) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        statusTitle,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isOn) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        statusHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    QfSurface(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("发光模式", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                flashModeNames.forEachIndexed { index, label ->
                                    MochiChip(
                                        label = label,
                                        selected = mode == index,
                                        onClick = { mode = index; error = null },
                                    )
                                }
                            }
                            if (mode == 2) {
                                Text(
                                    "频闪周期 ${strobeMs.toInt()} ms",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                QfSlider(
                                    value = strobeMs,
                                    onValueChange = { strobeMs = it },
                                    valueRange = 80f..500f,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else if (mode == 1) {
                                Text(
                                    "三短 · 三长 · 三短，每轮之间留出短暂间隔。",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.FlashlightOff,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text("此设备没有闪光灯", fontWeight = FontWeight.SemiBold)
                        Text(
                            statusHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                error?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                }

                OutlinedButton(
                    onClick = {
                        isOn = false
                        error = null
                        screenLight = true
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Icon(Icons.Default.BrightnessHigh, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("打开屏幕白光")
                }

                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("提示", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "屏幕白光会把屏幕亮度调到最高并保持常亮，点击白色区域即可关闭；长时间连续使用手电筒或屏幕白光会增加耗电与发热。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (screenLight) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White)
                    .clickable { screenLight = false },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "屏幕白光照明中\n点击任意位置关闭",
                    color = Color(0xFF8A8A8A),
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}