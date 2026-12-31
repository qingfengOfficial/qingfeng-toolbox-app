package com.toolbox.allinone.life

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

private fun formatStopwatch(ms: Long): String {
    val totalCentis = ms / 10
    val centis = totalCentis % 100
    val totalSec = totalCentis / 100
    val sec = totalSec % 60
    val min = (totalSec / 60) % 60
    val hour = totalSec / 3600
    return "%02d:%02d:%02d.%02d".format(hour, min, sec, centis)
}

@Composable
fun StopwatchScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { lifePrefs(context) }
    var elapsed by remember { mutableLongStateOf(prefs.getLong("stopwatch_elapsed", 0L)) }
    var running by remember { mutableStateOf(false) }
    var baseBeforeStart by remember { mutableLongStateOf(elapsed) }
    val laps = remember { mutableStateListOf<Long>() }
    if (laps.isEmpty()) {
        val arr = lifeGetArray(prefs, "stopwatch_laps")
        for (i in 0 until arr.length()) laps.add(arr.optLong(i))
    }
    val savedHistory = remember { mutableStateListOf<JSONObject>() }
    if (savedHistory.isEmpty()) {
        val arr = lifeGetArray(prefs, "stopwatch_history")
        for (i in 0 until arr.length()) runCatching { savedHistory.add(arr.getJSONObject(i)) }
    }

    fun saveLaps() {
        val arr = JSONArray(); laps.forEach { arr.put(it) }
        lifePutArray(prefs, "stopwatch_laps", arr)
    }
    fun pause() {
        if (running) {
            running = false
            prefs.edit().putLong("stopwatch_elapsed", elapsed).apply()
        }
    }

    LaunchedEffect(running) {
        if (running) {
            val start = SystemClock.elapsedRealtime()
            while (true) {
                withFrameNanos {
                    elapsed = baseBeforeStart + (SystemClock.elapsedRealtime() - start)
                }
            }
        }
    }

    LifePage("秒表", "高精度计时、分段计次与历史保存", onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LifeCard {
                    Text(formatStopwatch(elapsed), fontSize = 44.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.fillMaxWidth())
                }
            }
            item {
                LifeCard {
                    LifeRow {
                        Button(onClick = {
                            if (running) pause() else {
                                baseBeforeStart = elapsed
                                running = true
                            }
                        }, modifier = Modifier.weight(1f)) { Text(if (running) "暂停" else if (elapsed > 0) "继续" else "开始") }
                        OutlinedButton(onClick = {
                            if (running) {
                                laps.add(elapsed)
                                saveLaps()
                            }
                        }, enabled = running, modifier = Modifier.weight(1f)) { Text("计次") }
                    }
                    LifeRow {
                        OutlinedButton(onClick = {
                            pause()
                            elapsed = 0L; baseBeforeStart = 0L; laps.clear()
                            prefs.edit().putLong("stopwatch_elapsed", 0L).apply()
                            saveLaps()
                        }, modifier = Modifier.weight(1f)) { Text("复位") }
                        Button(onClick = {
                            pause()
                            if (elapsed > 0L) {
                                val item = JSONObject().put("ms", elapsed).put("laps", laps.size)
                                savedHistory.add(0, item)
                                while (savedHistory.size > 15) savedHistory.removeAt(savedHistory.lastIndex)
                                val arr = JSONArray(); savedHistory.forEach { arr.put(it) }
                                lifePutArray(prefs, "stopwatch_history", arr)
                                elapsed = 0L; baseBeforeStart = 0L; laps.clear()
                                prefs.edit().putLong("stopwatch_elapsed", 0L).apply()
                                saveLaps()
                            }
                        }, modifier = Modifier.weight(1f)) { Text("保存并复位") }
                    }
                }
            }
            if (laps.isNotEmpty()) {
                item { Text("本次计次", fontWeight = FontWeight.SemiBold) }
                items(laps.size) { index ->
                    val lap = laps[index]
                    val prev = if (index == 0) 0L else laps[index - 1]
                    LifeCard {
                        LifeRow {
                            Text("第 ${laps.size - index} 次", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            Text("分段 ${formatStopwatch(lap - prev)}", fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                            Text(formatStopwatch(lap), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            if (savedHistory.isNotEmpty()) {
                item { Text("历史记录（最多 15 条）", fontWeight = FontWeight.SemiBold) }
                items(savedHistory.size) { index ->
                    val item = savedHistory[index]
                    LifeCard {
                        LifeRow {
                            Text("总时长 ${formatStopwatch(item.optLong("ms"))}", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                            Text("${item.optInt("laps")} 次计次", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TextButton(onClick = {
                                savedHistory.removeAt(index)
                                val arr = JSONArray(); savedHistory.forEach { arr.put(it) }
                                lifePutArray(prefs, "stopwatch_history", arr)
                            }) { Text("删除") }
                        }
                    }
                }
            }
        }
    }
}