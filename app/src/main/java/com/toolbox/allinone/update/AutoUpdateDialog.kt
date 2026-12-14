package com.toolbox.allinone.update

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.core.AppVersion
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.LifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay

/** 每次 Activity 回到前台时执行一次检查；无更新/离线时不打扰用户。 */
@Composable
fun AutoUpdateDialog(onDismiss: () -> Unit = {}) {
    val context = LocalContext.current
    // MainActivity supplies the Activity context to the root Compose tree.
    // Using its LifecycleOwner avoids pulling in a newer lifecycle-compose API.
    val lifecycleOwner = context as? LifecycleOwner
    var foregroundEntry by remember { mutableIntStateOf(0) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var promptedVersion by remember { mutableStateOf<String?>(null) }
    val currentVersion = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull() ?: AppVersion.NAME
    }

    if (lifecycleOwner != null) {
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) foregroundEntry += 1
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
    }

    LaunchedEffect(foregroundEntry) {
        if (foregroundEntry == 0) return@LaunchedEffect
        delay(900)
        when (val result = Updater.checkDetailed(currentVersion)) {
            is UpdateCheckResult.Available -> {
                // Check again on every foreground entry, but do not reopen the same
                // release dialog after the user has dismissed it in this process.
                if (promptedVersion != result.info.version) {
                    promptedVersion = result.info.version
                    updateInfo = result.info
                }
            }
            is UpdateCheckResult.UpToDate -> Unit
            is UpdateCheckResult.Failed -> {
                android.util.Log.w("QfUpdater", "自动更新检查失败：${result.reason}")
            }
        }
    }

    updateInfo?.let { info ->
        UpdateAvailableDialog(
            info = info,
            currentVersion = currentVersion,
            onDismiss = { updateInfo = null; onDismiss() },
        )
    }
}

@Composable
fun UpdateAvailableDialog(
    info: UpdateInfo,
    currentVersion: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Default.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(12.dp),
                )
            }
        },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("发现新版本", fontWeight = FontWeight.Bold)
                Text(info.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    VersionChip("当前 v$currentVersion")
                    VersionChip("最新 v${info.version}", highlighted = true)
                }
                Text(
                    info.body.ifBlank { "本次版本暂无文字更新说明，请打开发布页面查看详细信息。" },
                    modifier = Modifier.fillMaxWidth().height(220.dp).verticalScroll(rememberScrollState()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("建议在稳定 Wi-Fi 网络下下载，并确认安装包来源。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            Button(onClick = {
                val target = info.downloadUrl ?: info.releaseUrl
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target))) }
                onDismiss()
            }) {
                Text(if (info.downloadUrl != null) "下载 APK" else "查看发布页面")
            }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("稍后") } },
    )
}

@Composable
private fun VersionChip(text: String, highlighted: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
