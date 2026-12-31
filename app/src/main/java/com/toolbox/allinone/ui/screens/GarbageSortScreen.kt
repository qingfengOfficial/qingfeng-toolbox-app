@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.toolbox.allinone.ui.screens

import android.content.Context
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.QfEmptyPanel
import com.toolbox.allinone.ui.theme.QfLoadingPanel
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField




/**
 * 垃圾分类词库整理自公开开放数据项目，并按 GB/T 19095-2019 校订；
 * 本项目只读取名称、分类码和说明，不包含上游源码。
 */
private data class GarbageEntry(
    val name: String,
    val category: Int,
    val note: String,
)

private data class GarbageCategory(
    val code: Int,
    val label: String,
    val hint: String,
    val accent: Color,
    val icon: ImageVector,
)

private val garbageCategories = listOf(
    GarbageCategory(0, "全部", "输入名称、包装或材质，查它属于哪一类。", Color(0xFF2E7D32), Icons.Default.Category),
    GarbageCategory(1, "可回收物", "适宜回收和资源化利用的纸、塑、玻璃、金属、织物等。", Color(0xFF2E7D32), Icons.Default.Refresh),
    GarbageCategory(2, "有害垃圾", "对人体健康或环境有直接/潜在危害，需单独投放。", Color(0xFFC62828), Icons.Default.Warning),
    GarbageCategory(3, "厨余垃圾", "易腐烂的食材废料、剩菜剩饭、果皮果核等。", Color(0xFFEF6C00), Icons.Default.Restaurant),
    GarbageCategory(4, "其他垃圾", "除可回收、有害、厨余之外，难以回收的低值废弃物。", Color(0xFF546E7A), Icons.Default.Delete),
)

private fun categoryOf(code: Int): GarbageCategory =
    garbageCategories.firstOrNull { it.code == code } ?: garbageCategories.last()

private fun loadGarbageEntries(context: Context): List<GarbageEntry> =
    context.assets.open("garbage/dictionary.tsv").bufferedReader(Charsets.UTF_8).useLines { lines ->
        lines.mapNotNull { raw ->
            if (raw.isBlank() || raw.startsWith("#")) return@mapNotNull null
            val parts = raw.split('\t')
            val name = parts.getOrNull(0)?.trim().orEmpty()
            val category = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: return@mapNotNull null
            if (name.isBlank() || category !in 1..4) null
            else GarbageEntry(name, category, parts.getOrNull(2)?.trim().orEmpty())
        }.toList()
    }

@Composable
fun GarbageSortScreen(navController: NavController) {
    val context = LocalContext.current
    var entries by remember { mutableStateOf(emptyList<GarbageEntry>()) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            runCatching { loadGarbageEntries(context) }
        }
        loaded.onSuccess {
            entries = it
            loading = false
        }.onFailure {
            loadError = it.message?.takeIf { message -> message.isNotBlank() } ?: "词库读取失败"
            loading = false
        }
    }

    val normalizedQuery = query.trim()
    val filtered = remember(entries, normalizedQuery, selectedCategory) {
        val base = entries.filter { selectedCategory == 0 || it.category == selectedCategory }
        if (normalizedQuery.isBlank()) {
            base.sortedBy { it.name }
        } else {
            base.filter {
                it.name.contains(normalizedQuery, ignoreCase = true) ||
                    it.note.contains(normalizedQuery, ignoreCase = true)
            }.sortedWith(
                compareBy<GarbageEntry> {
                    when {
                        it.name == normalizedQuery -> 0
                        it.name.startsWith(normalizedQuery, ignoreCase = true) -> 1
                        it.name.contains(normalizedQuery, ignoreCase = true) -> 2
                        else -> 3
                    }
                }.thenBy { it.name.length }.thenBy { it.name }
            )
        }
    }
    val counts = remember(entries) { entries.groupingBy { it.category }.eachCount() }
    val activeCategory = categoryOf(selectedCategory)

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        QfTopAppBarBack(
            onBack = { navController.popBackStack() },
            title = "垃圾分类",
            subtitle = "本地词库 · 离线可查 · 不联网"
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                FeatureHero(
                    title = "这件东西扔哪类？",
                    subtitle = "5,000+ 条常见物品，按 GB/T 19095-2019 校订；结果只作日常参考，具体以当地环卫口径为准。",
                    icon = Icons.Default.DeleteSweep,
                    eyebrow = "生活工具 · 离线词库",
                    accent = activeCategory.accent
                )
            }
            item {
                MochiTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "搜物品，如：奶茶杯、电池、口罩",
                    singleLine = true,
                    leading = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailing = {
                        if (query.isNotBlank()) {
                            MochiChip(
                                label = "清空",
                                selected = false,
                                onClick = { query = "" },
                            )
                        }
                    },
                    clearButton = false,
                    shape = RoundedCornerShape(18.dp),
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    garbageCategories.forEach { category ->
                        val count = if (category.code == 0) entries.size else (counts[category.code] ?: 0)
                        MochiChip(
                            label = "${category.label} $count",
                            selected = selectedCategory == category.code,
                            onClick = { selectedCategory = category.code },
                        )
                    }
                }
            }
            item {
                MochiListCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(shape = CircleShape, color = activeCategory.accent.copy(alpha = 0.14f)) {
                            Icon(
                                activeCategory.icon,
                                contentDescription = null,
                                tint = activeCategory.accent,
                                modifier = Modifier.padding(10.dp).size(22.dp)
                            )
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                if (activeCategory.code == 0) "全部类别" else activeCategory.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                activeCategory.hint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            "${if (activeCategory.code == 0) entries.size else (counts[activeCategory.code] ?: 0)} 条",
                            style = MaterialTheme.typography.labelLarge,
                            color = activeCategory.accent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    listOf("奶茶杯", "电池", "口罩", "快递盒", "鸡蛋壳").forEach { sample ->
                        MochiChip(
                            label = sample,
                            selected = false,
                            onClick = { query = sample },
                        )
                    }
                }
            }
            item {
                QfSectionHeader(
                    title = "查询结果",
                    subtitle = when {
                        loading -> "正在读取本地词库…"
                        loadError.isNotBlank() -> loadError
                        normalizedQuery.isBlank() -> "共 ${filtered.size} 条，按名称排列"
                        else -> "找到 ${filtered.size} 条" + if (filtered.size > 300) " · 显示前 300 条" else ""
                    }
                )
            }
            when {
                loading -> item { QfLoadingPanel("正在载入垃圾分类词库…") }
                loadError.isNotBlank() -> item {
                    QfEmptyPanel(
                        title = "词库没有载入",
                        message = loadError,
                        icon = Icons.Default.Warning
                    )
                }
                filtered.isEmpty() -> item {
                    QfEmptyPanel(
                        title = if (normalizedQuery.isBlank()) "这个分类暂时没有词条" else "没有找到“$normalizedQuery”",
                        message = "试试更短的关键词，或换用材质、包装名称搜索。词库没有收录时，请以当地分类指引为准。",
                        icon = Icons.Default.Search
                    )
                }
                else -> items(filtered.take(300)) { entry ->
                    GarbageRow(entry)
                }
            }
            item {
                Spacer(Modifier.width(1.dp))
                Text(
                    "词库来源：Lee-Jp/RefuseClassification（Apache-2.0）、rangyue624/GarbageClassificationSystem、WinriseF/WEB-garbage-sort、chriswangweb/KGData、BoYanZh/QQ-Group-Repeater（MIT）。完整许可见 assets/licenses/GARBAGE_SORT_NOTICE.txt。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun GarbageRow(entry: GarbageEntry) {
    val category = categoryOf(entry.category)
    MochiListCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(shape = RoundedCornerShape(12.dp), color = category.accent.copy(alpha = 0.12f)) {
                Icon(
                    category.icon,
                    contentDescription = null,
                    tint = category.accent,
                    modifier = Modifier.padding(9.dp).size(19.dp)
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    entry.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (entry.note.isNotBlank()) {
                    Text(
                        entry.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(shape = RoundedCornerShape(8.dp), color = category.accent.copy(alpha = 0.12f)) {
                Text(
                    category.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = category.accent,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
        }
    }
}
