package com.toolbox.allinone.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.QfPopupDefaults

/**
 * R89 睡眠定时面板：未开启时选择时长、渐弱时长与结束前提醒并开始定时；
 * 进行中显示「HH:mm 停止播放」、总时长/渐弱/提醒摘要，可延长 N 分钟、重新定时或取消定时。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicSleepSheet(
    status: MusicSleepStatus,
    initialConfig: MusicSleepConfig,
    onStart: (MusicSleepConfig) -> Unit,
    onExtend: (Int) -> Unit,
    onRestart: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    var duration by remember(initialConfig) { mutableIntStateOf(initialConfig.durationMinutes) }
    var fade by remember(initialConfig) { mutableIntStateOf(initialConfig.fadeSeconds) }
    var warn by remember(initialConfig) { mutableIntStateOf(initialConfig.warnMinutes) }

    ModalBottomSheet(
        shape = QfPopupDefaults.sheetShape,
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
                MusicSleepText.TITLE,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))

            if (status.active) {
                ActiveSleepContent(
                    status = status,
                    onExtend = onExtend,
                    onRestart = onRestart,
                    onCancel = onCancel,
                )
            } else {
                Text(
                    MusicSleepText.FADE_DESC,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(20.dp))

                Text(
                    MusicSleepText.DURATION,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(8.dp))
                SleepChoiceGrid(
                    options = MusicSleep.DURATION_OPTIONS,
                    selected = duration,
                    columns = 3,
                    label = { MusicSleep.durationLabel(it) },
                    onSelect = { duration = it },
                )

                Spacer(Modifier.height(18.dp))
                Text(
                    MusicSleepText.FADE,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    MusicSleepText.FADE_DESC,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${MusicSleepText.FADE_LENGTH} · ${MusicSleep.fadeLabel(fade)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                SleepChoiceGrid(
                    options = MusicSleep.FADE_OPTIONS,
                    selected = fade,
                    columns = 3,
                    label = { MusicSleep.fadeLabel(it) },
                    onSelect = { fade = it },
                )

                Spacer(Modifier.height(18.dp))
                Text(
                    MusicSleepText.WARN,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(8.dp))
                SleepChoiceGrid(
                    options = MusicSleep.WARN_OPTIONS,
                    selected = warn,
                    columns = 2,
                    label = { MusicSleep.warnLabel(it) },
                    onSelect = { warn = it },
                )

                Spacer(Modifier.height(22.dp))
                TextButton(
                    onClick = { onStart(MusicSleepConfig(duration, fade, warn).sanitized()) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(MusicSleepText.START, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ActiveSleepContent(
    status: MusicSleepStatus,
    onExtend: (Int) -> Unit,
    onRestart: () -> Unit,
    onCancel: () -> Unit,
) {
    val endLabel = remember(status.endAtMs) {
        if (status.endAtMs > 0L) MusicSleep.endAtLabel(status.endAtMs) else "--:-- 停止播放"
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Text(
                endLabel,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "${MusicSleepText.DURATION} · ${MusicSleep.durationLabel(status.totalMinutes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "${MusicSleepText.FADE_LENGTH} · ${MusicSleep.fadeLabel(status.config.fadeSeconds)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "${MusicSleepText.WARN} · ${MusicSleep.warnLabelShort(status.config.warnMinutes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    Spacer(Modifier.height(18.dp))
    Text(
        MusicSleepText.DURATION,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Medium,
    )
    Spacer(Modifier.height(6.dp))
    SleepChoiceGrid(
        options = MusicSleep.EXTEND_OPTIONS,
        selected = -1,
        columns = 2,
        label = { MusicSleepText.extend(it) },
        onSelect = onExtend,
    )

    Spacer(Modifier.height(16.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(
            onClick = onRestart,
            modifier = Modifier.weight(1f),
        ) {
            Text(MusicSleepText.RESTART)
        }
        TextButton(
            onClick = onCancel,
            modifier = Modifier.weight(1f),
        ) {
            Text(MusicSleepText.CANCEL)
        }
    }
}

@Composable
private fun SleepChoiceGrid(
    options: List<Int>,
    selected: Int,
    columns: Int,
    label: (Int) -> String,
    onSelect: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        options.chunked(columns).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { value ->
                    val active = value == selected
                    TextButton(
                        onClick = { onSelect(value) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            label(value),
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            color = if (active) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                        )
                    }
                }
                repeat(columns - row.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}