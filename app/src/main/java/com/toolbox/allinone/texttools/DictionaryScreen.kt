package com.toolbox.allinone.texttools

import com.toolbox.allinone.ui.theme.QfSurface
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField



private val DICT_SUGGESTIONS = listOf("hello", "serendipity", "一", "苹果", "画蛇添足", "泥菩萨过江")

/**
 * R75：离线词典（开源清单 #20）。
 * 数据来自 ECDICT + chinese-xinhua + chinese-dictionary（均为 MIT），
 * 内置 38k 英汉词条、16k 汉字、48k 常用两字词、30k 成语、14k 歇后语，全离线查询。
 */
@Composable
fun DictionaryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { DictionaryRepository(context) }
    var query by rememberSaveable { mutableStateOf("hello") }
    var modeName by rememberSaveable { mutableStateOf(DictionaryMode.ALL.name) }
    val mode = runCatching { DictionaryMode.valueOf(modeName) }.getOrDefault(DictionaryMode.ALL)
    var stats by remember { mutableStateOf<DictionaryStats?>(null) }
    var results by remember { mutableStateOf<DictionaryResults?>(null) }
    var loading by remember { mutableStateOf(false) }
    var preparing by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) { onDispose { repo.close() } }

    LaunchedEffect(Unit) {
        preparing = true
        val loaded = withContext(Dispatchers.IO) { runCatching { repo.stats() } }
        loaded.onSuccess { stats = it; preparing = false }
            .onFailure { error = "词典数据初始化失败：${it.message ?: "未知错误"}"; preparing = false }
    }

    LaunchedEffect(query, mode, preparing) {
        if (preparing) return@LaunchedEffect
        val q = query.trim()
        if (q.isEmpty()) { results = null; loading = false; error = null; return@LaunchedEffect }
        delay(220)
        loading = true
        val r = withContext(Dispatchers.IO) { runCatching { repo.search(q, mode) } }
        r.onSuccess { results = it; error = null; loading = false }
            .onFailure { error = "查询失败：${it.message ?: "未知错误"}"; loading = false }
    }

    Scaffold(
        topBar = {
            QfTopAppBarBack(
                onBack = onBack,
                title = "离线词典",
                subtitle = "ECDICT + 新华字典 + 汉语词典 · 全离线查询",
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                FeatureHero(
                    title = "英汉 · 汉字 · 词语 · 成语 · 歇后语",
                    subtitle = "接入 开源清单 #20：把 ECDICT、chinese-xinhua、chinese-dictionary 三份 MIT 数据集整理为内置 SQLite 词库，不联网即可查词；首次打开会解压约 27MB 词库到应用私有目录。",
                    icon = Icons.Default.MenuBook,
                    eyebrow = "工具 · 离线数据",
                )
            }
            item {
                MochiTextField(
                    value = query,
                    onValueChange = { query = it.take(64) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "输入英文、汉字、词语、成语或歇后语",
                    singleLine = true,
                    leading = { Icon(Icons.Default.Search, null) },
                    trailing = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) { Icon(Icons.Default.Clear, "清空") }
                        }
                    },
                    clearButton = false,
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DictionaryMode.entries.forEach { m ->
                        MochiChip(
                            label = m.label,
                            selected = mode == m,
                            onClick = { modeName = m.name },
                        )
                    }
                }
            }
            item {
                val s = stats
                if (preparing) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("正在准备离线词库（首次约 1–3 秒）…", style = MaterialTheme.typography.bodySmall)
                    }
                } else if (s != null) {
                    Text(
                        "词库：英汉 ${s.en} · 汉字 ${s.hanzi} · 词语 ${s.ci} · 成语 ${s.idiom} · 歇后语 ${s.xhy}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("试试：", style = MaterialTheme.typography.labelMedium)
                    DICT_SUGGESTIONS.take(4).forEach { sample ->
                        MochiChip(
                            label = sample,
                            selected = false,
                            onClick = { query = sample },
                        )
                    }
                }
            }
            error?.let { msg ->
                item {
                    QfSurface(modifier = Modifier.fillMaxWidth()) {
                        Text(msg, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(14.dp))
                    }
                }
            }
            if (loading) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                }
            }
            val r = results
            if (r != null && !loading) {
                if (r.count == 0) {
                    item {
                        QfSurface(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "没有找到与「${r.query}」匹配的词条。可以切换上方分类，或尝试更短的关键词。",
                                modifier = Modifier.padding(15.dp),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
                if (r.en.isNotEmpty()) {
                    item { DictSectionHeader("英汉词典 · ECDICT", r.en.size) }
                    items(r.en, key = { "en-${it.word}" }) { EnCard(it) }
                }
                if (r.hanzi.isNotEmpty()) {
                    item { DictSectionHeader("新华字典 · 汉字", r.hanzi.size) }
                    items(r.hanzi, key = { "hz-${it.word}" }) { HanziCard(it) }
                }
                if (r.ci.isNotEmpty()) {
                    item { DictSectionHeader("汉语词语", r.ci.size) }
                    items(r.ci, key = { "ci-${it.word}" }) { CiCard(it) }
                }
                if (r.idioms.isNotEmpty()) {
                    item { DictSectionHeader("成语词典", r.idioms.size) }
                    items(r.idioms, key = { "idiom-${it.word}" }) { IdiomCard(it) }
                }
                if (r.xhy.isNotEmpty()) {
                    item { DictSectionHeader("歇后语", r.xhy.size) }
                    items(r.xhy, key = { "xhy-${it.riddle}" }) { XhyCard(it) }
                }
            }
            item {
                Spacer(Modifier.height(6.dp))
                Text(
                    "数据来源：ECDICT（MIT）、chinese-xinhua（MIT）、chinese-dictionary（MIT）；完整许可见应用内「开源许可」或 assets/licenses。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DictSectionHeader(title: String, count: Int) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text("$count 条", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ExpandableBody(text: String, modifier: Modifier = Modifier, collapsedLines: Int = 5) {
    var expanded by remember(text) { mutableStateOf(false) }
    Column(modifier) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = if (expanded) Int.MAX_VALUE else collapsedLines,
            overflow = TextOverflow.Ellipsis,
        )
        if (text.length > 120) {
            Text(
                if (expanded) "收起" else "展开全文",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp).clickable { expanded = !expanded },
            )
        }
    }
}

@Composable
private fun EnCard(entry: EnEntry) {
    QfSurface(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(entry.word, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (entry.tag.isNotBlank()) {
                    Surface(shape = RoundedCornerShape(99.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)) {
                        Text(entry.tag.trim(), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp), color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            if (entry.phonetic.isNotBlank()) {
                Text("/${entry.phonetic}/", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (entry.translation.isNotBlank()) ExpandableBody(entry.translation)
            if (entry.definition.isNotBlank()) {
                Text("英文释义", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                Text(entry.definition, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (entry.exchange.isNotBlank()) {
                Text("词形：${entry.exchange}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HanziCard(entry: HanziEntry) {
    QfSurface(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(entry.word, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    if (entry.pinyin.isNotBlank()) Text(entry.pinyin, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    val meta = buildList {
                        if (entry.radicals.isNotBlank()) add("部首 ${entry.radicals}")
                        if (entry.strokes.isNotBlank()) add("${entry.strokes} 画")
                    }.joinToString(" · ")
                    if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (entry.explanation.isNotBlank()) ExpandableBody(entry.explanation, collapsedLines = 6)
        }
    }
}

@Composable
private fun CiCard(entry: CiEntry) {
    QfSurface(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(entry.word, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (entry.pinyin.isNotBlank()) Text(entry.pinyin, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            if (entry.explanation.isNotBlank()) ExpandableBody(entry.explanation, collapsedLines = 4)
        }
    }
}

@Composable
private fun IdiomCard(entry: IdiomEntry) {
    QfSurface(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(entry.word, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (entry.pinyin.isNotBlank()) Text(entry.pinyin, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            if (entry.explanation.isNotBlank()) ExpandableBody(entry.explanation, collapsedLines = 4)
            if (entry.derivation.isNotBlank()) Text("出处：${entry.derivation}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (entry.example.isNotBlank()) Text("例句：${entry.example}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun XhyCard(entry: XhyEntry) {
    QfSurface(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(entry.riddle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text("—— ${entry.answer}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}
