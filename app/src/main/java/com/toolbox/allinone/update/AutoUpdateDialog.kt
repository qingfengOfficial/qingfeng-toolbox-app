package com.toolbox.allinone.update

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.toolbox.allinone.core.AppVersion
import com.toolbox.allinone.feel.QfModalEntrance
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicBoolean
import com.toolbox.allinone.ui.theme.QfPopupDefaults

/**
 * 进程级自动更新检查闸门：一次冷启动进程只自动检查一次。
 *
 * 页面切换、导航重组、Activity 旋转重建、从文件选择器返回都不会重新触发自动检查；
 * 用户想主动检查时仍可从「设置 → 软件更新」进入（不经过本闸门）。
 */
private object AutoUpdateCheckSession {
    private val started = AtomicBoolean(false)

    fun tryBeginAutoCheck(): Boolean = started.compareAndSet(false, true)
}

/**
 * 更新提示状态：
 * - 只记录用户主动点「今日不再提示」的日期与当前安装包时间戳；同一天同一安装包内自动更新提示静默；
 * - 安装新 APK 后安装包时间戳变化，旧安装的“今日不再提示”自动失效，冷启动会重新检测提示；
 * - 不在本机持久化“今天已弹过”：每次冷启动只检查一次，有更新仍会正常提示；
 * - 手动「设置 → 软件更新」检查不受这里限制。
 */
internal object AutoUpdatePromptStore {
    private const val PREFS = "qf_update_prompt"
    private const val KEY_SNOOZE_DATE = "snooze_date"
    private const val KEY_SNOOZE_BUILD_TIME = "snooze_build_time"

    private fun today(): String = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())

    private fun buildTime(context: Context): Long = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
    }.getOrDefault(0L)

    fun isSnoozedToday(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getString(KEY_SNOOZE_DATE, null) == today() &&
            prefs.getLong(KEY_SNOOZE_BUILD_TIME, -1L) == buildTime(context)
    }

    fun snoozeToday(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_SNOOZE_DATE, today())
            .putLong(KEY_SNOOZE_BUILD_TIME, buildTime(context))
            .apply()
    }
}

/**
 * 冷启动自动更新检查：只在进程内第一次进入前台时检查一次。
 *
 * 修复旧逻辑的问题：
 * 1. 旧实现把 LifecycleObserver 挂在 Activity 上并在每次 ON_RESUME 检查；页面切换/重建或
 *    Compose 子树重入时 observer 会立刻收到当前 RESUMED 状态，导致更新弹窗反复弹出。
 * 2. 进程级闸门保证一次冷启动只自动检查并提示一次；用户未选「今日不再提示」时，下次冷启动
 *    仍会正常检测并提示，不被“今天已弹过”的持久化标记静默。
 */
@Composable
fun AutoUpdateDialog(onDismiss: () -> Unit = {}) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var foregroundEntry by remember { mutableIntStateOf(0) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    val currentVersion = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull() ?: AppVersion.NAME
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) foregroundEntry += 1
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(foregroundEntry) {
        if (foregroundEntry == 0) return@LaunchedEffect
        // 用户今天已选「今日不再提示」：直接跳过自动检查，不消耗本次进程检查闸门，次日回到前台仍会检查。
        if (AutoUpdatePromptStore.isSnoozedToday(context)) {
            com.toolbox.allinone.core.log.QfLog.i("QfUpdater", "自动更新检查跳过：今日已选择不再提示")
            return@LaunchedEffect
        }
        // 进程内只允许一次自动检查；任何页面切换或重组都不会再进入。
        if (!AutoUpdateCheckSession.tryBeginAutoCheck()) return@LaunchedEffect
        com.toolbox.allinone.core.log.QfLog.i("QfUpdater", "自动更新检查开始：当前版本 $currentVersion")
        delay(300)
        when (val result = Updater.checkDetailed(currentVersion)) {
            is UpdateCheckResult.Available -> {
                com.toolbox.allinone.core.log.QfLog.i("QfUpdater", "自动更新检查发现新版本：${result.info.version}")
                // 进程级闸门已保证本次冷启动只提示一次；这里直接展示，不再被“今日已弹过”拦截。
                updateInfo = result.info
            }
            is UpdateCheckResult.UpToDate -> {
                com.toolbox.allinone.core.log.QfLog.i("QfUpdater", "自动更新检查完成：已是最新版本")
            }
            is UpdateCheckResult.Failed -> {
                com.toolbox.allinone.core.log.QfLog.w("QfUpdater", "自动更新检查失败：${result.reason}")
                android.util.Log.w("QfUpdater", "自动更新检查失败：${result.reason}")
            }
        }
    }

    updateInfo?.let { info ->
        UpdateAvailableDialog(
            info = info,
            currentVersion = currentVersion,
            onDismiss = { updateInfo = null; onDismiss() },
            onSnoozeToday = {
                AutoUpdatePromptStore.snoozeToday(context)
                updateInfo = null
                onDismiss()
            },
        )
    }
}

@Composable
fun UpdateAvailableDialog(
    info: UpdateInfo,
    currentVersion: String,
    onDismiss: () -> Unit,
    onSnoozeToday: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val controller = remember(info.version, info.downloadUrl) { UpdateDownloadController(context) }
    val state by controller.state.collectAsState()

    DisposableEffect(controller) {
        onDispose { controller.dispose() }
    }
    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) controller.onHostResume()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var closing by remember { mutableStateOf(false) }
    val closeDialog: () -> Unit = {
        if (!closing) {
            if (state.status == UpdateDownloadStatus.DOWNLOADING || state.status == UpdateDownloadStatus.PREPARING) {
                controller.pause()
            }
            // 先播 150ms 反向退场，动画结束后再由 QfModalEntrance 回调 onDismiss 卸载
            closing = true
        }
    }

    Dialog(
        onDismissRequest = closeDialog,
        // 更新下载/探活期间只能通过右上角关闭按钮或底部操作显式结束，点卡片外空白与返回键都不打断。
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
            dismissOnBackPress = false,
        ),
    ) {
        Box(
            modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            QfModalEntrance(
                open = !closing,
                onCloseComplete = onDismiss,
                // Dialog 自带平台遮罩，这里只做面板入场/退场，避免双层遮罩叠加
                showScrim = false,
            ) {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 440.dp),
                shape = QfPopupDefaults.dialogShape,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Icon(
                                imageVector = Icons.Default.SystemUpdate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(11.dp).size(26.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text("发现新版本", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(
                                info.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = closeDialog, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "关闭", modifier = Modifier.size(20.dp))
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        VersionChip("当前 v$currentVersion")
                        VersionChip("最新 v${info.version}", highlighted = true)
                        info.downloadSizeBytes?.takeIf { it > 0L }?.let { VersionChip(formatUpdateBytes(it)) }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "更新内容",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                        ) {
                            Text(
                                info.body.ifBlank { "本次版本暂无文字更新说明，请打开发布页面查看详细信息。" },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 168.dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(12.dp),
                                style = MaterialTheme.typography.bodySmall,
                                lineHeight = 19.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (state.status == UpdateDownloadStatus.IDLE) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Default.CloudDownload,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        "GitHub 加速下载（先探活选最快）",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        if (info.downloadUrl != null) {
                                            "点击下载后先弹窗显示每条加速地址的真实延迟，自动选择最低延迟线路；下载、校验与安装全程在应用内完成，支持断点续传。"
                                        } else {
                                            "该版本暂未提供 APK 安装包，请稍后重试检查更新。"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        lineHeight = 17.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        UpdateDownloadPanel(state)
                    }

                    UpdateDialogActions(
                        info = info,
                        state = state,
                        controller = controller,
                        closeDialog = closeDialog,
                        onSnoozeToday = onSnoozeToday,
                    )
                }
            }
            }
        }
    }
}

@Composable
private fun UpdateDownloadPanel(state: UpdateDownloadUiState) {
    val primary = MaterialTheme.colorScheme.primary
    val statusText = when (state.status) {
        UpdateDownloadStatus.PREPARING -> "正在连接下载线路…"
        UpdateDownloadStatus.DOWNLOADING -> state.fraction?.let { "正在下载 ${(it * 100).toInt()}%" } ?: "正在下载…"
        UpdateDownloadStatus.PAUSED -> state.fraction?.let { "已暂停 ${(it * 100).toInt()}%" } ?: "已暂停"
        UpdateDownloadStatus.VERIFYING -> "正在校验安装包…"
        UpdateDownloadStatus.READY -> "安装包已就绪"
        UpdateDownloadStatus.FAILED -> "下载未完成"
        UpdateDownloadStatus.IDLE -> ""
    }
    val sourceLine = when {
        state.sourceLabel.isBlank() -> ""
        state.status == UpdateDownloadStatus.READY ->
            "下载来源：${if (state.accelerated) "加速线路" else "官方直连"} ${state.sourceLabel}"
        state.sourceCount > 0 ->
            "线路 ${state.sourceIndex + 1}/${state.sourceCount} · ${if (state.accelerated) "加速" else "官方直连"} · ${state.sourceLabel}"
        else -> state.sourceLabel
    }
    val containerColor = when (state.status) {
        UpdateDownloadStatus.FAILED -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
        UpdateDownloadStatus.READY -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    }
    Surface(shape = RoundedCornerShape(18.dp), color = containerColor) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.status == UpdateDownloadStatus.READY) {
                    Icon(Icons.Default.CheckCircle, null, tint = primary, modifier = Modifier.size(18.dp))
                }
                Text(
                    statusText,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (state.status == UpdateDownloadStatus.FAILED) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
                )
                if (state.totalBytes != null && state.totalBytes > 0L && state.status != UpdateDownloadStatus.READY) {
                    Text(
                        formatUpdateBytes(state.totalBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            val progress = state.fraction
            val barModifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50))
            when {
                state.status == UpdateDownloadStatus.PREPARING || (progress == null && state.status == UpdateDownloadStatus.DOWNLOADING) -> {
                    LinearProgressIndicator(
                        modifier = barModifier,
                        color = primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }
                progress != null -> {
                    LinearProgressIndicator(
                        progress = { if (state.status == UpdateDownloadStatus.READY) 1f else progress },
                        modifier = barModifier,
                        color = primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        gapSize = (-1).dp,
                        drawStopIndicator = {},
                    )
                }
            }

            if (state.bytes > 0L || state.totalBytes != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val total = state.totalBytes
                    Text(
                        if (total != null && total > 0L) {
                            "${formatUpdateBytes(state.bytes)} / ${formatUpdateBytes(total)}"
                        } else {
                            "已下载 ${formatUpdateBytes(state.bytes)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (state.status == UpdateDownloadStatus.DOWNLOADING && state.speedBytesPerSec > 0L) {
                        Text(
                            "${formatUpdateBytes(state.speedBytesPerSec)}/s",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = primary,
                        )
                    }
                }
            }

            if (sourceLine.isNotBlank()) {
                Text(
                    sourceLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.status == UpdateDownloadStatus.FAILED) MaterialTheme.colorScheme.onSurfaceVariant else primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            when (state.status) {
                UpdateDownloadStatus.READY -> Text(
                    "版本、大小与签名证书校验通过",
                    style = MaterialTheme.typography.labelSmall,
                    color = primary,
                )
                UpdateDownloadStatus.PAUSED -> Text(
                    "已下载部分会保留，关闭弹窗后可从「设置 → 软件更新」继续",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                UpdateDownloadStatus.FAILED -> {
                    Text(
                        state.message ?: "下载失败，请重试",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    if (state.bytes > 0L) {
                        Text(
                            "已保留 ${formatUpdateBytes(state.bytes)}，重试将优先断点续传",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                UpdateDownloadStatus.PREPARING -> state.message?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> Unit
            }

            state.notice?.let { notice ->
                val isProblem = notice.contains("无法") || notice.contains("失败")
                Text(
                    notice,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isProblem) MaterialTheme.colorScheme.error else primary,
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.UpdateDialogActions(
    info: UpdateInfo,
    state: UpdateDownloadUiState,
    controller: UpdateDownloadController,
    closeDialog: () -> Unit,
    onSnoozeToday: (() -> Unit)? = null,
) {
    when (state.status) {
        UpdateDownloadStatus.IDLE -> {
            if (info.downloadUrl != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val sizeText = info.downloadSizeBytes?.takeIf { it > 0L }?.let { " · ${formatUpdateBytes(it)}" }.orEmpty()
                    Button(
                        onClick = { controller.start(info) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Download, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("立即下载$sizeText", maxLines = 1)
                    }
                    OutlinedButton(onClick = closeDialog) { Text("稍后") }
                }
                if (onSnoozeToday != null) {
                    TextButton(
                        onClick = onSnoozeToday,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) { Text("今日不再提示") }
                }
            } else {
                Text(
                    "该版本暂未提供 APK 安装包，无法在应用内下载安装。",
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
                OutlinedButton(onClick = closeDialog, modifier = Modifier.fillMaxWidth()) {
                    Text("稍后")
                }
                if (onSnoozeToday != null) {
                    TextButton(
                        onClick = onSnoozeToday,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) { Text("今日不再提示") }
                }
            }
        }
        UpdateDownloadStatus.PREPARING, UpdateDownloadStatus.DOWNLOADING -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { controller.pause() },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.Pause, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("暂停")
                }
                OutlinedButton(
                    onClick = { controller.discard(info) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("取消下载")
                }
            }
            Text(
                "关闭弹窗会暂停并保留已下载部分",
                modifier = Modifier.align(Alignment.CenterHorizontally),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        UpdateDownloadStatus.PAUSED -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { controller.start(info) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (state.bytes > 0L) "继续下载" else "重新下载")
                }
                OutlinedButton(
                    onClick = { controller.discard(info) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("放弃")
                }
            }
        }
        UpdateDownloadStatus.VERIFYING -> {
            Button(
                onClick = {},
                enabled = false,
                modifier = Modifier.fillMaxWidth(),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(8.dp))
                Text("正在校验安装包…")
            }
        }
        UpdateDownloadStatus.READY -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { controller.requestInstall() },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.InstallMobile, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("立即安装")
                }
                OutlinedButton(
                    onClick = closeDialog,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("稍后")
                }
            }
        }
        UpdateDownloadStatus.FAILED -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { controller.start(info) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("重试")
                }
                OutlinedButton(
                    onClick = closeDialog,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("稍后")
                }
            }
            TextButton(
                onClick = { controller.discard(info) },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text("清除缓存，从头下载")
            }
        }
    }
}


@Composable
private fun VersionChip(text: String, highlighted: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            color = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
