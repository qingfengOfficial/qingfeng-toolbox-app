package com.toolbox.allinone.ui.preview

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.rememberNavController
import com.android.tools.screenshot.PreviewTest
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.media.MusicHistoryScreen
import com.toolbox.allinone.media.PlayHistory
import com.toolbox.allinone.reader.ReaderReadingStatsStore
import com.toolbox.allinone.ui.screens.ThemeStudioScreen
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip
import com.toolbox.allinone.ui.theme.ThemeStyle
import com.toolbox.allinone.ui.theme.ToolboxTheme

/** R64：主题工作室新增一键套装筛选（冻结动效，截首帧）。 */
@PreviewTest
@Preview(name = "R64 主题套装筛选", widthDp = 390, heightDp = 860, showBackground = true)
@Composable
fun R64ThemePackFilterScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GLASS) {
        CompositionLocalProvider(LocalMotionEnabled provides false) {
            ThemeStudioScreen(onBack = {})
        }
    }
}

/** R64：阅读热力图 30 天视图与点选当天详情（layoutlib 设计预览，数据为本地生成样例）。 */
@PreviewTest
@Preview(name = "R64 阅读热力图详情", widthDp = 390, heightDp = 760, showBackground = true)
@Composable
fun R64ReadingHeatmapScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        CompositionLocalProvider(LocalMotionEnabled provides false) {
            val today = java.time.LocalDate.now()
            val history = remember {
                (0 until 90).associate { offset ->
                    val date = today.minusDays(offset.toLong()).toString()
                    val seconds = when (offset) {
                        0 -> 24 * 60
                        1 -> 41 * 60
                        2 -> 18 * 60
                        3 -> 0
                        4 -> 52 * 60
                        5 -> 33 * 60
                        6 -> 12 * 60
                        else -> when ((offset * 37) % 9) {
                            0, 1 -> 0
                            2 -> 7 * 60
                            3 -> 16 * 60
                            4 -> 23 * 60
                            5 -> 31 * 60
                            6 -> 44 * 60
                            7 -> 58 * 60
                            else -> 27 * 60
                        }
                    }
                    date to seconds
                }
            }
            val goalSeconds = 30 * 60
            val days = remember(history) { ReaderReadingStatsStore.dailySeries(history, today, 30) }
            val maxSeconds = days.maxOfOrNull { it.seconds } ?: 0
            val activeDays = days.count { it.seconds > 0 }
            val totalSeconds = days.sumOf { it.seconds }
            val leadingBlanks = (days.firstOrNull()?.date?.dayOfWeek?.value ?: 1) - 1
            val cells: List<ReaderReadingStatsStore.DailyReading?> = remember(days) {
                buildList {
                    repeat(leadingBlanks) { add(null) }
                    addAll(days)
                    while (size % 7 != 0) add(null)
                }
            }
            val heatMax = maxOf(goalSeconds, maxSeconds, 60)
            val emptyColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            val primary = MaterialTheme.colorScheme.primary
            val weekdayLabels = listOf("一", "二", "三", "四", "五", "六", "日")
            val selectedDay = days.last()
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Surface(
                    modifier = Modifier.padding(20.dp).fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 6.dp,
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("阅读热力图", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "今天 ${today.monthValue} 月 ${today.dayOfMonth} 日 · 连续 7 天",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = true, onClick = {}, label = { Text("30 天") })
                            FilterChip(selected = false, onClick = {}, label = { Text("90 天") })
                            Spacer(Modifier.weight(1f))
                            Text("有阅读 $activeDays 天", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            weekdayLabels.forEach { label ->
                                Text(
                                    label,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            cells.chunked(7).forEach { row ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    row.forEach { day ->
                                        val shape = RoundedCornerShape(7.dp)
                                        val cellColor = if (day == null || day.seconds <= 0) {
                                            emptyColor
                                        } else {
                                            val fraction = (day.seconds.toFloat() / heatMax.toFloat()).coerceIn(0f, 1f)
                                            val alpha = when {
                                                fraction < 0.25f -> 0.28f
                                                fraction < 0.50f -> 0.48f
                                                fraction < 0.75f -> 0.70f
                                                else -> 1f
                                            }
                                            primary.copy(alpha = alpha)
                                        }
                                        val isToday = day?.date == today
                                        val isSelected = day != null && day.date == selectedDay.date
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(28.dp)
                                                .clip(shape)
                                                .background(cellColor)
                                                .then(
                                                    when {
                                                        isSelected -> Modifier.border(2.dp, MaterialTheme.colorScheme.tertiary, shape)
                                                        isToday -> Modifier.border(1.5.dp, primary, shape)
                                                        else -> Modifier
                                                    }
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (isToday) {
                                                Text(
                                                    "今",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 9.sp,
                                                    color = if ((day?.seconds ?: 0) > 0) MaterialTheme.colorScheme.onPrimary else primary,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                        ) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "${selectedDay.date.monthValue} 月 ${selectedDay.date.dayOfMonth} 日 · 周一",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text("今天", style = MaterialTheme.typography.labelSmall, color = primary, fontWeight = FontWeight.SemiBold)
                                }
                                Text("阅读 24 分钟 · 完成当日目标 80%", style = MaterialTheme.typography.bodySmall)
                                Text("距 30 分钟目标还差 6 分钟", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("少", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(4.dp))
                            listOf(emptyColor, primary.copy(alpha = 0.28f), primary.copy(alpha = 0.48f), primary.copy(alpha = 0.70f), primary).forEach { color ->
                                Box(Modifier.padding(horizontal = 2.dp).size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
                            }
                            Spacer(Modifier.width(4.dp))
                            Text("多", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.weight(1f))
                            Text("点色块查看当天", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f))
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            HeatMetric("30 天累计", "${totalSeconds / 60} 分钟", Modifier.weight(1f))
                            Box(Modifier.width(1.dp).height(24.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)))
                            HeatMetric("有记录日均", "${if (activeDays > 0) totalSeconds / activeDays / 60 else 0} 分钟", Modifier.weight(1f))
                            Box(Modifier.width(1.dp).height(24.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)))
                            HeatMetric("单日最高", "${maxSeconds / 60} 分钟", Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeatMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** R64：音乐最近播放搜索与时间筛选（使用实际页面组件与样例历史）。 */
@PreviewTest
@Preview(name = "R64 最近播放筛选", widthDp = 390, heightDp = 780, showBackground = true)
@Composable
fun R64MusicHistoryScreenshot() {
    val context = LocalContext.current
    remember {
        PlayHistory.clear(context)
        val now = System.currentTimeMillis()
        PlayHistory.record(
            context,
            PlayHistory.HistoryItem(
                uri = "file:///sample/tide_letter.flac",
                title = "潮汐来信",
                artist = "林屿",
                album = "夜航",
                playedAt = now - 20 * 60_000L,
            )
        )
        PlayHistory.record(
            context,
            PlayHistory.HistoryItem(
                uri = "file:///sample/morning_fog.mp3",
                title = "晨雾里的海",
                artist = "林屿",
                album = "潮汐来信",
                playedAt = now - 5 * 3_600_000L,
            )
        )
        PlayHistory.record(
            context,
            PlayHistory.HistoryItem(
                uri = "file:///sample/rain_city.m4a",
                title = "雨落旧城",
                artist = "白昼电台",
                album = "南方手记",
                playedAt = now - 2 * 86_400_000L,
            )
        )
        PlayHistory.record(
            context,
            PlayHistory.HistoryItem(
                uri = "file:///sample/wind_lane.mp3",
                title = "风穿过长街",
                artist = "陈默",
                album = "慢行",
                playedAt = now - 12 * 86_400_000L,
            )
        )
        PlayHistory.record(
            context,
            PlayHistory.HistoryItem(
                uri = "file:///sample/stars_sleep.mp3",
                title = "星子入睡",
                artist = "夏野",
                album = "夜空收集册",
                playedAt = now - 45 * 86_400_000L,
            )
        )
        true
    }
    val container = remember { AppContainer(context) }
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        CompositionLocalProvider(LocalMotionEnabled provides false) {
            MusicHistoryScreen(navController = rememberNavController(), container = container)
        }
    }
}