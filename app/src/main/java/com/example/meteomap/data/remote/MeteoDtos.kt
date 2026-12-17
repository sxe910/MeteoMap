package com.example.meteomap.data.remote

import kotlinx.serialization.Serializable

@Serializable
data class PlaceDto(
    val code: String,
    val name: String,
    val administrativeDivision: String = "",
    val countryCode: String = "",
    val coordinates: CoordinatesDto
)

@Serializable
data class CoordinatesDto(
    val latitude: Double,
    val longitude: Double
)

@Serializable
data class PlaceForecastResponseDto(
    val place: PlaceDto,
    val forecastType: String? = null,
    val forecastCreationTimeUtc: String? = null,
    val forecastTimestamps: List<ForecastTimestampDto> = emptyList()
)

@Serializable
data class ForecastTimestampDto(
    val forecastTimeUtc: String,
    val airTemperature: Double? = null,
    val feelsLikeTemperature: Double? = null,
    val windSpeed: Double? = null,
    val windGust: Double? = null,
    val windDirection: Int? = null,
    val cloudCover: Int? = null,
    val seaLevelPressure: Double? = null,
    val relativeHumidity: Int? = null,
    val totalPrecipitation: Double? = null,
    val conditionCode: String? = null
)

@Serializable
data class StationDto(
    val code: String,
    val name: String,
    val coordinates: CoordinatesDto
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
    val windSpeed: Double? = null,
    val windGust: Double? = null,
    val precipitation: Double? = null
)
