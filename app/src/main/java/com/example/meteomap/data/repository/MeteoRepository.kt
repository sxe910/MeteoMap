package com.example.meteomap.data.repository

import com.example.meteomap.domain.model.WeatherStation

interface MeteoRepository {
    suspend fun fetchStationsWithLatestObservations(): Result<List<WeatherStation>>
}
