package com.example.meteomap.data.remote

import retrofit2.http.GET
import retrofit2.http.Path

interface MeteoApiService {

    @GET("v1/places")
    suspend fun getPlaces(): List<PlaceDto>

    @GET("v1/places/{placeCode}/forecasts/long-term")
    suspend fun getPlaceLongTermForecast(
        @Path("placeCode") placeCode: String
    ): PlaceForecastResponseDto
}
