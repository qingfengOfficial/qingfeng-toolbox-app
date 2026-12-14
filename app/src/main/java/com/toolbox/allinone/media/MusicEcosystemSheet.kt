package com.toolbox.allinone.media
import com.toolbox.allinone.ui.theme.QfPopupDefaults

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import kotlinx.coroutines.launch

/**
 * 音源生态设置（对照产品设计）：
 * - 自定义音源：LX .js 脚本，从链接导入 / 从文件导入（.js）
 * - LX 源列表：导入后在列表里勾选一个启用
 * - 搜索源：聚合 / 网易云 / QQ / 酷我 / 阿哔 / 酷狗 / 汽水 单选
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicEcosystemSheet(
    onDismiss: () -> Unit,
    onSourcesChanged: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var lxSources by remember { mutableStateOf(MusicSourceStore.lxSources(context)) }
    var activeLxId by remember { mutableStateOf(MusicSourceStore.activeLxSourceId(context)) }
    var searchPlatform by remember { mutableStateOf(MusicSourceStore.searchPlatform(context)) }
    var importResult by remember { mutableStateOf<String?>(null) }
    var showUrlDialog by remember { mutableStateOf(false) }
    var showPasteDialog by remember { mutableStateOf(false) }
    var pastedScript by remember { mutableStateOf("") }
    var urlText by remember { mutableStateOf("") }
    var importingUrl by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<LxJsSource?>(null) }
    var installingBundled by remember { mutableStateOf(false) }

    fun refreshLx() {
        lxSources = MusicSourceStore.lxSources(context)
        activeLxId = MusicSourceStore.activeLxSourceId(context)
    }

    val fileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                importResult = null
                MusicSourceStore.importLxSourceFile(context, uri).onSuccess { imported ->
                    imported.forEach { MusicSourceStore.upsertLxSource(context, it) }
                    refreshLx()
                    importResult = if (imported.size == 1) {
                        "成功导入「${imported.first().name}」${imported.first().version}"
                    } else {
                        "音源包导入完成：成功保存 ${imported.size} 个来源"
                    }
                    onSourcesChanged()
                }.onFailure { failure ->
                    importResult = failure.message ?: "导入失败，请确认文件格式"
                }
            }
        }
    }

    // B 模式：指定 .js 文件作为音源（记住文件 Uri，每次从文件实时读取，更新自动生效）
    val specifyFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                importResult = null
                val name = uri.lastPathSegment?.substringAfterLast('/') ?: "音源文件"
                val result = MusicSourceStore.specifyLxFile(context, uri, name)
                result.onSuccess { src ->
                    lxSources = MusicSourceStore.lxSources(context)
                    activeLxId = MusicSourceStore.activeLxSourceId(context)
                    importResult = "已指定音源文件：${src.name}（${name}），文件更新后自动生效"
                    onSourcesChanged()
                }.onFailure { e ->
                    importResult = "指定文件失败：${e.message ?: "无法读取文件"}"
                }
            }
        }
    }

    ModalBottomSheet(
        shape = QfPopupDefaults.sheetShape,
        onDismissRequest = onDismiss
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 40.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.MusicNote, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(25.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("音源工作台", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("自定义 · 多源并发 · 自动回退", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        SourceMetric(value = lxSources.size.toString(), label = "已导入", modifier = Modifier.weight(1f))
                        SourceMetric(value = lxSources.count { it.enabled }.toString(), label = "已启用", modifier = Modifier.weight(1f))
                        SourceMetric(value = if (activeLxId != null) "已设置" else "自动", label = "主音源", modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Default.VerifiedUser, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("仅导入可信来源。音源是可执行脚本，可能发起网络请求；不要导入陌生人提供、来源不明的文件。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                modifier = Modifier.fillMaxWidth().clickable(enabled = !installingBundled) {
                    scope.launch {
                        installingBundled = true
                        importResult = null
                        MusicSourceStore.installBundledMolan(context)
                            .onSuccess { src ->
                                refreshLx()
                                val active = MusicSourceStore.activeLxSourceId(context) == src.id
                                importResult = if (active) {
                                    "已安装「${src.name}」${src.version}，并设为主音源；可在下方停用或删除"
                                } else {
                                    "已安装「${src.name}」${src.version}；同时启用的音源已达上限，请在下方手动设为主音源"
                                }
                                onSourcesChanged()
                            }
                            .onFailure { e ->
                                importResult = "安装内置音源失败：${e.message ?: "脚本读取异常"}"
                            }
                        installingBundled = false
                    }
                },
            ) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.MusicNote, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(23.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("内置 · 墨澜聚合音源 2.3.0", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("QQ / 网易云 / 酷我 / 酷狗 / 咪咕 · 90+ 后端 · MIT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("点击安装为普通 LX 脚本，可随时停用或删除", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    if (installingBundled) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("添加自定义音源", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("支持单个 .js、包含多个脚本的 ZIP、在线地址或直接粘贴脚本。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                SourceImportAction(
                    title = "在线导入", detail = "URL / GitHub", icon = Icons.Default.Link,
                    modifier = Modifier.weight(1f), onClick = { showUrlDialog = true }
                )
                SourceImportAction(
                    title = "本地导入", detail = ".js / .zip", icon = Icons.Default.FileOpen,
                    modifier = Modifier.weight(1f), onClick = { fileLauncher.launch(arrayOf("text/javascript", "application/javascript", "application/x-javascript", "text/plain", "application/zip", "application/x-zip-compressed")) }
                )
            }
            Spacer(Modifier.height(8.dp))
            androidx.compose.material3.OutlinedButton(
                onClick = { showPasteDialog = true },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(Icons.Default.Code, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("粘贴音源脚本")
            }
            Spacer(Modifier.height(8.dp))
            androidx.compose.material3.OutlinedButton(
                onClick = { specifyFileLauncher.launch(arrayOf("text/javascript", "application/javascript", "application/x-javascript", "text/plain")) },
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Default.FileOpen, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("指定 .js 文件（文件变更后重读）", style = MaterialTheme.typography.labelMedium)
            }

            importResult?.let { msg ->
                Spacer(Modifier.height(8.dp))
                Text(
                    msg,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (msg.startsWith("成功") || msg.startsWith("已识别") || msg.startsWith("已指定音源文件") || msg.startsWith("已将") || msg.startsWith("音源包导入完成")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }

            Spacer(Modifier.height(12.dp))
            Text("我的音源", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text("最多同时启用 ${LxRuntime.MAX_ENGINES} 个音源并发取链，主源优先，失败自动回退", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            if (lxSources.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                    Text("暂无音源；可导入 .js、ZIP 源包、GitHub 文件或粘贴脚本", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            } else {
                lxSources.forEach { source ->
                    LxSourceRow(
                        source = source,
                        isActive = source.id == activeLxId,
                        isEnabled = source.enabled,
                        onToggle = {
                            val enabledCount = lxSources.count { it.enabled }
                            if (!source.enabled && enabledCount >= LxRuntime.MAX_ENGINES) {
                                importResult = "为保证并发取链稳定，最多同时启用 ${LxRuntime.MAX_ENGINES} 个音源。请先停用一个来源。"
                            } else {
                                MusicSourceStore.toggleLxSource(context, source.id)
                                refreshLx()
                                onSourcesChanged()
                            }
                        },
                        onDelete = { deleteTarget = source },
                        onSetActive = {
                            if (MusicSourceStore.setActiveLxSource(context, source.id)) {
                                refreshLx()
                                importResult = "已将「${source.name}」设为主音源"
                                onSourcesChanged()
                            } else {
                                importResult = "同时启用的音源已达到 ${LxRuntime.MAX_ENGINES} 个上限，请先停用一个来源。"
                            }
                        },
                    )
                    Spacer(Modifier.height(6.dp))
                }
            }

            Spacer(Modifier.height(20.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))

            // ── 搜索源：聚合 + 6 平台 ──────────────────────────
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Search, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text("搜索源", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                if (activeLxId != null) {
                    "当前已启用脚本音源：优先使用所选平台对应的脚本源；脚本不支持时自动回退平台原生搜索"
                } else {
                    "选择搜索时使用的音乐平台；聚合搜索一次覆盖多个平台"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))

            MusicSourceStore.SearchPlatform.entries.forEach { platform ->
                val selected = searchPlatform == platform
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                        .clickable {
                            searchPlatform = platform
                            MusicSourceStore.setSearchPlatform(context, platform)
                            onSourcesChanged()
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Icon(
                        if (selected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        null,
                        modifier = Modifier.size(20.dp),
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(platform.title, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                        Text(platform.hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (selected) {
                        Text("当前", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(4.dp))
            }

            val platformAbility = when (searchPlatform) {
                MusicSourceStore.SearchPlatform.AGGREGATE ->
                    "并发搜索网易云 / QQ / 酷狗 / 酷我 / 咪咕，按同曲合并结果；歌单广场、专辑/歌手目录仍以网易云为主。"
                MusicSourceStore.SearchPlatform.NETEASE ->
                    "单曲 / 专辑 / 歌手 / 歌单搜索；官方榜单、歌单广场、每日推荐完整可用。"
                MusicSourceStore.SearchPlatform.QQ,
                MusicSourceStore.SearchPlatform.KUGOU,
                MusicSourceStore.SearchPlatform.KUWO ->
                    "单曲搜索 + 本平台榜单；专辑 / 歌手 / 歌单目录未接入。播放优先本平台直链。"
                MusicSourceStore.SearchPlatform.MIGU ->
                    "单曲搜索（20 条/页，最多 100 条）+ 本平台榜单；公开取链受咪咕限制，播放会自动做同曲跨平台匹配，播放器标注实际音源。"
                MusicSourceStore.SearchPlatform.BILIBILI,
                MusicSourceStore.SearchPlatform.QISHUI ->
                    "仅账号歌单；公开搜索 / 榜单尚未接入，不使用其它平台内容冒充。"
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(
                        "当前平台能力",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        platformAbility,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("完成") }
        }
    }

    // ── 从链接导入对话框 ──────────────────────────────────────
    if (showUrlDialog) {
        AlertDialog(
            onDismissRequest = { if (!importingUrl) showUrlDialog = false },
            title = { Text("从链接导入") },
            text = {
                Column {
                    Text("支持 .js 直链、GitHub raw 链接，也会尝试识别 GitHub 文件页。单脚本最大 1 MB；导入前会校验格式。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = urlText,
                        onValueChange = { urlText = it },
                        placeholder = { Text("https://example.com/lx-source.js") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (importingUrl) {
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("正在拉取脚本…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    importResult?.let { msg ->
                        if (msg.startsWith("成功")) {
                            Spacer(Modifier.height(8.dp))
                            Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = urlText.isNotBlank() && !importingUrl,
                    onClick = {
                        importingUrl = true
                        importResult = null
                        scope.launch {
                            val result = MusicSourceStore.fetchUrlText(urlText.trim())
                            if (result.text.isNullOrBlank()) {
                                importResult = result.error ?: "拉取失败，请检查 URL 或网络"
                            } else {
                                val parsed = MusicSourceStore.parseLxJs(result.text, urlText.trim())
                                if (parsed == null) {
                                    importResult = "未识别到音源脚本内容"
                                } else {
                                    MusicSourceStore.upsertLxSource(context, parsed)
                                    refreshLx()
                                    importResult = "成功导入「${parsed.name}」${parsed.version}"
                                    onSourcesChanged()
                                }
                            }
                            importingUrl = false
                        }
                    }
                ) { Text("导入") }
            },
            dismissButton = { TextButton(onClick = { if (!importingUrl) { showUrlDialog = false; urlText = "" } }) { Text("取消") } }
        )
    }

    if (showPasteDialog) {
        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            title = { Text("粘贴音源脚本") },
            text = {
                Column {
                    Text("粘贴完整的脚本音源 JavaScript。导入后可在列表里单独启用或设为主源。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = pastedScript,
                        onValueChange = { pastedScript = it.take(1_000_000) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 6,
                        maxLines = 10,
                        placeholder = { Text("/** @name 我的音源 */\nconst { EVENT_NAMES, ... } = window.lx") },
                        supportingText = { Text("${pastedScript.length} / 1,000,000 字符") },
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("安全提醒：只使用你信任的脚本；脚本可能执行网络请求。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                Button(
                    enabled = pastedScript.isNotBlank(),
                    onClick = {
                        val parsed = MusicSourceStore.parseLxJs(pastedScript)
                        if (parsed == null) {
                            importResult = "未识别到有效脚本音源结构；请确认脚本内容完整。"
                        } else {
                            MusicSourceStore.upsertLxSource(context, parsed)
                            refreshLx()
                            importResult = "成功导入「${parsed.name}」${parsed.version}"
                            pastedScript = ""
                            showPasteDialog = false
                            onSourcesChanged()
                        }
                    }
                ) { Text("校验并导入") }
            },
            dismissButton = { TextButton(onClick = { showPasteDialog = false }) { Text("取消") } },
        )
    }

    // ── 删除确认 ──────────────────────────────────────────────
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("删除音源") },
            text = { Text("确定删除「${target.name}」吗？删除后需重新导入才能恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    MusicSourceStore.removeLxSource(context, target.id)
                    refreshLx()
                    onSourcesChanged()
                    deleteTarget = null
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("取消") } }
        )
    }
}

@Composable
private fun LxSourceRow(
    source: LxJsSource,
    isActive: Boolean,
    isEnabled: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onSetActive: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isEnabled) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle)
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 【多源】勾选 = 启用（可多选）；不勾 = 停用
            androidx.compose.material3.Checkbox(
                checked = isEnabled,
                onCheckedChange = { onToggle() },
            )
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(source.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (isActive) {
                        Spacer(Modifier.width(6.dp))
                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.tertiaryContainer) {
                            Text("主源", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                        }
                    }
                    if (source.tag.isNotBlank()) {
                        Spacer(Modifier.width(6.dp))
                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)) {
                            Text(source.tag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text("${source.version} · ${source.author} · ${if (source.fileUri.isNullOrBlank()) "脚本源" else "文件源（自动更新）"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Text(
                if (isEnabled) if (isActive) "主源" else "已启用" else "停用",
                style = MaterialTheme.typography.labelMedium,
                color = if (isEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (isEnabled) FontWeight.SemiBold else FontWeight.Normal,
            )
            if (!isActive && isEnabled) {
                TextButton(onClick = onSetActive, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 2.dp)) {
                    Text("设主源", style = MaterialTheme.typography.labelSmall)
                }
            }
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.Default.Delete,
                contentDescription = "删除音源",
                modifier = Modifier.size(18.dp).clickable { onDelete() }.padding(2.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
private fun SourceMetric(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.66f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
    ) {
        Column(Modifier.padding(vertical = 9.dp, horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SourceImportAction(
    title: String,
    detail: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.height(88.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.76f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)),
        shadowElevation = 1.dp,
    ) {
        Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
