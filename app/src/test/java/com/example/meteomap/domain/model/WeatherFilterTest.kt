package com.example.meteomap.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherFilterTest {

    private val vilnius = WeatherPlace(
        code = "vilnius",
        name = "Vilnius",
        administrativeDivision = "Vilniaus miesto savivaldybė",
        countryCode = "LT",
        latitude = 54.687,
        longitude = 25.283
    )

    private val kaunas = WeatherPlace(
        code = "kaunas",
        name = "Kaunas",
        administrativeDivision = "Kauno miesto savivaldybė",
        countryCode = "LT",
        latitude = 54.898,
        longitude = 23.904
    )

    @Test
    fun `matches search query case-insensitively`() {
        val filter = PlaceFilter(searchQuery = "kaun")
        assertTrue(filter.matches(kaunas))
        assertFalse(filter.matches(vilnius))
    }

    @Test
    fun `matches administrative division and combined query`() {
        val filter = PlaceFilter(
            searchQuery = "viln",
            administrativeDivision = "Vilniaus miesto savivaldybė"
        )
        assertTrue(filter.matches(vilnius))
        assertFalse(filter.matches(kaunas))
    }
}
