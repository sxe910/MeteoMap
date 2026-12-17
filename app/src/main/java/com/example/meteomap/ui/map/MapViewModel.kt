package com.example.meteomap.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.meteomap.data.auth.AuthSessionProvider
import com.example.meteomap.data.repository.MeteoRepository
import com.example.meteomap.domain.model.NoInternetException
import com.example.meteomap.domain.model.PlaceCatalog
import com.example.meteomap.domain.model.PlaceFilter
import com.example.meteomap.domain.model.PlaceForecast
import com.example.meteomap.domain.model.PlaceHistory
import com.example.meteomap.domain.model.UnauthorizedException
import com.example.meteomap.domain.model.WeatherPlace
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface MapError {
    val message: String

    data class NoInternet(override val message: String) : MapError
    data class ApiFailure(override val message: String) : MapError
}

/** Past measurements for the selected place. */
sealed interface HistoryState {
    data object Idle : HistoryState
    data object Loading : HistoryState
    /** No weather station is close enough to the place. */
    data object NoStationNearby : HistoryState
    data object Failed : HistoryState
    data class Ready(val history: PlaceHistory) : HistoryState
}

data class MapUiState(
    val isLoadingPlaces: Boolean = false,
    val catalog: PlaceCatalog = PlaceCatalog.EMPTY,
    val filter: PlaceFilter = PlaceFilter(),
    /** Places shown on the map. Stored, not a getter, so it isn't recomputed per recomposition. */
    val filteredPlaces: List<WeatherPlace> = emptyList(),
    /** Ranked matches for the search box. */
    val suggestions: List<WeatherPlace> = emptyList(),
    val selectedPlace: WeatherPlace? = null,
    val isLoadingForecast: Boolean = false,
    val selectedForecast: PlaceForecast? = null,
    val forecastError: MapError? = null,
    val history: HistoryState = HistoryState.Idle,
    val placesError: MapError? = null
) {
    val allPlaces: List<WeatherPlace>
        get() = catalog.places
}

@HiltViewModel
class MapViewModel @Inject constructor(
    private val meteoRepository: MeteoRepository,
    private val authSessionProvider: AuthSessionProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(MapUiState())
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    private var placesJob: Job? = null
    private var forecastJob: Job? = null
    private var historyJob: Job? = null

    init {
        // MainActivity has no NavHost, so this ViewModel is Activity-scoped and outlives
        // a single auth session. Bind its state to the signed-in user: wipe everything
        // (and cancel in-flight loads) on sign-out, and load fresh data for each new user.
        viewModelScope.launch {
            authSessionProvider.authState
                .map { it?.uid }
                .distinctUntilChanged()
                .collect { uid ->
                    resetSessionState()
                    if (uid != null) loadPlaces()
                }
        }
    }

    fun loadPlaces() {
        // A newer load supersedes an older one, so a slow stale response can't win.
        placesJob?.cancel()
        placesJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPlaces = true, placesError = null) }
            meteoRepository.fetchPlaces()
                .onSuccess { places ->
                    _uiState.update {
                        it.copy(isLoadingPlaces = false, catalog = PlaceCatalog(places))
                            .withFilter(it.filter)
                    }
                }
                .onFailure { throwable ->
                    handleFailure(throwable) { mapError ->
                        _uiState.update { it.copy(isLoadingPlaces = false, placesError = mapError) }
                    }
                }
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.withFilter(it.filter.copy(searchQuery = query)) }
    }

    fun selectAdministrativeDivision(division: String?) {
        _uiState.update { it.withFilter(it.filter.copy(administrativeDivision = division)) }
    }

    fun toggleCountry(countryCode: String) {
        _uiState.update { state ->
            val codes = state.filter.countryCodes
            val updated = if (countryCode in codes) codes - countryCode else codes + countryCode
            // A municipality from a country that is no longer selected would match nothing.
            val division = state.filter.administrativeDivision?.takeIf { selected ->
                updated.isEmpty() || state.catalog.places.any {
                    it.administrativeDivision == selected && it.countryCode in updated
                }
            }
            state.withFilter(state.filter.copy(countryCodes = updated, administrativeDivision = division))
        }
    }

    fun clearFilters() {
        _uiState.update { it.withFilter(PlaceFilter()) }
    }

    fun selectPlace(place: WeatherPlace?) {
        forecastJob?.cancel()
        historyJob?.cancel()
        if (place == null) {
            _uiState.update {
                it.copy(
                    selectedPlace = null,
                    isLoadingForecast = false,
                    selectedForecast = null,
                    forecastError = null,
                    history = HistoryState.Idle
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                selectedPlace = place,
                isLoadingForecast = true,
                selectedForecast = null,
                forecastError = null
            )
        }
        loadForecastForPlace(place.code)
        loadHistoryForPlace(place)
    }

    fun retryForecast() {
        val code = _uiState.value.selectedPlace?.code ?: return
        forecastJob?.cancel()
        _uiState.update { it.copy(isLoadingForecast = true, forecastError = null) }
        loadForecastForPlace(code)
        val place = _uiState.value.selectedPlace
        if (place != null && _uiState.value.history is HistoryState.Failed) loadHistoryForPlace(place)
    }

    fun retryHistory() {
        _uiState.value.selectedPlace?.let(::loadHistoryForPlace)
    }

    private fun loadHistoryForPlace(place: WeatherPlace) {
        historyJob?.cancel()
        _uiState.update { it.copy(history = HistoryState.Loading) }
        historyJob = viewModelScope.launch {
            val result = meteoRepository.fetchPlaceHistory(place)
            // History is a nice-to-have: a failure never touches the forecast state.
            _uiState.update {
                it.copy(
                    history = result.fold(
                        onSuccess = { history ->
                            if (history == null || history.observations.isEmpty()) {
                                HistoryState.NoStationNearby
                            } else {
                                HistoryState.Ready(history)
                            }
                        },
                        onFailure = { HistoryState.Failed }
                    )
                )
            }
        }
    }

    private fun loadForecastForPlace(placeCode: String) {
        forecastJob = viewModelScope.launch {
            meteoRepository.fetchPlaceForecast(placeCode)
                .onSuccess { forecast ->
                    _uiState.update {
                        it.copy(
                            isLoadingForecast = false,
                            selectedForecast = forecast,
                            forecastError = null
                        )
                    }
                }
                .onFailure { throwable ->
                    handleFailure(throwable) { mapError ->
                        _uiState.update {
                            it.copy(isLoadingForecast = false, forecastError = mapError)
                        }
                    }
                }
        }
    }

    private fun handleFailure(throwable: Throwable, onMapped: (MapError) -> Unit) {
        when (throwable) {
            // The session ended or changed mid-flight. Don't call signOut() here: after an
            // account switch that would log out the *new* user. The authState collector
            // in init already resets this screen.
            is UnauthorizedException -> {
                _uiState.update { it.copy(isLoadingPlaces = false, isLoadingForecast = false) }
            }
            is NoInternetException -> {
                onMapped(MapError.NoInternet(throwable.message ?: "No internet connection."))
            }
            else -> {
                onMapped(MapError.ApiFailure(throwable.message ?: "Failed to load weather data."))
            }
        }
    }

    fun signOut() {
        resetSessionState()
        authSessionProvider.signOut()
    }

    private fun resetSessionState() {
        placesJob?.cancel()
        forecastJob?.cancel()
        historyJob?.cancel()
        placesJob = null
        forecastJob = null
        historyJob = null
        _uiState.value = MapUiState()
    }

    private fun MapUiState.withFilter(filter: PlaceFilter): MapUiState = copy(
        filter = filter,
        filteredPlaces = catalog.filter(filter),
        suggestions = catalog.suggestions(filter)
    )
}
