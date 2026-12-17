package com.example.meteomap.domain.model

enum class WeatherConditionCategory(val label: String) {
    ALL("All"),
    CLEAR("Clear"),
    CLOUDY("Cloudy"),
    RAIN("Rain"),
    SNOW("Snow"),
    THUNDER("Thunder"),
    FOG("Fog");

    companion object {
        fun fromConditionCode(code: String?): WeatherConditionCategory {
            if (code.isNullOrBlank()) return CLOUDY
            return when {
                code == "clear" -> CLEAR
                code.contains("thunder") -> THUNDER
                code.contains("snow") || code.contains("sleet") || code.contains("hail") -> SNOW
                code.contains("rain") -> RAIN
                code == "fog" -> FOG
                code.contains("cloudy") -> CLOUDY
                else -> CLOUDY
            }
        }
    }
}

data class WeatherPlace(
    val code: String,
    val name: String,
    val administrativeDivision: String,
    val countryCode: String,
    val latitude: Double,
    val longitude: Double
)

data class ForecastTimestamp(
    val forecastTimeUtc: String,
    val airTemperature: Double?,
    val feelsLikeTemperature: Double?,
    val windSpeed: Double?,
    val windGust: Double?,
    val windDirection: Int?,
    val cloudCover: Int?,
    val seaLevelPressure: Double?,
    val relativeHumidity: Int?,
    val totalPrecipitation: Double?,
    val conditionCode: String?
) {
    val conditionCategory: WeatherConditionCategory
        get() = WeatherConditionCategory.fromConditionCode(conditionCode)
}

data class PlaceForecast(
    val place: WeatherPlace,
    val forecastCreationTimeUtc: String?,
    val timestamps: List<ForecastTimestamp>
)
