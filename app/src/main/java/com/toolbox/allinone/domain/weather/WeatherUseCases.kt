package com.toolbox.allinone.domain.weather

import com.toolbox.allinone.weather.CityInfo
import com.toolbox.allinone.weather.WeatherData
import com.toolbox.allinone.weather.WeatherService

class WeatherUseCases(private val service: WeatherService) {
    suspend fun refresh(city: CityInfo): WeatherData = service.loadAll(city)
}
