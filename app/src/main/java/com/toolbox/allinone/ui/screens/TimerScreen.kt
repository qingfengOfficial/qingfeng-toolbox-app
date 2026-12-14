package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.theme.QfTopAppBar

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerScreen(navController: NavController) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("计时器") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("秒表") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("倒计时") })
            }
            when (selectedTab) {
                0 -> TimerStopwatchTab()
                1 -> CountdownTab()
            }
        }
    }
}

@Composable
private fun TimerStopwatchTab() {
    var elapsed by remember { mutableLongStateOf(0L) }
    var running by remember { mutableStateOf(false) }
    var laps by remember { mutableStateOf(listOf<Long>()) }

    LaunchedEffect(running) {
        if (running) {
            val start = System.currentTimeMillis() - elapsed
            while (running) {
                elapsed = System.currentTimeMillis() - start
                delay(10)
            }
        }
    }

    fun formatTime(ms: Long): String {
        val s = ms / 1000
        val m = s / 60
        val h = m / 60
        return "%02d:%02d:%02d.%03d".format(h % 60, m % 60, s % 60, ms % 1000)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(32.dp))
        Text(formatTime(elapsed), fontSize = 48.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)

        Spacer(Modifier.height(32.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (running) {
                Button(onClick = {
                    laps = listOf(elapsed) + laps
                }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)) {
                    Text("计次")
                }
                Button(onClick = { running = false }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                    Text("停止")
                }
            } else {
                Button(onClick = { running = true }) {
                    Text("开始")
                }
                OutlinedButton(onClick = { elapsed = 0; laps = emptyList() }) {
                    Text("重置")
                }
            }
        }

        if (laps.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            Text("计次记录", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            laps.take(5).forEachIndexed { idx, lap ->
                Text("第${laps.size - idx}次: ${formatTime(lap)}", fontFamily = FontFamily.Monospace)
            }
            if (laps.size > 5) {
                Text("还有 ${laps.size - 5} 条记录", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CountdownTab() {
    var totalSeconds by remember { mutableIntStateOf(60) }
    var remaining by remember { mutableLongStateOf(60_000L) }
    var running by remember { mutableStateOf(false) }
    var inputMinutes by remember { mutableStateOf("1") }

    LaunchedEffect(running) {
        if (running) {
            while (running && remaining > 0) {
                delay(10)
                remaining -= 10
                if (remaining <= 0) {
                    remaining = 0
                    running = false
                }
            }
        }
    }

    fun formatTime(ms: Long): String {
        val totalSec = (ms / 1000).toInt()
        val m = totalSec / 60
        val s = totalSec % 60
        val millis = (ms % 1000) / 10
        return "%02d:%02d.%02d".format(m, s, millis)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(32.dp))
        Text(formatTime(remaining), fontSize = 48.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)

        Spacer(Modifier.height(24.dp))
        if (!running && remaining == totalSeconds * 1000L) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = inputMinutes,
                    onValueChange = { inputMinutes = it },
                    label = { Text("分钟") },
                    modifier = Modifier.width(100.dp)
                )
                Button(onClick = {
                    val min = inputMinutes.toIntOrNull() ?: 1
                    totalSeconds = min * 60
                    remaining = totalSeconds * 1000L
                }) {
                    Text("设置")
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (running) {
                Button(onClick = { running = false }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                    Text("暂停")
                }
            } else {
                Button(onClick = {
                    if (remaining <= 0) remaining = totalSeconds * 1000L
                    running = true
                }) {
                    Text(if (remaining <= 0) "重新开始" else "开始")
                }
                OutlinedButton(onClick = { remaining = totalSeconds * 1000L }) {
                    Text("重置")
                }
            }
        }
    }
}
