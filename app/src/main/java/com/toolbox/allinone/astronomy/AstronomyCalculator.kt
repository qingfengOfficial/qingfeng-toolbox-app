package com.toolbox.allinone.astronomy

import org.shredzone.commons.suncalc.MoonIllumination
import org.shredzone.commons.suncalc.MoonPhase
import org.shredzone.commons.suncalc.MoonPosition
import org.shredzone.commons.suncalc.MoonTimes
import org.shredzone.commons.suncalc.SunPosition
import org.shredzone.commons.suncalc.SunTimes
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class PhaseEvent(val name: String, val time: String)

data class AstronomySnapshot(
    val locationName: String,
    val dateLabel: String,
    val sunrise: String?,
    val sunset: String?,
    val civilDawn: String?,
    val civilDusk: String?,
    val sunAzimuth: Int,
    val sunAltitude: Double,
    val sunDirection: String,
    val moonPhaseName: String,
    val moonTrend: String,
    val moonIlluminationPercent: Int,
    val moonrise: String?,
    val moonset: String?,
    val moonAzimuth: Int,
    val moonAltitude: Double,
    val moonDirection: String,
    val upcomingPhases: List<PhaseEvent>,
)

/**
 * 依据太阳/月亮位置算法计算当地日出日落、晨昏光、太阳与月亮方位、月及月相。
 * 只做天文几何计算，不依赖网络、定位权限或传感器；坐标由调用方提供。
 */
object AstronomyCalculator {
    private val clockFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
    private val eventFormat = DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.ROOT)
    private val dateFormat = DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.ROOT)

    fun compute(
        instant: Instant = Instant.now(),
        latitude: Double,
        longitude: Double,
        locationName: String,
        zone: ZoneId = ZoneId.systemDefault(),
    ): AstronomySnapshot {
        val now = instant.atZone(zone)
        val dayStart = now.toLocalDate().atStartOfDay(zone)

        val sunTimes = SunTimes.compute().on(dayStart).at(latitude, longitude).execute()
        val civilTimes = SunTimes.compute()
            .on(dayStart)
            .at(latitude, longitude)
            .twilight(SunTimes.Twilight.CIVIL)
            .execute()
        val sunPos = SunPosition.compute().on(now).at(latitude, longitude).execute()

        val illumination = MoonIllumination.compute().on(now).at(latitude, longitude).execute()
        val moonPos = MoonPosition.compute().on(now).at(latitude, longitude).execute()
        val moonTimes = MoonTimes.compute().on(now).at(latitude, longitude).execute()

        val phases = listOf(
            MoonPhase.Phase.NEW_MOON to "新月",
            MoonPhase.Phase.FIRST_QUARTER to "上弦月",
            MoonPhase.Phase.FULL_MOON to "满月",
            MoonPhase.Phase.LAST_QUARTER to "下弦月",
        ).mapNotNull { (phase, label) ->
            val time = runCatching {
                MoonPhase.compute().on(now).phase(phase).execute().time
            }.getOrNull() ?: return@mapNotNull null
            Triple(time, label, time.format(eventFormat))
        }.sortedBy { it.first }

        return AstronomySnapshot(
            locationName = locationName.ifBlank { "默认位置" },
            dateLabel = now.format(dateFormat),
            sunrise = sunTimes.rise?.format(clockFormat),
            sunset = sunTimes.set?.format(clockFormat),
            civilDawn = civilTimes.rise?.format(clockFormat),
            civilDusk = civilTimes.set?.format(clockFormat),
            sunAzimuth = normalizeDegrees(sunPos.azimuth),
            sunAltitude = sunPos.altitude,
            sunDirection = directionName(sunPos.azimuth),
            moonPhaseName = phaseName(illumination.closestPhase),
            moonTrend = if (illumination.phase <= 0.0) "渐盈" else "渐亏",
            moonIlluminationPercent = (illumination.fraction * 100.0).toInt().coerceIn(0, 100),
            moonrise = moonTimes.rise?.let { formatFuture(now, it) },
            moonset = moonTimes.set?.let { formatFuture(now, it) },
            moonAzimuth = normalizeDegrees(moonPos.azimuth),
            moonAltitude = moonPos.altitude,
            moonDirection = directionName(moonPos.azimuth),
            upcomingPhases = phases.map { PhaseEvent(it.second, it.third) },
        )
    }

    fun phaseName(phase: MoonPhase.Phase): String = when (phase) {
        MoonPhase.Phase.NEW_MOON -> "新月"
        MoonPhase.Phase.WAXING_CRESCENT -> "娥眉月"
        MoonPhase.Phase.FIRST_QUARTER -> "上弦月"
        MoonPhase.Phase.WAXING_GIBBOUS -> "盈凸月"
        MoonPhase.Phase.FULL_MOON -> "满月"
        MoonPhase.Phase.WANING_GIBBOUS -> "亏凸月"
        MoonPhase.Phase.LAST_QUARTER -> "下弦月"
        MoonPhase.Phase.WANING_CRESCENT -> "残月"
    }

    fun directionName(degrees: Double): String {
        val names = arrayOf("北", "东北", "东", "东南", "南", "西南", "西", "西北")
        val normalized = ((degrees % 360.0) + 360.0) % 360.0
        val index = Math.round(normalized / 45.0).toInt() % 8
        return names[index]
    }

    private fun normalizeDegrees(value: Double): Int {
        val normalized = ((value % 360.0) + 360.0) % 360.0
        return Math.round(normalized).toInt() % 360
    }

    private fun formatFuture(now: ZonedDateTime, target: ZonedDateTime): String =
        if (target.toLocalDate() == now.toLocalDate()) target.format(clockFormat)
        else target.format(eventFormat)
}