package com.toolbox.allinone.life

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import java.util.Locale
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private data class HotBoard(val id: String, val label: String, val endpoint: String)

private val hotBoards = listOf(
    HotBoard("baidu", "百度", "/v2/baidu/hot"),
    HotBoard("weibo", "微博", "/v2/weibo"),
    HotBoard("zhihu", "知乎", "/v2/zhihu"),
    HotBoard("toutiao", "头条", "/v2/toutiao"),
    HotBoard("douyin", "抖音", "/v2/douyin"),
    HotBoard("bili", "B站", "/v2/bili"),
    HotBoard("rednote", "小红书", "/v2/rednote"),
    HotBoard("quark", "夸克", "/v2/quark"),
    HotBoard("tieba", "贴吧", "/v2/baidu/tieba"),
)

private data class HotEntry(
    val rank: String,
    val title: String,
    val desc: String,
    val hot: String,
    val link: String,
)

private fun hotValueText(o: JSONObject): String {
    val desc = o.optString("hot_value_desc").ifBlank { o.optString("score_desc") }
    if (desc.isNotBlank()) return desc
    val hv = o.opt("hot_value")
    val sc = o.opt("score")
    val raw = if (hv is Number && hv.toLong() > 0L) hv else if (hv is String && hv.isNotBlank() && hv != "0") hv else sc
    if (raw is Number) {
        val value = raw.toLong()
        if (value <= 0L) return ""
        return if (value >= 10_000L) String.format(Locale.CHINA, "%.1f万", value / 10_000.0) else value.toString()
    }
    if (raw is String && raw.isNotBlank() && raw != "0") return raw.replace("w", "万").replace("W", "万")
    return ""
}

/** 今日热榜：聚合百度/微博/知乎/头条/抖音/B站/小红书/夸克/贴吧九平台热榜，主域失败自动切换 60s API 公共镜像。 */
@Composable
fun HotBoardScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { lifePrefs(context) }
    val scope = rememberCoroutineScope()
    val lastAttempts = remember { mutableMapOf<String, Long>() }

    var selected by remember { mutableStateOf("baidu") }
    var raw by remember { mutableStateOf(LifeWeb.cacheGet(prefs, "hot_baidu")) }
    var savedAt by remember { mutableLongStateOf(LifeWeb.cacheSavedAt(prefs, "hot_baidu")) }
    var loadingSlug by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf<Int?>(null) }

    fun load(slug: String, force: Boolean) {
        if (loadingSlug != null) return
        val now = System.currentTimeMillis()
        if (!force && now - (lastAttempts[slug] ?: 0L) < 60_000L) return
        lastAttempts[slug] = now
        loadingSlug = slug
        if (selected == slug) error = null
        scope.launch {
            try {
                val board = hotBoards.first { it.id == slug }
                val fresh = LifeWeb.fetch60sRaw(board.endpoint)
                LifeWeb.cachePut(prefs, "hot_$slug", fresh)
                if (selected == slug) {
                    raw = fresh
                    savedAt = LifeWeb.cacheSavedAt(prefs, "hot_$slug")
                    error = null
                }
            } catch (t: Throwable) {
                if (selected == slug) error = LifeWeb.errorText(t)
            } finally {
                if (loadingSlug == slug) loadingSlug = null
            }
        }
    }

    fun choose(slug: String) {
        if (slug == selected) return
        selected = slug
        raw = LifeWeb.cacheGet(prefs, "hot_$slug")
        savedAt = LifeWeb.cacheSavedAt(prefs, "hot_$slug")
        expanded = null
        error = null
    }

    LaunchedEffect(selected) {
        val currentRaw = LifeWeb.cacheGet(prefs, "hot_$selected")
        raw = currentRaw
        savedAt = LifeWeb.cacheSavedAt(prefs, "hot_$selected")
        val age = System.currentTimeMillis() - savedAt
        if (currentRaw == null || age > 5 * 60_000L) load(selected, force = false)
    }

    val boardLabel = hotBoards.firstOrNull { it.id == selected }?.label ?: "热榜"
    val data = LifeWeb.dataFromRaw(raw) as? JSONArray
    val entries = remember(raw) {
        if (data == null) emptyList() else List(data.length()) { i ->
            val o = data.optJSONObject(i) ?: JSONObject()
            HotEntry(
                rank = o.optString("rank").ifBlank { (i + 1).toString() },
                title = o.optString("title"),
                desc = o.optString("detail").ifBlank { o.optString("desc") }
                    .ifBlank { o.optString("summary") }.ifBlank { o.optString("abstract") },
                hot = hotValueText(o),
                link = o.optString("link").ifBlank { o.optString("url") }.replace("&amp;", "&"),
            )
        }.filter { it.title.isNotBlank() }
    }

    LifePage("今日热榜", "九大平台热榜 · 60s API 多线路", onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LifeCard {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        hotBoards.forEach { board ->
                            LifeChip(
                                text = board.label,
                                selected = selected == board.id,
                                onClick = { choose(board.id) },
                            )
                        }
                    }
                    Text(
                        "$boardLabel 热榜 · ${entries.size} 条 · " +
                            if (savedAt > 0L) "缓存 ${LifeWeb.formatTime(savedAt)}（${LifeWeb.formatAgo(savedAt)}）" else "尚未缓存",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { load(selected, force = true) },
                        enabled = loadingSlug == null,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (loadingSlug == selected) "刷新中…" else "刷新$boardLabel 热榜") }
                    Text(
                        "打开或切换榜单时自动更新（缓存 5 分钟内不重复请求）；主域限流时自动切换镜像，失败保留缓存。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (loadingSlug == selected) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) }
            }
            error?.let { msg ->
                item {
                    LifeCard {
                        Text("加载失败", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                        Text("$msg。已自动尝试备用镜像，仍失败时请稍后重试。", style = MaterialTheme.typography.bodySmall)
                        Button(
                            onClick = { load(selected, force = true) },
                            enabled = loadingSlug == null,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("重试") }
                    }
                }
            }

            if (entries.isEmpty() && loadingSlug != selected) {
                item {
                    LifeCard {
                        Text(
                            if (raw == null) "点击刷新获取${boardLabel}热榜。" else "${boardLabel}暂无榜单数据。",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            itemsIndexed(entries) { index, entry ->
                val isExpanded = expanded == index
                LifeCard(modifier = Modifier.clickable { expanded = if (isExpanded) null else index }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = when (entry.rank.toIntOrNull()) {
                                1, 2, 3 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            },
                        ) {
                            Text(
                                entry.rank,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if ((entry.rank.toIntOrNull() ?: 99) <= 3) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            entry.title,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (entry.desc.isNotBlank()) {
                        Text(
                            entry.desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (isExpanded) Int.MAX_VALUE else 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            entry.hot,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (entry.link.startsWith("http")) {
                            TextButton(onClick = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(entry.link))) }
                                    .onFailure { Toast.makeText(context, "无法打开链接", Toast.LENGTH_SHORT).show() }
                            }) { Text("查看") }
                        }
                    }
                }
            }

            item {
                LifeCard {
                    Text(
                        "数据来源：60s API（MIT，Vikiboss/60s）聚合各平台公开热榜；榜单排序与标题以来源站点为准。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}