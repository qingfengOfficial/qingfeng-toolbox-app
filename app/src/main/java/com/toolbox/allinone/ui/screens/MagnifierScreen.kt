package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.theme.QfTopAppBar

import android.Manifest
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
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import kotlin.math.max
import kotlin.math.min
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfSlider as Slider

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MagnifierScreen(navController: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var zoomLevel by remember { mutableFloatStateOf(0f) }
    var cameraControl by remember { mutableStateOf<CameraControl?>(null) }
    var flashlightOn by remember { mutableStateOf(false) }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var hasTorch by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        onDispose {
            runCatching { cameraControl?.enableTorch(false) }
            runCatching { cameraProvider?.unbindAll() }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("放大镜") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, "返回")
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
                Text("需要相机权限", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) { Text("授权") }
            }
            return@Scaffold
        }

        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            // 相机预览
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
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

            cameraError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            }
            // 控制面板
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // 变焦滑块
                    Text("变焦: ${"%.1f".format(1f + zoomLevel * 9f)}x", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    Slider(
                        value = zoomLevel,
                        onValueChange = { newZoom ->
                            zoomLevel = newZoom
                            cameraControl?.setLinearZoom(newZoom)
                        },
                        valueRange = 0f..1f
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("1x", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("10x", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Spacer(Modifier.height(12.dp))

                    // 快捷按钮
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        // 闪光灯
                        FilledTonalIconButton(
                            enabled = hasTorch && cameraControl != null,
                            onClick = {
                            flashlightOn = !flashlightOn
                            runCatching { cameraControl?.enableTorch(flashlightOn) }.onFailure { flashlightOn = false }
                        }) {
                            Icon(
                                if (flashlightOn) Icons.Default.FlashlightOff else Icons.Default.FlashlightOn,
                                "闪光灯"
                            )
                        }
                        // 重置变焦
                        FilledTonalIconButton(onClick = {
                            zoomLevel = 0f
                            cameraControl?.setLinearZoom(0f)
                        }) {
                            Icon(Icons.Default.Refresh, "重置")
                        }
                        // 拍照：把当前预览帧保存到系统相册
                        FilledTonalIconButton(onClick = {
                            val bitmap = previewView?.bitmap
                            if (bitmap == null) {
                                Toast.makeText(context, "当前没有可保存的画面", Toast.LENGTH_SHORT).show()
                            } else {
                                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                                    Toast.makeText(context, "Android 10及以上支持直接保存到系统相册", Toast.LENGTH_SHORT).show()
                                } else runCatching {
                                    val values = ContentValues().apply {
                                        put(MediaStore.Images.Media.DISPLAY_NAME, "qingfeng_magnifier_${System.currentTimeMillis()}.png")
                                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/清风工具箱")
                                            put(MediaStore.Images.Media.IS_PENDING, 1)
                                        }
                                    }
                                    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                                        ?: error("无法创建图片文件")
                                    context.contentResolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                                        ?: error("无法写入图片")
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                        values.clear(); values.put(MediaStore.Images.Media.IS_PENDING, 0)
                                        context.contentResolver.update(uri, values, null, null)
                                    }
                                    Toast.makeText(context, "照片已保存到相册", Toast.LENGTH_SHORT).show()
                                }.onFailure {
                                    Toast.makeText(context, "拍照失败：${it.message ?: "未知错误"}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }) {
                            Icon(Icons.Default.CameraAlt, "拍照")
                        }
                    }
                }
            }
        }
    }
}
