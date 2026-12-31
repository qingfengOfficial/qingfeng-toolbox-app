package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.theme.QfTopAppBar

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.ContentValues
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraControl
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import com.toolbox.allinone.ui.theme.QfFilledTonalButton as FilledTonalButton
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.toolbox.allinone.core.permission.PermissionCenter
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfSlider as Slider
import com.toolbox.allinone.ui.theme.QfSlider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.basic.MochiChip
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator



@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MagnifierScreen(navController: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var permissionRequested by remember { mutableStateOf(PermissionCenter.wasPermissionRequested(context, Manifest.permission.CAMERA)) }
    var zoomLevel by remember { mutableFloatStateOf(0f) }
    var cameraControl by remember { mutableStateOf<CameraControl?>(null) }
    var flashlightOn by remember { mutableStateOf(false) }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var hasTorch by remember { mutableStateOf(false) }
    var frozenBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var saving by remember { mutableStateOf(false) }
    var retryKey by remember { mutableIntStateOf(0) }

    fun applyLinearZoom(value: Float) {
        zoomLevel = value.coerceIn(0f, 1f)
        cameraControl?.setLinearZoom(zoomLevel)
    }

    fun presetZoom(multiplier: Int) {
        val linear = ((multiplier - 1) / 9f).coerceIn(0f, 1f)
        applyLinearZoom(linear)
    }

    fun toggleFreeze() {
        if (frozenBitmap != null) {
            frozenBitmap = null
            return
        }
        val bitmap = previewView?.bitmap
        if (bitmap == null) {
            Toast.makeText(context, "当前没有可冻结的画面", Toast.LENGTH_SHORT).show()
            return
        }
        frozenBitmap = bitmap
    }

    fun saveFrame() {
        if (saving) return
        val bitmap = frozenBitmap ?: previewView?.bitmap
        if (bitmap == null) {
            Toast.makeText(context, "当前没有可保存的画面", Toast.LENGTH_SHORT).show()
            return
        }
        saving = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { saveMagnifierPng(context, bitmap) }
            }
            result.onSuccess {
                Toast.makeText(context, "图片已保存到 清风工具箱/photos", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "保存失败：${it.message ?: "未知错误"}", Toast.LENGTH_SHORT).show()
            }
            saving = false
        }
    }

    DisposableEffect(lifecycleOwner) {
        onDispose {
            runCatching { cameraControl?.enableTorch(false) }
            runCatching { cameraProvider?.unbindAll() }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        PermissionCenter.markPermissionRequested(context, Manifest.permission.CAMERA)
        permissionRequested = true
        hasPermission = granted
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = PermissionCenter.isRuntimeGranted(context, Manifest.permission.CAMERA)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        // 首次进入直接弹系统授权；永久拒绝后不再重复空弹，改为页面按钮跳系统设置
        if (!hasPermission && !permissionRequested) {
            PermissionCenter.markPermissionRequested(context, Manifest.permission.CAMERA)
            permissionRequested = true
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("放大镜") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, "返回")
                    }
                },
                actions = {
                    if (frozenBitmap != null) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                "画面已冻结",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (!hasPermission) {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.CameraAlt, null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                val permanentlyDenied = PermissionCenter.isPermanentlyDenied(context, Manifest.permission.CAMERA)
                Text(if (permanentlyDenied) "相机权限已被系统禁止再次弹窗" else "需要相机权限", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    if (permanentlyDenied) "请到应用设置 → 权限 → 相机 中允许，返回后自动恢复。"
                    else "首次进入会自动弹窗；如未弹出可点下方按钮再次授权。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = {
                    if (permanentlyDenied) {
                        PermissionCenter.openAppSettings(context)
                    } else {
                        PermissionCenter.markPermissionRequested(context, Manifest.permission.CAMERA)
                        permissionRequested = true
                        permissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                }) { Text(if (permanentlyDenied) "前往系统设置" else "授权") }
            }
            return@Scaffold
        }

        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color.Black)
                    .pointerInput(frozenBitmap) {
                        if (frozenBitmap == null) {
                            detectTransformGestures { _, _, gestureZoom, _ ->
                                val next = (zoomLevel + (gestureZoom - 1f) * 1.6f).coerceIn(0f, 1f)
                                applyLinearZoom(next)
                            }
                        }
                    }
            ) {
                key(retryKey) {
                    AndroidView(
                        factory = { ctx ->
                            PreviewView(ctx).apply {
                                previewView = this
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener({
                                    runCatching {
                                        val provider = cameraProviderFuture.get()
                                        cameraProvider = provider
                                        provider.unbindAll()
                                        val preview = Preview.Builder().build().also {
                                            it.setSurfaceProvider(surfaceProvider)
                                        }
                                        val camera = provider.bindToLifecycle(
                                            lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview
                                        )
                                        cameraControl = camera.cameraControl
                                        hasTorch = camera.cameraInfo.hasFlashUnit()
                                        camera.cameraControl.setLinearZoom(zoomLevel.coerceIn(0f, 1f))
                                        cameraError = null
                                    }.onFailure {
                                        cameraError = "相机初始化失败：${it.message ?: "设备不支持或相机正在被占用"}"
                                    }
                                }, ContextCompat.getMainExecutor(ctx))
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                frozenBitmap?.let { bitmap ->
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "已冻结的放大画面",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                }

                Text(
                    if (frozenBitmap != null) "冻结画面 · 可保存或恢复预览"
                    else "双指缩放 · 点击下方按钮冻结或保存",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                        .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }

            cameraError?.let {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        cameraError = null
                        cameraControl = null
                        previewView = null
                        runCatching { cameraProvider?.unbindAll() }
                        retryKey += 1
                    }) { Text("重试") }
                }
            }

            MochiListCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "变焦 ${"%.1f".format(1f + zoomLevel * 9f)}x",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    QfSlider(
                        value = zoomLevel,
                        onValueChange = { applyLinearZoom(it) },
                        valueRange = 0f..1f,
                        enabled = frozenBitmap == null,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        listOf(1, 2, 5, 10).forEach { multiplier ->
                            val target = ((multiplier - 1) / 9f).coerceIn(0f, 1f)
                            MochiChip(
                                label = "${multiplier}x",
                                selected = kotlin.math.abs(zoomLevel - target) < 0.03f,
                                onClick = { presetZoom(multiplier) },
                                enabled = frozenBitmap == null,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { toggleFreeze() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(if (frozenBitmap != null) Icons.Default.PlayArrow else Icons.Default.AcUnit, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (frozenBitmap != null) "恢复预览" else "冻结画面")
                        }
                        FilledTonalButton(
                            onClick = { saveFrame() },
                            enabled = !saving,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (saving) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.SaveAlt, null, Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("保存图片")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalIconButton(
                            enabled = hasTorch && cameraControl != null,
                            onClick = {
                                flashlightOn = !flashlightOn
                                runCatching { cameraControl?.enableTorch(flashlightOn) }.onFailure { flashlightOn = false }
                            }
                        ) {
                            Icon(if (flashlightOn) Icons.Default.FlashlightOff else Icons.Default.FlashlightOn, "闪光灯")
                        }
                        Spacer(Modifier.width(18.dp))
                        FilledTonalIconButton(onClick = {
                            frozenBitmap = null
                            applyLinearZoom(0f)
                        }) {
                            Icon(Icons.Default.Refresh, "重置变焦")
                        }
                    }
                }
            }
        }
    }
}

private fun saveMagnifierPng(context: Context, bitmap: Bitmap) {
    var savedUri: android.net.Uri? = null
    try {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, "qingfeng_magnifier_${System.currentTimeMillis()}.png")
            put(MediaStore.Downloads.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= 29) {
                put(MediaStore.Downloads.RELATIVE_PATH, "Download/清风工具箱/photos")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
        }
        val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("无法创建图片文件")
        savedUri = uri
        val wrote = context.contentResolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        } ?: false
        if (!wrote) error("PNG 编码失败")
        if (Build.VERSION.SDK_INT >= 29) {
            val publish = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
            context.contentResolver.update(uri, publish, null, null)
        }
    } catch (error: Throwable) {
        savedUri?.let { runCatching { context.contentResolver.delete(it, null, null) } }
        throw error
    }
}