package com.example.meteomap.data.repository

import com.example.meteomap.data.remote.ConnectivityChecker
import com.example.meteomap.data.remote.CoordinatesDto
import com.example.meteomap.data.remote.ForecastTimestampDto
import com.example.meteomap.data.remote.MeteoApiService
import com.example.meteomap.data.remote.PlaceDto
import com.example.meteomap.data.remote.PlaceForecastResponseDto
import com.example.meteomap.domain.model.NoInternetException
import com.example.meteomap.domain.model.UnauthorizedException
import com.example.meteomap.testing.FakeAuthSessionProvider
import com.example.meteomap.testing.FakeAuthSessionProvider.Companion.USER_A
import com.example.meteomap.testing.FakeAuthSessionProvider.Companion.USER_B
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

    private lateinit var authSessionProvider: FakeAuthSessionProvider
    private lateinit var connectivityChecker: ConnectivityChecker
    private lateinit var apiService: MeteoApiService
    private lateinit var repository: MeteoRepositoryImpl

    private val placeDto = PlaceDto(
        code = "kaunas",
        name = "Kaunas",
        administrativeDivision = "Kauno miesto savivaldybė",
        countryCode = "LT",
        coordinates = CoordinatesDto(54.8985, 23.9036)
    )

    private val forecastDto = PlaceForecastResponseDto(
        place = placeDto,
        forecastType = "long-term",
        forecastCreationTimeUtc = "2026-12-17 12:00:00",
        forecastTimestamps = listOf(
            ForecastTimestampDto(
                forecastTimeUtc = "2026-12-17 13:00:00",
                airTemperature = 3.1,
                conditionCode = "clear"
            )
        )
    )

    @Before
    fun setUp() {
        authSessionProvider = FakeAuthSessionProvider()
        connectivityChecker = mockk()
        every { connectivityChecker.isOnline() } returns true
        apiService = mockk()
        repository = MeteoRepositoryImpl(authSessionProvider, connectivityChecker, apiService)
    }

    @Test
    fun `fetchPlaces returns UnauthorizedException without calling API when not logged in`() = runTest {
        val result = repository.fetchPlaces()

        assertTrue(result.exceptionOrNull() is UnauthorizedException)
        coVerify(exactly = 0) { apiService.getPlaces() }
    }

    @Test
    fun `fetchPlaceForecast returns UnauthorizedException without calling API when not logged in`() =
        runTest {
            val result = repository.fetchPlaceForecast("kaunas")

            assertTrue(result.exceptionOrNull() is UnauthorizedException)
            coVerify(exactly = 0) { apiService.getPlaceLongTermForecast(any()) }
        }

    @Test
    fun `fetchPlaces returns NoInternetException without calling API when offline`() = runTest {
        authSessionProvider.setUser(USER_A)
        every { connectivityChecker.isOnline() } returns false

        val result = repository.fetchPlaces()

        assertTrue(result.exceptionOrNull() is NoInternetException)
        coVerify(exactly = 0) { apiService.getPlaces() }
    }

    @Test
    fun `fetchPlaces and fetchPlaceForecast succeed when authenticated and online`() = runTest {
        authSessionProvider.setUser(USER_A)
        coEvery { apiService.getPlaces() } returns listOf(placeDto)
        coEvery { apiService.getPlaceLongTermForecast("kaunas") } returns forecastDto

        val placesResult = repository.fetchPlaces()
        val forecastResult = repository.fetchPlaceForecast("kaunas")

        assertEquals("Kaunas", placesResult.getOrThrow().first().name)
        assertEquals(3.1, forecastResult.getOrThrow().timestamps.first().airTemperature)
    }

    @Test
    fun `sign-out while places are loading returns Unauthorized instead of data`() = runTest {
        authSessionProvider.setUser(USER_A)
        coEvery { apiService.getPlaces() } answers {
            authSessionProvider.setUser(null)
            listOf(placeDto)
        }

        val result = repository.fetchPlaces()

        assertTrue(result.exceptionOrNull() is UnauthorizedException)
    }

    @Test
    fun `account switch while a forecast is loading never hands it to the new user`() = runTest {
        authSessionProvider.setUser(USER_A)
        coEvery { apiService.getPlaceLongTermForecast("kaunas") } answers {
            // A signs out and B signs in before A's response is delivered.
            authSessionProvider.setUser(USER_B)
            forecastDto
        }

        val result = repository.fetchPlaceForecast("kaunas")

        assertTrue(result.exceptionOrNull() is UnauthorizedException)
    }

    @Test
    fun `Unauthorized from the network interceptor is passed through unchanged`() = runTest {
        authSessionProvider.setUser(USER_A)
        coEvery { apiService.getPlaces() } throws UnauthorizedException()

        val result = repository.fetchPlaces()

        assertTrue(result.exceptionOrNull() is UnauthorizedException)
    }
}
