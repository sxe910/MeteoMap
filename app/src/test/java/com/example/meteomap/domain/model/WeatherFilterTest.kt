package com.example.meteomap.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherFilterTest {

    private fun stationWith(temp: Double?, conditionCode: String?): WeatherStation {
        return WeatherStation(
            code = "test-ams",
            name = "Test AMS",
            latitude = 54.7,
            longitude = 25.3,
            latestObservation = WeatherObservation(
                observationTimeUtc = "2026-12-17 10:00:00",
                airTemperature = temp,
                feelsLikeTemperature = temp,
                windSpeed = 3.0,
                windGust = 5.0,
                windDirection = 180,
                cloudCover = 50,
                seaLevelPressure = 1012.0,
                relativeHumidity = 80,
                precipitation = 0.0,
                conditionCode = conditionCode
            )
        )
    }

    @Test
    fun `matches condition category correctly`() {
        val rainyStation = stationWith(temp = 8.0, conditionCode = "light-rain")
        val clearStation = stationWith(temp = 12.0, conditionCode = "clear")

        val rainFilter = WeatherFilter(conditionCategory = WeatherConditionCategory.RAIN)

        assertTrue(rainFilter.matches(rainyStation))
        assertFalse(rainFilter.matches(clearStation))
    }

    @Test
    fun `matches temperature range and combined criteria`() {
        val coldClear = stationWith(temp = -5.0, conditionCode = "clear")
        val mildClear = stationWith(temp = 15.0, conditionCode = "clear")
        val mildRain = stationWith(temp = 15.0, conditionCode = "rain")

        val filter = WeatherFilter(
            conditionCategory = WeatherConditionCategory.CLEAR,
            minTemperature = 5.0,
            maxTemperature = 20.0
        )

        assertFalse(filter.matches(coldClear))
        assertTrue(filter.matches(mildClear))
        assertFalse(filter.matches(mildRain))
    }
}
