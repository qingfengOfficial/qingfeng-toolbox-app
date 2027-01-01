package com.toolbox.allinone.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.update.GithubAccelProbeCancelledException
import com.toolbox.allinone.update.GithubAccelProbeHub
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import ui.feice.mochi.basic.MochiTextField
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 云端书源服务（Yiove 公开书源库，非官方接口，仅作为用户主动导入的候选来源）。 */
internal const val READER_CLOUD_BOOK_SOURCE_API = "https://shuyuan-api.yiove.com"
internal const val READER_CLOUD_BOOK_SOURCE_PAGE_SIZE = 20

/** 单条云端书源的导入 JSON 地址；单条导入与加速探活共用同一口径。 */
internal fun readerCloudBookSourceImportUrl(id: String): String =
    "$READER_CLOUD_BOOK_SOURCE_API/import/book-source/${java.net.URLEncoder.encode(id.trim(), "UTF-8")}"

/** 单次「一键导入全部」最多抓取的书源条数（按当前筛选最新排序），避免云端全库数万条拖垮本机。 */
internal const val READER_CLOUD_BOOK_SOURCE_BATCH_MAX = 100

data class ReaderCloudBookSourceItem(
    val id: String,
    val name: String,
    val url: String,
    val description: String,
    val valid: Boolean,
    val views: Int,
    val addedText: String,
)

data class ReaderCloudBookSourcePage(
    val items: List<ReaderCloudBookSourceItem>,
    val total: Int,
    val page: Int,
    val size: Int,
    val pages: Int,
)

internal fun JSONObject.optCloudText(name: String): String =
    if (isNull(name)) "" else optString(name, "").trim()

internal fun formatReaderCloudBookSourceDate(epochSeconds: Long): String {
    if (epochSeconds <= 0L) return ""
    val millis = if (epochSeconds > 10_000_000_000L) epochSeconds else epochSeconds * 1000L
    return runCatching {
        SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date(millis))
    }.getOrDefault("")
}

/**
 * 云端书源读取前的线路探活弹窗：复用全局 [GithubAccelProbeHub] 弹窗展示真实延迟。
 * Yiove 公开接口不是 GitHub 地址，因此这里只探测云端书源接口本身（单条原始线路）；
 * 从 URL 导入 GitHub 书源文件时仍会走完整的 GitHub 多线路加速探活。
 */
private suspend fun probeCloudBookSourceRoute(rawUrl: String, subtitle: String) {
    GithubAccelProbeHub.probeWithDialog(
        rawUrl = rawUrl,
        title = "云端书源加速线路",
        subtitle = subtitle,
        holdMs = 900L,
        actionHint = "即将开始读取云端书源；如需中止请点右侧「取消」。",
    )
}

/**
 * 书源管理里的「云端书源」弹窗：
 * 在线搜索 Yiove 公开书源库，只展示元信息；点击导入后仍走现有 previewImportText -> 预览确认 -> importText。
 */
@Composable
internal fun ReaderCloudBookSourceDialog(
    repository: ReaderBookSourceRepository,
    onDismiss: () -> Unit,
    onPreviewReady: (String, BookSourceImportPreview) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var activeKeyword by remember { mutableStateOf("") }
    var page by remember { mutableStateOf(1) }
    var pageData by remember { mutableStateOf<ReaderCloudBookSourcePage?>(null) }
    var loading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var importingId by remember { mutableStateOf<String?>(null) }
    // 非空表示正在批量读取：first=已处理条数，second=本批总条数
    var batchProgress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var batchJob by remember { mutableStateOf<Job?>(null) }
    var requestSeq by remember { mutableStateOf(0) }
    var lastRequestKeyword by remember { mutableStateOf("") }
    var lastRequestPage by remember { mutableStateOf(1) }

    fun load(targetPage: Int, keyword: String) {
        if (loading || batchProgress != null) return
        loading = true
        loadError = null
        actionError = null
        requestSeq += 1
        val seq = requestSeq
        val safePage = targetPage.coerceAtLeast(1)
        lastRequestPage = safePage
        lastRequestKeyword = keyword
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    repository.cloudBookSources(
                        keyword = keyword,
                        page = safePage,
                        pageSize = READER_CLOUD_BOOK_SOURCE_PAGE_SIZE,
                    )
                }
                if (seq == requestSeq) {
                    pageData = result
                    page = result.page
                    activeKeyword = keyword
                }
            } catch (failure: Exception) {
                if (seq == requestSeq) {
                    loadError = failure.message.orEmpty().take(160).ifBlank { "网络异常" }
                }
            } finally {
                if (seq == requestSeq) loading = false
            }
        }
    }

    fun importItem(item: ReaderCloudBookSourceItem) {
        if (importingId != null || batchProgress != null) return
        importingId = item.id
        actionError = null
        scope.launch {
            try {
                probeCloudBookSourceRoute(
                    rawUrl = readerCloudBookSourceImportUrl(item.id),
                    subtitle = "读取「${item.name.take(18)}」前先探测云端书源接口延迟",
                )
                val result = withContext(Dispatchers.IO) {
                    val text = repository.cloudBookSourceImportText(item.id)
                    val preview = repository.previewImportText(text)
                    text to preview
                }
                val (text, preview) = result
                if (preview.validSources.isEmpty()) {
                    actionError = preview.messages.firstOrNull()?.take(160) ?: "没有识别到可导入的书源规则"
                } else {
                    onPreviewReady(text, preview)
                }
            } catch (cancelled: GithubAccelProbeCancelledException) {
                actionError = "已取消读取云端书源"
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                actionError = "读取书源失败：${failure.message.orEmpty().take(140)}"
            } finally {
                importingId = null
            }
        }
    }

    fun cancelBatchImport() {
        val job = batchJob ?: return
        // 先清掉当前批次身份与进度，旧协程在阻塞网络调用返回后只能看到已取消，不能再写回进度或覆盖新一批状态。
        batchJob = null
        batchProgress = null
        actionError = "已取消一键导入"
        job.cancel()
    }

    fun importAll() {
        if (loading || importingId != null || batchProgress != null) return
        actionError = null
        val keyword = activeKeyword
        val job = scope.launch(start = CoroutineStart.LAZY) {
            val myJob = currentCoroutineContext()[Job]
            try {
                ensureActive()
                batchProgress = 0 to 0
                probeCloudBookSourceRoute(
                    rawUrl = "$READER_CLOUD_BOOK_SOURCE_API/shuyuan/book-sources?page=1&page_size=1",
                    subtitle = "批量读取当前筛选最新 $READER_CLOUD_BOOK_SOURCE_BATCH_MAX 条前先探测云端书源接口延迟",
                )
                ensureActive()
                val first = withContext(Dispatchers.IO) {
                    repository.cloudBookSources(keyword, 1, READER_CLOUD_BOOK_SOURCE_PAGE_SIZE)
                }
                ensureActive()
                if (first.items.isEmpty()) {
                    if (batchJob === myJob) actionError = "当前筛选没有可导入的云端书源"
                    return@launch
                }
                val target = minOf(first.total.coerceAtLeast(first.items.size), READER_CLOUD_BOOK_SOURCE_BATCH_MAX)
                val pagesNeeded = ((target + READER_CLOUD_BOOK_SOURCE_PAGE_SIZE - 1) / READER_CLOUD_BOOK_SOURCE_PAGE_SIZE)
                    .coerceIn(1, first.pages.coerceAtLeast(1))
                val collected = LinkedHashMap<String, ReaderCloudBookSourceItem>()
                for (p in 1..pagesNeeded) {
                    ensureActive()
                    val pageData = if (p == 1) first else withContext(Dispatchers.IO) {
                        repository.cloudBookSources(keyword, p, READER_CLOUD_BOOK_SOURCE_PAGE_SIZE)
                    }
                    ensureActive()
                    for (item in pageData.items) {
                        if (collected.size >= target) break
                        collected.putIfAbsent(item.id, item)
                    }
                    if (collected.size >= target) break
                }
                val items = collected.values.toList()
                if (items.isEmpty()) {
                    if (batchJob === myJob) actionError = "当前筛选没有可导入的云端书源"
                    return@launch
                }
                if (batchJob === myJob) batchProgress = 0 to items.size
                val combined = JSONArray()
                var failed = 0
                val failedNames = mutableListOf<String>()
                items.forEachIndexed { index, item ->
                    ensureActive()
                    try {
                        val raw = withContext(Dispatchers.IO) { repository.cloudBookSourceImportText(item.id) }
                        when (val parsed = JSONTokener(raw).nextValue()) {
                            is JSONArray -> for (i in 0 until parsed.length()) combined.put(parsed.opt(i))
                            is JSONObject -> combined.put(parsed)
                            else -> throw IllegalStateException("返回内容不是 JSON 书源")
                        }
                    } catch (cancelled: CancellationException) {
                        // CancellationException 也是 Exception，必须单独透传，否则会被下面的失败计数吞掉并继续跑完整个批次。
                        throw cancelled
                    } catch (failure: Exception) {
                        failed++
                        if (failedNames.size < 3) failedNames += item.name.take(24)
                    }
                    ensureActive()
                    if (batchJob === myJob) batchProgress = index + 1 to items.size
                }
                ensureActive()
                if (combined.length() == 0) {
                    if (batchJob === myJob) {
                        actionError = "一键导入失败：没有取到可用书源" + if (failed > 0) "（失败 $failed 条）" else ""
                    }
                    return@launch
                }
                val text = combined.toString()
                val preview = withContext(Dispatchers.IO) { repository.previewImportText(text) }
                ensureActive()
                if (preview.validSources.isEmpty()) {
                    if (batchJob === myJob) {
                        actionError = preview.messages.firstOrNull()?.take(160) ?: "没有识别到可导入的书源规则"
                    }
                    return@launch
                }
                if (first.total > items.size) {
                    // 记录一次可见提示：预览弹窗会显示实际条数，这里仅用于关闭前日志与可追溯性。
                    ReaderLog.i("ReaderCloud", "一键导入当前筛选：云端共 ${first.total} 条，本批读取最新 ${items.size} 条（上限 $READER_CLOUD_BOOK_SOURCE_BATCH_MAX），失败 $failed 条")
                }
                if (batchJob === myJob) onPreviewReady(text, preview)
            } catch (cancelled: GithubAccelProbeCancelledException) {
                if (batchJob === myJob) actionError = "已取消一键导入"
            } catch (cancelled: CancellationException) {
                if (batchJob === myJob) actionError = "已取消一键导入"
                throw cancelled
            } catch (failure: Exception) {
                if (batchJob === myJob) {
                    actionError = "一键导入失败：${failure.message.orEmpty().take(140).ifBlank { "网络异常" }}"
                }
            } finally {
                if (batchJob === myJob) {
                    batchJob = null
                    batchProgress = null
                }
            }
        }
        batchJob = job
        job.start()
    }

    LaunchedEffect(Unit) { load(1, "") }

    AlertDialog(
        onDismissRequest = { if (importingId == null && batchProgress == null) onDismiss() },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("云端书源", fontWeight = FontWeight.Bold)
                Text(
                    "Yiove 公开书源库 · 导入前仍需预览确认",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "搜索公开书源库并选择要导入的书源。列表只读取元信息，不会自动导入或执行书源脚本；点击「导入」后会进入现有书源预览，由你确认后再保存。「一键导入全部书源」会抓取当前筛选下最新 $READER_CLOUD_BOOK_SOURCE_BATCH_MAX 条并合并到同一预览中统一确认（云端全库数万条，避免一次导入过多导致卡顿）。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MochiTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = "搜索书源名称或站点域名",
                    )
                    Button(
                        onClick = { load(1, query) },
                        enabled = !loading && importingId == null && batchProgress == null,
                        shape = RoundedCornerShape(12.dp),
                    ) { Text("搜索") }
                }
                if (activeKeyword.isNotBlank()) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            "当前搜索：$activeKeyword",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(enabled = !loading && importingId == null && batchProgress == null, onClick = {
                            query = ""
                            load(1, "")
                        }) { Text("清除") }
                    }
                }
                if (actionError != null) {
                    Text(
                        actionError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                val data = pageData
                when {
                    loading && data == null -> {
                        Box(Modifier.fillMaxWidth().padding(vertical = 28.dp), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(Modifier.size(26.dp), strokeWidth = 2.dp)
                                Text(
                                    "正在读取云端书源…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    loadError != null -> {
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = 20.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                "读取失败：$loadError",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                            )
                            TextButton(onClick = { load(lastRequestPage, lastRequestKeyword) }) { Text("重试") }
                        }
                    }
                    data == null || data.items.isEmpty() -> {
                        Box(Modifier.fillMaxWidth().padding(vertical = 28.dp), contentAlignment = Alignment.Center) {
                            Text(
                                if (activeKeyword.isBlank()) "云端书源库暂时没有返回内容" else "没有找到相关书源",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    else -> {
                        Column(
                            Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            data.items.forEach { item ->
                                key(item.id) {
                                    ReaderCloudBookSourceRow(
                                        item = item,
                                        importing = importingId == item.id,
                                        enabled = importingId == null && !loading && batchProgress == null,
                                        onImport = { importItem(item) },
                                    )
                                }
                            }
                        }
                    }
                }
                val currentBatch = batchProgress
                val canBatch = !loading && importingId == null && currentBatch == null && data != null && data.items.isNotEmpty()
                OutlinedButton(
                    onClick = { importAll() },
                    enabled = canBatch,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    if (currentBatch != null) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (currentBatch.second > 0) "正在读取书源 ${currentBatch.first}/${currentBatch.second}…"
                            else "正在读取云端列表…",
                            maxLines = 1,
                        )
                    } else {
                        Text("一键导入全部书源（最多 $READER_CLOUD_BOOK_SOURCE_BATCH_MAX 条）", maxLines = 1)
                    }
                }
                if (currentBatch != null) {
                    OutlinedButton(
                        onClick = { cancelBatchImport() },
                        enabled = batchJob != null,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("取消一键导入", maxLines = 1)
                    }
                }
                if (data != null) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            "共 ${data.total} 条 · 第 ${data.page}/${data.pages.coerceAtLeast(1)} 页",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            enabled = !loading && importingId == null && batchProgress == null && data.page > 1,
                            onClick = { load(data.page - 1, activeKeyword) },
                        ) { Text("上一页") }
                        TextButton(
                            enabled = !loading && importingId == null && batchProgress == null && data.pages > 0 && data.page < data.pages,
                            onClick = { load(data.page + 1, activeKeyword) },
                        ) { Text("下一页") }
                    }
                }
                Text(
                    "数据来自 Yiove 公开书源库，接口与书源可用性由第三方维护，可能随时变化。导入只保存规则，站点登录、Cookie 与规则有效性需自行验证；请遵守站点条款与作品版权。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            val batchRunning = batchProgress != null
            TextButton(
                enabled = importingId == null,
                onClick = {
                    if (batchRunning) cancelBatchImport()
                    onDismiss()
                },
            ) { Text(if (batchRunning) "取消并关闭" else "关闭") }
        },
    )
}

@Composable
private fun ReaderCloudBookSourceRow(
    item: ReaderCloudBookSourceItem,
    importing: Boolean,
    enabled: Boolean,
    onImport: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f)),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        item.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        item.url.ifBlank { "未提供站点地址" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = onImport,
                    enabled = enabled,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    if (importing) {
                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(5.dp))
                    }
                    Text(if (importing) "读取中" else "导入")
                }
            }
            if (item.description.isNotBlank()) {
                Text(
                    item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (item.valid) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                    } else {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.62f)
                    },
                ) {
                    Text(
                        if (item.valid) "上游标记有效" else "上游标记失效",
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.valid) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                    )
                }
                if (item.addedText.isNotBlank()) {
                    Text(
                        "收录 ${item.addedText}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (item.views > 0) {
                    Text(
                        "${item.views} 次查看",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
