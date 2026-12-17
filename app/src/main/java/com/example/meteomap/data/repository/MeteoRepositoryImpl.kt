package com.example.meteomap.data.repository

import com.example.meteomap.data.auth.AuthSessionProvider
import com.example.meteomap.data.remote.ConnectivityChecker
import com.example.meteomap.data.remote.MeteoApiService
import com.example.meteomap.data.remote.ObservationDto
import com.example.meteomap.data.remote.StationDto
import com.example.meteomap.domain.model.ApiException
import com.example.meteomap.domain.model.NoInternetException
import com.example.meteomap.domain.model.UnauthorizedException
import com.example.meteomap.domain.model.WeatherObservation
import com.example.meteomap.domain.model.WeatherStation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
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

    override suspend fun fetchStationsWithLatestObservations(): Result<List<WeatherStation>> {
        // Data-layer enforcement: never allow API calls when unauthenticated.
        if (!authSessionProvider.isLoggedIn) {
            return Result.failure(UnauthorizedException())
        }

        if (!connectivityChecker.isOnline()) {
            return Result.failure(NoInternetException())
        }

        return try {
            val stations = apiService.getStations()
            val semaphore = Semaphore(permits = MAX_CONCURRENT_OBSERVATION_CALLS)

            val stationsWithObservations = supervisorScope {
                stations.map { station ->
                    async {
                        semaphore.withPermit {
                            fetchStationObservationSafely(station)
                        }
                    }
                }.awaitAll()
            }

            Result.success(stationsWithObservations)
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

    private suspend fun fetchStationObservationSafely(station: StationDto): WeatherStation {
        val latestObs = try {
            apiService.getLatestObservations(station.code).observations.lastOrNull()?.toDomain()
        } catch (e: CancellationException) {
            throw e
        } catch (e: UnauthorizedException) {
            // Propagate auth failures immediately instead of swallowing them per-station.
            throw e
        } catch (_: Exception) {
            null
        }

        return WeatherStation(
            code = station.code,
            name = station.name,
            latitude = station.coordinates.latitude,
            longitude = station.coordinates.longitude,
            latestObservation = latestObs
        )
    }

    private fun ObservationDto.toDomain(): WeatherObservation = WeatherObservation(
        observationTimeUtc = observationTimeUtc,
        airTemperature = airTemperature,
        feelsLikeTemperature = feelsLikeTemperature,
        windSpeed = windSpeed,
        windGust = windGust,
        windDirection = windDirection,
        cloudCover = cloudCover,
        seaLevelPressure = seaLevelPressure,
        relativeHumidity = relativeHumidity,
        precipitation = precipitation,
        conditionCode = conditionCode
    )

    private companion object {
        const val MAX_CONCURRENT_OBSERVATION_CALLS = 6
    }
}
