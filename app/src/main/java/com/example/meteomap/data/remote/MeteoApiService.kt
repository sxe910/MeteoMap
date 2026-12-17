package com.example.meteomap.data.remote

import retrofit2.http.GET
import retrofit2.http.Path

interface MeteoApiService {

    @GET("v1/stations")
    suspend fun getStations(): List<StationDto>

    @GET("v1/stations/{stationCode}/observations/latest")
    suspend fun getLatestObservations(
        @Path("stationCode") stationCode: String
    ): StationObservationsResponseDto
}
