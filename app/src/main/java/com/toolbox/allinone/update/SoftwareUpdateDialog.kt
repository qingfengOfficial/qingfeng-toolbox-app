package com.toolbox.allinone.update

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.SystemUpdate
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.toolbox.allinone.core.AppVersion
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfPopupDefaults
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import kotlinx.coroutines.launch

/**
 * 统一「软件更新」面板（合并原「本地更新包」与「检查更新」两个入口）：
 * - 主路径：从 GitHub Releases 检查最新版 → 弹窗展示各加速地址延迟并自动选最低延迟 → 应用内下载、校验、安装；
 * - 全程不跳转浏览器/网页；
 * - 本机已有同包名同签名的 APK 时保留为「本机安装包」次级入口，避免重复下载。
 */
@Composable
fun SoftwareUpdateDialog(onDismiss: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var packages by remember { mutableStateOf<List<LocalUpdatePackage>?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    var checkNonce by remember { mutableIntStateOf(0) }
    var checking by remember { mutableStateOf(true) }
    var checkResult by remember { mutableStateOf<UpdateCheckResult?>(null) }
    var showUpdateDialog by remember { mutableStateOf<UpdateInfo?>(null) }
    val currentName = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull() ?: AppVersion.NAME
    }
    val currentCode = remember { LocalUpdate.currentVersionCode(context) }

    fun refreshLocal() {
        scope.launch { packages = LocalUpdate.scan(context) }
    }

    LaunchedEffect(Unit) { refreshLocal() }
    LaunchedEffect(checkNonce) {
        checking = true
        checkResult = Updater.checkDetailed(currentName)
        checking = false
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            importing = true
            message = null
            val pkg = LocalUpdate.importUri(context, uri)
            importing = false
            if (pkg == null) {
                message = "这个文件不是清风工具箱的安装包，或者读取失败"
            } else {
                message = "已导入 ${pkg.displayName}（v${pkg.versionName}）"
                refreshLocal()
            }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 440.dp),
                shape = QfPopupDefaults.dialogShape,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
            ) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .heightIn(max = 660.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                            Icon(
                                Icons.Default.SystemUpdate,
                                null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(11.dp).size(24.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("软件更新", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(
                                "当前 v$currentName（versionCode $currentCode）",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            enabled = !checking,
                            onClick = { checkNonce += 1 },
                            modifier = Modifier.size(36.dp),
                        ) { Icon(Icons.Default.Refresh, "重新检查更新", modifier = Modifier.size(20.dp)) }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.Close, "关闭", modifier = Modifier.size(20.dp))
                        }
                    }

                    Text(
                        "更新包从 GitHub Releases 获取；点击下载后先弹窗显示各加速地址延迟并自动选择最低延迟线路，下载、校验、安装全程在软件内完成，不跳转网页。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(13.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.CloudDownload,
                                    null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp),
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    "GitHub 正式版",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            when {
                                checking -> Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "正在检查 GitHub Releases 最新版本…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                checkResult is UpdateCheckResult.Available -> {
                                    val info = (checkResult as UpdateCheckResult.Available).info
                                    Text(
                                        "发现新版本 v${info.version} · ${info.title}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    info.downloadSizeBytes?.takeIf { it > 0L }?.let { size ->
                                        Text(
                                            "安装包 ${formatUpdateBytes(size)} · 应用内下载安装",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    info.body.trim().takeIf { it.isNotEmpty() }?.let { body ->
                                        Text(
                                            body.take(180) + if (body.length > 180) "…" else "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 4,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Button(
                                            onClick = { showUpdateDialog = info },
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(Icons.Default.InstallMobile, null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("下载并安装")
                                        }
                                        OutlinedButton(
                                            onClick = { checkNonce += 1 },
                                            modifier = Modifier.weight(1f),
                                        ) { Text("重新检查") }
                                    }
                                }
                                checkResult is UpdateCheckResult.UpToDate -> {
                                    val up = checkResult as UpdateCheckResult.UpToDate
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(7.dp))
                                        Text(
                                            if (up.installedIsNewerThanPublished) {
                                                "本机 v${up.installedVersion} 高于仓库公开版本 v${up.latestVersion}；当前版本尚未在 GitHub 发布。"
                                            } else {
                                                "当前已是最新版本 v${up.installedVersion}"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                checkResult is UpdateCheckResult.Failed -> {
                                    Text(
                                        "检查更新失败：${(checkResult as UpdateCheckResult.Failed).reason}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                    OutlinedButton(
                                        onClick = { checkNonce += 1 },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("重试检查")
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        "本机安装包（可选）",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "若手机里已有同包名同签名的 APK，可直接安装；也可以选文件或把 APK 放到 Download/清风工具箱/update 目录。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    val list = packages
                    when {
                        list == null || importing -> Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("正在扫描本地安装包…", style = MaterialTheme.typography.labelSmall)
                        }
                        list.isEmpty() -> Text(
                            "没有找到可用的本机安装包。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        else -> Column(
                            modifier = Modifier.heightIn(max = 190.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            list.forEach { pkg ->
                                LocalPackageRow(pkg) {
                                    if (LocalUpdate.needsInstallPermission(context)) {
                                        message = "请先允许本应用安装未知应用，返回后再点安装"
                                        LocalUpdate.openInstallPermissionSettings(context)
                                    } else {
                                        LocalUpdate.install(context, pkg)
                                            .onSuccess { message = "已交给系统安装程序，请确认安装" }
                                            .onFailure { message = "无法打开安装程序：${it.message ?: "未知错误"}" }
                                    }
                                }
                            }
                        }
                    }

                    message?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (it.contains("不是") || it.contains("无法")) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { picker.launch(arrayOf("*/*")) },
                            enabled = !importing,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.FolderOpen, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("选择 APK 文件")
                        }
                        OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                            Text("关闭")
                        }
                    }
                }
            }
        }
    }

    showUpdateDialog?.let { info ->
        UpdateAvailableDialog(
            info = info,
            currentVersion = currentName,
            onDismiss = { showUpdateDialog = null },
        )
    }
}

@Composable
private fun LocalPackageRow(pkg: LocalUpdatePackage, onInstall: () -> Unit) {
    val usable = pkg.installable
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (usable) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        modifier = Modifier.fillMaxWidth().clickable(enabled = usable) { onInstall() },
    ) {
        Row(Modifier.fillMaxWidth().padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (usable) Icons.Default.InstallMobile else Icons.Default.SdStorage,
                    null,
                    tint = if (usable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    pkg.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "v${pkg.versionName} · ${formatUpdateBytes(pkg.sizeBytes)} · ${pkg.origin.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    LocalUpdate.statusLabel(pkg),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (usable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            }
            if (usable) {
                TextButton(onClick = onInstall) {
                    Text("安装", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}