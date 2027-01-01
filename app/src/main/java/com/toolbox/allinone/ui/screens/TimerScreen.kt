package com.toolbox.allinone.ui.screens

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ButtonDefaults
import com.toolbox.allinone.ui.theme.QfHorizontalDivider as HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.toolbox.allinone.feel.QfInputErrorShakeBox
import com.toolbox.allinone.feel.rememberQfInputErrorShakeState
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.roundToInt
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField




private const val TIMER_PREFS = "toolbox_timer"
private const val KEY_LAST_DURATION = "last_duration_seconds"
private const val MAX_COUNTDOWN_SECONDS = 99 * 3600 + 59 * 60 + 59

private data class LapEntry(val totalMs: Long, val splitMs: Long)

private val COUNTDOWN_PRESETS = listOf(
    60 to "1 分钟",
    180 to "3 分钟",
    300 to "5 分钟",
    600 to "10 分钟",
    900 to "15 分钟",
    1500 to "25 分钟",
    1800 to "30 分钟",
    2700 to "45 分钟",
    3600 to "1 小时",
)

@Composable
fun TimerScreen(navController: NavController) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        QfTopAppBarBack(
            onBack = { navController.popBackStack() },
            title = "计时器",
            subtitle = "秒表 · 倒计时 · 单调时钟计时"
        )
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = androidx.compose.ui.graphics.Color.Transparent
        ) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("秒表") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("倒计时") })
        }
        AnimatedContent(
            targetState = selectedTab,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                if (targetState > initialState) {
                    (slideInHorizontally { it / 8 } + fadeIn(tween(180))) togetherWith
                        (slideOutHorizontally { -it / 8 } + fadeOut(tween(120)))
                } else {
                    (slideInHorizontally { -it / 8 } + fadeIn(tween(180))) togetherWith
                        (slideOutHorizontally { it / 8 } + fadeOut(tween(120)))
                }
            },
            label = "timerTabTransition"
        ) { tab ->
            if (tab == 0) TimerStopwatchTab() else TimerCountdownTab()
        }
    }
}

@Composable
private fun TimerStopwatchTab() {
    var elapsed by remember { mutableLongStateOf(0L) }
    var running by remember { mutableStateOf(false) }
    var anchorAt by remember { mutableLongStateOf(0L) }
    var laps by remember { mutableStateOf(listOf<LapEntry>()) }
    val haptic = LocalHapticFeedback.current

    fun currentElapsed(): Long = if (running) {
        (SystemClock.elapsedRealtime() - anchorAt).coerceAtLeast(0L)
    } else {
        elapsed
    }

    LaunchedEffect(running) {
        if (running) {
            while (isActive) {
                elapsed = (SystemClock.elapsedRealtime() - anchorAt).coerceAtLeast(0L)
                delay(33)
            }
        }
    }

    fun recordLap() {
        val now = currentElapsed()
        val previousTotal = laps.firstOrNull()?.totalMs ?: 0L
        if (now <= previousTotal) return
        val split = (now - previousTotal).coerceAtLeast(0L)
        laps = listOf(LapEntry(now, split)) + laps
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun reset() {
        running = false
        elapsed = 0L
        anchorAt = 0L
        laps = emptyList()
    }

    val bestSplit = if (laps.size >= 2) laps.minOfOrNull { it.splitMs } else null
    val worstSplit = if (laps.size >= 2) laps.maxOfOrNull { it.splitMs } else null
    val hasSpread = bestSplit != null && worstSplit != null && bestSplit != worstSplit
    val stateLabel = when {
        running -> "计时中"
        elapsed > 0L -> "已暂停"
        else -> "准备开始"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        MochiListCard(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    stateLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (running) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    formatStopwatch(elapsed),
                    fontSize = 46.sp,
                    lineHeight = 52.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center,
                    color = if (running) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    if (laps.isEmpty()) "点「计次」记录单圈用时与差值" else "共 ${laps.size} 圈 · 已自动标记最快与最慢圈",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (running) {
                Button(
                    onClick = { recordLap() },
                    modifier = Modifier.weight(1f).height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                ) {
                    Icon(Icons.Default.Flag, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("计次")
                }
                Button(
                    onClick = {
                        elapsed = currentElapsed()
                        running = false
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    modifier = Modifier.weight(1f).height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Default.Pause, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("暂停")
                }
            } else {
                Button(
                    onClick = {
                        anchorAt = SystemClock.elapsedRealtime() - elapsed
                        running = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                    modifier = Modifier.weight(1f).height(52.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (elapsed > 0L) "继续" else "开始")
                }
                OutlinedButton(
                    onClick = { recordLap() },
                    enabled = elapsed > 0L,
                    modifier = Modifier.weight(1f).height(52.dp)
                ) {
                    Icon(Icons.Default.Flag, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("计次")
                }
            }
        }

        if (elapsed > 0L || laps.isNotEmpty()) {
            TextButton(onClick = { reset() }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("重置秒表")
            }
        }

        AnimatedVisibility(visible = laps.isNotEmpty()) {
            MochiListCard(
                Modifier.fillMaxWidth().animateContentSize()
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "计次记录 · ${laps.size}",
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { laps = emptyList() }) { Text("清空") }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("圈次", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.8f))
                        Text("本圈", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.2f), textAlign = TextAlign.Center)
                        Text("总计", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.2f), textAlign = TextAlign.End)
                    }
                    HorizontalDivider()
                    laps.forEachIndexed { index, lap ->
                        val isBest = hasSpread && lap.splitMs == bestSplit
                        val isWorst = hasSpread && lap.splitMs == worstSplit
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(0.8f)) {
                                Text("第 ${laps.size - index} 圈", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                if (isBest) {
                                    Text("最快", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                } else if (isWorst) {
                                    Text("最慢", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                                }
                            }
                            Text(
                                formatStopwatch(lap.splitMs),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = if (isBest) MaterialTheme.colorScheme.primary else if (isWorst) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1.2f)
                            )
                            Text(
                                formatStopwatch(lap.totalMs),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1.2f)
                            )
                        }
                    }
                }
            }
        }

        Text(
            "秒表使用系统单调时钟计算，切到后台再回来不会累计漂移；暂停后可继续或重置。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
    }
}

@Composable
private fun TimerCountdownTab() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(TIMER_PREFS, Context.MODE_PRIVATE) }
    val haptic = LocalHapticFeedback.current
    val initialSeconds = remember {
        prefs.getInt(KEY_LAST_DURATION, 300).coerceIn(1, MAX_COUNTDOWN_SECONDS)
    }
    var totalSeconds by remember { mutableIntStateOf(initialSeconds) }
    var remainingMs by remember { mutableLongStateOf(initialSeconds * 1000L) }
    var running by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var deadlineAt by remember { mutableLongStateOf(0L) }
    var inputH by remember { mutableStateOf((initialSeconds / 3600).toString()) }
    var inputM by remember { mutableStateOf(((initialSeconds % 3600) / 60).toString()) }
    var inputS by remember { mutableStateOf((initialSeconds % 60).toString()) }
    var inputError by remember { mutableStateOf<String?>(null) }
    val inputShake = rememberQfInputErrorShakeState()

    fun applyDuration(seconds: Int) {
        val safe = seconds.coerceIn(1, MAX_COUNTDOWN_SECONDS)
        totalSeconds = safe
        remainingMs = safe * 1000L
        running = false
        finished = false
        deadlineAt = 0L
        inputH = (safe / 3600).toString()
        inputM = ((safe % 3600) / 60).toString()
        inputS = (safe % 60).toString()
        inputError = null
        prefs.edit().putInt(KEY_LAST_DURATION, safe).apply()
    }

    fun pause() {
        if (deadlineAt > 0L) {
            remainingMs = (deadlineAt - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        }
        running = false
    }

    fun reset() {
        running = false
        finished = false
        deadlineAt = 0L
        remainingMs = totalSeconds * 1000L
    }

    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        val endAt = SystemClock.elapsedRealtime() + remainingMs
        deadlineAt = endAt
        while (isActive && remainingMs > 0L) {
            remainingMs = (endAt - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            if (remainingMs <= 0L) {
                running = false
                finished = true
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                runCatching {
                    val tone = ToneGenerator(AudioManager.STREAM_ALARM, 85)
                    val handler = Handler(Looper.getMainLooper())
                    tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 850)
                    handler.postDelayed({
                        runCatching { tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 650) }
                    }, 650L)
                    handler.postDelayed({
                        runCatching { tone.release() }
                    }, 1800L)
                }
                break
            }
            delay(40)
        }
    }

    val totalMs = totalSeconds * 1000L
    val rawProgress = if (totalMs <= 0L) 0f else (1f - remainingMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(140, easing = LinearEasing),
        label = "countdownRing"
    )
    val progressColor = when {
        finished -> MaterialTheme.colorScheme.error
        running -> MaterialTheme.colorScheme.primary
        remainingMs < totalMs -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.outline
    }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val statusLabel = when {
        finished -> "倒计时完成"
        running -> "剩余"
        remainingMs < totalMs -> "已暂停"
        else -> "准备开始"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        MochiListCard(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(Modifier.size(236.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val stroke = 12.dp.toPx()
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                        if (animatedProgress > 0.001f) {
                            drawArc(
                                color = progressColor,
                                startAngle = -90f,
                                sweepAngle = 360f * animatedProgress,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (finished) {
                            Icon(Icons.Default.Alarm, null, modifier = Modifier.size(38.dp), tint = MaterialTheme.colorScheme.error)
                            Text("时间到", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                            Text(formatDuration(totalSeconds), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Text(
                                formatCountdown(remainingMs),
                                fontSize = if (totalSeconds >= 3600) 42.sp else 52.sp,
                                lineHeight = 58.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = if (running) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(statusLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "${(animatedProgress * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = progressColor
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (running) {
                Button(
                    onClick = {
                        pause()
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    modifier = Modifier.weight(1f).height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Default.Pause, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("暂停")
                }
            } else {
                Button(
                    onClick = {
                        if (finished || remainingMs <= 0L) {
                            remainingMs = totalSeconds * 1000L
                            finished = false
                        }
                        deadlineAt = SystemClock.elapsedRealtime() + remainingMs
                        running = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                    modifier = Modifier.weight(1f).height(52.dp)
                ) {
                    Icon(if (finished || remainingMs <= 0L) Icons.Default.Refresh else Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        when {
                            finished || remainingMs <= 0L -> "重新开始"
                            remainingMs < totalMs -> "继续"
                            else -> "开始"
                        }
                    )
                }
                OutlinedButton(
                    onClick = { reset() },
                    enabled = remainingMs < totalMs || finished,
                    modifier = Modifier.height(52.dp)
                ) {
                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("重置")
                }
            }
        }

        Text(
            "快捷时长",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            COUNTDOWN_PRESETS.forEach { (seconds, label) ->
                MochiChip(
                    label = label,
                    selected = totalSeconds == seconds && remainingMs == totalMs && !finished,
                    onClick = { applyDuration(seconds) },
                    enabled = !running,
                )
            }
        }

        MochiListCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("自定义时长", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text(
                        if (running) "暂停后可修改" else "最多 99 小时",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                QfInputErrorShakeBox(
                    shakeKey = inputShake.key,
                    active = inputError != null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DurationField(inputH, { inputH = it.filter(Char::isDigit).take(2); inputError = null }, "时", !running, Modifier.weight(1f))
                        Text(":", fontWeight = FontWeight.Bold)
                        DurationField(inputM, { inputM = it.filter(Char::isDigit).take(2); inputError = null }, "分", !running, Modifier.weight(1f))
                        Text(":", fontWeight = FontWeight.Bold)
                        DurationField(inputS, { inputS = it.filter(Char::isDigit).take(2); inputError = null }, "秒", !running, Modifier.weight(1f))
                    }
                }
                Button(
                    onClick = {
                        val h = inputH.toIntOrNull() ?: 0
                        val m = inputM.toIntOrNull() ?: 0
                        val s = inputS.toIntOrNull() ?: 0
                        val nextError = when {
                            m !in 0..59 || s !in 0..59 -> "分和秒需在 0–59 之间"
                            h * 3600 + m * 60 + s <= 0 -> "时长需要大于 0 秒"
                            else -> null
                        }
                        if (nextError != null) {
                            inputError = nextError
                            inputShake.shake()
                        } else {
                            applyDuration(h * 3600 + m * 60 + s)
                        }
                    },
                    enabled = !running,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("应用时长")
                }
                inputError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        Text(
            "倒计时使用系统单调时钟，结束时响铃并震动；上次使用的时长会自动记住。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
    }
}

@Composable
private fun DurationField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    MochiTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        placeholder = label,
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(12.dp),
    )
}

private fun formatStopwatch(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L)) / 1000L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    val millis = (ms.coerceAtLeast(0L)) % 1000L
    return String.format(Locale.ROOT, "%02d:%02d:%02d.%03d", h % 100L, m, s, millis)
}

private fun formatCountdown(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val totalSec = (safeMs + 999L) / 1000L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", m, s)
    }
}

private fun formatDuration(totalSeconds: Int): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) {
        String.format(Locale.ROOT, "%d 小时 %02d 分 %02d 秒", h, m, s)
    } else if (m > 0) {
        String.format(Locale.ROOT, "%d 分 %02d 秒", m, s)
    } else {
        String.format(Locale.ROOT, "%d 秒", s)
    }
}