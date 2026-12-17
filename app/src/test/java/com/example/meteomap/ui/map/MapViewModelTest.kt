package com.example.meteomap.ui.map

import com.example.meteomap.data.repository.MeteoRepository
import com.example.meteomap.domain.model.PlaceForecast
import com.example.meteomap.domain.model.PlaceHistory
import com.example.meteomap.domain.model.UnauthorizedException
import com.example.meteomap.domain.model.WeatherPlace
import com.example.meteomap.testing.FakeAuthSessionProvider
import com.example.meteomap.testing.FakeAuthSessionProvider.Companion.USER_A
import com.example.meteomap.testing.FakeAuthSessionProvider.Companion.USER_B
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MapViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    /** Repository whose place loads stay in flight until the test completes them. */
    private class GatedRepository : MeteoRepository {
        val pending = mutableListOf<CompletableDeferred<Result<List<WeatherPlace>>>>()

        override suspend fun fetchPlaces(): Result<List<WeatherPlace>> {
            val call = CompletableDeferred<Result<List<WeatherPlace>>>()
            pending += call
            return call.await()
        }

        override suspend fun fetchPlaceForecast(placeCode: String): Result<PlaceForecast> =
            CompletableDeferred<Result<PlaceForecast>>().await()

        override suspend fun fetchPlaceHistory(place: WeatherPlace): Result<PlaceHistory?> =
            Result.success(null)
    }

    private fun place(
        code: String,
        name: String = "Place $code",
        division: String = "Division",
        country: String = "LT"
    ) = WeatherPlace(
        code = code,
        name = name,
        administrativeDivision = division,
        countryCode = country,
        latitude = 54.7,
        longitude = 25.3
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun kotlinx.coroutines.test.TestScope.loadedViewModel(
        places: List<WeatherPlace>
    ): MapViewModel {
        val repo = GatedRepository()
        val viewModel = MapViewModel(repo, FakeAuthSessionProvider(USER_A))
        advanceUntilIdle()
        repo.pending.single().complete(Result.success(places))
        advanceUntilIdle()
        return viewModel
    }

    @Test
    fun `loads places for the signed-in user`() = runTest(dispatcher) {
        val viewModel = loadedViewModel(listOf(place("a1")))

        val state = viewModel.uiState.value
        assertFalse(state.isLoadingPlaces)
        assertEquals(listOf("a1"), state.allPlaces.map { it.code })
        assertEquals(listOf("a1"), state.filteredPlaces.map { it.code })
    }

    @Test
    fun `search is accent-insensitive and updates map places and suggestions`() = runTest(dispatcher) {
        val viewModel = loadedViewModel(
            listOf(place("siauliai", "Šiauliai"), place("vilnius", "Vilnius"))
        )

        viewModel.onSearchQueryChange("siaul")

        val state = viewModel.uiState.value
        assertEquals(listOf("siauliai"), state.filteredPlaces.map { it.code })
        assertEquals(listOf("siauliai"), state.suggestions.map { it.code })
    }

    @Test
    fun `country toggle filters and drops a municipality from a deselected country`() =
        runTest(dispatcher) {
            val viewModel = loadedViewModel(
                listOf(
                    place("vilnius", division = "Vilniaus m. sav.", country = "LT"),
                    place("riga", division = "Rīga", country = "LV")
                )
            )
            viewModel.selectAdministrativeDivision("Vilniaus m. sav.")

            viewModel.toggleCountry("LV")

            val state = viewModel.uiState.value
            assertEquals(setOf("LV"), state.filter.countryCodes)
            assertNull(state.filter.administrativeDivision)
            assertEquals(listOf("riga"), state.filteredPlaces.map { it.code })
        }

    @Test
    fun `refresh keeps the active filter applied to the new data`() = runTest(dispatcher) {
        val repo = GatedRepository()
        val viewModel = MapViewModel(repo, FakeAuthSessionProvider(USER_A))
        advanceUntilIdle()
        repo.pending[0].complete(Result.success(listOf(place("a", "Alpha"))))
        advanceUntilIdle()
        viewModel.onSearchQueryChange("beta")

        viewModel.loadPlaces()
        advanceUntilIdle()
        repo.pending[1].complete(Result.success(listOf(place("a", "Alpha"), place("b", "Beta"))))
        advanceUntilIdle()

        assertEquals(listOf("b"), viewModel.uiState.value.filteredPlaces.map { it.code })
    }

    @Test
    fun `sign-out mid-flight cancels the load and its late result is never shown`() = runTest(dispatcher) {
        val auth = FakeAuthSessionProvider(USER_A)
        val repo = GatedRepository()
        val viewModel = MapViewModel(repo, auth)
        advanceUntilIdle()

        auth.setUser(null)
        advanceUntilIdle()
        repo.pending.single().complete(Result.success(listOf(place("a1"))))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.allPlaces.isEmpty())
        assertFalse(state.isLoadingPlaces)
    }

    @Test
    fun `next user never sees previous user's data, filter or selection`() = runTest(dispatcher) {
        val auth = FakeAuthSessionProvider(USER_A)
        val repo = GatedRepository()
        val viewModel = MapViewModel(repo, auth)
        advanceUntilIdle()
        repo.pending[0].complete(Result.success(listOf(place("a1"))))
        advanceUntilIdle()
        viewModel.onSearchQueryChange("a1")
        viewModel.selectPlace(viewModel.uiState.value.allPlaces.first())

        viewModel.signOut()
        advanceUntilIdle()
        val cleared = viewModel.uiState.value
        assertTrue(cleared.allPlaces.isEmpty())
        assertNull(cleared.selectedPlace)
        assertEquals("", cleared.filter.searchQuery)

        auth.setUser(USER_B)
        advanceUntilIdle()
        assertEquals(2, repo.pending.size)
        repo.pending[1].complete(Result.success(listOf(place("b1"))))
        advanceUntilIdle()

        assertEquals(listOf("b1"), viewModel.uiState.value.allPlaces.map { it.code })
    }

    @Test
    fun `Unauthorized result does not sign out whoever is currently logged in`() = runTest(dispatcher) {
        val auth = FakeAuthSessionProvider(USER_A)
        val repo = GatedRepository()
        val viewModel = MapViewModel(repo, auth)
        advanceUntilIdle()

        repo.pending.single().complete(Result.failure(UnauthorizedException()))
        advanceUntilIdle()

        assertEquals(0, auth.signOutCalls)
        assertFalse(viewModel.uiState.value.isLoadingPlaces)
    }

    @Test
    fun `a newer refresh supersedes an older in-flight one`() = runTest(dispatcher) {
        val repo = GatedRepository()
        val viewModel = MapViewModel(repo, FakeAuthSessionProvider(USER_A))
        advanceUntilIdle()

        viewModel.loadPlaces()
        advanceUntilIdle()
        repo.pending[1].complete(Result.success(listOf(place("new"))))
        repo.pending[0].complete(Result.success(listOf(place("stale"))))
        advanceUntilIdle()

        assertEquals(listOf("new"), viewModel.uiState.value.allPlaces.map { it.code })
    }
}
