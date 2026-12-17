package com.example.meteomap.data.repository

import com.example.meteomap.domain.model.PlaceForecast
import com.example.meteomap.domain.model.PlaceHistory
import com.example.meteomap.domain.model.WeatherPlace

interface MeteoRepository {
    suspend fun fetchPlaces(): Result<List<WeatherPlace>>
    suspend fun fetchPlaceForecast(placeCode: String): Result<PlaceForecast>

    /**
     * Past measurements from the nearest weather station, or `null` inside the Result when no
     * station is close enough to stand in for [place].
     */
    suspend fun fetchPlaceHistory(place: WeatherPlace): Result<PlaceHistory?>
}
