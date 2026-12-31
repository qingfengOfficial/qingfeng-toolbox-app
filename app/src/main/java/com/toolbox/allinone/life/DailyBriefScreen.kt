package com.toolbox.allinone.life

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private const val DAILY_BRIEF_CACHE = "daily_brief"

/** R80：参考实现 daily_brief 对应页面，数据来自 60s API /v2/60s。 */
@Composable
fun DailyBriefScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val prefs = remember { lifePrefs(context) }
    val scope = rememberCoroutineScope()

    var raw by remember { mutableStateOf(LifeWeb.cacheGet(prefs, DAILY_BRIEF_CACHE)) }
    var savedAt by remember { mutableLongStateOf(LifeWeb.cacheSavedAt(prefs, DAILY_BRIEF_CACHE)) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        if (loading) return
        loading = true
        error = null
        scope.launch {
            try {
                val fresh = LifeWeb.fetch60sRaw("/v2/60s")
                LifeWeb.cachePut(prefs, DAILY_BRIEF_CACHE, fresh)
                raw = fresh
                savedAt = LifeWeb.cacheSavedAt(prefs, DAILY_BRIEF_CACHE)
            } catch (t: Throwable) {
                error = LifeWeb.errorText(t)
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        val cachedData = LifeWeb.dataFromRaw(raw) as? JSONObject
        val cachedDate = cachedData?.optString("date").orEmpty()
        if (raw == null || cachedDate != LocalDate.now().toString()) refresh()
    }

    val data = LifeWeb.dataFromRaw(raw) as? JSONObject
    val date = data?.optString("date").orEmpty()
    val week = data?.optString("day_of_week").orEmpty()
    val lunar = data?.optString("lunar_date").orEmpty()
    val tip = data?.optString("tip").orEmpty()
    val link = data?.optString("link").orEmpty()
    val updated = data?.optString("api_updated").orEmpty().ifBlank { data?.optString("updated").orEmpty() }
    val newsArr = data?.optJSONArray("news") ?: JSONArray()
    val news = remember(raw) {
        List(newsArr.length()) { newsArr.optString(it) }.filter { it.isNotBlank() }
    }

    LifePage("每日简报", "60秒读懂世界 · 60s API", onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LifeCard {
                    if (date.isNotBlank() || week.isNotBlank() || lunar.isNotBlank()) {
                        Text(
                            listOf(date, week, lunar).filter { it.isNotBlank() }.joinToString(" · "),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    } else {
                        Text("每日简报", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        if (savedAt > 0L) "缓存时间 ${LifeWeb.formatTime(savedAt)}（${LifeWeb.formatAgo(savedAt)}）" else "尚未缓存",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (updated.isNotBlank()) {
                        Text(
                            "数据源更新 $updated",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LifeRow {
                        Button(
                            onClick = { refresh() },
                            enabled = !loading,
                            modifier = Modifier.weight(1f),
                        ) { Text(if (loading) "刷新中…" else "刷新") }
                        OutlinedButton(
                            onClick = {
                                if (news.isEmpty()) {
                                    Toast.makeText(context, "暂无可复制内容", Toast.LENGTH_SHORT).show()
                                } else {
                                    val text = buildString {
                                        appendLine("【每日简报】${listOf(date, week, lunar).filter { it.isNotBlank() }.joinToString(" ")}")
                                        news.forEachIndexed { i, s -> appendLine("${i + 1}. $s") }
                                        if (tip.isNotBlank()) appendLine("每日一句：$tip")
                                    }
                                    clipboard.setText(AnnotatedString(text.trim()))
                                    Toast.makeText(context, "简报已复制", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text("复制简报") }
                    }
                }
            }

            if (loading) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) }
            }
            error?.let { msg ->
                item {
                    LifeCard {
                        Text("加载失败", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                        Text("$msg。已自动尝试备用镜像，仍失败时请稍后重试；已保留上次缓存。", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = { refresh() }, enabled = !loading) { Text("重试") }
                    }
                }
            }

            if (news.isNotEmpty()) {
                item {
                    Text(
                        "今日要闻 · ${news.size} 条",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                itemsIndexed(news) { index, item ->
                    LifeCard {
                        Text(
                            "${index + 1}. $item",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            } else if (!loading && raw != null) {
                item {
                    LifeCard { Text("暂无简报内容，点击刷新重试。", style = MaterialTheme.typography.bodySmall) }
                }
            }

            if (tip.isNotBlank()) {
                item {
                    LifeCard {
                        Text("每日一句", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(tip, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    }
                }
            }

            item {
                LifeCard {
                    Text(
                        "数据来源：60s API（MIT，Vikiboss/60s）· 需联网，失败时显示本地缓存。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (link.startsWith("http")) {
                        OutlinedButton(onClick = {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                                .onFailure { Toast.makeText(context, "无法打开链接", Toast.LENGTH_SHORT).show() }
                        }) { Text("查看原文") }
                    }
                }
            }
        }
    }
}