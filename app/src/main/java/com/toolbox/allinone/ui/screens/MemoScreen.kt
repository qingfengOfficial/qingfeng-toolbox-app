package com.toolbox.allinone.ui.screens
import androidx.activity.compose.BackHandler
import com.toolbox.allinone.ui.LocalQfBottomChromeVisible
import com.toolbox.allinone.ui.rememberQfBackAction
import com.toolbox.allinone.ui.theme.QfDropdownMenu
import com.toolbox.allinone.ui.theme.QfTopAppBar
import com.toolbox.allinone.ui.theme.QfCapabilityPanel
import com.toolbox.allinone.ui.theme.QfQuickAction
import com.toolbox.allinone.ui.theme.QfQuickActionRail
import com.toolbox.allinone.ui.theme.QfMetricGrid
import com.toolbox.allinone.ui.theme.QfMetricItem
import com.toolbox.allinone.ui.theme.QfStatePanel
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.FeatureStatusChip

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import io.iamjosephmj.flinger.behaviours.FlingPresets
import com.mikepenz.markdown.m3.Markdown
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import java.text.SimpleDateFormat
import java.util.*
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.TextView
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.text.HtmlCompat
import android.text.Html
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.launch
import com.toolbox.allinone.data.repository.MemoRepository
import org.commonmark.parser.Parser
import org.commonmark.renderer.html.HtmlRenderer
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.material3.MochiMaterialTheme
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import com.toolbox.allinone.ui.theme.QfSwitch
import com.toolbox.allinone.ui.theme.QfCheckbox as Checkbox
import com.toolbox.allinone.ui.theme.QfDropdownMenuItem

// ===== 数据模型 =====
data class MemoItem(
    val id: Long = 0L,
    val title: String = "",
    val content: String,
    val category: String = "默认",
    val color: Int = 0, // 0=默认, 1=红, 2=橙, 3=绿, 4=蓝, 5=紫
    val pinned: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
    val checklist: List<CheckItem> = emptyList(),
    val isMarkdown: Boolean = false
)

data class CheckItem(val text: String, val checked: Boolean = false)

val memoColors = listOf(
    Color.Unspecified, // 默认
    Color(0xFFEF5350), // 红
    Color(0xFFFF9800), // 橙
    Color(0xFF66BB6A), // 绿
    Color(0xFF42A5F5), // 蓝
    Color(0xFFAB47BC), // 紫
)
val memoColorNames = listOf("默认", "红色", "橙色", "绿色", "蓝色", "紫色")
val memoCategories = listOf("全部", "默认", "工作", "生活", "学习", "灵感")

// ==================== 主界面 ====================
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MemoScreen(navController: NavController) {
    val context = LocalContext.current
    val qfBack = rememberQfBackAction(navController)
    val prefs = remember { context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE) }
    val repository = remember { MemoRepository(context) }
    val scope = rememberCoroutineScope()
    val defaultMemos = remember {
        normalizeMemoIds(listOf(
            MemoItem(title = "会议笔记", content = "讨论目标和产品路线图", category = "工作", color = 4, pinned = true),
            MemoItem(title = "购物清单", content = "牛奶、面包、鸡蛋、水果", category = "生活", color = 3, checklist = listOf(CheckItem("牛奶", true), CheckItem("面包"), CheckItem("鸡蛋"), CheckItem("水果"))),
            MemoItem(title = "读书心得", content = "记录本周读书收获", category = "学习", color = 5)
        ))
    }
    val memoPrefs = remember { context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE) }
    var memos by remember { mutableStateOf(defaultMemos) }
    var storageReady by remember { mutableStateOf(false) }
    var memoError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        runCatching {
            val loaded = normalizeMemoIds(repository.loadActive())
            if (loaded.isNotEmpty()) {
                repository.saveAll(loaded)
                memos = loaded
            } else {
                // 首次安装才展示示例备忘；从设置里清空后即使数据库为空也不再自动补回示例。
                val alreadySeeded = memoPrefs.getBoolean("memo_seeded", false)
                memos = if (alreadySeeded) emptyList() else defaultMemos
                if (!alreadySeeded) memoPrefs.edit().putBoolean("memo_seeded", true).apply()
            }
            storageReady = true
            memoError = null
            com.toolbox.allinone.core.AppLogger.i(context, "Memo", "room load count=${memos.size}")
        }.onFailure { e ->
            storageReady = true
            memoError = e.message ?: e.javaClass.simpleName
            com.toolbox.allinone.core.AppLogger.e(context, "Memo", "room load failed", e)
        }
    }
    LaunchedEffect(memos, storageReady) {
        if (!storageReady) return@LaunchedEffect
        runCatching {
            repository.saveAll(memos)
            memoError = null
            com.toolbox.allinone.core.AppLogger.i(context, "Memo", "room persist count=${memos.size}")
        }.onFailure { e ->
            memoError = e.message ?: e.javaClass.simpleName
            com.toolbox.allinone.core.AppLogger.e(context, "Memo", "room persist failed", e)
        }
    }
    var showEditor by remember { mutableStateOf(false) }
    var editingMemo by remember { mutableStateOf<MemoItem?>(null) }
    var selectedCategory by remember { mutableStateOf("全部") }
    var searchQuery by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf("recent") }
    var showSortMenu by remember { mutableStateOf(false) }
    val chromeVisible = LocalQfBottomChromeVisible.current
    val handleMemoBack: () -> Unit = {
        if (showSearch) {
            showSearch = false
            searchQuery = ""
        } else {
            qfBack()
        }
    }
    // 系统返回键与顶栏返回一致：搜索态先退搜索，列表态才离开备忘页。
    BackHandler(enabled = showSearch) {
        showSearch = false
        searchQuery = ""
    }

    // 编辑器
    if (showEditor) {
        MemoEditor(
            initial = editingMemo,
            onDismiss = { showEditor = false; editingMemo = null },
            onSave = { memo ->
                val editing = editingMemo
                if (editing != null) {
                    memos = memos.map { if (it.id == editing.id) memo.copy(id = it.id, timestamp = it.timestamp) else it }
                } else {
                    val usedIds = memos.mapTo(HashSet()) { it.id }
                    var newId = memo.id
                    if (newId <= 0L || !usedIds.add(newId)) {
                        newId = System.currentTimeMillis()
                        while (!usedIds.add(newId)) newId++
                    }
                    memos = listOf(memo.copy(id = newId)) + memos
                }
                showEditor = false; editingMemo = null
            }
        )
        return
    }

    // 筛选
    val filtered = remember(memos, selectedCategory, searchQuery, sortMode) {
        val base = memos.filter { memo ->
            (selectedCategory == "全部" || (selectedCategory == "置顶" && memo.pinned) || memo.category == selectedCategory) &&
            (searchQuery.isBlank() || memo.title.contains(searchQuery, true) || memo.content.contains(searchQuery, true))
        }
        when (sortMode) {
            "title" -> base.sortedWith(compareByDescending<MemoItem> { it.pinned }.thenBy { it.title.lowercase(Locale.getDefault()) })
            "category" -> base.sortedWith(compareByDescending<MemoItem> { it.pinned }.thenBy { it.category }.thenByDescending { it.timestamp })
            else -> base.sortedWith(compareByDescending<MemoItem> { it.pinned }.thenByDescending { it.timestamp })
        }
    }

    // R134：备忘页接入组件库主题桥，搜索框与分类芯片统一改用组件库。
    MochiMaterialTheme(useMochiControls = true) {
    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { if (showSearch) {
                    MochiTextField(
                        value = searchQuery, onValueChange = { searchQuery = it },
                        placeholder = "搜索备忘...",
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                        clearButton = true,
                        leading = { Icon(Icons.Default.Search, null, Modifier.size(18.dp)) },
                    )
                } else {
                    Text("备忘录")
                }},
                navigationIcon = {
                    IconButton(onClick = handleMemoBack) { Icon(Icons.Default.ArrowBack, "返回") }
                },
                actions = {
                    Box {
                        IconButton(onClick = { showSortMenu = true }) { Icon(Icons.Default.Sort, "排序") }
                        QfDropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            listOf("recent" to "最近修改", "title" to "标题", "category" to "分类").forEach { (id, label) ->
                                QfDropdownMenuItem(
                                    text = { Text(label) },
                                    trailingIcon = { if (sortMode == id) Icon(Icons.Default.Check, null) },
                                    onClick = { sortMode = id; showSortMenu = false }
                                )
                            }
                        }
                    }
                    IconButton(onClick = { showSearch = !showSearch; if (!showSearch) searchQuery = "" }) {
                        Icon(if (showSearch) Icons.Default.Close else Icons.Default.Search, null)
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingMemo = null; showEditor = true },
                modifier = if (chromeVisible) Modifier.padding(bottom = 84.dp) else Modifier,
            ) {
                Icon(Icons.Default.Add, "添加")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            memoError?.takeIf { it.isNotBlank() }?.let { message ->
                QfStatePanel(
                    title = "备忘存储异常",
                    message = message,
                    icon = Icons.Default.Storage,
                    actionLabel = "重新加载",
                    onAction = {
                        scope.launch {
                            runCatching { repository.loadActive() }.onSuccess { loaded -> memos = normalizeMemoIds(loaded) }.onFailure { e -> memoError = e.message ?: e.javaClass.simpleName }
                        }
                    },
                    error = true,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
            // Markor 风格：分类筛选改为横向轨道，避免小屏被多个 Chip 挤满。
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                items(memoCategories) { cat ->
                    val count = if (cat == "全部") memos.size else memos.count { it.category == cat }
                    MochiChip(
                        label = "$cat $count",
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val pinned = filtered.count { it.pinned }
                QfSectionHeader(
                    title = if (selectedCategory == "全部") "全部备忘" else selectedCategory,
                    subtitle = "${filtered.size} 条" + if (pinned > 0) " · $pinned 条置顶" else " · 长按卡片置顶",
                    modifier = Modifier.weight(1f)
                )
                FeatureStatusChip(
                    text = if (searchQuery.isBlank()) "离线" else "搜索中",
                    icon = if (searchQuery.isBlank()) Icons.Default.CloudOff else Icons.Default.Search
                )
            }

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    com.toolbox.allinone.ui.theme.QfEmptyState(
                        title = "暂无备忘",
                        message = if (searchQuery.isBlank()) "点击右下角 + 开始记录" else "换一个关键词试试",
                        icon = Icons.Default.StickyNote2
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = if (chromeVisible) 104.dp else 16.dp),
                    flingBehavior = FlingPresets.smooth(),
                ) {
                    items(filtered, key = { it.id }) { memo ->
                        MemoCard(
                            memo = memo,
                            onClick = { editingMemo = memo; showEditor = true },
                            onPin = { memos = memos.map { if (it.id == memo.id) it.copy(pinned = !it.pinned) else it } },
                            onDelete = {
                                memos = memos.filter { it.id != memo.id }
                                scope.launch { runCatching { repository.moveToTrash(memo.id) }.onFailure { e ->
                                    memoError = e.message ?: e.javaClass.simpleName
                                } }
                            },
                            onShare = {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, memo.title.ifBlank { "清风备忘" })
                                    putExtra(Intent.EXTRA_TEXT, memo.content)
                                }
                                context.startActivity(Intent.createChooser(share, "分享备忘"))
                            },
                            onCheckToggle = { idx ->
                                memos = memos.map { m ->
                                    if (m.id == memo.id) m.copy(checklist = m.checklist.mapIndexed { i, c ->
                                        if (i == idx) c.copy(checked = !c.checked) else c
                                    }) else m
                                }
                            }
                        )
                    }
                }
            }
        }
    }
    }
}

// ===== 备忘卡片 =====
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MemoCard(
    memo: MemoItem,
    onClick: () -> Unit, onPin: () -> Unit, onDelete: () -> Unit, onShare: () -> Unit,
    onCheckToggle: (Int) -> Unit
) {
    val safeColorIndex = memo.color.coerceIn(0, memoColors.lastIndex)
    val cardColor = if (safeColorIndex > 0) memoColors[safeColorIndex].copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
    val borderColor = if (safeColorIndex > 0) memoColors[safeColorIndex].copy(alpha = 0.3f) else Color.Transparent
    val timeText = formatRelativeTime(memo.timestamp)

    ElevatedCard(
        modifier = Modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onPin),
        colors = CardDefaults.elevatedCardColors(containerColor = cardColor),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = if (safeColorIndex > 0) 2.dp else 1.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp)) {
            // 标题行
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (memo.pinned) {
                    Icon(Icons.Default.PushPin, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(4.dp))
                }
                if (memo.title.isNotBlank()) {
                    Text(memo.title, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                } else {
                    Spacer(Modifier.weight(1f))
                }
                // 分类标签
                if (memo.category != "默认") {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (safeColorIndex > 0) memoColors[safeColorIndex].copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(memo.category, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            color = if (safeColorIndex > 0) memoColors[safeColorIndex] else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // 内容
            if (memo.checklist.isNotEmpty()) {
                // 清单模式
                memo.checklist.forEachIndexed { idx, item ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { onCheckToggle(idx) }.padding(vertical = 2.dp)
                    ) {
                        Checkbox(checked = item.checked, onCheckedChange = { onCheckToggle(idx) }, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            item.text, fontSize = 13.sp,
                            color = if (item.checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            textDecoration = if (item.checked) androidx.compose.ui.text.style.TextDecoration.LineThrough else null
                        )
                    }
                }
                // 额外文本
                if (memo.content.isNotBlank()) {
                    Text(memo.content, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                }
            } else {
                Text(memo.content, fontSize = 13.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
            }

            Spacer(Modifier.height(8.dp))

            // 底栏
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(timeText, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onPin, modifier = Modifier.size(44.dp)) {
                    Icon(if (memo.pinned) Icons.Default.PushPin else Icons.Default.PushPin, "置顶",
                        modifier = Modifier.size(16.dp),
                        tint = if (memo.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onShare, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Default.Share, "分享", modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Default.Delete, "删除", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

// ===== 编辑器 =====
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoEditor(initial: MemoItem?, onDismiss: () -> Unit, onSave: (MemoItem) -> Unit) {
    val context = LocalContext.current
    var title by rememberSaveable { mutableStateOf(initial?.title ?: "") }
    var content by rememberSaveable { mutableStateOf(initial?.content ?: "") }
    var category by rememberSaveable { mutableStateOf(initial?.category ?: "默认") }
    var colorIdx by remember { mutableIntStateOf(initial?.color ?: 0) }
    var isChecklist by remember { mutableStateOf(initial?.checklist?.isNotEmpty() == true) }
    var checklist by remember { mutableStateOf(initial?.checklist ?: listOf(CheckItem(""))) }
    var isMarkdown by remember { mutableStateOf(initial?.isMarkdown == true) }
    var markdownPreview by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    val chromeVisible = LocalQfBottomChromeVisible.current
    // 返回键与左上角关闭一致：先回备忘列表，而不是把整个备忘页退出。
    BackHandler(onBack = onDismiss)

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null && isMarkdown) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            content = content + if (content.isBlank()) "![图片]($uri)" else "\n\n![图片]($uri)"
        }
    }
    val markdownExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(content) }
                    ?: error("无法创建导出文件")
            }.onFailure {
                com.toolbox.allinone.core.AppLogger.e(context, "Memo", "markdown export failed", it)
            }
        }
    }

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text(if (initial != null) "编辑备忘" else "新建备忘") },
                navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "关闭") } },
                actions = {
                    if (!isChecklist && isMarkdown) {
                        IconButton(onClick = { markdownPreview = !markdownPreview }) {
                            Icon(if (markdownPreview) Icons.Default.Edit else Icons.Default.Visibility, if (markdownPreview) "编辑 Markdown" else "预览 Markdown")
                        }
                        IconButton(onClick = { markdownExporter.launch((title.ifBlank { "清风备忘" }) + ".md") }) {
                            Icon(Icons.Default.FileDownload, "导出 Markdown")
                        }
                    }
                    TextButton(onClick = {
                        val finalContent = content
                        val finalChecklist = if (isChecklist) checklist.filter { it.text.isNotBlank() } else emptyList()
                        if (finalContent.isNotBlank() || finalChecklist.isNotEmpty()) {
                            onSave(MemoItem(
                                title = title, content = finalContent, category = category,
                                color = colorIdx, checklist = finalChecklist,
                                pinned = initial?.pinned ?: false,
                                isMarkdown = !isChecklist && isMarkdown
                            ))
                        }
                    }) { Text("保存") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(
                start = 16.dp, top = 16.dp, end = 16.dp,
                bottom = if (chromeVisible) 96.dp else 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MochiChip(
                    label = "纯文本",
                    selected = !isChecklist && !isMarkdown,
                    onClick = { isChecklist = false; isMarkdown = false; markdownPreview = false },
                )
                MochiChip(
                    label = "Markdown",
                    selected = !isChecklist && isMarkdown,
                    onClick = { isChecklist = false; isMarkdown = true; markdownPreview = false },
                )
                MochiChip(
                    label = "清单",
                    selected = isChecklist,
                    onClick = { isChecklist = true; isMarkdown = false; markdownPreview = false },
                )
            }

            MochiTextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "标题（可选）",
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium,
            )

            if (isChecklist) {
                Text("清单", style = MaterialTheme.typography.labelLarge)
                checklist.forEachIndexed { idx, item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = item.checked, onCheckedChange = {
                            checklist = checklist.mapIndexed { i, c -> if (i == idx) c.copy(checked = !c.checked) else c }
                        })
                        MochiTextField(
                            value = item.text,
                            onValueChange = { checklist = checklist.mapIndexed { i, c -> if (i == idx) c.copy(text = it) else c } },
                            modifier = Modifier.weight(1f),
                            placeholder = "待办项...",
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium,
                        )
                        IconButton(onClick = { checklist = checklist.filterIndexed { i, _ -> i != idx } }, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Default.Close, "移除待办项", modifier = Modifier.size(18.dp))
                        }
                    }
                }
                TextButton(onClick = { checklist = checklist + CheckItem("") }) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp)); Text("添加项")
                }
                MochiTextField(
                    value = content,
                    onValueChange = { content = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "备注（可选）",
                    singleLine = false,
                )
            } else if (isMarkdown && markdownPreview) {
                MarkdownPreview(content = content, modifier = Modifier.fillMaxWidth().weight(1f))
            } else {
                MochiTextField(
                    value = content,
                    onValueChange = { content = it },
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    placeholder = if (isMarkdown) "支持 # 标题、- 列表、**加粗**、```代码块```…" else "输入内容...",
                    singleLine = false,
                )
            }

            Divider()
            Text("颜色", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                memoColors.forEachIndexed { idx, color ->
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .selectable(
                                selected = colorIdx == idx,
                                role = Role.RadioButton,
                                onClick = { colorIdx = idx },
                            )
                            .semantics { contentDescription = "备忘录颜色 ${idx + 1}" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(if (idx == 0) MaterialTheme.colorScheme.surfaceVariant else color),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (colorIdx == idx) {
                                Icon(Icons.Default.Check, null, modifier = Modifier.size(15.dp),
                                    tint = if (idx == 0) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFFF7F9FC))
                            }
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("分类：", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.width(8.dp))
                Box {
                    MochiChip(label = category, selected = true, onClick = { showCategoryMenu = true })
                    QfDropdownMenu(expanded = showCategoryMenu, onDismissRequest = { showCategoryMenu = false }) {
                        memoCategories.filter { it != "全部" }.forEach { cat ->
                            QfDropdownMenuItem(text = { Text(cat) }, onClick = { category = cat; showCategoryMenu = false })
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (!isChecklist) {
                    MochiChip(
                        label = "Markdown",
                        selected = isMarkdown,
                        onClick = { isMarkdown = !isMarkdown; markdownPreview = false },
                        leadingIcon = { Icon(Icons.Default.Code, null, modifier = Modifier.size(16.dp)) },
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("清单模式", style = MaterialTheme.typography.bodySmall)
                    QfSwitch(checked = isChecklist, onCheckedChange = {
                        isChecklist = it
                        if (it && checklist.isEmpty()) checklist = listOf(CheckItem(""))
                    })
                }
            }
            if (!isChecklist && isMarkdown) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MochiChip(
                        label = "标题",
                        selected = false,
                        onClick = { content += "\n# " },
                    )
                    MochiChip(
                        label = "列表",
                        selected = false,
                        onClick = { content += "\n- " },
                    )
                    MochiChip(
                        label = "加粗",
                        selected = false,
                        onClick = { content += " **加粗** " },
                    )
                    MochiChip(
                        label = "插图",
                        selected = false,
                        onClick = { imagePicker.launch(arrayOf("image/*")) },
                    )
                }
            }
        }
    }
}

/**
 * R75 #32：预览由 commonmark + AndroidView TextView 换成
 * multiplatform-markdown-renderer-m3 的原生 Compose Markdown 渲染（标题/列表/表格/代码块/引用/复选框等），
 * 跟随应用 M3 主题色与字体，不再经过 HTML 中转。
 */
@Composable
private fun MarkdownPreview(content: String, modifier: Modifier = Modifier) {
    Markdown(
        content = content,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(14.dp),
    )
}

private class LocalMemoImageGetter(private val context: android.content.Context) : Html.ImageGetter {
    override fun getDrawable(source: String?): Drawable {
        val transparent = ColorDrawable(AndroidColor.TRANSPARENT).apply { setBounds(0, 0, 1, 1) }
        if (source.isNullOrBlank()) return transparent
        return runCatching {
            val drawable = context.contentResolver.openInputStream(Uri.parse(source))?.use { Drawable.createFromStream(it, source) }
                ?: return@runCatching transparent
            val maxWidth = (context.resources.displayMetrics.widthPixels * 0.78f).toInt().coerceAtLeast(120)
            val intrinsicWidth = drawable.intrinsicWidth.coerceAtLeast(1)
            val intrinsicHeight = drawable.intrinsicHeight.coerceAtLeast(1)
            val width = minOf(intrinsicWidth, maxWidth)
            val height = (intrinsicHeight.toFloat() * width / intrinsicWidth).toInt().coerceAtLeast(1)
            drawable.setBounds(0, 0, width, height)
            drawable
        }.getOrElse { transparent }
    }
}

// ===== 时间格式化 =====
fun formatRelativeTime(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    return when {
        diff < 60_000 -> "刚刚"
        diff < 3600_000 -> "${diff / 60_000}分钟前"
        diff < 86400_000 -> "${diff / 3600_000}小时前"
        diff < 172800_000 -> "昨天"
        diff < 604800_000 -> "${diff / 86400_000}天前"
        else -> {
            val sdf = SimpleDateFormat("MM/dd", Locale.getDefault())
            sdf.format(Date(timestamp))
        }
    }
}

private fun normalizeMemoIds(source: List<MemoItem>): List<MemoItem> {
    val used = HashSet<Long>(source.size)
    var next = System.currentTimeMillis()
    return source.map { item ->
        var id = item.id
        if (id <= 0L || !used.add(id)) {
            do { next++ } while (!used.add(next))
            id = next
        }
        item.copy(id = id)
    }
}
