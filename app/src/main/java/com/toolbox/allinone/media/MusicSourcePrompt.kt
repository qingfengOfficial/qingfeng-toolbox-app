package com.toolbox.allinone.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfCheckbox as Checkbox
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.ui.window.DialogProperties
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
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.update.GithubAccelProbeCancelledException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/**
 * R109：进入音乐模块时的音源提醒。
 *
 * 触发条件（在 [MusicHomeScreen] 里判断）：当前没有任何已启用的 LX 音源，且没在「稍后」冷却期内。
 * 文案必须讲清两件事：脚本是联网从 GitHub 实时取的、不是安装包自带的；不装也还有平台原生搜索可用。
 *
 * R121 改法：**直接把云端清单列出来，按收录日期倒序，用户自己勾选要装哪几个。**
 *
 * 改之前这里只列 [MusicCloudSources.FALLBACK] 里 `recommended = true` 的那两条，而且给的是
 * 「一键获取推荐」——两个问题：①它读的是**代码内置**清单，不是云端清单，往仓库里加源对这个弹窗完全无效；
 * ②哪些源该装由代码替用户决定。现在改成：读云端清单（失败才回退内置）、全量列出、默认只勾推荐项、
 * 勾几个装几个。默认勾选只是「给个起点」，不阻止用户改。
 */
@Composable
fun MusicSourcePromptDialog(
    onDismiss: () -> Unit,
    onImported: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var busyJob by remember { mutableStateOf<Job?>(null) }
    var result by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var catalog by remember { mutableStateOf<MusicCloudCatalog?>(null) }
    // 勾选状态按 id 存：列表会随清单刷新重排，按下标存会错位到别的源上。
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }

    // 打开即强制同步云端清单（清 CDN 缓存 + 时间戳）：仓库新增音源立刻出现在这里，不等发版。
    LaunchedEffect(Unit) {
        val loaded = MusicCloudSources.refreshCatalog(context)
        catalog = loaded
        // 默认勾上「清单标了推荐」的条目；用户不动就直接走推荐，动了就完全听用户的。
        selected = loaded.sources.filter { it.recommended }.map { it.id }.toSet()
        loading = false
    }

    val ordered = remember(catalog) {
        catalog?.let { MusicCloudSources.sortedByDate(it.sources) } ?: emptyList()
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

    MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current)) {
    AlertDialog(
        // 点弹窗外部空白不关闭，避免误触打断正在查看/获取的提示；获取中按返回键等同于点「取消获取」。
        onDismissRequest = { if (busy) cancelFetch() else onDismiss() },
        properties = DialogProperties(dismissOnClickOutside = false),
        shape = musicDialogShape(),
        containerColor = musicSheetCardColor(),
        tonalElevation = 0.dp,
        icon = { Icon(Icons.Default.Cloud, null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("还没有音源脚本 · 云端 " + ordered.size + " 条可选", fontWeight = FontWeight.Bold, fontFamily = musicUiDisplayFamily()) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    "清风不再把音源脚本打进安装包，改为从 GitHub 实时拉取最新版（自动走加速线路，失败回退官方直连）。" +
                        "下面是云端清单里的全部条目，按收录日期从新到旧排列，勾选你要的即可；不装也能用平台原生搜索。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                catalog?.let { loaded ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            MusicCloudSources.catalogLine(loaded),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            enabled = !busy && !loading,
                            onClick = {
                                scope.launch {
                                    loading = true
                                    val refreshed = MusicCloudSources.refreshCatalog(context)
                                    catalog = refreshed
                                    selected = refreshed.sources.filter { it.recommended }.map { it.id }.toSet()
                                    loading = false
                                }
                            },
                        ) { Text(if (loading) "同步中…" else "刷新") }
                    }
                    if (!loaded.fromRemote) {
                        Text(
                            "云端清单没取到，下面是随版本内置的兜底条目；联网后重新进入音乐页可看到最新清单。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (loading) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "正在实时同步云端清单…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            // 清单会越加越长，弹窗里给一个固定上限 + 内部滚动，避免按钮被挤出屏幕。
                            .heightIn(max = 300.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        ordered.forEach { source ->
                            CloudPickRow(
                                source = source,
                                checked = selected.contains(source.id),
                                enabled = !busy,
                                onToggle = {
                                    selected = if (selected.contains(source.id)) {
                                        selected - source.id
                                    } else {
                                        selected + source.id
                                    }
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "已选 " + chosen.size + " / " + ordered.size + " 条" +
                            (MusicCloudSources.latestDate(ordered).takeIf { it.isNotBlank() }
                                ?.let { " · 最近收录 " + it } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                result?.let { msg ->
                    Spacer(Modifier.height(4.dp))
                    Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                if (busy) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("正在从云端获取，可随时取消…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                // 批量获取前只弹一次加速探活弹窗并显示各线路延迟；后续脚本复用同一份线路顺序。
                                val template = MusicCloudSources.probeTemplateFor(
                                    chosen,
                                    title = "云端音源加速线路",
                                    subtitle = "获取选中 ${chosen.size} 个音源前探测各加速地址延迟，自动选择最低延迟线路",
                                )
                                ensureActive()
                                // 串行装：复用同一探活顺序，串行还能让第一条先可用。
                                chosen.forEach { source ->
                                    ensureActive()
                                    MusicCloudSources.install(context, source, template)
                                        .onSuccess { ok++ }
                                        .onFailure { lastError = it.message }
                                    ensureActive()
                                }
                                if (busyJob === myJob) {
                                    result = when {
                                        ok > 0 -> "已获取 $ok 个音源，可在「音源生态」里切换主音源"
                                        chosen.isEmpty() -> "没有勾选任何音源"
                                        else -> "获取失败：" + (lastError ?: "网络异常，可稍后重试或手动导入")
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
                                    result = "获取失败：" + (error.message ?: "网络异常，可稍后重试或手动导入")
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
                        MusicSourcePromptPrefs.snooze(context)
                        onDismiss()
                    }
                },
            ) {
                Text(if (busy) "取消获取" else "稍后")
            }
        },
    )
    }
}

/** 弹窗里的一行可选音源：勾选框 + 名称/版本 + 日期 + 平台 + 风险标注。 */
@Composable
private fun CloudPickRow(
    source: MusicCloudSource,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else Color.Transparent)
            .padding(horizontal = 3.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() }, enabled = enabled)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    source.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    "v" + source.version,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    MusicCloudSources.dateLabel(source),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                )
            }
            Text(
                source.platforms + " · " + source.license,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // 风险标注单独一行红字：用户自选的前提是看得见代价，不能只把好处摆在勾选框旁边。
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
