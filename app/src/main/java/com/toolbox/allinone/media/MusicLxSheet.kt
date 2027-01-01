package com.toolbox.allinone.media

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.material3.MochiMaterialTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.ui.theme.QfSwitch as Switch

/** R101「自定义音源」详情面板：优选模式、音质检测矩阵、来源统计、运行日志与加密格式说明。 */
@Composable
fun MusicLxSheet(onDismiss: () -> Unit) {
    MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current)) {
        MochiMaterialTheme(useMochiControls = true) { MusicLxSheetContent(onDismiss) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MusicLxSheetContent(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var settings by remember { mutableStateOf(MusicLxStore.load(context)) }
    var sources by remember { mutableStateOf(MusicSourceStore.lxSources(context)) }
    var activeId by remember { mutableStateOf(MusicSourceStore.activeLxSourceId(context)) }
    var checks by remember { mutableStateOf<List<MusicLxSourceCheck>>(emptyList()) }
    var running by remember { mutableStateOf(false) }
    var runningText by remember { mutableStateOf("") }
    var logs by remember { mutableStateOf(MusicLxStore.logs(context)) }
    var logFilter by remember { mutableStateOf(MusicLxText.LOGS_ALL) }
    var expandedId by remember { mutableStateOf<String?>(null) }
    var clearConfirm by remember { mutableStateOf(false) }
    val stats = remember { MusicLxController.healthStats(context) }
    val pool = MusicLxRules.poolSources(sources, settings, activeId)

    fun refresh() {
        sources = MusicSourceStore.lxSources(context)
        activeId = MusicSourceStore.activeLxSourceId(context)
        settings = MusicLxStore.load(context)
        logs = MusicLxStore.logs(context)
    }

    fun commit(next: MusicLxSettings) {
        settings = MusicLxStore.save(context, next)
    }

    fun runCheck() {
        if (running) return
        running = true
        runningText = MusicLxText.CHECK_PREPARING
        scope.launch {
            val active = sources.filter { it.enabled }
            runningText = MusicLxRules.checkRunning(0, active.size)
            checks = MusicLxController.inspect(context)
            refresh()
            running = false
        }
    }

    val cardBorder = musicSheetCardBorderColor()?.let { BorderStroke(1.dp, it) }
    ModalBottomSheet(
        shape = musicSheetShape(),
        containerColor = musicSheetCanvasColor(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        onDismissRequest = onDismiss,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp),
        ) {
            Text(MusicLxText.TITLE, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, fontFamily = musicUiDisplayFamily())
            Spacer(Modifier.height(2.dp))
            Text(
                MusicLxText.EMPTY_BODY,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(10.dp))
            Text(MusicLxText.MODE, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(MusicLxRules.MODE_AUTO, MusicLxRules.MODE_MANUAL).forEach { mode ->
                    MochiChip(
                        label = MusicLxRules.modeLabel(mode),
                        selected = settings.mode == mode,
                        onClick = { commit(settings.copy(mode = mode)) },
                    )
                }
            }
            Text(
                MusicLxRules.modeHint(settings.mode) + " · " + MusicLxRules.maxPoolSize() + "/" + pool.size,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(12.dp))
            Text(MusicLxText.SCRIPTS, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            if (sources.isEmpty()) {
                Text(MusicLxText.EMPTY_TITLE, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                sources.forEach { src ->
                    Surface(
                        shape = musicSurfaceShape(),
                        color = musicSheetCardColor(raised = true),
                        border = cardBorder,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    ) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(src.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        "${src.version} · ${src.author} · ${if (src.enabled) MusicLxText.STATUS_READY else MusicLxText.STATUS_IDLE}" +
                                            if (src.id == activeId) " · ${MusicLxText.IN_USE}" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(checked = src.enabled, onCheckedChange = {
                                    val enabled = MusicSourceStore.toggleLxSource(context, src.id)
                                    if (enabled) MusicLxController.logImport(context, src, true, "启用")
                                    refresh()
                                })
                            }
                            if (src.enabled) {
                                val inPool = src.id !in settings.excludedPoolIds
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    if (src.id != activeId) {
                                        TextButton(onClick = {
                                            MusicSourceStore.setActiveLxSource(context, src.id)
                                            refresh()
                                        }) { Text(MusicLxText.SET_CURRENT) }
                                    }
                                    TextButton(onClick = {
                                        settings = MusicLxStore.togglePool(context, src.id)
                                    }) { Text(if (inPool) MusicLxText.LEAVE_POOL else MusicLxText.POOLED) }
                                }
                            }
                        }
                    }
                }
            }
            Text(
                MusicLxRules.autoSummary(pool.size, sources.size),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )

            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(MusicLxText.CHECK, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        when {
                            running -> runningText
                            settings.lastCheckAt <= 0L -> MusicLxRules.neverCheckedText(sources)
                            MusicLxRules.isCheckOutdated(settings, sources) -> MusicLxText.CHECK_OUTDATED
                            else -> MusicLxText.CHECK_LEGEND
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(enabled = !running && sources.any { it.enabled }, onClick = { runCheck() }) {
                    Text(if (settings.lastCheckAt > 0L) MusicLxText.CHECK_AGAIN else MusicLxText.CHECK_RUN)
                }
            }
            if (checks.isNotEmpty()) {
                val passed = checks.count { it.canPlay }
                Text(
                    MusicLxRules.checkSummary(passed, checks.size, settings.lastCheckAt),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                checks.forEach { check ->
                    Surface(
                        shape = musicSurfaceShape(),
                        color = musicSheetCardColor(raised = true),
                        border = cardBorder,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    ) {
                        Column(Modifier.fillMaxWidth().padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(check.name + " " + check.version, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                    Text(
                                        check.status + " · " + MusicLxRules.platformNames(check.platforms) + " · " +
                                            MusicLxRules.platformSummary(check.qualities),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(onClick = {
                                    expandedId = if (expandedId == check.sourceId) null else check.sourceId
                                }) { Text(MusicLxText.CHECK_DETAILS) }
                            }
                            if (expandedId == check.sourceId) {
                                Text(
                                    MusicLxRules.detailFile(check.status, check.detail) + " · " + check.elapsedMs + "ms",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                check.cells.forEach { cell ->
                                    Text(
                                        "${cell.platformLabel} · ${cell.forQuality} · ${cell.status}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (sources.isNotEmpty() && settings.lastCheckAt > 0L) {
                Text(
                    MusicLxText.CHECK_DETAILS_TITLE + " · " + MusicLxText.CHECK_PENDING,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (stats.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(MusicLxText.SCORES, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                stats.take(5).forEach { item ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item.source, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, maxLines = 1)
                            Text(
                                MusicLxRules.statsSummaryLine(item),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        MusicLxRules.scoreStatus(item)?.let { status ->
                            Text(status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(MusicLxText.LOGS, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        MusicLxController.logSummary(context),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (clearConfirm) {
                    TextButton(onClick = {
                        MusicLxStore.clearLogs(context)
                        clearConfirm = false
                        logs = emptyList()
                    }) { Text(MusicLxText.LOGS_CLEAR) }
                    TextButton(onClick = { clearConfirm = false }) { Text(MusicLxText.DISMISS) }
                } else {
                    TextButton(enabled = logs.isNotEmpty(), onClick = { clearConfirm = true }) { Text(MusicLxText.LOGS_CLEAR) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MusicLxRules.logLevels().forEach { level ->
                    MochiChip(
                        label = level,
                        selected = logFilter == level,
                        onClick = { logFilter = level },
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            val shownLogs = MusicLxRules.filterLogs(
                logs,
                if (logFilter == MusicLxText.LOGS_ALL) null else logFilter,
            ).takeLast(20).reversed()
            if (shownLogs.isEmpty()) {
                Text(MusicLxText.LOGS_EMPTY, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                shownLogs.forEach { entry ->
                    Text(
                        MusicLxRules.logLine(entry),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (entry.level == MusicLxText.LOGS_ERROR) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                MusicLxText.SEALED + " · " + MusicLxText.SEALED_VALUE + "（mflac / mgg / qmc / tkm 等后缀仅识别，不破解）",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(MusicLxText.DISMISS) }
            }
        }
    }
}
