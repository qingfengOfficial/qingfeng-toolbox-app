package com.toolbox.allinone.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WarningAmber
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.data.backup.BackupRestoreManager
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import com.toolbox.allinone.ui.theme.NativeSurfaceCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun BackupRestoreScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    val timestamp = remember { SimpleDateFormat("yyyyMMdd_HHmm", Locale.ROOT).format(Date()) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                status = "正在整理本地数据…"
                isError = false
                runCatching { BackupRestoreManager.exportTo(context, uri) }
                    .onSuccess { status = "备份已导出。请把文件保存到可信任的位置。" }
                    .onFailure { status = "备份失败：${it.message ?: "未知错误"}"; isError = true }
                busy = false
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                status = "正在验证文件并合并本地数据…"
                isError = false
                runCatching { BackupRestoreManager.restoreFrom(context, uri) }
                    .onSuccess { summary ->
                        status = "恢复完成：备忘新增/更新 ${summary.notes} 条、闹钟新增 ${summary.alarms} 个（默认关闭）、生活记录新增/更新 ${summary.lifeRecords} 条、计步记录合并 ${summary.stepRecords} 条、城市新增 ${summary.cities} 个；设置文件 ${summary.preferenceFiles} 个。为保护本机较新数据，保留本机冲突记录 ${summary.conflictsKeptLocal} 条。备份格式版本：${summary.migratedFromVersion}。"
                    }
                    .onFailure { status = "恢复失败：${it.message ?: "未知错误"}"; isError = true }
                busy = false
            }
        }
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
        Column(
            modifier = Modifier.fillMaxSize().padding(padding),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            androidx.compose.foundation.lazy.LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    FeatureHero(
                        title = "重要数据，自己掌控",
                        subtitle = "离线生成 JSON 备份。恢复采用合并策略，不会清空当前所有数据。",
                        icon = Icons.Default.Backup,
                        eyebrow = "本地数据管理",
                        accent = MaterialTheme.colorScheme.primary,
                    )
                }
                item {
                    NativeSurfaceCard(Modifier.fillMaxWidth()) {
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
                    NativeSurfaceCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Default.FileDownload, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(23.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("从备份恢复", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text("先校验整个备份再写入；本机较新的备忘/生活记录优先保留，计步取较高值，已存在城市不覆盖。闹钟使用新 ID 且默认关闭。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/*")) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                                Text("选择备份文件并恢复")
                            }
                        }
                    }
                }
                item {
                    NativeSurfaceCard(Modifier.fillMaxWidth()) {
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
                                Text("备份在设备上生成，不会上传到清风服务器。请自行保管文件，避免将个人备忘分享给他人。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                if (busy) item {
                    NativeSurfaceCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 3.dp)
                            Text(status ?: "正在处理…", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                } else if (status != null) item {
                    NativeSurfaceCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(if (isError) Icons.Default.WarningAmber else Icons.Default.CheckCircle, null, tint = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                            Text(status.orEmpty(), color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }
}
