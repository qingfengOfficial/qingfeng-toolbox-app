package com.toolbox.allinone.media

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.material3.MochiMaterialTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.QfDatePickerDialog
import com.toolbox.allinone.ui.theme.LocalThemeDark
import java.time.LocalDate
import java.time.LocalTime

/**
 * R95 收听提醒面板（歌单详情页入口）：
 * 日期（仅一次）、时间、重复（仅一次 / 每天 / 工作日 / 周末）、提前通知（准时 / 5 / 15 / 30 分钟），
 * 实时预览；保存后写入 qf_music_reminders 并交给 AlarmManager 调度；可取消已有提醒。
 */
@Composable
fun MusicReminderSheet(
    playlistId: String,
    playlistTitle: String,
    onDismiss: () -> Unit,
    onChanged: () -> Unit = {},
) {
    MochiMaterialTheme(useMochiControls = true) {
        MusicReminderSheetContent(playlistId, playlistTitle, onDismiss, onChanged)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MusicReminderSheetContent(
    playlistId: String,
    playlistTitle: String,
    onDismiss: () -> Unit,
    onChanged: () -> Unit = {},
) {
    val context = LocalContext.current
    val reminderId = remember(playlistId) { MusicReminderRules.idForPlaylist(playlistId) }
    val existing = remember(reminderId) { MusicReminderStore.get(context, reminderId) }
    var saved by remember(reminderId) { mutableStateOf(existing) }
    var date by remember(reminderId) {
        mutableStateOf(
            existing?.takeIf { it.dateEpochDay > 0L }?.let { LocalDate.ofEpochDay(it.dateEpochDay) }
                ?: LocalDate.now().plusDays(1)
        )
    }
    var time by remember(reminderId) {
        mutableStateOf(
            existing?.let { LocalTime.of(it.hour.coerceIn(0, 23), it.minute.coerceIn(0, 59)) }
                ?: LocalTime.of(8, 0)
        )
    }
    var repeat by remember(reminderId) { mutableStateOf(existing?.repeat ?: MusicReminderRepeat.ONCE) }
    var leadMinutes by remember(reminderId) { mutableStateOf(existing?.leadMinutes ?: 0) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var noticeIsError by remember { mutableStateOf(false) }

    val draft = MusicReminderRules.sanitize(
        MusicReminder(
            id = reminderId,
            playlistId = playlistId,
            title = playlistTitle.trim().ifBlank { "歌单" },
            hour = time.hour,
            minute = time.minute,
            repeat = repeat,
            dateEpochDay = date.toEpochDay(),
            leadMinutes = leadMinutes,
            enabled = true,
            createdAt = saved?.createdAt ?: System.currentTimeMillis(),
        )
    )
    val trigger = MusicReminderRules.nextTriggerMillis(
        draft,
        System.currentTimeMillis(),
        java.time.ZoneId.systemDefault(),
    )
    val past = trigger == null

    MusicThemeBottomSheet(
        onDismissRequest = onDismiss,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp),
        ) {
            Text(
                MusicReminderText.TITLE,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                draft.title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))

            if (repeat == MusicReminderRepeat.ONCE) {
                ReminderPickerRow(
                    label = MusicReminderText.DATE,
                    value = MusicReminderRules.dateLabel(date.toEpochDay()),
                    onClick = { showDatePicker = true },
                )
                Spacer(Modifier.height(8.dp))
            }
            ReminderPickerRow(
                label = MusicReminderText.TIME,
                value = MusicReminderRules.timeText(time.hour, time.minute),
                onClick = { showTimePicker = true },
            )

            Spacer(Modifier.height(16.dp))
            Text(
                MusicReminderText.REPEAT,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MusicReminderRules.repeatOptions().forEach { option ->
                    MochiChip(
                        label = MusicReminderRules.repeatLabel(option),
                        selected = option == repeat,
                        onClick = {
                            repeat = option
                            notice = null
                        },
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                MusicReminderText.LEAD,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MusicReminderRules.LEAD_PRESETS.forEach { option ->
                    MochiChip(
                        label = MusicReminderRules.leadLabel(option),
                        selected = option == leadMinutes,
                        onClick = {
                            leadMinutes = option
                            notice = null
                        },
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Surface(
                shape = musicSurfaceShape(),
                color = musicSheetCardColor(),
                border = musicSheetCardBorder(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Text(
                        if (past) MusicReminderText.PAST else MusicReminderRules.previewText(draft),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = if (past) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    )
                    if (repeat != MusicReminderRepeat.ONCE) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            MusicReminderRules.repeatingText(repeat),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            notice?.let { message ->
                Spacer(Modifier.height(10.dp))
                Text(
                    message,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (noticeIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = {
                        val stored = runCatching { MusicReminderStore.save(context, draft) }.getOrNull()
                        if (stored == null) {
                            notice = MusicReminderText.SAVE_FAILED
                            noticeIsError = true
                        } else if (!stored.enabled) {
                            notice = MusicReminderText.PAST
                            noticeIsError = true
                        } else {
                            saved = stored
                            notice = MusicReminderText.SAVED
                            noticeIsError = false
                            onChanged()
                        }
                    },
                    enabled = !past,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(MusicReminderText.SAVE)
                }
                Spacer(Modifier.width(10.dp))
                TextButton(onClick = onDismiss) {
                    Text(MusicReminderText.CLOSE)
                }
            }

            if (saved != null) {
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        MusicReminderStore.remove(context, reminderId)
                        saved = null
                        notice = MusicReminderText.CANCELLED
                        noticeIsError = false
                        onChanged()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(MusicReminderText.CANCEL, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (showDatePicker) {
        MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current)) {
            QfDatePickerDialog(
                initialDate = date,
                onDateSelected = {
                    date = it
                    notice = null
                },
                onDismissRequest = { showDatePicker = false },
                yearRange = LocalDate.now().year..(LocalDate.now().year + 5),
            )
        }
    }

    if (showTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = time.hour,
            initialMinute = time.minute,
            is24Hour = true,
        )
        MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current)) {
            TimePickerDialog(
                onDismissRequest = { showTimePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        time = LocalTime.of(pickerState.hour, pickerState.minute)
                        showTimePicker = false
                        notice = null
                    }) { Text("确定") }
                },
                dismissButton = {
                    TextButton(onClick = { showTimePicker = false }) { Text("取消") }
                },
                title = { Text(MusicReminderText.TIME) },
                shape = musicDialogShape(),
            ) {
                TimePicker(state = pickerState)
            }
        }
    }
}

@Composable
private fun ReminderPickerRow(
    label: String,
    value: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = musicSurfaceShape(),
        color = musicSheetCardColor(),
        border = musicSheetCardBorder(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    value,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
            }
            TextButton(onClick = onClick) {
                Text("更改")
            }
        }
    }
}

/** R95 收听提醒总览（音乐我的页入口）：列出全部有效提醒，可打开对应歌单或取消提醒。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicRemindersSheet(
    onDismiss: () -> Unit,
    onOpenPlaylist: (String) -> Unit = {},
) {
    val context = LocalContext.current
    var reminders by remember { mutableStateOf(MusicReminderStore.active(context)) }
    var notice by remember { mutableStateOf<String?>(null) }

    MusicThemeBottomSheet(
        onDismissRequest = onDismiss,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp),
        ) {
            Text(
                MusicReminderText.TITLE,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(12.dp))
            notice?.let { message ->
                Text(
                    message,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(8.dp))
            }
            if (reminders.isEmpty()) {
                Text(
                    MusicReminderText.LIST_EMPTY,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                reminders.forEach { reminder ->
                    Surface(
                        shape = musicSurfaceShape(),
                        color = musicSheetCardColor(),
                        border = musicSheetCardBorder(),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    ) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Text(
                                reminder.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                MusicReminderRules.nextText(reminder),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (reminder.repeat != MusicReminderRepeat.ONCE) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    MusicReminderRules.repeatingText(reminder.repeat),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (reminder.playlistId.isNotBlank()) {
                                    TextButton(onClick = {
                                        onDismiss()
                                        onOpenPlaylist(reminder.playlistId)
                                    }) {
                                        Text(MusicReminderText.OPEN_PLAYLIST)
                                    }
                                }
                                TextButton(onClick = {
                                    MusicReminderStore.remove(context, reminder.id)
                                    reminders = MusicReminderStore.active(context)
                                    notice = MusicReminderText.CANCELLED
                                }) {
                                    Text(
                                        MusicReminderText.CANCEL,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.End),
            ) {
                Text(MusicReminderText.CLOSE)
            }
        }
    }
}
