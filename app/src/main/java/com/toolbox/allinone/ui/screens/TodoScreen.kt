@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.toolbox.allinone.ui.screens

import android.content.Context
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.material3.MochiMaterialTheme
import com.toolbox.allinone.ui.animation.AnimatedItemVisibility
import com.toolbox.allinone.feel.BurstStar
import com.toolbox.allinone.feel.QfDrawCheckbox
import com.toolbox.allinone.feel.QfSwipeToDeleteRow
import com.toolbox.allinone.feel.FeelSpec
import com.toolbox.allinone.feel.rememberCountUp
import com.toolbox.allinone.feel.rememberFeelConfig
import kotlin.math.roundToInt
import com.toolbox.allinone.ui.theme.QfEmptyPanel
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private const val TODO_PREFS = "toolbox_todo"
private const val TODO_KEY = "items"

data class TodoItem(
    val id: Long,
    val title: String,
    val done: Boolean = false,
    val important: Boolean = false,
    val dueAt: Long = 0L,
    val createdAt: Long = 0L
)

@Composable
fun TodoScreen(navController: NavController) {
    val context = LocalContext.current
    val items = remember { mutableStateListOf<TodoItem>().apply { addAll(loadTodos(context)) } }
    var draft by remember { mutableStateOf("") }
    var draftImportant by remember { mutableStateOf(false) }
    var draftDue by remember { mutableStateOf<Long?>(null) }
    var filter by remember { mutableStateOf("全部") }
    var swipedId by remember { mutableStateOf<Long?>(null) }
    val showAll: () -> Unit = { filter = "全部" }

    LaunchedEffect(filter) {
        swipedId = null
    }

    fun persist() = saveTodos(context, items)

    fun add() {
        val title = draft.trim()
        if (title.isEmpty()) return
        items.add(
            TodoItem(
                id = System.currentTimeMillis(),
                title = title,
                important = draftImportant,
                dueAt = draftDue ?: 0L,
                createdAt = System.currentTimeMillis()
            )
        )
        draft = ""
        draftImportant = false
        draftDue = null
        persist()
    }

    val doneCount = items.count { it.done }
    val progress = if (items.isEmpty()) 0f else doneCount.toFloat() / items.size
    val feel = rememberFeelConfig()
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = if (feel.enabled) tween(feel.ms(320), easing = FeelSpec.smoothEase) else tween(0),
        label = "todoProgress",
    )
    val shownPercent = rememberCountUp(progress * 100f)
    val visible = items.filter {
        when (filter) {
            "未完成" -> !it.done
            "已完成" -> it.done
            else -> true
        }
    }.sortedWith(
        compareBy<TodoItem> { it.done }
            .thenByDescending { it.important }
            .thenBy { if (it.dueAt == 0L) Long.MAX_VALUE else it.dueAt }
            .thenByDescending { it.createdAt }
    )

    // R134：待办页接入组件库主题桥，输入框、筛选芯片与卡片统一改用组件库。
    MochiMaterialTheme(useMochiControls = true) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        QfTopAppBarBack(
            onBack = { navController.popBackStack() },
            title = "待办清单",
            subtitle = "优先级 · 截止日 · 本地保存",
            actions = {
                if (doneCount > 0) {
                    TextButton(onClick = {
                        items.filter { it.done }.forEach { finished -> items.remove(finished) }
                        persist()
                    }) {
                        Icon(Icons.Default.DeleteOutline, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("清除已完成")
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                MochiListCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("今天要做 ${items.count { !it.done }} 件", fontWeight = FontWeight.SemiBold)
                                Text(
                                    "已完成 $doneCount · 共 ${items.size} 件",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                "${shownPercent.roundToInt()}%",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        )
                    }
                }
            }

            item {
                MochiListCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MochiTextField(
                                value = draft,
                                onValueChange = { draft = it },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                placeholder = "添加一件事…",
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { add() })
                            )
                            Spacer(Modifier.width(8.dp))
                            FilledIconButton(onClick = { add() }, enabled = draft.isNotBlank()) {
                                Icon(Icons.Default.Add, "添加")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                            MochiChip(
                                label = "重要",
                                selected = draftImportant,
                                onClick = { draftImportant = !draftImportant },
                                leadingIcon = {
                                    Icon(
                                        if (draftImportant) Icons.Default.Star else Icons.Default.StarBorder,
                                        null,
                                        Modifier.size(15.dp)
                                    )
                                }
                            )
                            MochiChip(
                                label = "今天",
                                selected = draftDue != null && isSameDay(draftDue!!, LocalDate.now()),
                                onClick = { draftDue = endOfDayMillis(LocalDate.now()) },
                            )
                            MochiChip(
                                label = "明天",
                                selected = draftDue != null && isSameDay(draftDue!!, LocalDate.now().plusDays(1)),
                                onClick = { draftDue = endOfDayMillis(LocalDate.now().plusDays(1)) },
                            )
                            if (draftDue != null) {
                                TextButton(onClick = { draftDue = null }) { Text("清除日期") }
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    listOf("全部", "未完成", "已完成").forEach { label ->
                        val count = when (label) {
                            "未完成" -> items.count { !it.done }
                            "已完成" -> doneCount
                            else -> items.size
                        }
                        MochiChip(
                            label = "$label $count",
                            selected = filter == label,
                            onClick = { filter = label },
                        )
                    }
                }
            }

            if (visible.isEmpty()) {
                item {
                    QfEmptyPanel(
                        title = if (items.isEmpty()) "还没有待办" else "这个筛选下是空的",
                        message = if (items.isEmpty()) "在上面输入一件事，回车即可添加。" else "切换筛选，或先去完成一件。",
                        icon = Icons.Default.Check,
                        actionLabel = if (items.isEmpty()) null else "看全部",
                        onAction = if (items.isEmpty()) null else showAll
                    )
                }
            } else {
                itemsIndexed(visible, key = { _, it -> it.id }) { index, item ->
                    AnimatedItemVisibility(index) {
                        QfSwipeToDeleteRow(
                            open = swipedId == item.id,
                            onOpenChange = { open ->
                                swipedId = when {
                                    open -> item.id
                                    swipedId == item.id -> null
                                    else -> swipedId
                                }
                            },
                            onDelete = {
                                val index = items.indexOfFirst { it.id == item.id }
                                if (index >= 0) items.removeAt(index)
                                if (swipedId == item.id) swipedId = null
                                persist()
                            },
                            modifier = Modifier.animateItem(),
                        ) {
                            TodoRow(
                                modifier = Modifier,
                                item = item,
                                onToggleDone = {
                                    val index = items.indexOfFirst { it.id == item.id }
                                    if (index >= 0) {
                                        items[index] = item.copy(done = !item.done)
                                        if (swipedId == item.id) swipedId = null
                                        persist()
                                    }
                                },
                                onToggleImportant = {
                                    val index = items.indexOfFirst { it.id == item.id }
                                    if (index >= 0) {
                                        items[index] = item.copy(important = !item.important)
                                        persist()
                                    }
                                },
                                onDelete = {
                                    val index = items.indexOfFirst { it.id == item.id }
                                    if (index >= 0) items.removeAt(index)
                                    if (swipedId == item.id) swipedId = null
                                    persist()
                                }
                            )
                        }
                    }
                }
            }

            item {
                QfSectionHeader(
                    title = "说明",
                    subtitle = "数据只存本机，卸载应用会一起删除。",
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
    }
}

@Composable
private fun TodoRow(
    item: TodoItem,
    onToggleDone: () -> Unit,
    onToggleImportant: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MochiListCard(modifier = Modifier.fillMaxWidth().then(modifier)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(Modifier.width(8.dp))
            QfDrawCheckbox(checked = item.done, onCheckedChange = { onToggleDone() }, size = 28.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    item.title,
                    fontWeight = FontWeight.Medium,
                    textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (item.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val due = dueText(item.dueAt)
                if (due != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = if (due.second) MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                        ) {
                            Text(
                                due.first,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (due.second) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        if (item.important) {
                            Spacer(Modifier.width(6.dp))
                            Text("重要", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                        }
                    }
                }
            }
            BurstStar(
                selected = item.important,
                onToggle = onToggleImportant,
                tint = MaterialTheme.colorScheme.tertiary,
                iconSize = 17.dp,
                boxSize = 32.dp,
                idleTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            )
            IconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Default.DeleteOutline, "删除", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun dueText(dueAt: Long): Pair<String, Boolean>? {
    if (dueAt <= 0L) return null
    val date = Instant.ofEpochMilli(dueAt).atZone(ZoneId.systemDefault()).toLocalDate()
    val today = LocalDate.now()
    val days = ChronoUnit.DAYS.between(today, date)
    return when {
        days < 0 -> "逾期 ${-days} 天" to true
        days == 0L -> "今天" to false
        days == 1L -> "明天" to false
        else -> "$date · 还有 $days 天" to false
    }
}

private fun isSameDay(millis: Long, day: LocalDate): Boolean =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate() == day

private fun endOfDayMillis(day: LocalDate): Long =
    day.atTime(23, 59).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

private fun loadTodos(context: Context): List<TodoItem> {
    val raw = context.getSharedPreferences(TODO_PREFS, Context.MODE_PRIVATE).getString(TODO_KEY, null) ?: return emptyList()
    return runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { index ->
            val obj = array.optJSONObject(index) ?: return@mapNotNull null
            val title = obj.optString("title")
            if (title.isBlank()) return@mapNotNull null
            TodoItem(
                id = obj.optLong("id", index.toLong()),
                title = title,
                done = obj.optBoolean("done", false),
                important = obj.optBoolean("important", false),
                dueAt = obj.optLong("dueAt", 0L),
                createdAt = obj.optLong("createdAt", 0L)
            )
        }
    }.getOrDefault(emptyList())
}

private fun saveTodos(context: Context, items: List<TodoItem>) {
    val array = JSONArray()
    items.forEach { item ->
        array.put(
            JSONObject().apply {
                put("id", item.id)
                put("title", item.title)
                put("done", item.done)
                put("important", item.important)
                put("dueAt", item.dueAt)
                put("createdAt", item.createdAt)
            }
        )
    }
    context.getSharedPreferences(TODO_PREFS, Context.MODE_PRIVATE)
        .edit().putString(TODO_KEY, array.toString()).apply()
}
