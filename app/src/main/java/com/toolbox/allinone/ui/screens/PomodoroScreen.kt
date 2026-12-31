@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.toolbox.allinone.ui.screens

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import kotlinx.coroutines.delay
import java.time.LocalDate
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.basic.MochiChip



private const val POMODORO_PREFS = "toolbox_pomodoro"
private const val POMODORO_DATE = "date"
private const val POMODORO_COUNT = "count"

private data class PomodoroMode(val label: String, val minutes: Int, val hint: String)

private val pomodoroModes = listOf(
    PomodoroMode("专注", 25, "25 分钟全神贯注"),
    PomodoroMode("短休", 5, "5 分钟起身活动"),
    PomodoroMode("长休", 15, "每 4 个番茄长休一次")
)

@Composable
fun PomodoroScreen(navController: NavController) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val motionEnabled = LocalMotionEnabled.current
    val tone = remember { runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80) }.getOrNull() }
    DisposableEffect(tone) {
        onDispose { runCatching { tone?.release() } }
    }
    var modeIndex by remember { mutableIntStateOf(0) }
    var remaining by remember { mutableIntStateOf(pomodoroModes[0].minutes * 60) }
    var running by remember { mutableStateOf(false) }
    var endAt by remember { mutableLongStateOf(0L) }
    var todayCount by remember { mutableIntStateOf(loadTodayCount(context)) }
    val mode = pomodoroModes[modeIndex]
    val total = mode.minutes * 60

    fun persistCount(count: Int) {
        context.getSharedPreferences(POMODORO_PREFS, Context.MODE_PRIVATE).edit()
            .putString(POMODORO_DATE, LocalDate.now().toString())
            .putInt(POMODORO_COUNT, count)
            .apply()
    }

    fun switchMode(index: Int) {
        running = false
        modeIndex = index
        remaining = pomodoroModes[index].minutes * 60
    }

    fun startOrPause() {
        if (running) {
            val left = ((endAt - SystemClock.elapsedRealtime()) / 1000L).coerceAtLeast(0L).toInt()
            remaining = if (left > 0) left else remaining
            running = false
        } else {
            if (remaining <= 0) remaining = total
            endAt = SystemClock.elapsedRealtime() + remaining * 1000L
            running = true
        }
    }

    LaunchedEffect(running, endAt) {
        if (!running) return@LaunchedEffect
        while (running) {
            val left = ((endAt - SystemClock.elapsedRealtime()) / 1000L).coerceAtLeast(0L).toInt()
            remaining = left
            if (left <= 0) {
                running = false
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                runCatching { tone?.startTone(ToneGenerator.TONE_PROP_BEEP2, 300) }
                if (modeIndex == 0) {
                    todayCount += 1
                    persistCount(todayCount)
                    // 每完成 4 个番茄进入长休，其余进入短休，和页面提示保持一致。
                    switchMode(if (todayCount % 4 == 0) 2 else 1)
                } else {
                    switchMode(0)
                }
                break
            }
            delay(200)
        }
    }

    val progress = if (total <= 0) 0f else (1f - remaining.toFloat() / total).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = if (motionEnabled) tween(220) else tween(0),
        label = "pomodoroRingProgress"
    )

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        QfTopAppBarBack(
            onBack = { navController.popBackStack() },
            title = "番茄钟",
            subtitle = "25 分钟专注 · 5 分钟休息",
            actions = {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.LocalFireDepartment, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        Spacer(Modifier.width(3.dp))
                        Text("今日 $todayCount", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pomodoroModes.forEachIndexed { index, item ->
                        MochiChip(
                            label = "${item.label} ${item.minutes}",
                            selected = modeIndex == index,
                            onClick = { switchMode(index) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            item {
                MochiListCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 22.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val track = MaterialTheme.colorScheme.surfaceVariant
                            val accent = if (modeIndex == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                            Canvas(Modifier.size(232.dp)) {
                                val stroke = 12.dp.toPx()
                                val inset = stroke / 2
                                drawArc(
                                    color = track,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = Size(size.width - stroke, size.height - stroke),
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = accent,
                                    startAngle = -90f,
                                    sweepAngle = 360f * animatedProgress,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = Size(size.width - stroke, size.height - stroke),
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    formatClock(remaining),
                                    fontSize = 44.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    if (running) "${mode.label}中" else mode.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (modeIndex == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                        Text(mode.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(onClick = {
                                running = false
                                remaining = total
                            }) {
                                Icon(Icons.Default.Refresh, null, Modifier.size(17.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("重置")
                            }
                            Button(onClick = { startOrPause() }, modifier = Modifier.weight(1f)) {
                                Icon(if (running) Icons.Default.Pause else Icons.Default.PlayArrow, null, Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (running) "暂停" else "开始专注")
                            }
                            OutlinedButton(onClick = { switchMode(if (modeIndex == 0) 1 else 0) }) {
                                Icon(Icons.Default.SkipNext, null, Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            item {
                MochiListCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("今日进度", fontWeight = FontWeight.SemiBold)
                            Text(
                                "已完成 $todayCount 个番茄 · 约 ${todayCount * 25} 分钟",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            "${(todayCount % 4)}/4",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            item {
                QfSectionHeader("用法", "一个番茄 = 25 分钟专注 + 5 分钟休息")
            }
            item {
                MochiListCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("1. 选「专注 25」，点开始，中途只做一件事。", style = MaterialTheme.typography.bodySmall)
                        Text("2. 计时结束自动切到短休，起身喝水、看远处。", style = MaterialTheme.typography.bodySmall)
                        Text("3. 每完成 4 个番茄，换一次「长休 15」。", style = MaterialTheme.typography.bodySmall)
                        Text(
                            "离开本页会停止计时，适合在应用内专注；后台计时需要前台服务，后续再加。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private fun formatClock(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return "%02d:%02d".format(safe / 60, safe % 60)
}

private fun loadTodayCount(context: Context): Int {
    val prefs = context.getSharedPreferences(POMODORO_PREFS, Context.MODE_PRIVATE)
    val savedDate = prefs.getString(POMODORO_DATE, null)
    return if (savedDate == LocalDate.now().toString()) prefs.getInt(POMODORO_COUNT, 0) else 0
}
