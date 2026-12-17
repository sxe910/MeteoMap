package com.example.meteomap.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.meteomap.data.auth.AuthSessionProvider
import com.example.meteomap.data.repository.MeteoRepository
import com.example.meteomap.domain.model.NoInternetException
import com.example.meteomap.domain.model.UnauthorizedException
import com.example.meteomap.domain.model.WeatherConditionCategory
import com.example.meteomap.domain.model.WeatherFilter
import com.example.meteomap.domain.model.WeatherStation
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface MapError {
    val message: String

    data class NoInternet(override val message: String) : MapError
    data class ApiFailure(override val message: String) : MapError
}

data class MapUiState(
    val isLoading: Boolean = false,
    val allStations: List<WeatherStation> = emptyList(),
    val filter: WeatherFilter = WeatherFilter(),
    val selectedStation: WeatherStation? = null,
    val error: MapError? = null
) {
    val filteredStations: List<WeatherStation>
        get() = allStations.filter { filter.matches(it) }
}

@HiltViewModel
class MapViewModel @Inject constructor(
    private val meteoRepository: MeteoRepository,
    private val authSessionProvider: AuthSessionProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(MapUiState())
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    init {
        loadStations()
    }

    fun loadStations() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            meteoRepository.fetchStationsWithLatestObservations()
                .onSuccess { stations ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            allStations = stations,
                            error = null
                        )
                    }
                }
                .onFailure { throwable ->
                    when (throwable) {
                        is UnauthorizedException -> {
                            _uiState.update { it.copy(isLoading = false) }
                            authSessionProvider.signOut()
                        }
                        is NoInternetException -> {
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    error = MapError.NoInternet(
                                        throwable.message ?: "No internet connection."
                                    )
                                )
                            }
                        }
                        else -> {
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    error = MapError.ApiFailure(
                                        throwable.message ?: "Failed to load weather stations."
                                    )
                                )
                            }
                        }
                    }
                }
        }
    }

    fun selectConditionFilter(category: WeatherConditionCategory) {
        _uiState.update {
            it.copy(filter = it.filter.copy(conditionCategory = category))
        }
    }

    fun setTemperatureRange(minTemp: Double?, maxTemp: Double?) {
        _uiState.update {
            it.copy(
                filter = it.filter.copy(
                    minTemperature = minTemp,
                    maxTemperature = maxTemp
                )
            )
        }
    }

    fun clearFilters() {
        _uiState.update { it.copy(filter = WeatherFilter()) }
    }

    fun selectStation(station: WeatherStation?) {
        _uiState.update { it.copy(selectedStation = station) }
    }

    fun signOut() {
        authSessionProvider.signOut()
    }
}
