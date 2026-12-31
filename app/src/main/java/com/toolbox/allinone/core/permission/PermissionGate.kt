package com.toolbox.allinone.core.permission

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.hjq.permissions.XXPermissions
import com.hjq.permissions.OnPermissionCallback
import com.hjq.permissions.permission.PermissionLists
import com.hjq.permissions.permission.base.IPermission
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton

/**
 * Shows a friendly capability explanation when a feature needs permissions.
 * 首次进入且从未请求过时直接弹系统授权框；拒绝后保留「再次授权 / 去系统设置」入口，
 * 永久拒绝（系统不再弹框）时自动改为跳系统应用设置，避免点了没反应。
 * Dismissing the dialog never blocks the feature from rendering.
 */
@Composable
fun ModulePermissionGate(
    requirement: PermissionCenter.Requirement,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showDialog by remember(requirement.module) { mutableStateOf(false) }
    var permissionDialogShown by remember(requirement.module) { mutableStateOf(false) }
    var deniedPermanently by remember(requirement.module) { mutableStateOf(false) }
    var pendingSpecial by remember(requirement.module) { mutableStateOf(false) }

    fun openNextSpecial(): Boolean {
        val sdk = android.os.Build.VERSION.SDK_INT
        if (requirement.needsExactAlarm && !PermissionCenter.exactAlarmAllowed(context)) {
            PermissionCenter.openExactAlarmSettings(context)
            return true
        }
        if (requirement.needsFullScreenIntent && !PermissionCenter.fullScreenIntentAllowed(context)) {
            PermissionCenter.openFullScreenIntentSettings(context)
            return true
        }
        if (requirement.needsAllFilesAccess && !PermissionCenter.allFilesAccessAllowed(context)) {
            PermissionCenter.openAllFilesSettings(context)
            return true
        }
        if (requirement.needsInstallUnknownApps && !PermissionCenter.installUnknownAppsAllowed(context)) {
            PermissionCenter.openInstallUnknownAppsSettings(context)
            return true
        }
        return false
    }

    fun refresh() {
        val satisfied = PermissionCenter.isSatisfied(context, requirement)
        if (satisfied) {
            showDialog = false
            deniedPermanently = false
            permissionDialogShown = false
        } else {
            val missing = PermissionCenter.missingRuntimePermissions(context, requirement)
            deniedPermanently = missing.any { PermissionCenter.isPermanentlyDenied(context, it) }
        }
    }

    DisposableEffect(lifecycleOwner, requirement.module) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refresh()
                if (pendingSpecial) {
                    pendingSpecial = false
                    if (PermissionCenter.runtimeSatisfied(context, requirement)) {
                        // 精确闹钟 / 全屏提醒往往是两个设置页：从第一个返回后继续打开下一个
                        if (openNextSpecial()) pendingSpecial = true
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // R75 #29：运行时权限统一走 XXPermissions 28.3。
    // 它会按 Android 版本自动把权限映射到对应的底层权限（如定位 / 附近设备 / 通知 / 媒体权限），
    // 并处理「拒绝一次」「永久拒绝不再弹窗」等不同系统行为，避免旧 launcher 在某些机型上不弹窗。
    fun launchXxRequest(missing: List<String>) {
        val mapped = missing.mapNotNull { name -> xxPermissionFor(name) }
        missing.forEach { PermissionCenter.markPermissionRequested(context, it) }
        if (mapped.isEmpty()) {
            deniedPermanently = true
            showDialog = true
            permissionDialogShown = true
            return
        }
        val activity = context.findActivity()
        val request = if (activity != null) XXPermissions.with(activity) else XXPermissions.with(context)
        request.permissions(mapped).request(object : OnPermissionCallback {
            override fun onPermissionResult(grantedList: List<IPermission>, deniedList: List<IPermission>) {
                val stillMissing = PermissionCenter.missingRuntimePermissions(context, requirement)
                if (PermissionCenter.runtimeSatisfied(context, requirement)) {
                    // 运行时权限齐了 → 继续处理精确闹钟 / 全屏提醒等特殊设置
                    showDialog = false
                    deniedPermanently = false
                    if (openNextSpecial()) {
                        pendingSpecial = true
                    }
                } else {
                    deniedPermanently = if (activity != null && deniedList.isNotEmpty()) {
                        XXPermissions.isDoNotAskAgainPermissions(activity, deniedList) ||
                            stillMissing.any { PermissionCenter.isPermanentlyDenied(context, it) }
                    } else {
                        stillMissing.any { PermissionCenter.isPermanentlyDenied(context, it) }
                    }
                    showDialog = true
                    permissionDialogShown = true
                }
            }
        })
    }

    fun requestRuntimeOrSettings() {
        val missing = PermissionCenter.missingRuntimePermissions(context, requirement)
        if (PermissionCenter.runtimeSatisfied(context, requirement)) {
            showDialog = false
            if (openNextSpecial()) pendingSpecial = true
            return
        }
        val permanent = missing.any { PermissionCenter.isPermanentlyDenied(context, it) }
        if (permanent) {
            deniedPermanently = true
            showDialog = false
            PermissionCenter.openPermissionSettings(context, missing)
            return
        }
        launchXxRequest(missing)
    }

    LaunchedEffect(requirement.module) {
        refresh()
        if (PermissionCenter.isSatisfied(context, requirement)) return@LaunchedEffect
        val missing = PermissionCenter.missingRuntimePermissions(context, requirement)
        val neverAsked = missing.isNotEmpty() && missing.none { PermissionCenter.wasPermissionRequested(context, it) }
        if (neverAsked) {
            // 首次进入：直接弹系统授权，避免"需要权限但没弹出来"
            launchXxRequest(missing)
        } else if (missing.isNotEmpty() || PermissionCenter.specialSatisfied(context, requirement).not()) {
            // 之前拒绝或只差特殊权限：显示说明/去设置入口（每次进入只自动提示一次）
            if (!permissionDialogShown) {
                showDialog = true
                permissionDialogShown = true
            }
        }
    }

    content()

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (deniedPermanently) "权限已被系统禁止再次弹窗" else requirement.title) },
            text = {
                Text(
                    when {
                        deniedPermanently ->
                            "系统不会再次显示授权弹窗。请前往「应用设置 → 权限」手动允许，返回后会自动生效。\n\n" + requirement.reason
                        PermissionCenter.missingRuntimePermissions(context, requirement).isNotEmpty() ->
                            "还没有授予所需权限，可能被拒绝了一次。可以再次点击授权；如果系统不再弹窗，请到应用设置手动开启。\n\n" + requirement.reason
                        else -> requirement.reason
                    }
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (deniedPermanently) {
                        showDialog = false
                        PermissionCenter.openPermissionSettings(
                            context,
                            PermissionCenter.missingRuntimePermissions(context, requirement),
                        )
                    } else {
                        showDialog = false
                        requestRuntimeOrSettings()
                    }
                }) { Text(if (deniedPermanently) "前往系统设置" else "去授权") }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("暂不") }
            }
        )
    }
}

/** XXPermissions 28.3 用 IPermission 描述权限；这里把 PermissionCenter 的 Manifest 字符串映射过去。 */
private fun xxPermissionFor(name: String): IPermission? = when (name) {
    android.Manifest.permission.CAMERA -> PermissionLists.getCameraPermission()
    android.Manifest.permission.RECORD_AUDIO -> PermissionLists.getRecordAudioPermission()
    android.Manifest.permission.READ_MEDIA_AUDIO -> PermissionLists.getReadMediaAudioPermission()
    android.Manifest.permission.READ_EXTERNAL_STORAGE -> PermissionLists.getReadExternalStoragePermission()
    android.Manifest.permission.WRITE_EXTERNAL_STORAGE -> PermissionLists.getWriteExternalStoragePermission()
    android.Manifest.permission.POST_NOTIFICATIONS -> PermissionLists.getPostNotificationsPermission()
    android.Manifest.permission.ACTIVITY_RECOGNITION -> PermissionLists.getActivityRecognitionPermission()
    android.Manifest.permission.ACCESS_FINE_LOCATION -> PermissionLists.getAccessFineLocationPermission()
    android.Manifest.permission.ACCESS_COARSE_LOCATION -> PermissionLists.getAccessCoarseLocationPermission()
    else -> null
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
