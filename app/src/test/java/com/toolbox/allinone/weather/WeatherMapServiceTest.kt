package com.toolbox.allinone.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherMapServiceTest {
    @Test
    fun cacheRoundTripKeepsExpandedMetrics() {
        val point = WeatherMapPoint(
            province = "北京", city = "北京", lat = 39.9, lon = 116.4,
            temp = 5.0, humidity = 40, visibilityKm = 18.5, rain = 0.2,
            showers = 0.1, snowfall = 0.0, surfacePressure = 1008.0, isDay = 1,
        )
        val raw = WeatherMapService.encode(WeatherMapSnapshot(updatedAt = 123L, points = listOf(point)))
        val decoded = WeatherMapService.decode(raw)
        assertEquals(1, decoded.points.size)
        assertEquals(18.5, decoded.points[0].visibilityKm, 0.001)
        assertEquals(0.2, decoded.points[0].rain, 0.001)
        assertEquals(1008.0, decoded.points[0].surfacePressure, 0.001)
        assertTrue(decoded.points[0].isDay == 1)
    }
}
