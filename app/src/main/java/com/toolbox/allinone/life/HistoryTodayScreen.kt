package com.toolbox.allinone.life

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch
import org.json.JSONObject

private const val HISTORY_CACHE = "history_today"

private data class HistoryEntry(
    val year: String,
    val title: String,
    val description: String,
    val type: String,
    val link: String,
)

private val historyFilters = listOf("全部", "事件", "出生", "逝世")

private fun historyTypeLabel(type: String): String = when (type) {
    "birth" -> "出生"
    "death" -> "逝世"
    else -> "事件"
}

/** R80：参考实现 today_in_history 对应页面，数据来自 60s API /v2/today-in-history。 */
@Composable
fun HistoryTodayScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val prefs = remember { lifePrefs(context) }
    val scope = rememberCoroutineScope()

    var raw by remember { mutableStateOf(LifeWeb.cacheGet(prefs, HISTORY_CACHE)) }
    var savedAt by remember { mutableLongStateOf(LifeWeb.cacheSavedAt(prefs, HISTORY_CACHE)) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var filter by remember { mutableStateOf("全部") }
    var expanded by remember { mutableStateOf<Int?>(null) }

    fun refresh() {
        if (loading) return
        loading = true
        error = null
        scope.launch {
            try {
                val fresh = LifeWeb.fetch60sRaw("/v2/today-in-history")
                LifeWeb.cachePut(prefs, HISTORY_CACHE, fresh)
                raw = fresh
                savedAt = LifeWeb.cacheSavedAt(prefs, HISTORY_CACHE)
            } catch (t: Throwable) {
                error = LifeWeb.errorText(t)
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        val cached = LifeWeb.dataFromRaw(raw) as? JSONObject
        val todayMonthDay = LocalDate.now().format(DateTimeFormatter.ofPattern("MM-dd"))
        if (raw == null || cached?.optString("date").orEmpty() != todayMonthDay) refresh()
    }
    LaunchedEffect(filter) { expanded = null }

    val data = LifeWeb.dataFromRaw(raw) as? JSONObject
    val date = data?.optString("date").orEmpty()
    val itemArr = data?.optJSONArray("items")
    val allEntries = remember(raw) {
        if (itemArr == null) emptyList() else List(itemArr.length()) { i ->
            val o = itemArr.optJSONObject(i) ?: JSONObject()
            HistoryEntry(
                year = o.optString("year"),
                title = o.optString("title"),
                description = o.optString("description"),
                type = o.optString("event_type"),
                link = o.optString("link"),
            )
        }.filter { it.title.isNotBlank() }
    }
    val entries = remember(allEntries, filter) {
        if (filter == "全部") allEntries else allEntries.filter { historyTypeLabel(it.type) == filter }
    }

    LifePage("历史上的今天", "往昔今日 · 60s API", onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LifeCard {
                    Text(
                        if (date.isNotBlank()) "$date · 共 ${allEntries.size} 条" else "历史上的今天",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (savedAt > 0L) "缓存于 ${LifeWeb.formatTime(savedAt)}（${LifeWeb.formatAgo(savedAt)}）" else "尚未缓存",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        historyFilters.forEach { label ->
                            LifeChip(text = label, selected = filter == label, onClick = { filter = label })
                        }
                    }
                    LifeRow {
                        Button(
                            onClick = { refresh() },
                            enabled = !loading,
                            modifier = Modifier.weight(1f),
                        ) { Text(if (loading) "刷新中…" else "刷新") }
                        OutlinedButton(
                            onClick = {
                                if (entries.isEmpty()) {
                                    Toast.makeText(context, "暂无可复制内容", Toast.LENGTH_SHORT).show()
                                } else {
                                    val text = buildString {
                                        appendLine("【历史上的今天 · $date】")
                                        entries.forEach { appendLine("${it.year}年 ${it.title}（${historyTypeLabel(it.type)}）\n${it.description}") }
                                    }
                                    clipboard.setText(AnnotatedString(text.trim()))
                                    Toast.makeText(context, "已复制 ${entries.size} 条", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text("复制当前") }
                    }
                }
            }

            if (loading) item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) }
            error?.let { msg ->
                item {
                    LifeCard {
                        Text("加载失败", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                        Text("$msg。已自动尝试备用镜像，仍失败时可稍后重试；已保留上次缓存。", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = { refresh() }, enabled = !loading) { Text("重试") }
                    }
                }
            }

            if (entries.isEmpty() && !loading) {
                item {
                    LifeCard {
                        Text(
                            if (raw == null) "点击刷新获取今日历史事件。" else "当前筛选下暂无条目。",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            itemsIndexed(entries) { index, entry ->
                val isExpanded = expanded == index
                LifeCard(modifier = Modifier.clickable { expanded = if (isExpanded) null else index }) {
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        ) {
                            Text(
                                entry.year,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(
                            entry.title,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (entry.description.isNotBlank()) {
                        Text(
                            entry.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (isExpanded) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (entry.description.length > 72) {
                            Text(
                                if (isExpanded) "收起" else "展开全文",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    LifeRow {
                        Text(
                            historyTypeLabel(entry.type),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        if (isExpanded && entry.link.startsWith("http")) {
                            OutlinedButton(onClick = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(entry.link))) }
                                    .onFailure { Toast.makeText(context, "无法打开链接", Toast.LENGTH_SHORT).show() }
                            }) { Text("查看词条") }
                        }
                    }
                }
            }

            item {
                LifeCard {
                    Text(
                        "数据来源：60s API（MIT，Vikiboss/60s）· 历史词条内容来自公开百科，仅供参考。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}