package com.example.meteomap.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.FilterDrama
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Dehaze
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.meteomap.domain.model.WeatherConditionCategory
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/** Icon for a meteo.lt condition code, a bit finer-grained than [WeatherConditionCategory]. */
fun weatherIcon(conditionCode: String?): ImageVector {
    val code = conditionCode.orEmpty()
    return when {
        code == "clear" -> Icons.Filled.WbSunny
        code == "partly-cloudy" || code.contains("sunny-intervals") -> Icons.Filled.FilterDrama
        code.contains("thunder") -> Icons.Filled.Thunderstorm
        code.contains("snow") -> Icons.Filled.AcUnit
        code.contains("sleet") || code.contains("hail") || code == "freezing-rain" -> Icons.Filled.Grain
        code.contains("rain") -> Icons.Filled.Umbrella
        code == "fog" -> Icons.Filled.Dehaze
        else -> Icons.Filled.Cloud
    }
}

/** Short human label for screen readers and the hero card. */
fun weatherLabel(conditionCode: String?): String =
    conditionCode
        ?.replace('-', ' ')
        ?.replaceFirstChar { it.uppercase() }
        ?: "Unknown"

/** Background gradient for the forecast hero, so the weather reads at a glance. */
fun weatherGradient(category: WeatherConditionCategory): Brush {
    val (top, bottom) = when (category) {
        WeatherConditionCategory.CLEAR -> Color(0xFFFFB347) to Color(0xFFFF7E5F)
        WeatherConditionCategory.RAIN -> Color(0xFF4B79CF) to Color(0xFF2B4C8C)
        WeatherConditionCategory.SNOW -> Color(0xFF8EC5FC) to Color(0xFF6A8DD8)
        WeatherConditionCategory.THUNDER -> Color(0xFF5B4B8A) to Color(0xFF2E2650)
        WeatherConditionCategory.FOG -> Color(0xFF9AA6B8) to Color(0xFF6B778A)
        WeatherConditionCategory.CLOUDY,
        WeatherConditionCategory.ALL -> Color(0xFF6E9BEF) to Color(0xFF4A6FC4)
    }
    return Brush.linearGradient(listOf(top, bottom))
}

/** "12°" — rounded, no unit clutter. */
fun Double?.asDegrees(): String = this?.let { "${it.roundToInt()}°" } ?: "–"

/** ISO-2 country code → flag emoji, e.g. "LT" → 🇱🇹. Falls back to the code. */
fun countryFlag(countryCode: String): String {
    if (countryCode.length != 2 || !countryCode.all { it.isLetter() }) return countryCode
    val base = 0x1F1E6 - 'A'.code
    return countryCode.uppercase().map { String(Character.toChars(base + it.code)) }.joinToString("")
}

private val utcFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
private val hourFormat = DateTimeFormatter.ofPattern("HH:mm")

/** meteo.lt UTC timestamp ("yyyy-MM-dd HH:mm:ss") → Instant, or null if malformed. */
fun utcInstant(text: String): java.time.Instant? = runCatching {
    LocalDateTime.parse(text, utcFormat).toInstant(ZoneOffset.UTC)
}.getOrNull()

/** meteo.lt UTC timestamp → local "HH:mm"; falls back to the raw text. */
fun localHour(forecastTimeUtc: String): String = runCatching {
    LocalDateTime.parse(forecastTimeUtc, utcFormat)
        .atOffset(ZoneOffset.UTC)
        .atZoneSameInstant(ZoneId.systemDefault())
        .format(hourFormat)
}.getOrElse { forecastTimeUtc.takeLast(8).take(5) }
