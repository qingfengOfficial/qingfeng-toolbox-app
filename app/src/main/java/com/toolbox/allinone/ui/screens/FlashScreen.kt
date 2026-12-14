package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.theme.QfTopAppBar

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlashScreen(navController: NavController) {
    val context = LocalContext.current
    var isOn by remember { mutableStateOf(false) }
    val hasFlash = remember {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)
    }

    DisposableEffect(Unit) {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        onDispose {
            runCatching {
                val id = cameraManager?.cameraIdList?.firstOrNull { cameraManager.getCameraCharacteristics(it).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
                if (id != null) cameraManager.setTorchMode(id, false)
            }
        }
    }

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("手电筒") },
                navigationIcon = {
                    IconButton(onClick = {
                        // Turn off before leaving
                        try {
                            val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                            val id = cm?.cameraIdList?.firstOrNull { cm.getCameraCharacteristics(it).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
                            if (id != null) cm.setTorchMode(id, false)
                        } catch (_: Exception) {}
                        navController.popBackStack()
                    }) {
                        Icon(Icons.Default.ArrowBack, "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (!hasFlash) {
                Text("此设备没有闪光灯", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
            } else {
                // Big toggle button
                IconButton(
                    onClick = {
                        isOn = !isOn
                        try {
                            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: error("无法获取相机服务")
                            val cameraId = cameraManager.cameraIdList.firstOrNull {
                                cameraManager.getCameraCharacteristics(it).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                            } ?: error("没有可用闪光灯")
                            cameraManager.setTorchMode(cameraId, isOn)
                        } catch (_: Exception) {
                            isOn = !isOn
                        }
                    },
                    modifier = Modifier
                        .size(160.dp)
                        .clip(CircleShape)
                        .background(if (isOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Icon(
                        if (isOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                        contentDescription = if (isOn) "关闭" else "开启",
                        modifier = Modifier.size(80.dp),
                        tint = if (isOn) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(24.dp))

                Text(
                    if (isOn) "已开启" else "已关闭",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    if (isOn) "点击关闭手电筒" else "点击开启手电筒",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
