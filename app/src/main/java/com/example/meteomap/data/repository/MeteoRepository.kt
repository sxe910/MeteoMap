package com.example.meteomap.data.repository

import com.example.meteomap.domain.model.PlaceForecast
import com.example.meteomap.domain.model.WeatherPlace

interface MeteoRepository {
    suspend fun fetchPlaces(): Result<List<WeatherPlace>>
    suspend fun fetchPlaceForecast(placeCode: String): Result<PlaceForecast>
}
