package com.toolbox.allinone.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import com.toolbox.allinone.ui.theme.QfHorizontalDivider as HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.data.backup.BackupRestoreManager
import com.toolbox.allinone.feel.QfProgressSteps
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import ui.feice.mochi.list.MochiListCard


private data class BackupPreview(
    val uri: Uri,
    val createdAt: Long,
    val appVersion: String,
    val version: Int,
    val notes: Int,
    val alarms: Int,
    val lifeRecords: Int,
    val stepRecords: Int,
    val cities: Int,
    val preferenceFiles: Int,
)

private data class BackupHistoryEntry(
    val time: Long,
    val action: String,
    val detail: String,
    val success: Boolean,
)

private const val BACKUP_FORMAT = "qingfeng-toolbox-backup"
private const val BACKUP_HISTORY_PREFS = "qf_backup_history"
private const val BACKUP_HISTORY_KEY = "entries"
private const val BACKUP_MAX_HISTORY = 6

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun BackupRestoreScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<BackupPreview?>(null) }
    var history by remember { mutableStateOf(loadBackupHistory(context)) }
    val timestamp = remember { SimpleDateFormat("yyyyMMdd_HHmm", Locale.ROOT).format(Date()) }
    val restoreStep = when {
        busy -> 2
        status?.startsWith("恢复完成") == true && !isError -> 3
        pendingImport != null -> 1
        status?.startsWith("恢复失败") == true -> 2
        else -> 0
    }

    fun finishRestore(preview: BackupPreview) {
        scope.launch {
            busy = true
            status = "正在恢复并合并本地数据…"
            isError = false
            runCatching { BackupRestoreManager.restoreFrom(context, preview.uri) }
                .onSuccess { summary ->
                    status = "恢复完成：备忘新增/更新 ${summary.notes} 条、闹钟新增 ${summary.alarms} 个（默认关闭）、生活记录新增/更新 ${summary.lifeRecords} 条、计步记录合并 ${summary.stepRecords} 条、城市新增 ${summary.cities} 个；设置文件 ${summary.preferenceFiles} 个。为保护本机较新数据，保留本机冲突记录 ${summary.conflictsKeptLocal} 条。备份格式版本：${summary.migratedFromVersion}。"
                    history = appendBackupHistory(
                        context,
                        BackupHistoryEntry(
                            time = System.currentTimeMillis(),
                            action = "恢复备份",
                            detail = "备忘 ${summary.notes} · 闹钟 ${summary.alarms} · 生活记录 ${summary.lifeRecords} · 计步 ${summary.stepRecords} · 城市 ${summary.cities} · 设置 ${summary.preferenceFiles}",
                            success = true,
                        )
                    )
                }
                .onFailure {
                    status = "恢复失败：${it.message ?: "未知错误"}"
                    isError = true
                    history = appendBackupHistory(
                        context,
                        BackupHistoryEntry(
                            time = System.currentTimeMillis(),
                            action = "恢复备份",
                            detail = "未写入：${it.message ?: "未知错误"}",
                            success = false,
                        )
                    )
                }
            busy = false
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                status = "正在整理本地数据…"
                isError = false
                runCatching { BackupRestoreManager.exportTo(context, uri) }
                    .onSuccess {
                        status = "备份已导出。请把文件保存到可信任的位置。"
                        history = appendBackupHistory(
                            context,
                            BackupHistoryEntry(
                                time = System.currentTimeMillis(),
                                action = "导出备份",
                                detail = "离线 JSON 已生成",
                                success = true,
                            )
                        )
                    }
                    .onFailure {
                        status = "备份失败：${it.message ?: "未知错误"}"
                        isError = true
                        history = appendBackupHistory(
                            context,
                            BackupHistoryEntry(
                                time = System.currentTimeMillis(),
                                action = "导出备份",
                                detail = it.message ?: "未知错误",
                                success = false,
                            )
                        )
                    }
                busy = false
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                status = "正在校验备份文件…"
                isError = false
                runCatching { withContext(Dispatchers.IO) { inspectBackup(context, uri) } }
                    .onSuccess {
                        pendingImport = it
                        status = null
                    }
                    .onFailure {
                        status = "读取备份失败：${it.message ?: "未知错误"}"
                        isError = true
                    }
                busy = false
            }
        }
    }

    pendingImport?.let { preview ->
        AlertDialog(
            onDismissRequest = { if (!busy) pendingImport = null },
            title = { Text("确认恢复此备份？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("备份时间：${formatBackupTime(preview.createdAt)}")
                    Text("来源版本：${preview.appVersion.ifBlank { "未知" }} · 格式 v${preview.version}")
                    Text(
                        "包含：备忘 ${preview.notes} 条、闹钟 ${preview.alarms} 个、生活记录 ${preview.lifeRecords} 条、计步 ${preview.stepRecords} 条、城市 ${preview.cities} 个、设置文件 ${preview.preferenceFiles} 个"
                    )
                    Text(
                        "恢复采用合并策略，不会清空本机现有数据；本机较新的记录优先保留，闹钟默认关闭。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingImport = null
                        finishRestore(preview)
                    },
                    enabled = !busy
                ) { Text("确认恢复") }
            },
            dismissButton = {
                TextButton(onClick = { if (!busy) pendingImport = null }) { Text("取消") }
            }
        )
    }

    Scaffold(
        topBar = {
            QfTopAppBarBack(
                onBack = onBack,
                title = "备份与恢复",
                backEnabled = !busy,
                subtitle = "离线 JSON · 合并恢复"
            )
        },
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
    ) { padding ->
        androidx.compose.foundation.lazy.LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                FeatureHero(
                    title = "重要数据，自己掌控",
                    subtitle = "离线生成 JSON 备份。恢复前先预览内容与数量，合并写入，不会清空当前所有数据。",
                    icon = Icons.Default.Backup,
                    eyebrow = "本地数据管理",
                    accent = MaterialTheme.colorScheme.primary,
                )
            }
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    QfProgressSteps(
                        labels = listOf("选择备份", "核对内容", "合并恢复", "完成"),
                        hints = listOf(
                            "选择要恢复的备份文件并解析预览",
                            "核对备份内容与数量，确认后才会写入",
                            "正在合并写入本机数据",
                            "恢复完成，可在下方查看摘要",
                        ),
                        currentStep = restoreStep,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp),
                    )
                }
            }
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.FileUpload, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(23.dp))
                            Column(Modifier.weight(1f)) {
                                Text("导出应用数据备份", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("备忘、闹钟、计步、城市、生活记录、书架、音乐/视频收藏、本地歌单和常规设置", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Button(onClick = { exportLauncher.launch("qingfeng-toolbox-backup-$timestamp.json") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Backup, null)
                            Spacer(Modifier.size(8.dp))
                            Text("创建备份文件")
                        }
                    }
                }
            }
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.FileDownload, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(23.dp))
                            Column(Modifier.weight(1f)) {
                                Text("从备份恢复", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("先解析并预览备份内容，确认后才写入；本机较新的备忘/生活记录优先保留，计步取较高值，已存在城市不覆盖。闹钟使用新 ID 且默认关闭。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/*")) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            Text("选择备份文件并预览")
                        }
                    }
                }
            }
            if (history.isNotEmpty()) {
                item {
                    MochiListCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "最近备份与恢复",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { clearBackupHistory(context); history = emptyList() }) { Text("清空") }
                            }
                            history.forEachIndexed { index, entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        if (entry.success) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                                        null,
                                        tint = if (entry.success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text(
                                            "${entry.action} · ${formatBackupTime(entry.time)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            entry.detail,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (index != history.lastIndex) HorizontalDivider()
                            }
                        }
                    }
                }
            }
            if (busy) {
                item {
                    MochiListCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 3.dp)
                            Text(status ?: "正在处理…", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            } else if (status != null) {
                item {
                    MochiListCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(if (isError) Icons.Default.WarningAmber else Icons.Default.CheckCircle, null, tint = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                            Text(status.orEmpty(), color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Lock, null, tint = MaterialTheme.colorScheme.primary)
                            Text("隐私与安全", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Text("备份不会导出密钥保管箱中的 API Key、Cookie、Token、授权头或服务器密钥。视频源配置会去除请求头并清理 URL 中的敏感查询字段；签名视频链接、带凭据的 URL 与本地视频 URI 不会备份。恢复时新增闹钟会分配新 ID 且默认关闭，避免覆盖当前闹钟或复用系统调度标识；请检查后手动启用。", style = MaterialTheme.typography.bodyMedium)
                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.WarningAmber, null, tint = MaterialTheme.colorScheme.tertiary)
                            Text("备份的是应用管理的数据，不复制本地书籍/音频/视频文件本体、播放缓存和临时任务，也不包含系统无法重新授权的外部文件 URI 权限。迁移设备后，个别本地书籍/文件可能需要重新选择；本地歌单里的设备专属 URI 会被剔除，仅保留可安全迁移的链接。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.CloudOff, null, tint = MaterialTheme.colorScheme.primary)
                            Text("备份在设备上生成，不会上传到清风服务器。请自行保管文件，避免将个人备忘分享给他人。最近操作记录仅保存操作类型、时间与统计数量，不保存文件路径。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

private fun inspectBackup(context: Context, uri: Uri): BackupPreview {
    val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            total += count
            require(total <= 20 * 1024 * 1024) { "备份文件超过 20 MB 安全限制" }
            output.write(buffer, 0, count)
        }
        output.toString(Charsets.UTF_8.name())
    } ?: error("无法读取备份文件")
    val root = runCatching { JSONObject(raw) }.getOrElse { error("备份文件不是有效 JSON") }
    require(root.optString("format") == BACKUP_FORMAT) { "这不是清风工具箱的数据备份文件" }
    val version = root.optInt("version", -1)
    require(version in 1..1) { "备份版本 $version 不受当前版本支持" }
    val prefs = root.optJSONObject("preferences")
    return BackupPreview(
        uri = uri,
        createdAt = root.optLong("createdAt", 0L),
        appVersion = root.optString("appVersion", ""),
        version = version,
        notes = root.optJSONArray("notes")?.length() ?: 0,
        alarms = root.optJSONArray("alarms")?.length() ?: 0,
        lifeRecords = root.optJSONArray("lifeToolRecords")?.length() ?: 0,
        stepRecords = root.optJSONArray("stepRecords")?.length() ?: 0,
        cities = root.optJSONArray("cities")?.length() ?: 0,
        preferenceFiles = prefs?.length() ?: 0,
    )
}

private fun loadBackupHistory(context: Context): List<BackupHistoryEntry> {
    val raw = context.getSharedPreferences(BACKUP_HISTORY_PREFS, Context.MODE_PRIVATE)
        .getString(BACKUP_HISTORY_KEY, "[]") ?: "[]"
    return runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { index ->
            array.optJSONObject(index)?.let { obj ->
                BackupHistoryEntry(
                    time = obj.optLong("time", 0L),
                    action = obj.optString("action", ""),
                    detail = obj.optString("detail", ""),
                    success = obj.optBoolean("success", true),
                )
            }
        }
    }.getOrDefault(emptyList())
}

private fun appendBackupHistory(context: Context, entry: BackupHistoryEntry): List<BackupHistoryEntry> {
    val next = (listOf(entry) + loadBackupHistory(context)).take(BACKUP_MAX_HISTORY)
    val array = JSONArray()
    next.forEach { item ->
        array.put(JSONObject().apply {
            put("time", item.time)
            put("action", item.action)
            put("detail", item.detail.take(180))
            put("success", item.success)
        })
    }
    context.getSharedPreferences(BACKUP_HISTORY_PREFS, Context.MODE_PRIVATE)
        .edit().putString(BACKUP_HISTORY_KEY, array.toString()).apply()
    return next
}

private fun clearBackupHistory(context: Context) {
    context.getSharedPreferences(BACKUP_HISTORY_PREFS, Context.MODE_PRIVATE)
        .edit().remove(BACKUP_HISTORY_KEY).apply()
}

private fun formatBackupTime(ms: Long): String {
    if (ms <= 0L) return "未知时间"
    return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(ms))
}