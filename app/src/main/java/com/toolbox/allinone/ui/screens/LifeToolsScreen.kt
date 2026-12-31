package com.toolbox.allinone.ui.screens

import com.toolbox.allinone.ui.QfTypedRoute
import com.toolbox.allinone.ui.navigateTyped
import com.toolbox.allinone.ui.theme.QfDatePickerDialog
import com.toolbox.allinone.ui.theme.QfTopAppBar

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.data.db.LifeToolRecordEntity
import com.toolbox.allinone.lifetools.LifeToolActionKit
import com.toolbox.allinone.lifetools.LifeToolCatalog
import com.toolbox.allinone.lifetools.LifeToolCategory
import com.toolbox.allinone.lifetools.LifeToolRepository
import com.toolbox.allinone.lifetools.DecisionScoreSnapshot
import com.toolbox.allinone.lifetools.LocalSecretBox
import com.toolbox.allinone.ui.theme.NativeSectionTitle
import com.toolbox.allinone.ui.theme.QfInfoColor
import com.toolbox.allinone.ui.theme.QfSpacing
import com.toolbox.allinone.ui.theme.QfSuccessColor
import com.toolbox.allinone.ui.theme.qfClickable
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.material3.MochiMaterialTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import com.toolbox.allinone.ui.theme.QfSlider
import ui.feice.mochi.basic.MochiTextField


private const val TOOL_WISH = "wish_capsule"
private const val TOOL_DECISION = "decision_weight"
private const val TOOL_REVIEW = "weekly_review"
private const val TOOL_GROWTH = "growth_tree"
private const val TOOL_TIMELINE = "life_timeline"

@Composable
fun LifeToolsScreen(navController: NavController) {
    val categories = remember { listOf("全部") + LifeToolCategory.values().map { it.title } }
    var selected by remember { mutableStateOf("全部") }
    val visible = remember(selected) {
        if (selected == "全部") LifeToolCatalog.all else LifeToolCatalog.all.filter { it.category.title == selected }
    }

    // R133：生活工具入口接入组件库主题桥，分类芯片与工具卡片统一改用组件库。
    MochiMaterialTheme(useMochiControls = true) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            NativeSectionTitle(
                title = "生活工具",
                subtitle = "把情绪价值、现实决策、成长复盘和时间底座放进同一个本地工具系统"
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                categories.forEach { category ->
                    MochiChip(
                        label = category,
                        selected = selected == category,
                        onClick = { selected = category },
                    )
                }
            }
        }
        items(visible, key = { it.id }) { tool ->
            MochiListCard(modifier = Modifier.fillMaxWidth()) {
                MochiListRow(
                    title = tool.title,
                    subtitle = tool.description,
                    leading = {
                        androidx.compose.material3.Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Icon(tool.icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(10.dp).size(23.dp))
                        }
                    },
                    trailing = {
                        Icon(Icons.Default.LockOpen, contentDescription = "已开放", tint = QfSuccessColor)
                    },
                    chevron = true,
                    onClick = {
                        navController.navigateTyped(tool.mvpRoute?.let { QfTypedRoute.fromLegacy(it) } ?: QfTypedRoute.LifeTool(tool.id))
                    },
                )
            }
        }
    }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WishCapsuleScreen(navController: NavController) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repository = remember { LifeToolRepository(context) }
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var unlockAt by remember { mutableLongStateOf(System.currentTimeMillis() + TimeUnit.DAYS.toMillis(365)) }
    var showDatePicker by remember { mutableStateOf(false) }
    var records by remember { mutableStateOf<List<LifeToolRecordEntity>>(emptyList()) }
    var openedText by remember { mutableStateOf<String?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var savingCapsule by remember { mutableStateOf(false) }

    // Refresh near the next unlock time so an open screen does not keep capsules locked forever.
    LaunchedEffect(Unit) {
        while (isActive) {
            now = System.currentTimeMillis()
            records = runCatching { repository.byTool(TOOL_WISH) }.getOrElse { emptyList() }
            val nextUnlock = records.mapNotNull { it.lockedUntil }.filter { it > now }.minOrNull()
            val waitMillis = if (nextUnlock == null) 60_000L else (nextUnlock - now).coerceIn(1_000L, 60_000L)
            delay(waitMillis)
        }
    }
    if (showDatePicker) {
        QfDatePickerDialog(
            initialDate = Instant.ofEpochMilli(unlockAt).atZone(ZoneId.systemDefault()).toLocalDate(),
            onDateSelected = {
                unlockAt = localDateToUnlock(it, now)
                validationError = null
            },
            onDismissRequest = { showDatePicker = false },
        )
    }

    Scaffold(topBar = { QfTopAppBar(title = { Text("愿望胶囊") }, navigationIcon = { IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.Lock, null) } }) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("写给未来的自己", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("内容会在本机加密保存；在解锁时间之前，列表不会显示正文。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MochiTextField(
                            value = title,
                            onValueChange = { title = it; validationError = null },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = "胶囊标题",
                            singleLine = true,
                        )
                        MochiTextField(
                            value = message,
                            onValueChange = { message = it; validationError = null },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = "想封存的内容",
                            singleLine = false,
                        )
                        Text("解锁时间：${formatDate(unlockAt)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("30天" to 30L, "90天" to 90L, "1年" to 365L).forEach { (label, days) ->
                                OutlinedButton(onClick = { unlockAt = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(days); validationError = null }) { Text(label) }
                            }
                        }
                        OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.CalendarMonth, null); Spacer(Modifier.size(6.dp)); Text("选择日期") }
                        validationError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                        Button(
                            onClick = {
                                when {
                                    title.isBlank() -> validationError = "请先填写胶囊标题。"
                                    message.isBlank() -> validationError = "请先写下要封存的内容。"
                                    unlockAt <= System.currentTimeMillis() -> validationError = "解锁时间必须晚于当前时间，请重新选择。"
                                    savingCapsule -> Unit
                                    else -> scope.launch {
                                        savingCapsule = true
                                        runCatching {
                                            val encrypted = withContext(Dispatchers.IO) { LocalSecretBox.encrypt(message.trim()) }
                                            repository.save(TOOL_WISH, title.trim(), encrypted, reminderAt = unlockAt, lockedUntil = unlockAt)
                                            LifeToolActionKit.scheduleReminder(context, "愿望胶囊：${title.trim()}", unlockAt)
                                            records = repository.byTool(TOOL_WISH)
                                        }.onSuccess {
                                            title = ""; message = ""
                                            feedback = "胶囊已加密封存。到达解锁时间后，打开卡片即可阅读。"
                                        }.onFailure { error -> validationError = "保存失败：${error.localizedMessage ?: "本地存储不可用"}" }
                                        savingCapsule = false
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !savingCapsule
                        ) { Icon(Icons.Default.Lock, null); Spacer(Modifier.size(6.dp)); Text(if (savingCapsule) "加密封存中…" else "封存到未来") }
                    }
                }
            }
            item { NativeSectionTitle("已封存（${records.size}）", "解锁前只显示标题和日期；打开已解锁的胶囊查看正文") }
            if (records.isEmpty()) {
                item {
                    MochiListCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.EventNote, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
                            Text("还没有封存内容", fontWeight = FontWeight.SemiBold)
                            Text("可以先为未来的自己留下一句话。", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            items(records, key = { it.id }) { record ->
                val unlocked = record.lockedUntil == null || record.lockedUntil <= now
                MochiListCard(Modifier.fillMaxWidth().qfClickable {
                    if (unlocked) scope.launch {
                        openedText = withContext(Dispatchers.IO) {
                            runCatching { LocalSecretBox.decrypt(record.payload) }.getOrElse { "这条胶囊暂时无法解锁。请确认本机密钥仍可用。" }
                        }
                    }
                }) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (unlocked) Icons.Default.LockOpen else Icons.Default.Lock, null, tint = if (unlocked) QfSuccessColor else QfInfoColor)
                        Spacer(Modifier.size(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(record.title, fontWeight = FontWeight.SemiBold)
                            Text(if (unlocked) "已解锁 · ${formatDate(record.lockedUntil ?: record.updatedAt)}" else "解锁于 ${formatDate(record.lockedUntil ?: 0L)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (unlocked) Text("打开", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
    openedText?.let { text ->
        AlertDialog(onDismissRequest = { openedText = null }, title = { Text("胶囊内容") }, text = { androidx.compose.foundation.text.selection.SelectionContainer { Text(text) } }, confirmButton = { TextButton(onClick = { openedText = null }) { Text("关闭") } }, dismissButton = { TextButton(onClick = { LifeToolActionKit.openCalendar(context, "回看愿望胶囊") }) { Text("加入日历") } })
    }
    feedback?.let { text -> AlertDialog(onDismissRequest = { feedback = null }, title = { Text("已完成") }, text = { Text(text) }, confirmButton = { TextButton(onClick = { feedback = null }) { Text("知道了") } }) }
}

@Composable
fun KnowledgeBaseScreen(navController: NavController) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repository = remember { LifeToolRepository(context) }
    val scope = rememberCoroutineScope()
    var records by remember { mutableStateOf<List<LifeToolRecordEntity>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var favoritesOnly by remember { mutableStateOf(false) }
    var editorVisible by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var draftTitle by remember { mutableStateOf("") }
    var draftContent by remember { mutableStateOf("") }
    var draftTags by remember { mutableStateOf("") }
    var validation by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<LifeToolRecordEntity?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    fun reload() {
        scope.launch { records = runCatching { repository.byTool(TOOL_KNOWLEDGE) }.getOrElse { feedback = "读取知识库失败：${it.localizedMessage ?: "本地数据库错误"}"; emptyList() } }
    }
    LaunchedEffect(Unit) { reload() }
    val filtered = remember(records, query, favoritesOnly) {
        records.filter { record ->
            val data = decodeKnowledgePayload(record.payload)
            (!favoritesOnly || record.favorite) && (query.isBlank() || record.title.contains(query, true) || data.first.contains(query, true) || data.second.contains(query, true))
        }
    }

    fun openEditor(record: LifeToolRecordEntity? = null) {
        editingId = record?.id
        draftTitle = record?.title.orEmpty()
        val decoded = record?.let { decodeKnowledgePayload(it.payload) }
        draftContent = decoded?.first.orEmpty()
        draftTags = decoded?.second.orEmpty()
        validation = null
        editorVisible = true
    }

    Scaffold(topBar = { QfTopAppBar(title = { Text("个人知识库") }, navigationIcon = { IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.EventNote, "返回") } }, actions = { IconButton(onClick = { openEditor() }) { Icon(Icons.Default.Add, "新建笔记") } }) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("把知识、灵感与经验留在本机", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("支持关键词检索、标签整理、收藏、编辑和删除；无需登录或联网。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MochiTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = "搜索标题、正文或标签",
                            singleLine = true,
                            leading = { Icon(Icons.Default.Search, null) },
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MochiChip(
                                label = "全部笔记",
                                selected = !favoritesOnly,
                                onClick = { favoritesOnly = false },
                            )
                            MochiChip(
                                label = "只看收藏",
                                selected = favoritesOnly,
                                onClick = { favoritesOnly = true },
                            )
                        }
                        Button(onClick = { openEditor() }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Add, null); Spacer(Modifier.size(6.dp)); Text("新建知识卡片") }
                    }
                }
            }
            feedback?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) } }
            item { NativeSectionTitle("知识卡片", "共 ${filtered.size} 条${if (favoritesOnly) "收藏" else "记录"}") }
            if (filtered.isEmpty()) {
                item {
                    MochiListCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Search, null, modifier = Modifier.size(30.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(if (query.isBlank() && !favoritesOnly) "知识库还是空的" else "没有找到匹配内容", fontWeight = FontWeight.SemiBold)
                            Text("可以新建一张知识卡片，或尝试更短的关键词。", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            items(filtered, key = { it.id }) { record ->
                val decoded = remember(record.payload) { decodeKnowledgePayload(record.payload) }
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(record.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                                Text("更新于 ${formatDate(record.updatedAt)}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                            }
                            IconButton(onClick = {
                                scope.launch { runCatching { repository.update(record.copy(favorite = !record.favorite)) }.onSuccess { reload() }.onFailure { feedback = "收藏状态保存失败。" } }
                            }) { Icon(if (record.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, if (record.favorite) "取消收藏" else "收藏", tint = if (record.favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                        if (decoded.second.isNotBlank()) Text("# " + decoded.second, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                        Text(decoded.first, maxLines = 4, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = { openEditor(record) }) { Icon(Icons.Default.Edit, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.size(4.dp)); Text("编辑") }
                            TextButton(onClick = { deleting = record }) { Icon(Icons.Default.Delete, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.size(4.dp)); Text("删除") }
                        }
                    }
                }
            }
        }
    }

    if (editorVisible) {
        AlertDialog(
            onDismissRequest = { if (!saving) editorVisible = false },
            title = { Text(if (editingId == null) "新建知识卡片" else "编辑知识卡片") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MochiTextField(
                        value = draftTitle,
                        onValueChange = { draftTitle = it; validation = null },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "标题",
                        singleLine = true,
                    )
                    MochiTextField(
                        value = draftTags,
                        onValueChange = { draftTags = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "标签（用逗号分隔）",
                        singleLine = true,
                    )
                    MochiTextField(
                        value = draftContent,
                        onValueChange = { draftContent = it; validation = null },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "正文 / 经验 / 灵感",
                        singleLine = false,
                    )
                    validation?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                TextButton(enabled = !saving, onClick = {
                    when {
                        draftTitle.isBlank() -> validation = "标题不能为空。"
                        draftContent.isBlank() -> validation = "正文不能为空。"
                        else -> scope.launch {
                            saving = true
                            val payload = JSONObject().put("schemaVersion", 1).put("content", draftContent.trim()).put("tags", draftTags.split(',', '，').map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(", ")).toString()
                            runCatching {
                                val existing = editingId?.let { id -> records.firstOrNull { it.id == id } }
                                if (existing == null) repository.save(TOOL_KNOWLEDGE, draftTitle.trim(), payload)
                                else repository.update(existing.copy(title = draftTitle.trim(), payload = payload))
                                records = repository.byTool(TOOL_KNOWLEDGE)
                            }.onSuccess {
                                editorVisible = false
                                feedback = if (editingId == null) "知识卡片已保存到本机。" else "知识卡片已更新。"
                            }.onFailure { validation = "保存失败：${it.localizedMessage ?: "本地数据库错误"}" }
                            saving = false
                        }
                    }
                }) { Text(if (saving) "保存中…" else "保存") }
            },
            dismissButton = { TextButton(enabled = !saving, onClick = { editorVisible = false }) { Text("取消") } }
        )
    }
    deleting?.let { record ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("删除知识卡片？") },
            text = { Text("“${record.title}”将从本机知识库中删除，且无法撤销。") },
            confirmButton = { TextButton(onClick = {
                deleting = null
                scope.launch { runCatching { repository.delete(record.id); records = repository.byTool(TOOL_KNOWLEDGE) }.onSuccess { feedback = "已删除知识卡片。" }.onFailure { feedback = "删除失败：${it.localizedMessage ?: "本地数据库错误"}" } }
            }) { Text("删除") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("取消") } }
        )
    }
}

private const val TOOL_KNOWLEDGE = "knowledge_base"

private fun decodeKnowledgePayload(raw: String): Pair<String, String> {
    val json = runCatching { JSONObject(raw) }.getOrNull()
    return if (json != null && json.has("content")) {
        json.optString("content", "") to json.optString("tags", "")
    } else {
        raw to ""
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DecisionWeightScreen(navController: NavController) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { LifeToolRepository(context) }
    var a by remember { mutableStateOf("") }
    var b by remember { mutableStateOf("") }
    var aBenefit by remember { mutableFloatStateOf(7f) }
    var bBenefit by remember { mutableFloatStateOf(7f) }
    var aCost by remember { mutableFloatStateOf(5f) }
    var bCost by remember { mutableFloatStateOf(5f) }
    var preference by remember { mutableFloatStateOf(5f) }
    var snapshot by remember { mutableStateOf<DecisionScoreSnapshot?>(null) }
    var records by remember { mutableStateOf<List<LifeToolRecordEntity>>(emptyList()) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var legacyText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { records = runCatching { repository.byTool(TOOL_DECISION) }.getOrElse { emptyList() } }

    fun calculate(): DecisionScoreSnapshot = DecisionScoreSnapshot.calculate(
        optionA = a,
        optionB = b,
        benefitA = aBenefit,
        benefitB = bBenefit,
        costA = aCost,
        costB = bCost,
        preferenceA = preference
    )

    fun restore(record: LifeToolRecordEntity) {
        val restored = DecisionScoreSnapshot.fromJson(record.payload)
        if (restored == null) {
            legacyText = record.payload
            feedback = "这是旧版文字记录，已显示原文；旧记录无法还原当时的滑块参数。"
        } else {
            legacyText = null
            a = restored.optionA
            b = restored.optionB
            aBenefit = restored.benefitA
            bBenefit = restored.benefitB
            aCost = restored.costA
            bCost = restored.costB
            preference = restored.preferenceA
            snapshot = restored
            feedback = "已恢复该条决策的输入与结果。"
        }
    }

    Scaffold(topBar = { QfTopAppBar(title = { Text("现实权衡决策器") }, navigationIcon = { IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.Assessment, null) } }) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("把模糊纠结拆成可复查的条件", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("统一评分：收益 50%、代价反向分 25%、个人偏好 25%。评分仅用于整理输入，不代表成功概率。", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            MochiTextField(
                                value = a,
                                onValueChange = { a = it; snapshot = null },
                                modifier = Modifier.weight(1f),
                                placeholder = "选择 A",
                                singleLine = true,
                            )
                            MochiTextField(
                                value = b,
                                onValueChange = { b = it; snapshot = null },
                                modifier = Modifier.weight(1f),
                                placeholder = "选择 B",
                                singleLine = true,
                            )
                        }
                        Text("A 预期收益：${aBenefit.roundToInt()} / 10")
                        QfSlider(value = aBenefit, onValueChange = { aBenefit = it; snapshot = null }, valueRange = 0f..10f)
                        Text("B 预期收益：${bBenefit.roundToInt()} / 10")
                        QfSlider(value = bBenefit, onValueChange = { bBenefit = it; snapshot = null }, valueRange = 0f..10f)
                        Text("A 代价 / 风险：${aCost.roundToInt()} / 10（越高越不利）")
                        QfSlider(value = aCost, onValueChange = { aCost = it; snapshot = null }, valueRange = 0f..10f)
                        Text("B 代价 / 风险：${bCost.roundToInt()} / 10（越高越不利）")
                        QfSlider(value = bCost, onValueChange = { bCost = it; snapshot = null }, valueRange = 0f..10f)
                        Text("个人偏好：${preference.roundToInt()} / 10（0 更偏 B，10 更偏 A）")
                        QfSlider(value = preference, onValueChange = { preference = it; snapshot = null }, valueRange = 0f..10f)
                        Button(onClick = { snapshot = calculate(); feedback = null }, modifier = Modifier.fillMaxWidth()) { Text("对比两个选项") }
                    }
                }
            }
            snapshot?.let { value ->
                item {
                    MochiListCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("结构化结果", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${value.optionA} · ${String.format(Locale.US, "%.1f", value.scoreA)}", fontWeight = FontWeight.SemiBold)
                                    com.toolbox.allinone.ui.theme.QfLinearProgressIndicator(progress = { com.toolbox.allinone.ui.animation.safeProgress(value.scoreA / 10f) }, modifier = Modifier.fillMaxWidth())
                                }
                                Spacer(Modifier.size(12.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${value.optionB} · ${String.format(Locale.US, "%.1f", value.scoreB)}", fontWeight = FontWeight.SemiBold)
                                    com.toolbox.allinone.ui.theme.QfLinearProgressIndicator(progress = { com.toolbox.allinone.ui.animation.safeProgress(value.scoreB / 10f) }, modifier = Modifier.fillMaxWidth())
                                }
                            }
                            Text(value.comparison)
                            Text("建议再核对：最坏情况是否可承受、哪些条件不能妥协、是否可以先做低成本试验。", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            LifeToolResultActions(context = context, scope = scope, title = "现实权衡：${value.optionA} / ${value.optionB}", content = value.summary(), reminderAt = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(7), toolId = TOOL_DECISION)
                            Button(onClick = {
                                scope.launch {
                                    runCatching {
                                        repository.save(TOOL_DECISION, "${value.optionA} / ${value.optionB}", value.toJson())
                                        records = repository.byTool(TOOL_DECISION)
                                    }.onSuccess { feedback = "已保存完整参数与参考分，可在下方历史记录中恢复。" }
                                        .onFailure { feedback = "保存失败：${it.localizedMessage ?: "本地数据库错误"}" }
                                }
                            }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Save, null); Spacer(Modifier.size(6.dp)); Text("保存本次对比") }
                        }
                    }
                }
            }
            feedback?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) } }
            legacyText?.let { text -> item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("旧版决策原文", fontWeight = FontWeight.SemiBold)
                        androidx.compose.foundation.text.selection.SelectionContainer { Text(text) }
                    }
                }
            } }
            item { NativeSectionTitle("历史决策（${records.size}）", "保存后可以恢复当时的选项和评分参数") }
            if (records.isEmpty()) {
                item { Text("还没有保存的决策记录。", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 4.dp)) }
            }
            items(records, key = { it.id }) { record ->
                val historical = remember(record.payload) { DecisionScoreSnapshot.fromJson(record.payload) }
                MochiListCard(Modifier.fillMaxWidth().qfClickable { restore(record) }) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(record.title, fontWeight = FontWeight.SemiBold)
                            Text(if (historical != null) "A ${String.format(Locale.US, "%.1f", historical.scoreA)} · B ${String.format(Locale.US, "%.1f", historical.scoreB)} · ${formatDate(record.updatedAt)}" else "旧版记录 · ${formatDate(record.updatedAt)}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { restore(record) }) { Text("恢复") }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklyReviewScreen(navController: NavController) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var learned by remember { mutableStateOf("") }
    var regret by remember { mutableStateOf("") }
    var progress by remember { mutableStateOf("") }
    var nextGoal by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf<String?>(null) }

    fun text() = buildString {
        appendLine("本周学到：$learned")
        appendLine("本周收获：$progress")
        appendLine("本周遗憾：$regret")
        append("下周目标：$nextGoal")
    }

    Scaffold(topBar = { QfTopAppBar(title = { Text("每周复盘") }, navigationIcon = { IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.EventNote, null) } }) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { NativeSectionTitle("四问复盘", "先把事实写下来，再决定下一周做什么") }
            item { ReviewField("本周学到什么？", learned) { learned = it } }
            item { ReviewField("本周最大的收获？", progress) { progress = it } }
            item { ReviewField("哪里没有按计划进行？", regret) { regret = it } }
            item { ReviewField("下周最重要的一个目标？", nextGoal) { nextGoal = it } }
            item {
                Button(onClick = {
                    val content = text()
                    saved = content
                    scope.launch {
                        LifeToolActionKit.saveToMemo(context, "每周复盘", content)
                        LifeToolActionKit.scheduleReminder(context, "下周复盘", System.currentTimeMillis() + TimeUnit.DAYS.toMillis(7))
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("保存复盘并设置下周提醒") }
            }
            saved?.let { content ->
                item {
                    MochiListCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("已保存", color = QfSuccessColor, fontWeight = FontWeight.SemiBold)
                            androidx.compose.foundation.text.selection.SelectionContainer { Text(content) }
                            LifeToolResultActions(context, scope, "每周复盘", content, toolId = TOOL_REVIEW)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewField(label: String, value: String, onValueChange: (String) -> Unit) {
    MochiTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = label,
        singleLine = false,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrowthTreeScreen(navController: NavController) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { LifeToolRepository(context) }
    var habit by remember { mutableStateOf("") }
    var count by remember { mutableIntStateOf(0) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val record = repository.byTool(TOOL_GROWTH).firstOrNull()
        if (record != null) {
            val json = runCatching { JSONObject(record.payload) }.getOrNull()
            habit = json?.optString("habit", "") ?: ""
            count = json?.optInt("count", 0) ?: 0
        }
        loaded = true
    }
    val stage = when {
        count >= 30 -> "成树"
        count >= 14 -> "茂盛"
        count >= 7 -> "成长"
        count >= 3 -> "幼苗"
        else -> "种子"
    }
    val progress = (count / 30f).coerceIn(0f, 1f)
    Scaffold(topBar = { QfTopAppBar(title = { Text("技能打卡成长树") }, navigationIcon = { IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.AutoGraph, null) } }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MochiListCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stage, style = MaterialTheme.typography.headlineMedium, color = QfInfoColor, fontWeight = FontWeight.Bold)
                    Text(if (habit.isBlank()) "先写下一个你想培养的技能或习惯" else habit, fontWeight = FontWeight.SemiBold)
                    Text("已打卡 $count 次")
                    com.toolbox.allinone.ui.theme.QfLinearProgressIndicator(progress = { com.toolbox.allinone.ui.animation.safeProgress(progress) }, modifier = Modifier.fillMaxWidth())
                    MochiTextField(
                        value = habit,
                        onValueChange = { habit = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "习惯名称",
                        singleLine = true,
                    )
                    Button(
                        onClick = {
                            if (!loaded) return@Button
                            count += 1
                            scope.launch {
                                repository.save(TOOL_GROWTH, "成长树", JSONObject().put("habit", habit).put("count", count).toString(), id = "growth_tree_state")
                                LifeToolActionKit.saveToMemo(context, "成长树打卡", "${habit.ifBlank { "未命名习惯" }}：累计打卡 $count 次，当前阶段：$stage")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Icon(Icons.Default.CheckCircle, null); Spacer(Modifier.size(6.dp)); Text("今天打卡") }
                    LifeToolResultActions(context, scope, "成长树", "${habit.ifBlank { "未命名习惯" }}：累计打卡 $count 次。", toolId = TOOL_GROWTH)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LifeTimelineScreen(navController: NavController) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { LifeToolRepository(context) }
    var title by remember { mutableStateOf("") }
    var dateAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var events by remember { mutableStateOf<List<LifeToolRecordEntity>>(emptyList()) }
    LaunchedEffect(Unit) { events = repository.byTool(TOOL_TIMELINE) }
    if (showDatePicker) {
        QfDatePickerDialog(
            initialDate = Instant.ofEpochMilli(dateAt).atZone(ZoneId.systemDefault()).toLocalDate(),
            onDateSelected = { dateAt = localDateToUnlock(it, System.currentTimeMillis()) },
            onDismissRequest = { showDatePicker = false },
        )
    }
    val ordered = remember(events) { events.sortedBy { record -> runCatching { JSONObject(record.payload).optLong("date", record.createdAt) }.getOrDefault(record.createdAt) } }
    Scaffold(topBar = { QfTopAppBar(title = { Text("人生大事时间轴") }, navigationIcon = { IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.CalendarMonth, null) } }) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MochiTextField(
                            value = title,
                            onValueChange = { title = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = "重要节点",
                            singleLine = true,
                        )
                        OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) { Text("日期：${formatDate(dateAt)}") }
                        Button(onClick = {
                            if (title.isBlank()) return@Button
                            scope.launch {
                                repository.save(TOOL_TIMELINE, title.trim(), JSONObject().put("title", title.trim()).put("date", dateAt).toString())
                                events = repository.byTool(TOOL_TIMELINE)
                                title = ""
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Add, null); Spacer(Modifier.size(6.dp)); Text("添加节点") }
                    }
                }
            }
            items(ordered, key = { it.id }) { record ->
                val json = remember(record.payload) { runCatching { JSONObject(record.payload) }.getOrNull() }
                MochiListCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                            Column(Modifier.size(54.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(SimpleDateFormat("MM", Locale.CHINA).format(Date(json?.optLong("date", record.createdAt) ?: record.createdAt)), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(SimpleDateFormat("dd", Locale.CHINA).format(Date(json?.optLong("date", record.createdAt) ?: record.createdAt)), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(json?.optString("title", record.title) ?: record.title, fontWeight = FontWeight.SemiBold)
                            Text(formatDate(json?.optLong("date", record.createdAt) ?: record.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (ordered.isNotEmpty()) item {
                LifeToolResultActions(context, scope, "人生时间轴", ordered.joinToString("\n") { r -> runCatching { JSONObject(r.payload).optString("title", r.title) }.getOrDefault(r.title) }, toolId = TOOL_TIMELINE)

            }
        }
    }
}

@Composable
private fun LifeToolResultActions(
    context: android.content.Context,
    scope: kotlinx.coroutines.CoroutineScope,
    title: String,
    content: String,
    reminderAt: Long? = null,
    toolId: String = title
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TextButton(onClick = { scope.launch { LifeToolActionKit.saveToMemo(context, title, content) } }) { Icon(Icons.Default.Save, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.size(4.dp)); Text("备忘") }
        TextButton(onClick = { LifeToolActionKit.openCalendar(context, title, reminderAt) }) { Icon(Icons.Default.CalendarMonth, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.size(4.dp)); Text("日历") }
        TextButton(onClick = { LifeToolActionKit.scheduleReminder(context, title, reminderAt) }) { Icon(Icons.Default.NotificationsActive, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.size(4.dp)); Text("提醒") }
        TextButton(onClick = { LifeToolActionKit.toggleFavorite(context, toolId) }) { Icon(Icons.Default.FavoriteBorder, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.size(4.dp)); Text("收藏") }
    }
}

private fun String.format1(): String = String.format(Locale.US, "%.1f", toDoubleOrNull() ?: 0.0)
private fun Float.format1(): String = String.format(Locale.US, "%.1f", this)
/** Convert a selected calendar day to the local unlock timestamp, keeping 23:59 for a past same-day choice. */
private fun localDateToUnlock(date: LocalDate, now: Long): Long {
    val selected = Calendar.getInstance().apply {
        clear()
        set(date.year, date.monthValue - 1, date.dayOfMonth, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val today = Calendar.getInstance().apply { timeInMillis = now }
    val sameDay = selected.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
        selected.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)
    if (sameDay && selected.timeInMillis <= now) {
        selected.set(Calendar.HOUR_OF_DAY, 23)
        selected.set(Calendar.MINUTE, 59)
        selected.set(Calendar.SECOND, 0)
    }
    return selected.timeInMillis
}

private fun formatDate(millis: Long): String = if (millis <= 0L) "未设置" else SimpleDateFormat("yyyy年M月d日", Locale.CHINA).format(Date(millis))
