package com.toolbox.allinone.media

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfCheckbox as Checkbox
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfPopupDefaults
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.ui.window.DialogProperties
import com.toolbox.allinone.update.GithubAccelProbeCancelledException
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/** 来源管理页的云端影视源分区（独立成 LazyListScope 扩展，避免把主页面 Composable 撑得过大）。 */
internal fun LazyListScope.videoCloudSourcesItems(
    context: Context,
    catalog: VideoCloudCatalog?,
    loading: Boolean,
    busyId: String?,
    onRefresh: () -> Unit,
    onInstall: (VideoCloudSource) -> Unit,
    onActivate: (VideoCloudSource) -> Unit,
    onRemove: (VideoCloudSource) -> Unit,
    statusFor: (VideoCloudSource) -> VideoCenterStore.SourceStatus? = { null },
    testingId: String? = null,
    onTest: (VideoCloudSource) -> Unit = {},
) {
    item {
        SectionHeading("云端影视源", "清单来自 GitHub，按日期排序；可同时获取多条，选一条设为主源，其余已获取源仍参与聚合搜索") {
            TextButton(enabled = !loading && busyId == null, onClick = onRefresh) {
                if (loading) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                else Icon(Icons.Default.Refresh, null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (loading) "同步中…" else "刷新")
            }
        }
    }
    if (catalog != null) {
        item {
            val catalogIds = remember(catalog) { catalog.sources.map { it.id }.toSet() }
            val installedCount = VideoCloudSources.installedClouds(context).count { it.id in catalogIds }
            Text(
                VideoCloudSources.catalogLine(catalog) +
                    (catalog.message?.let { " · $it" } ?: "") +
                    " · 已获取 $installedCount/${catalog.sources.size} 条",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(VideoCloudSources.sortedByDate(catalog.sources), key = { "cloud:" + it.id }) { cloud ->
            VideoCloudSourceCard(
                source = cloud,
                state = VideoCloudSources.stateOf(context, cloud),
                active = VideoCloudSources.isActive(context, cloud),
                busy = busyId == cloud.id,
                status = statusFor(cloud),
                testing = testingId == VideoCloudSources.sourceIdFor(cloud.id),
                onTest = { onTest(cloud) },
                onInstall = { onInstall(cloud) },
                onActivate = { onActivate(cloud) },
                onRemove = { onRemove(cloud) },
            )
        }
    }
    if (catalog == null && loading) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(15.dp), strokeWidth = 2.dp)
                Text("正在读取云端影视源清单…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** 进入视频模块时的云端影视源提醒（与云端音源提示同一套逻辑：列出清单、按日期排序、自己勾选）。 */
@Composable
internal fun VideoSourcePromptDialog(
    onDismiss: () -> Unit,
    onImported: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var busyJob by remember { mutableStateOf<Job?>(null) }
    var loading by remember { mutableStateOf(true) }
    var catalog by remember { mutableStateOf<VideoCloudCatalog?>(null) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var result by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val loaded = VideoCloudSources.refreshCatalog(context)
        catalog = loaded
        selected = loaded.sources.filter { it.recommended }.map { it.id }.toSet()
        loading = false
    }
    val ordered = remember(catalog) {
        catalog?.let { VideoCloudSources.sortedByDate(it.sources) } ?: emptyList()
    }
    val chosen = ordered.filter { selected.contains(it.id) }

    fun cancelFetch() {
        val job = busyJob ?: return
        // 先解除当前批次身份并立即恢复按钮，旧协程在阻塞请求返回后不能再写回结果或触发 onImported。
        busyJob = null
        busy = false
        result = "已取消获取"
        job.cancel()
    }

    VideoThemeScope {
    AlertDialog(
        // 点弹窗外部空白不关闭，避免误触打断正在查看/获取的提示；获取中按返回键等同于点「取消获取」。
        onDismissRequest = { if (busy) cancelFetch() else onDismiss() },
        properties = DialogProperties(dismissOnClickOutside = false),
        shape = QfPopupDefaults.dialogShape,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        icon = { Icon(Icons.Default.CloudDownload, null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("还没有影视源 · 云端 " + ordered.size + " 条可选", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    "影视脚本不再写死在安装包里，改为从 GitHub 实时获取最新脚本（走加速线路并展示各线路延迟）。" +
                        "下面是云端清单里的全部条目，按日期从新到旧排列；每条脚本默认包含 9 个一级源（影探、小山、咕噜、橘汁、" +
                        "四源4K、河豚、片帝、未来4K、找剧），勾选你要的即可。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                catalog?.let { loaded ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            VideoCloudSources.catalogLine(loaded),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            enabled = !busy && !loading,
                            onClick = {
                                scope.launch {
                                    loading = true
                                    val refreshed = runCatching {
                                        VideoCloudSources.refreshCatalogWithProbe(context)
                                    }.getOrNull()
                                    if (refreshed != null) {
                                        catalog = refreshed
                                        selected = refreshed.sources.filter { it.recommended }.map { it.id }.toSet()
                                        result = null
                                    } else {
                                        result = "已取消刷新云端影视源清单"
                                    }
                                    loading = false
                                }
                            },
                        ) { Text(if (loading) "同步中…" else "刷新") }
                    }
                    if (!loaded.fromRemote) {
                        Text(
                            "云端清单没取到（或签名校验未通过），下面是随版本内置的兜底条目；联网后重新进入视频页可看到最新清单。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "已选 " + chosen.size + " / " + ordered.size + " 条" +
                        (ordered.map { it.added }.filter { it.isNotBlank() }.maxOrNull()
                            ?.let { " · 最近收录 " + it } ?: ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                result?.let { text ->
                    if (text.isNotBlank()) {
                        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                    }
                }
                if (loading) {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("正在读取云端影视源清单…", style = MaterialTheme.typography.bodySmall)
                    }
                } else if (busy) {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("正在从云端获取，可随时取消…", style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    Column(
                        Modifier.fillMaxWidth().heightIn(max = 310.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ordered.forEach { source ->
                            VideoCloudPickRow(
                                source = source,
                                checked = selected.contains(source.id),
                                enabled = !busy,
                                onToggle = {
                                    selected = if (selected.contains(source.id)) selected - source.id
                                    else selected + source.id
                                },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && !loading && chosen.isNotEmpty(),
                onClick = {
                    if (!busy) {
                        busy = true
                        result = null
                        val job = scope.launch(start = CoroutineStart.LAZY) {
                            val myJob = currentCoroutineContext()[Job]
                            var ok = 0
                            var lastError: String? = null
                            try {
                                ensureActive()
                                val template = VideoCloudSources.probeTemplateFor(
                                    chosen,
                                    title = "云端影视源加速线路",
                                    subtitle = "获取选中 ${chosen.size} 个影视源前探测各加速地址延迟，自动选择最低延迟线路",
                                )
                                ensureActive()
                                for (source in chosen) {
                                    ensureActive()
                                    VideoCloudSources.install(context, source, template)
                                        .onSuccess { ok++ }
                                        .onFailure { lastError = it.message }
                                    ensureActive()
                                }
                                if (busyJob === myJob) {
                                    result = when {
                                        ok > 0 -> "已获取 $ok 个影视源，可在「云端影视源」里设为主源或切换；多个已获取脚本会一起参与聚合搜索"
                                        else -> "获取失败：" + (lastError ?: "网络异常，可稍后重试")
                                    }
                                    if (ok > 0) onImported()
                                }
                            } catch (cancelled: CancellationException) {
                                if (busyJob === myJob) result = "已取消获取"
                                throw cancelled
                            } catch (cancelled: GithubAccelProbeCancelledException) {
                                if (busyJob === myJob) result = "已取消获取"
                            } catch (error: Exception) {
                                if (busyJob === myJob) {
                                    result = "获取失败：" + (error.message ?: "网络异常，可稍后重试")
                                }
                            } finally {
                                if (busyJob === myJob) {
                                    busyJob = null
                                    busy = false
                                }
                            }
                        }
                        busyJob = job
                        job.start()
                    }
                },
            ) {
                Text(
                    when {
                        busy -> "获取中…"
                        loading -> "读取中…"
                        chosen.isEmpty() -> "请勾选"
                        else -> "获取选中 " + chosen.size + " 个"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    if (busy) {
                        cancelFetch()
                    } else {
                        VideoCloudSources.snoozePrompt(context)
                        onDismiss()
                    }
                },
            ) { Text(if (busy) "取消获取" else "稍后") }
        },
    )
    }
}

@Composable
private fun VideoCloudPickRow(
    source: VideoCloudSource,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    Surface(
        onClick = { if (enabled) onToggle() },
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(
            1.dp,
            if (checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        ),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.Top) {
            Checkbox(checked = checked, onCheckedChange = { if (enabled) onToggle() }, enabled = enabled)
            Column(Modifier.weight(1f).padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        source.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (source.recommended) {
                        Spacer(Modifier.width(6.dp))
                        CloudTag("推荐")
                    }
                }
                Text(
                    "日期 " + source.date.ifBlank { source.added.ifBlank { "未标注" } } +
                        " · v" + source.version + " · " + source.sourceTags.size + " 源",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (source.note.isNotBlank()) {
                    Text(
                        source.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (source.risk.isNotBlank()) {
                    Text(
                        source.risk,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** 接口管理页里的云端影视源卡片。 */
@Composable
internal fun VideoCloudSourceCard(
    source: VideoCloudSource,
    state: VideoCloudState,
    active: Boolean,
    busy: Boolean,
    status: VideoCenterStore.SourceStatus? = null,
    testing: Boolean = false,
    onTest: (() -> Unit)? = null,
    onInstall: () -> Unit,
    onActivate: () -> Unit,
    onRemove: () -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary
    val stateText = when {
        state == VideoCloudState.CONTENT_CHANGED && active -> "当前主源 · 云端内容已变化（按内容更新）"
        state == VideoCloudState.CONTENT_CHANGED -> "本机已获取 · 云端内容已变化（按内容更新）"
        active -> "当前主源 · 内容与清单一致"
        state == VideoCloudState.INSTALLED -> "本机已获取 · 未设为主源"
        else -> "尚未获取"
    }
    val stateColor = when {
        state == VideoCloudState.NOT_INSTALLED -> MaterialTheme.colorScheme.onSurfaceVariant
        state == VideoCloudState.CONTENT_CHANGED -> MaterialTheme.colorScheme.error
        else -> primary
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        border = BorderStroke(
            1.dp,
            if (active) primary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        ),
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(38.dp)) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Cloud, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                    }
                }
                Column(Modifier.weight(1f).padding(start = 9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(source.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        "日期 " + source.date.ifBlank { "未标注" } + " · v" + source.version + " · " + source.author,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (source.recommended) CloudTag("推荐")
            }
            if (source.sourceTags.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    source.sourceTags.take(9).forEach { tag -> CloudTag(tag) }
                }
            }
            if (source.note.isNotBlank()) {
                Text(source.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            if (source.risk.isNotBlank()) {
                Text(source.risk, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    when {
                        busy -> Icons.Default.Refresh
                        state == VideoCloudState.CONTENT_CHANGED -> Icons.Default.Warning
                        active || state == VideoCloudState.INSTALLED -> Icons.Default.CheckCircle
                        else -> Icons.Default.CloudDownload
                    },
                    null,
                    modifier = Modifier.size(15.dp),
                    tint = stateColor,
                )
                Text(
                    if (busy) "正在获取并校验…" else stateText,
                    style = MaterialTheme.typography.labelSmall,
                    color = stateColor,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (state != VideoCloudState.NOT_INSTALLED && (testing || status != null)) {
                val ok = status?.ok == true
                Text(
                    when {
                        testing -> "正在检测脚本可用性…"
                        status == null -> "尚未检测"
                        ok -> "可用 · ${status.itemCount} 条 · ${status.latencyMs} ms" + (status.message.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "")
                        else -> "不可用 · " + status.message.ifBlank { "请检查脚本或网络" }.take(56)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        testing -> MaterialTheme.colorScheme.primary
                        ok -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.error
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                when {
                    state == VideoCloudState.CONTENT_CHANGED -> {
                        TextButton(onClick = onInstall, enabled = !busy, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Refresh, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("按内容更新")
                        }
                        if (!active) {
                            TextButton(onClick = onActivate, enabled = !busy) {
                                Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("设为主源")
                            }
                        }
                        if (onTest != null) {
                            TextButton(onClick = onTest, enabled = !busy && !testing) { Text(if (testing) "检测中" else "检测") }
                        }
                        TextButton(onClick = onRemove, enabled = !busy) { Text("移除") }
                    }
                    state == VideoCloudState.NOT_INSTALLED -> {
                        TextButton(onClick = onInstall, enabled = !busy, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.CloudDownload, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("获取并设为主源")
                        }
                    }
                    active -> {
                        if (onTest != null) {
                            TextButton(onClick = onTest, enabled = !busy && !testing) { Text(if (testing) "检测中" else "检测") }
                        }
                        TextButton(onClick = onRemove, enabled = !busy, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Delete, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("移除")
                        }
                    }
                    else -> {
                        TextButton(onClick = onActivate, enabled = !busy, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("设为主源")
                        }
                        if (onTest != null) {
                            TextButton(onClick = onTest, enabled = !busy && !testing) { Text(if (testing) "检测中" else "检测") }
                        }
                        TextButton(onClick = onRemove, enabled = !busy) { Text("移除") }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CloudTag(text: String) {
    Surface(shape = RoundedCornerShape(7.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
