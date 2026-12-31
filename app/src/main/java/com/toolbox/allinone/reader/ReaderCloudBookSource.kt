package com.toolbox.allinone.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import ui.feice.mochi.basic.MochiTextField
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 云端书源服务（Yiove 公开书源库，非官方接口，仅作为用户主动导入的候选来源）。 */
internal const val READER_CLOUD_BOOK_SOURCE_API = "https://shuyuan-api.yiove.com"
internal const val READER_CLOUD_BOOK_SOURCE_PAGE_SIZE = 20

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
    var requestSeq by remember { mutableStateOf(0) }
    var lastRequestKeyword by remember { mutableStateOf("") }
    var lastRequestPage by remember { mutableStateOf(1) }

    fun load(targetPage: Int, keyword: String) {
        if (loading) return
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
        if (importingId != null) return
        importingId = item.id
        actionError = null
        scope.launch {
            try {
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
            } catch (failure: Exception) {
                actionError = "读取书源失败：${failure.message.orEmpty().take(140)}"
            } finally {
                importingId = null
            }
        }
    }

    LaunchedEffect(Unit) { load(1, "") }

    AlertDialog(
        onDismissRequest = { if (importingId == null) onDismiss() },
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
                Modifier.fillMaxWidth().heightIn(max = 470.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "搜索公开书源库并选择要导入的书源。列表只读取元信息，不会自动导入或执行书源脚本；点击「导入」后会进入现有书源预览，由你确认后再保存。",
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
                        enabled = !loading && importingId == null,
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
                        TextButton(enabled = !loading && importingId == null, onClick = {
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
                Box(Modifier.fillMaxWidth().height(240.dp)) {
                    when {
                        loading && data == null -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
                                Modifier.fillMaxSize(),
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
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    if (activeKeyword.isBlank()) "云端书源库暂时没有返回内容" else "没有找到相关书源",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        else -> {
                            LazyColumn(
                                Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(data.items, key = { it.id }) { item ->
                                    ReaderCloudBookSourceRow(
                                        item = item,
                                        importing = importingId == item.id,
                                        enabled = importingId == null && !loading,
                                        onImport = { importItem(item) },
                                    )
                                }
                            }
                        }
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
                            enabled = !loading && importingId == null && data.page > 1,
                            onClick = { load(data.page - 1, activeKeyword) },
                        ) { Text("上一页") }
                        TextButton(
                            enabled = !loading && importingId == null && data.pages > 0 && data.page < data.pages,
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
            TextButton(enabled = importingId == null, onClick = onDismiss) { Text("关闭") }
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
