package com.toolbox.allinone.statistics

import com.toolbox.allinone.data.db.AppDatabase
import com.toolbox.chart.ChartDataset
import com.toolbox.chart.ChartPeriod
import com.toolbox.chart.ChartRepository
import com.toolbox.allinone.domain.StatisticsGateway
import com.toolbox.chart.window

/** Business-facing statistics facade; UI never knows which tables feed a chart. */
class StatisticsRepository(database: AppDatabase) : StatisticsGateway {
    private val charts = ChartRepository(ChartDataProviderImpl(database))

    override suspend fun load(period: ChartPeriod): StatisticsSnapshot {
        val window = period.window()
        val steps = charts.line("steps_daily", "每日步数趋势", "步", window)
        val tools = charts.pie("life_tools", "生活工具使用分布", window)
        val daily = charts.line("life_tools_daily", "生活工具活跃趋势", "次", window)
        val notes = charts.line("notes_daily", "备忘录记录趋势", "条", window)
        val growth = charts.progress("growth_checkins", "成长树累计打卡", window, maxValue = 30.0)
        val mood = charts.heat("mood_heat", "情绪月度热力", window)
        val media = charts.line("preview_media_daily", "媒体播放时长", "分钟", window)
        val reader = charts.line("preview_reader_daily", "阅读时长", "分钟", window)
        return StatisticsSnapshot(
            period = period,
            steps = steps.takeIf { it.line?.points?.isNotEmpty() == true },
            toolUsage = tools.takeIf { it.pie.isNotEmpty() },
            activity = daily.takeIf { it.line?.points?.isNotEmpty() == true },
            notes = notes.takeIf { it.line?.points?.isNotEmpty() == true },
            growth = growth.takeIf { it.progress?.value ?: 0.0 > 0.0 },
            mood = mood.takeIf { it.heat.isNotEmpty() },
            mediaPlayback = media.takeIf { it.line?.points?.isNotEmpty() == true },
            readerReading = reader.takeIf { it.line?.points?.isNotEmpty() == true }
        )
    }
}

data class StatisticsSnapshot(
    val period: ChartPeriod,
    val steps: ChartDataset?,
    val toolUsage: ChartDataset?,
    val activity: ChartDataset?,
    val notes: ChartDataset?,
    val growth: ChartDataset?,
    val mood: ChartDataset?,
    val mediaPlayback: ChartDataset? = null,
    val readerReading: ChartDataset? = null
)
