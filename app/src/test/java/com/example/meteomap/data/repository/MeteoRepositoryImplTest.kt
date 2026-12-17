package com.example.meteomap.data.repository

import com.example.meteomap.data.auth.AuthSessionProvider
import com.example.meteomap.data.remote.ConnectivityChecker
import com.example.meteomap.data.remote.CoordinatesDto
import com.example.meteomap.data.remote.MeteoApiService
import com.example.meteomap.data.remote.ObservationDto
import com.example.meteomap.data.remote.StationDto
import com.example.meteomap.data.remote.StationObservationsResponseDto
import com.example.meteomap.domain.model.NoInternetException
import com.example.meteomap.domain.model.UnauthorizedException
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MeteoRepositoryImplTest {

    private lateinit var authSessionProvider: AuthSessionProvider
    private lateinit var connectivityChecker: ConnectivityChecker
    private lateinit var apiService: MeteoApiService
    private lateinit var repository: MeteoRepositoryImpl

    @Before
    fun setUp() {
        authSessionProvider = mockk()
        connectivityChecker = mockk()
        apiService = mockk()
        repository = MeteoRepositoryImpl(authSessionProvider, connectivityChecker, apiService)
    }

    @Test
    fun `returns UnauthorizedException without calling API when not logged in`() = runTest {
        every { authSessionProvider.isLoggedIn } returns false
        every { connectivityChecker.isOnline() } returns true

        val result = repository.fetchStationsWithLatestObservations()

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is UnauthorizedException)
        coVerify(exactly = 0) { apiService.getStations() }
    }

    @Test
    fun `returns NoInternetException without calling API when offline`() = runTest {
        every { authSessionProvider.isLoggedIn } returns true
        every { connectivityChecker.isOnline() } returns false

        val result = repository.fetchStationsWithLatestObservations()

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is NoInternetException)
        coVerify(exactly = 0) { apiService.getStations() }
    }

    @Test
    fun `fetches stations and latest observations when authenticated and online`() = runTest {
        every { authSessionProvider.isLoggedIn } returns true
        every { connectivityChecker.isOnline() } returns true

        val station = StationDto(
            code = "vilniaus-ams",
            name = "Vilniaus AMS",
            coordinates = CoordinatesDto(54.62599, 25.10706)
        )
        coEvery { apiService.getStations() } returns listOf(station)
        coEvery { apiService.getLatestObservations("vilniaus-ams") } returns StationObservationsResponseDto(
            station = station,
            observations = listOf(
                ObservationDto(
                    observationTimeUtc = "2026-12-17 10:00:00",
                    airTemperature = 2.5,
                    conditionCode = "clear"
                )
            )
        )

        val result = repository.fetchStationsWithLatestObservations()

        assertTrue(result.isSuccess)
        val stations = result.getOrThrow()
        assertEquals(1, stations.size)
        assertEquals("Vilniaus AMS", stations.first().name)
        assertEquals(2.5, stations.first().latestObservation?.airTemperature)
    }
}
