package com.example.meteomap.data.repository

import com.example.meteomap.data.auth.AuthSessionProvider
import com.example.meteomap.data.remote.ConnectivityChecker
import com.example.meteomap.data.remote.ForecastTimestampDto
import com.example.meteomap.data.remote.MeteoApiService
import com.example.meteomap.data.remote.ObservationDto
import com.example.meteomap.data.remote.PlaceDto
import com.example.meteomap.data.remote.StationDto
import com.example.meteomap.domain.model.ApiException
import com.example.meteomap.domain.model.ForecastTimestamp
import com.example.meteomap.domain.model.NoInternetException
import com.example.meteomap.domain.model.PlaceForecast
import com.example.meteomap.domain.model.PlaceHistory
import com.example.meteomap.domain.model.WeatherObservation
import com.example.meteomap.domain.model.UnauthorizedException
import com.example.meteomap.domain.model.WeatherPlace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MeteoRepositoryImpl @Inject constructor(
    private val authSessionProvider: AuthSessionProvider,
    private val connectivityChecker: ConnectivityChecker,
    private val apiService: MeteoApiService
) : MeteoRepository {

    override suspend fun fetchPlaces(): Result<List<WeatherPlace>> {
        return executeProtectedRequest {
            apiService.getPlaces().map { it.toDomain() }
        }
    }

    override suspend fun fetchPlaceForecast(placeCode: String): Result<PlaceForecast> {
        return executeProtectedRequest {
            val response = apiService.getPlaceLongTermForecast(placeCode)
            PlaceForecast(
                place = response.place.toDomain(),
                forecastCreationTimeUtc = response.forecastCreationTimeUtc,
                timestamps = response.forecastTimestamps.map { it.toDomain() }
            )
        }
    }

    private val stationsLock = Mutex()
    private var cachedStations: List<StationDto>? = null

    override suspend fun fetchPlaceHistory(place: WeatherPlace): Result<PlaceHistory?> {
        return executeProtectedRequest {
            val nearest = stations()
                .map { it to distanceKm(place.latitude, place.longitude, it.coordinates.latitude, it.coordinates.longitude) }
                .minByOrNull { it.second }
                ?.takeIf { it.second <= MAX_STATION_DISTANCE_KM }
                ?: return@executeProtectedRequest null
            val (station, distance) = nearest

            val now = Instant.now()
            val since = now.minusSeconds(HISTORY_HOURS * 3600L)
            val today = LocalDate.now(ZoneOffset.UTC)
            val days = (HISTORY_DAYS downTo 0).map { today.minusDays(it.toLong()).toString() }

            val observations = coroutineScope {
                days.map { day -> async { observationsFor(station.code, day) } }.awaitAll()
            }
                .flatten()
                .filter { obs -> parseUtc(obs.observationTimeUtc)?.let { it in since..now } == true }
                .sortedBy { it.observationTimeUtc }
                .map { it.toDomain() }

            PlaceHistory(stationName = station.name, distanceKm = distance, observations = observations)
        }
    }

    private suspend fun stations(): List<StationDto> = stationsLock.withLock {
        cachedStations ?: apiService.getStations().also { cachedStations = it }
    }

    /** A day with no published data yet (e.g. just after midnight UTC) comes back as 404. */
    private suspend fun observationsFor(stationCode: String, day: String): List<ObservationDto> =
        try {
            apiService.getStationObservations(stationCode, day).observations
        } catch (e: HttpException) {
            if (e.code() == 404) emptyList() else throw e
        }

    private suspend fun <T> executeProtectedRequest(block: suspend () -> T): Result<T> {
        // Data-layer enforcement: never allow API calls when unauthenticated.
        // The request is bound to the session (uid) that started it.
        val sessionUid = authSessionProvider.currentUser?.uid
            ?: return Result.failure(UnauthorizedException())

        if (!connectivityChecker.isOnline()) {
            return Result.failure(NoInternetException())
        }

        return try {
            val data = block()
            // Never return data if the user signed out, or a different user signed in,
            // while the request was in flight.
            if (authSessionProvider.currentUser?.uid != sessionUid) {
                throw UnauthorizedException("Auth session ended while weather data was loading.")
            }
            Result.success(data)
        } catch (e: CancellationException) {
            throw e
        } catch (e: UnauthorizedException) {
            Result.failure(e)
        } catch (e: NoInternetException) {
            Result.failure(e)
        } catch (e: UnknownHostException) {
            Result.failure(NoInternetException())
        } catch (e: ConnectException) {
            Result.failure(NoInternetException())
        } catch (e: SocketTimeoutException) {
            Result.failure(NoInternetException("Connection timed out. Please try again."))
        } catch (e: HttpException) {
            Result.failure(
                ApiException(
                    statusCode = e.code(),
                    message = "Weather API error (${e.code()}): ${e.message()}"
                )
            )
        } catch (e: Exception) {
            Result.failure(
                ApiException(message = e.message ?: "Unexpected error loading weather data.")
            )
        }
    }

    private fun PlaceDto.toDomain(): WeatherPlace = WeatherPlace(
        code = code,
        name = name,
        administrativeDivision = administrativeDivision,
        countryCode = countryCode,
        latitude = coordinates.latitude,
        longitude = coordinates.longitude
    )

    private fun ForecastTimestampDto.toDomain(): ForecastTimestamp = ForecastTimestamp(
        forecastTimeUtc = forecastTimeUtc,
        airTemperature = airTemperature,
        feelsLikeTemperature = feelsLikeTemperature,
        windSpeed = windSpeed,
        windGust = windGust,
        windDirection = windDirection,
        cloudCover = cloudCover,
        seaLevelPressure = seaLevelPressure,
        relativeHumidity = relativeHumidity,
        totalPrecipitation = totalPrecipitation,
        conditionCode = conditionCode
    )

    private fun ObservationDto.toDomain(): WeatherObservation = WeatherObservation(
        observationTimeUtc = observationTimeUtc,
        airTemperature = airTemperature,
        windSpeed = windSpeed,
        windGust = windGust,
        precipitation = precipitation
    )

    private companion object {
        /** Farther than this, a station's readings don't describe the place well. */
        const val MAX_STATION_DISTANCE_KM = 40.0
        const val HISTORY_DAYS = 3
        const val HISTORY_HOURS = 72
        val UTC_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

        fun parseUtc(text: String): Instant? =
            runCatching { LocalDateTime.parse(text, UTC_FORMAT).toInstant(ZoneOffset.UTC) }.getOrNull()

        fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
            return 2 * 6371.0 * asin(sqrt(a))
        }
    }
}
