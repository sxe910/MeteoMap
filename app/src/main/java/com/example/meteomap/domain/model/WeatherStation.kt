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

data class WeatherObservation(
    val observationTimeUtc: String,
    val airTemperature: Double?,
    val feelsLikeTemperature: Double?,
    val windSpeed: Double?,
    val windGust: Double?,
    val windDirection: Int?,
    val cloudCover: Int?,
    val seaLevelPressure: Double?,
    val relativeHumidity: Int?,
    val precipitation: Double?,
    val conditionCode: String?
) {
    val conditionCategory: WeatherConditionCategory
        get() = WeatherConditionCategory.fromConditionCode(conditionCode)
}

data class WeatherStation(
    val code: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val latestObservation: WeatherObservation?
)

data class WeatherFilter(
    val conditionCategory: WeatherConditionCategory = WeatherConditionCategory.ALL,
    val minTemperature: Double? = null,
    val maxTemperature: Double? = null
) {
    fun matches(station: WeatherStation): Boolean {
        val obs = station.latestObservation
        if (conditionCategory != WeatherConditionCategory.ALL) {
            if (obs == null || obs.conditionCategory != conditionCategory) {
                return false
            }
        }
        if (minTemperature != null) {
            val temp = obs?.airTemperature ?: return false
            if (temp < minTemperature) return false
        }
        if (maxTemperature != null) {
            val temp = obs?.airTemperature ?: return false
            if (temp > maxTemperature) return false
        }
        return true
    }

    val isActive: Boolean
        get() = conditionCategory != WeatherConditionCategory.ALL ||
            minTemperature != null ||
            maxTemperature != null
}
