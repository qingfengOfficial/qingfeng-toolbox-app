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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.toolbox.allinone.ui.theme.NativeSurfaceCard
import com.toolbox.allinone.ui.theme.QfDatePickerDialog
import com.toolbox.allinone.ui.theme.QfEmptyPanel
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import com.toolbox.allinone.ui.theme.qfClickable
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private const val COUNTDOWN_PREFS = "toolbox_countdown"
private const val COUNTDOWN_KEY = "events"
private val isoDate: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

data class CountdownEvent(
    val id: Long,
    val title: String,
    val dateIso: String,
    val note: String = ""
)

@Composable
fun CountdownScreen(navController: NavController) {
    val context = LocalContext.current
    val events = remember { mutableStateListOf<CountdownEvent>().apply { addAll(loadEvents(context)) } }
    var showAdd by remember { mutableStateOf(false) }
    var draftTitle by remember { mutableStateOf("") }
    var draftNote by remember { mutableStateOf("") }
    var draftDate by remember { mutableStateOf(LocalDate.now().plusDays(30)) }
    var showPicker by remember { mutableStateOf(false) }

    fun persist() = saveEvents(context, events)

    val sorted = events.sortedWith(
        compareBy<CountdownEvent> {
            val days = daysBetween(it)
            if (days >= 0) 0 else 1
        }.thenBy {
            val days = daysBetween(it)
            if (days >= 0) days else -days
        }
    )
    val next = events.filter { daysBetween(it) >= 0 }.minByOrNull { daysBetween(it) }
    val nextDays = next?.let { daysBetween(it) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        QfTopAppBarBack(
            onBack = { navController.popBackStack() },
            title = "倒数日",
            subtitle = "考试、生日、纪念日 · 本地保存",
            actions = {
                IconButton(onClick = {
                    draftTitle = ""
                    draftNote = ""
                    draftDate = LocalDate.now().plusDays(30)
                    showAdd = true
                }) { Icon(Icons.Default.Add, "添加倒数日") }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                if (next != null) {
                    NextCountdownCard(next, nextDays ?: 0L)
                } else {
                    NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("还没有将来的日子", fontWeight = FontWeight.SemiBold)
                            Text(
                                "点右上角 + 添加考试、生日或纪念日。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item {
                QfSectionHeader(
                    title = "全部日子",
                    subtitle = "共 ${events.size} 个 · 最近的排前面",
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            if (sorted.isEmpty()) {
                item {
                    QfEmptyPanel(
                        title = "还没有倒数日",
                        message = "添加一个日子，每天打开都能看到还剩多少天。",
                        icon = Icons.Default.Event,
                        actionLabel = "添加",
                        onAction = { showAdd = true }
                    )
                }
            } else {
                items(sorted, key = { it.id }) { event ->
                    CountdownRow(event, onDelete = {
                        val index = events.indexOfFirst { it.id == event.id }
                        if (index >= 0) events.removeAt(index)
                        persist()
                    })
                }
            }
            item {
                Text(
                    "日期按本机时区计算，跨年、闰年都按日历天数走。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("添加倒数日") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = draftTitle,
                        onValueChange = { draftTitle = it },
                        singleLine = true,
                        label = { Text("名称") },
                        placeholder = { Text("期末考试 / 生日") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draftNote,
                        onValueChange = { draftNote = it },
                        singleLine = true,
                        label = { Text("备注（可选）") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth().qfClickable { showPicker = true },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.CalendarMonth, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(draftDate.format(isoDate), fontWeight = FontWeight.Medium)
                            Spacer(Modifier.weight(1f))
                            Text("选择日期", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = draftTitle.isNotBlank(),
                    onClick = {
                        events.add(
                            CountdownEvent(
                                id = System.currentTimeMillis(),
                                title = draftTitle.trim(),
                                dateIso = draftDate.format(isoDate),
                                note = draftNote.trim()
                            )
                        )
                        persist()
                        showAdd = false
                    }
                ) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("取消") } }
        )
    }

    if (showPicker) {
        QfDatePickerDialog(
            initialDate = draftDate,
            onDateSelected = { draftDate = it },
            onDismissRequest = { showPicker = false },
        )
    }
}

@Composable
private fun NextCountdownCard(event: CountdownEvent, days: Long) {
    NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    "最近的日子",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(event.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(
                    parseDate(event.dateIso)?.format(DateTimeFormatter.ofPattern("yyyy'年'M'月'd'日'")) ?: event.dateIso,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (event.note.isNotBlank()) {
                    Text(event.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    if (days == 0L) "今天" else "$days",
                    fontSize = if (days == 0L) 28.sp else 40.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (days != 0L) {
                    Text("天后", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun CountdownRow(event: CountdownEvent, onDelete: () -> Unit) {
    val days = daysBetween(event)
    val date = parseDate(event.dateIso)
    val isPast = days < 0
    NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = if (isPast) 0.06f else 0.11f)
            ) {
                Column(
                    modifier = Modifier.width(52.dp).padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        date?.monthValue?.toString() ?: "--",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isPast) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "月",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(event.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    buildString {
                        append(date?.format(DateTimeFormatter.ofPattern("yyyy.M.d")) ?: event.dateIso)
                        if (event.note.isNotBlank()) append(" · ${event.note}")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(horizontal = 6.dp)) {
                Text(
                    when {
                        days == 0L -> "今天"
                        days > 0 -> "$days 天"
                        else -> "${-days} 天前"
                    },
                    fontWeight = FontWeight.Bold,
                    color = if (isPast) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                )
                Text(
                    when {
                        days == 0L -> "就是今天"
                        days > 0 -> "还有"
                        else -> "已过去"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Default.DeleteOutline, "删除", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun parseDate(iso: String): LocalDate? = runCatching { LocalDate.parse(iso, isoDate) }.getOrNull()

private fun daysBetween(event: CountdownEvent): Long {
    val date = parseDate(event.dateIso) ?: return Long.MAX_VALUE
    return ChronoUnit.DAYS.between(LocalDate.now(), date)
}

private fun loadEvents(context: Context): List<CountdownEvent> {
    val raw = context.getSharedPreferences(COUNTDOWN_PREFS, Context.MODE_PRIVATE)
        .getString(COUNTDOWN_KEY, null) ?: return emptyList()
    return runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { index ->
            val obj = array.optJSONObject(index) ?: return@mapNotNull null
            val title = obj.optString("title")
            val date = obj.optString("date")
            if (title.isBlank() || parseDate(date) == null) return@mapNotNull null
            CountdownEvent(
                id = obj.optLong("id", index.toLong()),
                title = title,
                dateIso = date,
                note = obj.optString("note")
            )
        }
    }.getOrDefault(emptyList())
}

private fun saveEvents(context: Context, events: List<CountdownEvent>) {
    val array = JSONArray()
    events.forEach { event ->
        array.put(
            JSONObject().apply {
                put("id", event.id)
                put("title", event.title)
                put("date", event.dateIso)
                put("note", event.note)
            }
        )
    }
    context.getSharedPreferences(COUNTDOWN_PREFS, Context.MODE_PRIVATE)
        .edit().putString(COUNTDOWN_KEY, array.toString()).apply()
}
