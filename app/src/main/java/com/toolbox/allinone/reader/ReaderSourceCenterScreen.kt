package com.toolbox.allinone.reader

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import com.toolbox.allinone.ui.theme.LocalThemeDark
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.toolbox.allinone.notify.StatusNotifier
import com.toolbox.allinone.ui.QfRoutes
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.material3.MochiMaterialTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfFilledTonalButton as FilledTonalButton
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import com.toolbox.allinone.ui.theme.QfSwitch
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator

/**
 * Reader source switch + update center.
 *
 * The shelf row keeps its existing qfbook URI. This screen resolves the embedded sourceId/bookUrl,
 * checks the current table of contents, and can replace the book with the same title from another
 * enabled source while matching the current chapter title.
 */
@Composable
fun ReaderSourceCenterScreen(navController: NavController) {
    MochiMaterialTheme(useMochiControls = true) {
        // 与阅读空间共用同一套暖纸书卷主题，独立路由进入时也不退回全局配色。
        val isDark = LocalThemeDark.current
        MaterialTheme(colorScheme = readerColorScheme(isDark)) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(readerBackgroundColors(isDark)))) {
                ReaderSourceCenterScreenContent(navController)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderSourceCenterScreenContent(navController: NavController) {
    val context = LocalContext.current
    val library = remember { ReaderLibraryRepository(context) }
    val sourceRepository = remember { ReaderBookSourceRepository(context) }
    val updateStore = remember { ReaderUpdateStore(context) }
    val pool = remember { com.toolbox.allinone.core.AppContainer.from(context).readerBookSourceEnginePool }
    val scope = rememberCoroutineScope()

    var books by remember { mutableStateOf(library.all()) }
    var sources by remember { mutableStateOf(sourceRepository.all()) }
    var snapshots by remember { mutableStateOf(updateStore.all()) }
    var checkingIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var checkingAll by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var switchBook by remember { mutableStateOf<ShelfBook?>(null) }
    var switching by remember { mutableStateOf(false) }
    var autoCheck by remember { mutableStateOf(ReaderUpdateScheduler.isEnabled(context)) }

    val eligible = remember(books) { books.filter { readerSourceTarget(it) != null } }
    val sourceNames = remember(sources) { sources.associate { it.id to it.name } }
    val updateCount = eligible.count { snapshots[it.id]?.hasUpdate == true }

    fun refresh() {
        books = library.all()
        sources = sourceRepository.all()
        snapshots = updateStore.all()
    }

    fun checkOne(book: ShelfBook) {
        if (book.id in checkingIds) return
        checkingIds = checkingIds + book.id
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { checkReaderBookUpdate(pool, updateStore, book) }
            }
            checkingIds = checkingIds - book.id
            val failure = result.exceptionOrNull()
            val update = result.getOrNull()
            snapshots = updateStore.all()
            when {
                failure != null -> message = "检查失败：${failure.message.orEmpty()}"
                update?.error != null -> message = "检查失败：${update.error}"
                update?.hasUpdate == true -> message = "《${book.title}》发现更新：${update.latestTitle}"
                update != null -> message = "《${book.title}》已是最新（${update.chapterCount} 章）"
            }
        }
    }

    fun checkAll() {
        if (checkingAll || eligible.isEmpty()) return
        checkingAll = true
        scope.launch {
            var updates = 0
            var failures = 0
            for (book in eligible.take(30)) {
                checkingIds = checkingIds + book.id
                val update = withContext(Dispatchers.IO) {
                    runCatching { checkReaderBookUpdate(pool, updateStore, book) }.getOrNull()
                }
                checkingIds = checkingIds - book.id
                if (update?.error != null) failures++ else if (update?.hasUpdate == true) updates++
                snapshots = updateStore.all()
            }
            checkingAll = false
            message = when {
                updates > 0 -> "检查完成：$updates 本有更新" + if (failures > 0) "，$failures 本失败" else ""
                failures > 0 -> "检查完成：$failures 本失败，其余已是最新"
                else -> "检查完成：全部已是最新"
            }
            if (updates > 0) {
                StatusNotifier.show(
                    context,
                    "阅读更新提醒",
                    "$updates 本书有新的章节，点开查看",
                    7401,
                    StatusNotifier.Feature.TOOLS,
                    route = QfRoutes.READER_SOURCE_CENTER,
                )
            }
        }
    }

    fun performSwitch(book: ShelfBook, candidate: ReaderSourceCandidate) {
        if (switching) return
        switching = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { switchReaderSource(library, pool, updateStore, book, candidate) }
            }
            switching = false
            result.onSuccess { switched ->
                switchBook = null
                refresh()
                message = "已换到「${candidate.sourceName}」 · 第 ${switched.chapterIndex + 1}/${switched.chapterCount} 章"
                Toast.makeText(context, "换源完成，阅读进度已按章节标题对齐", Toast.LENGTH_LONG).show()
            }.onFailure {
                message = "换源失败：${it.message.orEmpty()}"
            }
        }
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            ReaderHubTopBar(
                title = "换源与更新",
                subtitle = "检查更新 · 按章节标题对齐换源",
                onBack = { navController.popBackStack() },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp),
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    tonalElevation = 0.dp,
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.SwapHoriz, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("自定义书源书架", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            MochiChip(label = if (checkingAll) "检查中" else "检查全部", selected = false, onClick = { checkAll() }, enabled = !checkingAll)
                        }
                        Text(
                            "${eligible.size} 本可换源 · ${updateCount} 本有更新。检查会读取书源目录，不下载正文；换源按当前章节标题对齐进度。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("后台自动检查", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Text("每 12 小时检查目录，有更新时发通知", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            QfSwitch(
                                checked = autoCheck,
                                onCheckedChange = { enabled ->
                                    autoCheck = enabled
                                    ReaderUpdateScheduler.setEnabled(context, enabled)
                                    message = if (enabled) "已开启后台更新检查" else "已关闭后台更新检查"
                                },
                            )
                        }
                        if (message != null) {
                            Text(message.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            if (eligible.isEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.MenuBook, null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(10.dp))
                        Text("书架里还没有自定义书源的书", fontWeight = FontWeight.Bold)
                        Text(
                            "先在「书源管理」导入书源，再从在线书库搜索并打开一本书。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            items(eligible, key = { it.id }) { book ->
                val target = readerSourceTarget(book)
                val sourceName = target?.let { sourceNames[it.sourceId] ?: it.sourceId }.orEmpty()
                val snapshot = snapshots[book.id]
                val checking = book.id in checkingIds
                ReaderSourceBookCard(
                    book = book,
                    sourceName = sourceName,
                    sourceUrl = target?.bookUrl.orEmpty(),
                    snapshot = snapshot,
                    checking = checking,
                    onCheck = { checkOne(book) },
                    onSwitch = {
                        message = null
                        switchBook = book
                    },
                )
            }
        }
    }

    switchBook?.let { book ->
        SourceSwitchDialog(
            book = book,
            sources = sources,
            pool = pool,
            switching = switching,
            onDismiss = { if (!switching) switchBook = null },
            onPick = { candidate -> performSwitch(book, candidate) },
        )
    }
}

@Composable
private fun ReaderSourceBookCard(
    book: ShelfBook,
    sourceName: String,
    sourceUrl: String,
    snapshot: ReaderUpdateSnapshot?,
    checking: Boolean,
    onCheck: () -> Unit,
    onSwitch: () -> Unit,
) {
    val hasUpdate = snapshot?.hasUpdate == true
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (hasUpdate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        tonalElevation = 0.dp,
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(book.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOf(book.author.ifBlank { "未知作者" }, sourceName.ifBlank { "未知书源" }).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (hasUpdate) {
                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                        Text(
                            "有更新",
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
            Text(
                when {
                    snapshot == null -> "还没检查过目录"
                    snapshot.chapterCount <= 0 -> "目录基线为空"
                    else -> "最新：${snapshot.latestTitle.ifBlank { "未知章节" }} · ${snapshot.chapterCount} 章"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (hasUpdate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (snapshot?.checkedAt != null && snapshot.checkedAt > 0) {
                        "上次检查 ${formatReaderCheckTime(snapshot.checkedAt)}"
                    } else "未检查",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.weight(1f),
                )
                if (checking) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    TextButton(onClick = onCheck) { Text("检查") }
                    FilledTonalButton(onClick = onSwitch) {
                        Icon(Icons.Default.SwapHoriz, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("换源")
                    }
                }
            }
            if (sourceUrl.isNotBlank()) {
                Text(sourceUrl, fontSize = 9.sp, color = MaterialTheme.colorScheme.outline, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SourceSwitchDialog(
    book: ShelfBook,
    sources: List<ReaderBookSource>,
    pool: ReaderBookSourceEnginePool,
    switching: Boolean,
    onDismiss: () -> Unit,
    onPick: (ReaderSourceCandidate) -> Unit,
) {
    var loading by remember { mutableStateOf(true) }
    var candidates by remember { mutableStateOf<List<ReaderSourceCandidate>>(emptyList()) }
    var errors by remember { mutableStateOf<List<String>>(emptyList()) }
    val currentSourceId = readerSourceTarget(book)?.sourceId.orEmpty()

    LaunchedEffect(book.id, sources) {
        loading = true
        val result = withContext(Dispatchers.IO) {
            runCatching {
                searchReaderSourceCandidates(pool, sources, book.title, book.author, currentSourceId)
            }
        }
        loading = false
        result.onSuccess { (found, failures) ->
            candidates = found
            errors = failures
        }.onFailure {
            errors = listOf(it.message ?: "换源搜索失败")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("换源", fontWeight = FontWeight.Bold)
                Text("《${book.title}》", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        text = {
            Column(Modifier.heightIn(max = 430.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                if (loading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text("正在全部启用书源中搜索同名书…", style = MaterialTheme.typography.bodySmall)
                }
                errors.take(3).forEach { error ->
                    Text("· $error", fontSize = 10.sp, color = MaterialTheme.colorScheme.error, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (!loading && candidates.isEmpty()) {
                    Text(
                        "没有找到同名且作者匹配的候选。可以只保留当前源，或检查其他书源的搜索规则。",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(candidates, key = { "${it.sourceId}|${it.novel.bookUrl ?: it.novel.textUrl}" }) { candidate ->
                        Surface(
                            onClick = { if (!switching) onPick(candidate) },
                            enabled = !switching,
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        ) {
                            Column(Modifier.fillMaxWidth().padding(10.dp)) {
                                Text(candidate.novel.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${candidate.sourceName} · ${candidate.novel.author.ifBlank { "未知作者" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                if (switching) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("正在加载新目录并替换书架…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss, enabled = !switching) { Text("关闭") } },
    )
}

private fun formatReaderCheckTime(time: Long): String =
    runCatching { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(time)) }.getOrDefault("")
