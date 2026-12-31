package com.toolbox.allinone.life

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfSlider as Slider
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ui.feice.mochi.basic.MochiTextField


private val danmakuColors = listOf(
    "白" to Color.White, "黄" to Color(0xFFFFEB3B), "青" to Color(0xFF00E5FF),
    "绿" to Color(0xFF69F0AE), "红" to Color(0xFFFF5252), "粉" to Color(0xFFFF80AB),
)

@Composable
fun DanmakuScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { lifePrefs(context) }
    var text by remember { mutableStateOf(prefs.getString("danmaku_text", "生日快乐！") ?: "生日快乐！") }
    var speed by remember { mutableFloatStateOf(prefs.getFloat("danmaku_speed", 1.8f)) }
    var colorIndex by remember { mutableStateOf(prefs.getInt("danmaku_color", 1)) }
    var fontSize by remember { mutableFloatStateOf(prefs.getFloat("danmaku_size", 64f)) }
    var x by remember { mutableFloatStateOf(0f) }
    var boxWidth by remember { mutableFloatStateOf(0f) }
    var textWidth by remember { mutableFloatStateOf(0f) }
    val color = danmakuColors.getOrElse(colorIndex) { danmakuColors[0] }.second

    LaunchedEffect(text, speed) {
        prefs.edit().putString("danmaku_text", text).putFloat("danmaku_speed", speed).apply()
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last == 0L) {
                    last = now
                    if (x == 0f) x = boxWidth
                } else {
                    val dt = ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                    last = now
                    x -= speed * 75f * dt
                    if (textWidth > 0f && x < -textWidth) x = boxWidth
                }
            }
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().background(Color.Black)) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) { Text("← 返回", color = Color.White) }
            Text("手持弹幕", color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TextButton(onClick = { x = boxWidth }) { Text("重新开始", color = Color(0xFF00E5FF)) }
        }
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().weight(1f).background(Color.Black).clipToBounds().onSizeChanged {
                boxWidth = it.width.toFloat()
                if (x == 0f) x = boxWidth
            },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text.ifBlank { " " },
                color = color,
                fontSize = fontSize.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .graphicsLayer { translationX = x }
                    .onSizeChanged { textWidth = it.width.toFloat() },
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth().background(Color(0xFF121212)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MochiTextField(
                value = text,
                onValueChange = { text = it.take(120) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "弹幕内容（最多 120 字）",
                singleLine = true,
            )
            LifeRow {
                Text("速度", color = Color.White, style = MaterialTheme.typography.bodySmall)
                Slider(value = speed, onValueChange = { speed = it }, valueRange = 0.5f..4f, modifier = Modifier.weight(1f))
            }
            LifeRow {
                Text("字号", color = Color.White, style = MaterialTheme.typography.bodySmall)
                Slider(value = fontSize, onValueChange = { fontSize = it; prefs.edit().putFloat("danmaku_size", it).apply() }, valueRange = 32f..110f, modifier = Modifier.weight(1f))
            }
            androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                danmakuColors.forEachIndexed { index, (name, c) ->
                    Box(
                        modifier = Modifier
                            .background(if (index == colorIndex) Color.White else Color.Transparent)
                            .padding(2.dp)
                    ) {
                        LifeChip(name, selected = index == colorIndex, onClick = {
                            colorIndex = index
                            prefs.edit().putInt("danmaku_color", index).apply()
                        })
                    }
                }
            }
            Text("提示：把屏幕亮度调高、横屏举给朋友看效果更好；所有设置会保存在本机。", color = Color(0xFFB0B0B0), style = MaterialTheme.typography.labelSmall)
        }
    }
}