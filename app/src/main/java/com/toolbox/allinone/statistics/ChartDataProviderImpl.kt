package com.toolbox.allinone.statistics

import com.toolbox.allinone.data.db.AppDatabase
import com.toolbox.allinone.lifetools.LifeToolCatalog
import com.toolbox.chart.ChartDataProvider
import com.toolbox.chart.ChartPoint
import com.toolbox.chart.ChartWindow
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Adapter from the app's raw business tables into the module-chart data protocol. */
class ChartDataProviderImpl(private val db: AppDatabase) : ChartDataProvider {
    private val dateFormatter = DateTimeFormatter.ofPattern("MM-dd")

    override suspend fun points(metric: String, window: ChartWindow): List<ChartPoint> {
        val windowStart = window.startMillis
        val windowEnd = window.endMillis
        return when (metric) {
        "steps_daily" -> db.stepDao().recent(370).mapNotNull { record ->
            val day = runCatching { LocalDate.parse(record.dateKey) }.getOrNull()
                ?: record.dateKey.toLongOrNull()?.let { LocalDate.ofEpochDay(it) }
                ?: return@mapNotNull null
            val time = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            if (within(time, windowStart, windowEnd)) ChartPoint(day.format(dateFormatter), record.steps.toDouble(), time) else null
        }
        "life_tools" -> db.lifeToolRecordDao().all().asSequence()
            .filter { within(it.createdAt, windowStart, windowEnd) }
            .map { ChartPoint(toolTitle(it.toolId), 1.0, it.createdAt) }
            .toList()
        "life_tools_daily" -> db.lifeToolRecordDao().all().asSequence()
            .filter { within(it.createdAt, windowStart, windowEnd) }
            .map {
                ChartPoint(
                    Instant.ofEpochMilli(it.createdAt).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFormatter),
                    1.0,
                    it.createdAt
                )
            }
            .toList()
        "notes_daily" -> db.noteDao().getActive().asSequence()
            .filter { within(it.modifiedAt, windowStart, windowEnd) }
            .map {
                ChartPoint(
                    Instant.ofEpochMilli(it.modifiedAt).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFormatter),
                    1.0,
                    it.modifiedAt
                )
            }
            .toList()
        "alarm_actions" -> db.alarmDao().history().asSequence()
            .filter { within(it.triggeredAt, windowStart, windowEnd) }
            .map { ChartPoint(it.action.ifBlank { "提醒" }, 1.0, it.triggeredAt) }
            .toList()
        "growth_checkins" -> db.lifeToolRecordDao().byTool("growth_tree")
            .asSequence()
            .filter { within(it.updatedAt, windowStart, windowEnd) }
            .mapNotNull { record ->
                val json = runCatching { JSONObject(record.payload) }.getOrNull() ?: return@mapNotNull null
                val count = json.optInt("count", 0)
                if (count > 0) ChartPoint("成长树", count.toDouble(), record.updatedAt) else null
            }
            .take(1)
            .toList()
        "mood_heat" -> db.lifeToolRecordDao().byTool("mood_color").asSequence()
            .filter { within(it.createdAt, windowStart, windowEnd) }
            .mapNotNull { record ->
                val json = runCatching { JSONObject(record.payload) }.getOrNull() ?: return@mapNotNull null
                ChartPoint(
                    json.optString("mood", record.title),
                    json.optDouble("score", json.optDouble("value", 1.0)),
                    record.createdAt
                )
            }
            .toList()
        "preview_media_daily", "preview_reader_daily" -> db.previewUsageDao()
            .between(windowStart ?: 0L, windowEnd)
            .filter {
                val target = if (metric == "preview_media_daily") "media" else "reader"
                it.usageType == target
            }
            .groupBy {
                Instant.ofEpochMilli(it.startedAt).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFormatter)
            }
            .map { (day, items) ->
                ChartPoint(day, items.sumOf { it.durationMs } / 60_000.0, items.minOf { it.startedAt })
            }
            .sortedBy { it.timestamp ?: 0L }
        else -> emptyList()
        }
    }

    private fun within(timestamp: Long, startMillis: Long?, endMillis: Long): Boolean =
        (startMillis == null || timestamp >= startMillis) && timestamp <= endMillis

    private fun toolTitle(id: String): String = LifeToolCatalog.all.firstOrNull { it.id == id }?.title ?: id
}
