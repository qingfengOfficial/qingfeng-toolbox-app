package com.toolbox.allinone.weather

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 用真实接口抓取的响应样本验证国内天气接口解析器的字段完整性。 */
class PublicWeatherApiTest {
    private val city = CityInfo(name = "赣州", province = "江西", lat = 25.83, lon = 114.93)

    private fun fixture(name: String): JSONObject {
        val stream = javaClass.classLoader!!.getResourceAsStream("weather/$name")
            ?: error("缺少测试样本 weather/$name")
        return JSONObject(stream.bufferedReader(Charsets.UTF_8).use { it.readText() })
    }

    @Test
    fun parsesAllSectionsFromLiveShapedResponse() {
        val weatherRoot = fixture("cyapi_weather_sample.json")
        val alertRoot = fixture("cyapi_alert_sample.json")
        var weatherCalls = 0
        var alertCalls = 0
        val api = PublicWeatherApi { url ->
            if (url.contains("/alert/location")) {
                alertCalls++
                alertRoot
            } else {
                weatherCalls++
                weatherRoot
            }
        }

        val current = api.current(city)
        assertTrue(current.isValid)
        assertTrue(current.temp in -50..60)
        assertTrue(current.humidity in 0..100)
        assertTrue(current.condition.isNotBlank() && current.condition != "未知")
        assertTrue(current.windDir.isNotBlank())
        assertTrue(current.pressure > 500)

        val hourly = api.hourly(city)
        assertEquals(24, hourly.size)
        assertTrue(hourly.all { it.hour.length == 2 && it.temp in -80..70 })
        assertTrue(hourly.any { it.pop in 0..100 })

        val daily = api.daily(city)
        assertEquals(15, daily.size)
        assertEquals("今天", daily.first().weekDay)
        assertTrue(daily.all { it.date.length == 10 && it.tempMax >= it.tempMin })
        assertTrue(daily.any { it.iconDay > 0 })

        val air = api.airQuality(city)
        assertTrue(air.aqi > 0)
        assertTrue(air.description.contains("中国标准"))
        assertTrue(air.pm25 >= 0 && air.pm10 >= 0)

        val indices = api.lifeIndices(city)
        assertTrue(indices.size >= 3)
        assertTrue(indices.any { it.name == "防晒" })

        val alerts = api.alerts(city)
        assertTrue(alerts.isNotEmpty())
        assertTrue(alerts.first().title.isNotBlank())
        assertTrue(alerts.first().severity >= 0)

        assertEquals("同一城市 10 分钟内天气请求应复用缓存", 1, weatherCalls)
        assertEquals(1, alertCalls)
        assertFalse(air.aqi == 0)
    }

    @Test
    fun missingAlertsArrayWithAdminsMeansNoWarnings() {
        val api = PublicWeatherApi { url ->
            if (url.contains("/alert/location")) {
                JSONObject("""{"admins":[{"name":"章贡区","code":"360702"}]}""")
            } else {
                error("无预警解析不应请求天气接口")
            }
        }
        val alerts = api.alerts(city)
        assertTrue(alerts.isEmpty())
    }

    @Test
    fun malformedAlertResponseWithoutAdminsIsRejected() {
        val api = PublicWeatherApi { JSONObject("""{"status":"error"}""") }
        var failed = false
        try {
            api.alerts(city)
        } catch (_: IllegalStateException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun rejectsInvalidCoordinates() {
        val api = PublicWeatherApi { error("不应发请求") }
        var failed = false
        try {
            api.weatherJson(CityInfo())
        } catch (_: IllegalArgumentException) {
            failed = true
        }
        assertTrue(failed)
    }
}