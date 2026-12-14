package com.toolbox.allinone.widget

import android.content.Context
import android.view.View
import android.widget.RemoteViews
import com.toolbox.allinone.R
import kotlin.math.roundToInt

/**
 * 清风桌面小组件 3.0：纯 Android RemoteViews 渲染。
 *
 * Glance 已从运行时渲染路径移除。预览图片、实例配置和数据源保持不变，
 * 这样可以更直接地控制 Android 10+ 的真实桌面布局。
 */
class WeatherWidgetReceiver : QfAppWidgetProvider() {
    override suspend fun render(context: Context, appWidgetId: Int): RemoteViews {
        val weather = WidgetDataSource.loadWeather(context)
        val style = WidgetConfigStore.style(context, appWidgetId)
        val theme = WidgetConfigStore.theme(context, appWidgetId)
        return WidgetRenderEngine.weather(context, appWidgetId).apply {
            WidgetRenderEngine.theme(this, theme, context, "weather", appWidgetId)
            WidgetRenderEngine.weatherSurface(this, context, theme)
            val hasData = weather.available
            val condition = weather.condition.ifBlank { "等待同步" }
            val title = weather.city.ifBlank { "天气" }
            WidgetRenderEngine.header(this, title, R.drawable.ic_widget_weather, WidgetDataSource.weatherStatus(weather))
            WidgetRenderEngine.primary(this, if (hasData) "${weather.temp}°" else "—", if (style == "compact") 30f else 38f, if (hasData) condition else "打开天气完成首次同步")
            WidgetRenderEngine.secondary(this, if (hasData) condition else "县 / 区 / 乡镇天气")
            WidgetRenderEngine.meta(this, if (hasData) "${when (WidgetDataSource.weatherStatus(weather)) {
                "数据较旧" -> "缓存较旧 · "
                "时间异常" -> "设备时间异常 · "
                else -> ""
            }}更新于 ${formatWidgetTime(weather.lastRefreshAt)}" else "本地天气小组件 · 点击同步")
            WidgetRenderEngine.weatherScene(this, weather)
            WidgetRenderEngine.weatherStats(this, weather, showWind = hasData)
            WidgetRenderEngine.weatherForecast(this, weather)
            WidgetRenderEngine.footer(this, if (style == "quick") "打开天气 ›" else "查看天气详情 ›", visible = style != "compact")
        }
    }
}

private fun formatWidgetTime(timestamp: Long): String {
    if (timestamp <= 0L) return "未同步"
    val deltaMinutes = ((System.currentTimeMillis() - timestamp).coerceAtLeast(0L) / 60_000L).toInt()
    return when {
        deltaMinutes < 1 -> "刚刚"
        deltaMinutes < 60 -> "${deltaMinutes}分钟前"
        else -> "${deltaMinutes / 60}小时前"
    }
}


class StepWidgetReceiver : QfAppWidgetProvider() {
    override suspend fun render(context: Context, appWidgetId: Int): RemoteViews {
        val steps = WidgetDataSource.loadSteps(context)
        val ratio = steps.current.toFloat() / steps.target.coerceAtLeast(1)
        val style = WidgetConfigStore.style(context, appWidgetId)
        val theme = WidgetConfigStore.theme(context, appWidgetId)
        return WidgetRenderEngine.unified(context, appWidgetId, "tool_health").apply {
            WidgetRenderEngine.theme(this, theme, context, "tool_health", appWidgetId)
            WidgetRenderEngine.header(this, "今日步数", R.drawable.ic_widget_step, "${(ratio * 100).toInt().coerceIn(0, 100)}%")
            WidgetRenderEngine.primary(this, steps.current.toString(), if (style == "compact") 28f else 31f, "步")
            WidgetRenderEngine.secondary(this, "目标 ${steps.target} 步")
            WidgetRenderEngine.meta(this, if (ratio >= 1f) "今日目标已完成" else "继续保持")
            WidgetRenderEngine.ringProgress(this, ratio, context, WidgetDesign.GREEN)
            WidgetRenderEngine.hide(this, R.id.widget_progress_container)
            WidgetRenderEngine.hide(this, R.id.widget_dot_container)
            WidgetRenderEngine.footer(this, "打开健康 ›", style != "compact")
        }
    }
}

class ClockWidgetReceiver : QfAppWidgetProvider() {
    override suspend fun render(context: Context, appWidgetId: Int): RemoteViews {
        val alarm = WidgetDataSource.loadNextAlarm(context)
        val style = WidgetConfigStore.style(context, appWidgetId)
        val theme = WidgetConfigStore.theme(context, appWidgetId)
        return WidgetRenderEngine.unified(context, appWidgetId, "clock").apply {
            WidgetRenderEngine.theme(this, theme, context, "clock", appWidgetId)
            WidgetRenderEngine.header(this, "下一闹钟", R.drawable.ic_widget_alarm)
            if (alarm == null) {
                WidgetRenderEngine.primary(this, "暂无", if (style == "compact") 26f else 29f)
                WidgetRenderEngine.secondary(this, "当前没有启用的闹钟")
                WidgetRenderEngine.meta(this, "轻触设置")
            } else {
                val delta = if (alarm.deltaMinutes >= 60) {
                    "${alarm.deltaMinutes / 60}小时${alarm.deltaMinutes % 60}分后"
                } else {
                    "${alarm.deltaMinutes}分钟后"
                }
                WidgetRenderEngine.primary(this, alarm.timeText, if (style == "compact") 28f else 32f)
                WidgetRenderEngine.secondary(this, if (alarm.label.isBlank()) delta else "${alarm.label} · $delta", true, context)
                WidgetRenderEngine.meta(this, "下一次提醒")
            }
            WidgetRenderEngine.hide(this, R.id.widget_progress_container)
            WidgetRenderEngine.footer(this, "打开闹钟 ›", style != "compact")
        }
    }
}

class MemoWidgetReceiver : QfAppWidgetProvider() {
    override suspend fun render(context: Context, appWidgetId: Int): RemoteViews {
        val count = WidgetDataSource.loadMemoCount(context).coerceAtLeast(0)
        val style = WidgetConfigStore.style(context, appWidgetId)
        val theme = WidgetConfigStore.theme(context, appWidgetId)
        return WidgetRenderEngine.unified(context, appWidgetId, "tool_memo").apply {
            WidgetRenderEngine.theme(this, theme, context, "tool_memo", appWidgetId)
            WidgetRenderEngine.header(this, "备忘录", R.drawable.ic_widget_memo, "$count 条")
            WidgetRenderEngine.primary(this, count.toString(), if (style == "compact") 28f else 32f)
            WidgetRenderEngine.secondary(this, if (count > 0) "待处理备忘" else "今天没有待处理事项")
            WidgetRenderEngine.meta(this, "本地记录")
            WidgetRenderEngine.hide(this, R.id.widget_progress_container)
            WidgetRenderEngine.footer(this, "打开备忘录 ›", style != "compact")
        }
    }
}


class CalculatorWidgetReceiver : QfAppWidgetProvider() {
    override suspend fun render(context: Context, appWidgetId: Int): RemoteViews {
        val recentCount = WidgetDataSource.loadRecentOperationCount(context, "tool_calc")
        val recent = WidgetDataSource.loadRecentTools(context, 1).firstOrNull()?.route == "tool_calc"
        val operationLabel = if (recentCount > 0) "最近 $recentCount 次操作" else "还没有计算记录"
        val style = WidgetConfigStore.style(context, appWidgetId)
        val theme = WidgetConfigStore.theme(context, appWidgetId)
        return WidgetRenderEngine.unified(context, appWidgetId, "tool_calc").apply {
            WidgetRenderEngine.theme(this, theme, context, "tool_calc", appWidgetId)
            WidgetRenderEngine.header(this, "计算器", R.drawable.ic_widget_calculator, if (recent) "刚使用" else "离线")
            WidgetRenderEngine.primary(this, if (recentCount > 0) "$recentCount" else "—", if (style == "compact") 28f else 32f, "次记录")
            WidgetRenderEngine.secondary(this, operationLabel)
            WidgetRenderEngine.meta(this, "四则 · 科学 · 百分比 · 本地")
            WidgetRenderEngine.hide(this, R.id.widget_progress_container)
            WidgetRenderEngine.footer(this, "打开计算器 ›", style != "compact")
        }
    }
}

class HealthWidgetReceiver : QfAppWidgetProvider() {
    override suspend fun render(context: Context, appWidgetId: Int): RemoteViews {
        val steps = WidgetDataSource.loadSteps(context)
        val ratio = (steps.current.toFloat() / steps.target.coerceAtLeast(1)).coerceIn(0f, 1f)
        val granted = WidgetDataSource.isHealthPermissionGranted(context)
        val style = WidgetConfigStore.style(context, appWidgetId)
        val theme = WidgetConfigStore.theme(context, appWidgetId)
        return WidgetRenderEngine.unified(context, appWidgetId, "tool_health").apply {
            WidgetRenderEngine.theme(this, theme, context, "tool_health", appWidgetId)
            WidgetRenderEngine.header(this, "健康", R.drawable.ic_widget_health, if (granted) "今日" else "需授权")
            WidgetRenderEngine.primary(this, steps.current.toString(), if (style == "compact") 27f else 31f, "步")
            WidgetRenderEngine.secondary(this, if (granted) "目标 ${steps.target} 步 · ${(ratio * 100).toInt()}%" else "开启活动识别后开始统计")
            WidgetRenderEngine.meta(this, if (ratio >= 1f) "今日目标已完成" else "计步 · 权限 · 趋势")
            WidgetRenderEngine.ringProgress(this, ratio, context, WidgetDesign.GREEN)
            WidgetRenderEngine.hide(this, R.id.widget_progress_container)
            WidgetRenderEngine.hide(this, R.id.widget_dot_container)
            WidgetRenderEngine.footer(this, "打开健康 ›", style != "compact")
        }
    }
}

class ToolsWidgetReceiver : QfAppWidgetProvider() {
    override suspend fun render(context: Context, appWidgetId: Int): RemoteViews {
        val recent = WidgetDataSource.loadRecentTools(context, 3)
        val style = WidgetConfigStore.style(context, appWidgetId)
        val theme = WidgetConfigStore.theme(context, appWidgetId)
        val primary = recent.firstOrNull()?.name ?: "工具中心"
        val secondary = when {
            recent.size >= 3 -> "最近：${recent.joinToString(" · ") { it.name }}"
            recent.isNotEmpty() -> "最近：${recent.joinToString(" · ") { it.name }}"
            else -> "常用功能会显示在这里"
        }
        return WidgetRenderEngine.unified(context, appWidgetId, "tools").apply {
            WidgetRenderEngine.theme(this, theme, context, "tools", appWidgetId)
            WidgetRenderEngine.header(this, "工具", R.drawable.ic_widget_tools, if (recent.isEmpty()) "待使用" else "最近")
            WidgetRenderEngine.primary(this, primary, if (style == "compact") 17f else 21f)
            WidgetRenderEngine.secondary(this, secondary)
            WidgetRenderEngine.meta(this, "本地工具 · 最近使用 ${recent.size} 项")
            WidgetRenderEngine.hide(this, R.id.widget_progress_container)
            WidgetRenderEngine.footer(this, "打开工具中心 ›", style != "compact")
        }
    }
}

class FileWidgetReceiver : QfAppWidgetProvider() {
    override suspend fun render(context: Context, appWidgetId: Int): RemoteViews {
        val recent = WidgetDataSource.loadRecentFiles(context, 4)
        val style = WidgetConfigStore.style(context, appWidgetId)
        val theme = WidgetConfigStore.theme(context, appWidgetId)
        val latest = recent.firstOrNull()?.name ?: "暂无最近文件"
        return WidgetRenderEngine.unified(context, appWidgetId, "file_tools").apply {
            WidgetRenderEngine.theme(this, theme, context, "file_tools", appWidgetId)
            WidgetRenderEngine.header(this, "文件工具", R.drawable.ic_widget_file, if (recent.isEmpty()) "待打开" else "最近")
            WidgetRenderEngine.primary(this, if (recent.isEmpty()) "—" else "${recent.size}", if (style == "compact") 28f else 31f, "最近文件")
            WidgetRenderEngine.secondary(this, latest)
            WidgetRenderEngine.meta(this, "浏览 · 预览 · 转换 · 清理 · 快传")
            WidgetRenderEngine.hide(this, R.id.widget_progress_container)
            WidgetRenderEngine.footer(this, "打开文件工具 ›", style != "compact")
        }
    }
}

class InfraredWidgetReceiver : QfAppWidgetProvider() {
    override suspend fun render(context: Context, appWidgetId: Int): RemoteViews {
        val infrared = WidgetDataSource.loadInfrared(context)
        val style = WidgetConfigStore.style(context, appWidgetId)
        val theme = WidgetConfigStore.theme(context, appWidgetId)
        return WidgetRenderEngine.unified(context, appWidgetId, "tool_infrared").apply {
            WidgetRenderEngine.theme(this, theme, context, "tool_infrared", appWidgetId)
            WidgetRenderEngine.header(this, "红外遥控", R.drawable.ic_widget_ir, if (infrared.supported) "可用" else "不支持")
            WidgetRenderEngine.primary(this, if (infrared.supported) infrared.controllerCount.toString() else "—", if (style == "compact") 28f else 31f, "遥控器")
            WidgetRenderEngine.secondary(this, if (infrared.supported) "已保存 ${infrared.controllerCount} 个遥控器" else "本机没有红外发射器")
            WidgetRenderEngine.meta(this, if (infrared.supported) "电视 · 空调 · 家电 · 宏" else "支持设备将自动显示此能力")
            WidgetRenderEngine.hide(this, R.id.widget_progress_container)
            WidgetRenderEngine.footer(this, "打开红外遥控 ›", style != "compact")
        }
    }
}

class ConvertWidgetReceiver : QfAppWidgetProvider() {
    override suspend fun render(context: Context, appWidgetId: Int): RemoteViews {
        val task = WidgetDataSource.loadLatestConversion(context)
        val style = WidgetConfigStore.style(context, appWidgetId)
        val theme = WidgetConfigStore.theme(context, appWidgetId)
        return WidgetRenderEngine.unified(context, appWidgetId, "tool_converter").apply {
            WidgetRenderEngine.theme(this, theme, context, "conversion", appWidgetId)
            WidgetRenderEngine.header(this, "格式转换", R.drawable.ic_widget_convert, task?.statusLabel() ?: "待处理")
            WidgetRenderEngine.primary(this, task?.targetExtension ?: "—", if (style == "compact") 25f else 30f, "目标")
            WidgetRenderEngine.secondary(this, task?.sourceName ?: "选择文件开始转换")
            WidgetRenderEngine.meta(this, task?.message?.ifBlank { "本地转换队列" } ?: "图片 · 文档 · 音视频")
            if (task != null) {
                WidgetRenderEngine.progress(this, task.progress / 100f, if (task.status == "FAILED") WidgetRenderEngine.ProgressMode.RED else WidgetRenderEngine.ProgressMode.BLUE)
            } else {
                WidgetRenderEngine.hide(this, R.id.widget_progress_container)
            }
            WidgetRenderEngine.footer(this, "打开格式转换 ›", style != "compact")
        }
    }
}

private fun WidgetConversion.statusLabel(): String = when (status.uppercase()) {
    "RUNNING", "PROCESSING" -> "处理中"
    "SUCCESS", "DONE", "COMPLETED" -> "已完成"
    "FAILED", "ERROR" -> "失败"
    "QUEUED" -> "排队中"
    else -> status.ifBlank { "待处理" }
}

class BatteryWidgetReceiver : QfAppWidgetProvider() {
    override suspend fun render(context: Context, appWidgetId: Int): RemoteViews {
        val battery = WidgetDataSource.loadBattery(context)
        val style = WidgetConfigStore.style(context, appWidgetId)
        val theme = WidgetConfigStore.theme(context, appWidgetId)
        val mode = when {
            battery.level <= 20 -> WidgetRenderEngine.ProgressMode.RED
            battery.charging -> WidgetRenderEngine.ProgressMode.GREEN
            else -> WidgetRenderEngine.ProgressMode.BLUE
        }
        return WidgetRenderEngine.unified(context, appWidgetId, "tool_device").apply {
            WidgetRenderEngine.theme(this, theme, context, "battery", appWidgetId)
            WidgetRenderEngine.header(
                this,
                "电池",
                R.drawable.ic_widget_battery,
                when {
                    battery.charging && battery.level >= 100 -> "已充满"
                    battery.charging -> "充电中"
                    battery.level <= 20 -> "电量低"
                    else -> "正常"
                }
            )
            WidgetRenderEngine.primary(this, "${battery.level}%", if (style == "compact") 28f else 31f)
            WidgetRenderEngine.secondary(this, if (battery.charging) "设备正在充电" else "当前电池状态")
            WidgetRenderEngine.meta(this, "系统电量")
            WidgetRenderEngine.progress(this, battery.level / 100f, mode)
            WidgetRenderEngine.dotProgress(this, (battery.level / 10f).roundToInt().coerceIn(0, 10), 10, context)
            WidgetRenderEngine.footer(this, "打开设备信息 ›", style != "compact")
        }
    }
}

class OverviewWidgetReceiver : QfAppWidgetProvider() {
    override suspend fun render(context: Context, appWidgetId: Int): RemoteViews {
        val weather = WidgetDataSource.loadWeather(context)
        val alarm = WidgetDataSource.loadNextAlarm(context)
        val memoCount = WidgetDataSource.loadMemoCount(context)
        val battery = WidgetDataSource.loadBattery(context)
        val theme = WidgetConfigStore.theme(context, appWidgetId)
        val style = WidgetConfigStore.style(context, appWidgetId)
        return WidgetRenderEngine.overview(context, appWidgetId).apply {
            WidgetRenderEngine.theme(this, theme, context, "home", appWidgetId)
            setImageViewResource(R.id.overview_icon, R.drawable.ic_widget_overview)
            setTextViewText(R.id.overview_title, "清风总览")
            setTextViewText(R.id.overview_trailing, "今日")

            setTextViewText(R.id.overview_alarm_label, "下一闹钟")
            setTextViewText(R.id.overview_alarm_value, alarm?.timeText ?: "未设置")
            setTextViewText(
                R.id.overview_alarm_meta,
                when {
                    alarm == null -> "今天没有待提醒"
                    alarm.deltaMinutes < 60 -> "${alarm.deltaMinutes}分钟后"
                    else -> "${alarm.deltaMinutes / 60}小时${alarm.deltaMinutes % 60}分后"
                }
            )

            val hasWeather = weather.available
            setTextViewText(R.id.overview_weather_label, weather.city.ifBlank { "当前位置" })
            setTextViewText(R.id.overview_weather_value, if (hasWeather) "${weather.temp}°" else "—")
            setTextViewText(R.id.overview_weather_meta, if (hasWeather) weather.condition else "天气待同步")

            setTextViewText(R.id.overview_memo, "备忘 $memoCount 条")
            setTextViewText(R.id.overview_battery, "电量 ${battery.level}%")
            setTextViewText(R.id.overview_footer, "打开清风工具箱 ›")
            setViewVisibility(R.id.overview_footer, if (style == "compact") View.GONE else View.VISIBLE)
            setProgressBar(R.id.overview_battery_progress, 100, battery.level, false)
            if (style == "quick") {
                listOf(R.id.overview_alarm_meta, R.id.overview_weather_meta, R.id.overview_memo, R.id.overview_battery, R.id.overview_battery_progress).forEach {
                    setViewVisibility(it, View.GONE)
                }
            }
        }
    }
}


/** 图8：运动小组件——环形进度为预渲染 Bitmap，适配 RemoteViews。 */
class ExerciseWidgetReceiver : QfAppWidgetProvider() {
    override suspend fun render(context: Context, appWidgetId: Int): RemoteViews {
        val steps = WidgetDataSource.loadSteps(context)
        val ratio = (steps.current.toFloat() / steps.target.coerceAtLeast(1)).coerceIn(0f, 1f)
        val theme = WidgetConfigStore.theme(context, appWidgetId)
        return WidgetRenderEngine.unified(context, appWidgetId, "tool_health").apply {
            WidgetRenderEngine.theme(this, theme, context, "exercise", appWidgetId)
            WidgetRenderEngine.header(this, "运动", R.drawable.ic_widget_exercise, "今日")
            WidgetRenderEngine.ringProgress(this, ratio, context, WidgetDesign.GREEN)
            WidgetRenderEngine.primary(this, "${(ratio * 100).toInt()}%", 27f, "目标 ${steps.target}")
            WidgetRenderEngine.secondary(this, "已完成 ${steps.current} 步")
            WidgetRenderEngine.meta(this, if (ratio >= 1f) "今日目标已完成" else "继续保持活动")
            WidgetRenderEngine.hide(this, R.id.widget_progress_container)
            WidgetRenderEngine.hide(this, R.id.widget_dot_container)
            WidgetRenderEngine.footer(this, "打开运动 ›", WidgetConfigStore.style(context, appWidgetId) != "compact")
        }
    }
}

/** 图9：温度卡——天气数据的极简只读变体。 */
class TemperatureWidgetReceiver : QfAppWidgetProvider() {
    override suspend fun render(context: Context, appWidgetId: Int): RemoteViews {
        val weather = WidgetDataSource.loadWeather(context)
        val theme = WidgetConfigStore.theme(context, appWidgetId)
        return WidgetRenderEngine.weather(context, appWidgetId).apply {
            WidgetRenderEngine.theme(this, theme, context, "temperature", appWidgetId)
            WidgetRenderEngine.weatherSurface(this, context, theme)
            val hasData = weather.available
            WidgetRenderEngine.header(this, weather.city.ifBlank { "温度" }, R.drawable.ic_widget_temperature, if (hasData) "实时" else "待同步")
            WidgetRenderEngine.primary(this, if (hasData) "${weather.temp}°" else "—", 36f, if (hasData) "体感 ${weather.feelsLike}°" else "天气待同步")
            WidgetRenderEngine.secondary(this, weather.condition.ifBlank { "打开天气完成首次同步" })
            WidgetRenderEngine.meta(this, if (hasData) "湿度 ${weather.humidity}% · 风 ${String.format(java.util.Locale.getDefault(), "%.1f", weather.windSpeed)}级" else "本地天气小组件")
            WidgetRenderEngine.weatherScene(this, weather)
            WidgetRenderEngine.weatherStats(this, weather, showWind = hasData)
            WidgetRenderEngine.weatherForecast(this, weather)
            WidgetRenderEngine.footer(this, "打开天气 ›", WidgetConfigStore.style(context, appWidgetId) != "compact")
        }
    }
}

/** 图10：文档卡——快速进入文件工具/最近文档。 */
class DocumentWidgetReceiver : QfAppWidgetProvider() {
    override suspend fun render(context: Context, appWidgetId: Int): RemoteViews {
        val recent = WidgetDataSource.loadRecentFiles(context, 4)
        val theme = WidgetConfigStore.theme(context, appWidgetId)
        val latest = recent.firstOrNull()?.name ?: "暂无最近文档"
        return WidgetRenderEngine.unified(context, appWidgetId, "file_tools").apply {
            WidgetRenderEngine.theme(this, theme, context, "file_tools", appWidgetId)
            WidgetRenderEngine.header(this, "文档", R.drawable.ic_widget_document, if (recent.isEmpty()) "等待" else "最近")
            WidgetRenderEngine.primary(this, if (recent.isEmpty()) "—" else "${recent.size}", 29f, "个最近文件")
            WidgetRenderEngine.secondary(this, latest)
            WidgetRenderEngine.meta(this, if (recent.size > 1) "还有 ${recent.size - 1} 个可快速恢复" else "万能打开 · 阅读 · 预览")
            WidgetRenderEngine.hide(this, R.id.widget_progress_container)
            WidgetRenderEngine.hide(this, R.id.widget_dot_container)
            WidgetRenderEngine.hideRing(this)
            WidgetRenderEngine.footer(this, "打开文件工具 ›", WidgetConfigStore.style(context, appWidgetId) != "compact")
        }
    }
}

class FileTransferWidgetReceiver : QfAppWidgetProvider() {
    override suspend fun render(context: Context, appWidgetId: Int): RemoteViews {
        val transfer = WidgetDataSource.loadTransfer(context)
        val theme = WidgetConfigStore.theme(context, appWidgetId)
        return WidgetRenderEngine.unified(context, appWidgetId, "file_share").apply {
            WidgetRenderEngine.theme(this, theme, context, "file_share", appWidgetId)
            WidgetRenderEngine.header(this, "文件快传", R.drawable.ic_widget_transfer, if (transfer.count == 0) "待发送" else "最近")
            WidgetRenderEngine.primary(this, if (transfer.count == 0) "—" else transfer.count.toString(), 30f, "次记录")
            WidgetRenderEngine.secondary(this, transfer.summary)
            WidgetRenderEngine.meta(this, if (transfer.count == 0) "同网传输 · 无需登录" else "成功 ${transfer.successCount}/${transfer.count} · 局域网")
            WidgetRenderEngine.hide(this, R.id.widget_progress_container)
            WidgetRenderEngine.hide(this, R.id.widget_dot_container)
            WidgetRenderEngine.hideRing(this)
            WidgetRenderEngine.footer(this, "打开文件快传 ›", WidgetConfigStore.style(context, appWidgetId) != "compact")
        }
    }
}

