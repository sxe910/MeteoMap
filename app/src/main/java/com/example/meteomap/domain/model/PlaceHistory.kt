package com.example.meteomap.domain.model

/** One hourly measurement from a weather station. */
data class WeatherObservation(
    val observationTimeUtc: String,
    val airTemperature: Double?,
    val windSpeed: Double?,
    val windGust: Double?,
    val precipitation: Double?
)

/** Recent measurements from the station nearest to a place. */
data class PlaceHistory(
    val stationName: String,
    val distanceKm: Double,
    val observations: List<WeatherObservation>
)
