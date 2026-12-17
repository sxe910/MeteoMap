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

    @GET("v1/stations")
    suspend fun getStations(): List<StationDto>

    /** Hourly measurements for one UTC day, [date] as yyyy-MM-dd. */
    @GET("v1/stations/{stationCode}/observations/{date}")
    suspend fun getStationObservations(
        @Path("stationCode") stationCode: String,
        @Path("date") date: String
    ): StationObservationsResponseDto
}
