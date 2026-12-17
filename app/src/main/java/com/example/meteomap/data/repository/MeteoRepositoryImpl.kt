package com.example.meteomap.data.repository

import com.example.meteomap.data.auth.AuthSessionProvider
import com.example.meteomap.data.remote.ConnectivityChecker
import com.example.meteomap.data.remote.ForecastTimestampDto
import com.example.meteomap.data.remote.MeteoApiService
import com.example.meteomap.data.remote.PlaceDto
import com.example.meteomap.domain.model.ApiException
import com.example.meteomap.domain.model.ForecastTimestamp
import com.example.meteomap.domain.model.NoInternetException
import com.example.meteomap.domain.model.PlaceForecast
import com.example.meteomap.domain.model.UnauthorizedException
import com.example.meteomap.domain.model.WeatherPlace
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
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
}
