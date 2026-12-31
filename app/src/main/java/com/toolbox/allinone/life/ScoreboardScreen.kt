package com.toolbox.allinone.life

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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import ui.feice.mochi.basic.MochiTextField


@Composable
fun ScoreboardScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { lifePrefs(context) }
    val saved = remember { lifeGetJson(prefs, "scoreboard_state") }
    var nameA by remember { mutableStateOf(saved?.optString("nameA", "红队") ?: "红队") }
    var nameB by remember { mutableStateOf(saved?.optString("nameB", "蓝队") ?: "蓝队") }
    var scoreA by remember { mutableIntStateOf(saved?.optInt("scoreA", 0) ?: 0) }
    var scoreB by remember { mutableIntStateOf(saved?.optInt("scoreB", 0) ?: 0) }
    var step by remember { mutableIntStateOf(saved?.optInt("step", 1) ?: 1) }
    var running by remember { mutableStateOf(false) }
    var elapsedMs by remember { mutableLongStateOf(saved?.optLong("elapsedMs", 0L) ?: 0L) }
    val history = remember { mutableStateListOf<JSONObject>() }
    if (history.isEmpty()) {
        val arr = lifeGetArray(prefs, "scoreboard_history")
        for (i in 0 until arr.length()) runCatching { history.add(arr.getJSONObject(i)) }
    }

    fun persist() {
        lifePutJson(prefs, "scoreboard_state", JSONObject()
            .put("nameA", nameA).put("nameB", nameB)
            .put("scoreA", scoreA).put("scoreB", scoreB)
            .put("step", step).put("elapsedMs", elapsedMs))
    }
    fun pushHistory() {
        val item = JSONObject()
            .put("nameA", nameA).put("nameB", nameB)
            .put("scoreA", scoreA).put("scoreB", scoreB)
            .put("elapsedMs", elapsedMs)
            .put("time", LocalDateTime.now().format(DateTimeFormatter.ofPattern("MM-dd HH:mm")))
        history.add(0, item)
        while (history.size > 20) history.removeAt(history.lastIndex)
        val arr = JSONArray(); history.forEach { arr.put(it) }
        lifePutArray(prefs, "scoreboard_history", arr)
    }

    LaunchedEffect(running) {
        if (running) {
            var last = 0L
            while (running) {
                withFrameNanos { now ->
                    if (last != 0L) elapsedMs += (now - last) / 1_000_000L
                    last = now
                }
                if (elapsedMs % 1000L < 20L) persist()
            }
        }
    }

    LifePage("计分板", "双队计分、计时与对局记录", onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LifeCard {
                    LifeRow {
                        MochiTextField(
                            value = nameA,
                            onValueChange = { nameA = it; persist() },
                            modifier = Modifier.weight(1f),
                            placeholder = "A 队 / 选手",
                            singleLine = true,
                        )
                        MochiTextField(
                            value = nameB,
                            onValueChange = { nameB = it; persist() },
                            modifier = Modifier.weight(1f),
                            placeholder = "B 队 / 选手",
                            singleLine = true,
                        )
                    }
                    LifeRow {
                        androidx.compose.foundation.layout.Column(Modifier.weight(1f), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                            Text(nameA.ifBlank { "A 队" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("$scoreA", fontSize = 64.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                            LifeRow {
                                OutlinedButton(onClick = { scoreA -= step; persist() }, modifier = Modifier.weight(1f)) { Text("-$step") }
                                Button(onClick = { scoreA += step; persist() }, modifier = Modifier.weight(1f)) { Text("+$step") }
                            }
                        }
                        androidx.compose.foundation.layout.Column(Modifier.weight(1f), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                            Text(nameB.ifBlank { "B 队" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("$scoreB", fontSize = 64.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.tertiary)
                            LifeRow {
                                OutlinedButton(onClick = { scoreB -= step; persist() }, modifier = Modifier.weight(1f)) { Text("-$step") }
                                Button(onClick = { scoreB += step; persist() }, modifier = Modifier.weight(1f)) { Text("+$step") }
                            }
                        }
                    }
                    LifeRow {
                        Text("每次增减", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        listOf(1, 2, 3, 5, 10).forEach { n ->
                            LifeChip("+$n", selected = step == n, onClick = { step = n; persist() })
                        }
                    }
                }
            }
            item {
                LifeCard {
                    LifeRow {
                        val totalSec = elapsedMs / 1000L
                        Text("用时 ${"%02d:%02d".format(totalSec / 60, totalSec % 60)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = {
                            running = !running
                            if (!running) persist()
                        }) { Text(if (running) "暂停" else "开始计时") }
                        OutlinedButton(onClick = { running = false; elapsedMs = 0L; persist() }) { Text("归零计时") }
                    }
                    LifeRow {
                        Button(onClick = {
                            pushHistory()
                            scoreA = 0; scoreB = 0; elapsedMs = 0L; running = false; persist()
                        }, modifier = Modifier.weight(1f)) { Text("记录本局并清零") }
                        OutlinedButton(onClick = {
                            scoreA = 0; scoreB = 0; elapsedMs = 0L; running = false; persist()
                        }, modifier = Modifier.weight(1f)) { Text("仅清零") }
                    }
                }
            }
            item { Text("对局记录（最多 20 条）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold) }
            if (history.isEmpty()) item { Text("还没有记录，点击“记录本局并清零”保存当前比分。", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(history.size) { index ->
                val h = history[index]
                LifeCard {
                    LifeRow {
                        Text("${h.optString("nameA", "A")} ${h.optInt("scoreA")} : ${h.optInt("scoreB")} ${h.optString("nameB", "B")}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(h.optString("time"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    LifeRow {
                        Text("用时 ${h.optLong("elapsedMs") / 1000L} 秒", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            history.removeAt(index)
                            val arr = JSONArray(); history.forEach { arr.put(it) }
                            lifePutArray(prefs, "scoreboard_history", arr)
                        }) { Text("删除") }
                    }
                }
            }
        }
    }
}