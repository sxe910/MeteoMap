package com.example.meteomap.data.remote

import kotlinx.serialization.Serializable

@Serializable
data class StationDto(
    val code: String,
    val name: String,
    val coordinates: CoordinatesDto
)

@Serializable
data class CoordinatesDto(
    val latitude: Double,
    val longitude: Double
)

@Serializable
data class StationObservationsResponseDto(
    val station: StationDto,
    val observations: List<ObservationDto> = emptyList()
)

@Serializable
data class ObservationDto(
    val observationTimeUtc: String,
    val airTemperature: Double? = null,
    val feelsLikeTemperature: Double? = null,
    val windSpeed: Double? = null,
    val windGust: Double? = null,
    val windDirection: Int? = null,
    val cloudCover: Int? = null,
    val seaLevelPressure: Double? = null,
    val relativeHumidity: Int? = null,
    val precipitation: Double? = null,
    val conditionCode: String? = null
)
