package com.toolbox.allinone.life

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import java.time.LocalDate
import org.json.JSONObject

@Composable
fun WoodfishScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { lifePrefs(context) }
    val todayKey = LocalDate.now().toString()
    var total by remember { mutableIntStateOf(prefs.getInt("woodfish_total", 0)) }
    var goal by remember { mutableIntStateOf(prefs.getInt("woodfish_goal", 108)) }
    var today by remember { mutableIntStateOf(prefs.getInt("woodfish_today_$todayKey", 0)) }
    var soundOn by remember { mutableStateOf(prefs.getBoolean("woodfish_sound", true)) }
    val haptic = LocalHapticFeedback.current
    val tone = remember { runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 75) }.getOrNull() }
    DisposableEffect(Unit) { onDispose { runCatching { tone?.release() } } }

    fun knock() {
        total += 1
        today += 1
        prefs.edit().putInt("woodfish_total", total).putInt("woodfish_today_$todayKey", today).apply()
        val history = lifeGetJson(prefs, "woodfish_days") ?: JSONObject()
        history.put(todayKey, today)
        lifePutJson(prefs, "woodfish_days", history)
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (soundOn) runCatching { tone?.startTone(ToneGenerator.TONE_PROP_BEEP2, 35) }
    }

    val history = lifeGetJson(prefs, "woodfish_days") ?: JSONObject()
    val week = (0L..6L).map { offset ->
        val key = LocalDate.now().minusDays(offset).toString()
        key to history.optInt(key, 0)
    }.reversed()
    val maxDay = maxOf(1, week.maxOfOrNull { it.second } ?: 1)

    LifePage("电子木鱼", "敲击计数、每日目标与统计", onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LifeCard {
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("今日功德", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$today", fontSize = 56.sp, fontWeight = FontWeight.Bold)
                        Text("总敲击 $total · 每日目标 $goal", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                        .clickable { knock() },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("功 德", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text("+1", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            item {
                LifeCard {
                    LifeRow {
                        OutlinedButton(onClick = { if (goal > 1) { goal -= 1; prefs.edit().putInt("woodfish_goal", goal).apply() } }, modifier = Modifier.weight(1f)) { Text("目标 -1") }
                        OutlinedButton(onClick = { goal += 1; prefs.edit().putInt("woodfish_goal", goal).apply() }, modifier = Modifier.weight(1f)) { Text("目标 +1") }
                        Button(onClick = { soundOn = !soundOn; prefs.edit().putBoolean("woodfish_sound", soundOn).apply() }, modifier = Modifier.weight(1f)) { Text(if (soundOn) "音效开" else "音效关") }
                    }
                    Text("进度 ${(today * 100 / maxOf(1, goal)).coerceAtMost(100)}% · 全部记录仅保存在本机", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                LifeCard {
                    Text("最近 7 天", fontWeight = FontWeight.SemiBold)
                    week.forEach { (day, count) ->
                        LifeRow {
                            Text(day.takeLast(5), style = MaterialTheme.typography.labelSmall)
                            Box(modifier = Modifier.weight(1f).height(8.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp)).background(Color.Transparent)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(count.toFloat() / maxDay)
                                        .height(8.dp)
                                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                                )
                            }
                            Text("$count", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}