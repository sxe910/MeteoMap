package com.example.meteomap.ui.map

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.meteomap.domain.model.FacetCount
import com.example.meteomap.domain.model.PlaceFilter
import com.example.meteomap.domain.model.PlaceForecast
import com.example.meteomap.domain.model.SearchText
import com.example.meteomap.domain.model.WeatherPlace

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    userEmail: String,
    viewModel: MapViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    var showDivisionDialog by remember { mutableStateOf(false) }
    var searchFocused by remember { mutableStateOf(false) }

    val selectPlace: (WeatherPlace) -> Unit = { place ->
        focusManager.clearFocus()
        viewModel.selectPlace(place)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "MeteoMap",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (userEmail.isNotBlank()) {
                            Text(
                                text = userEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = viewModel::loadPlaces,
                        enabled = !uiState.isLoadingPlaces
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh places")
                    }
                    IconButton(onClick = viewModel::signOut) {
                        Icon(
                            Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Log out"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PlaceSearchAndFilterBar(
                filter = uiState.filter,
                matchingCount = uiState.filteredPlaces.size,
                totalCount = uiState.allPlaces.size,
                countries = uiState.catalog.countries,
                onSearchQueryChange = viewModel::onSearchQueryChange,
                onSearchFocusChange = { searchFocused = it },
                onSearchSubmit = { focusManager.clearFocus() },
                onToggleCountry = viewModel::toggleCountry,
                onOpenDivisionPicker = { showDivisionDialog = true },
                onClearFilters = viewModel::clearFilters
            )

            // Everything below the filter bar overlays the map, so nothing resizes it.
            Box(modifier = Modifier.fillMaxSize()) {
                PlacesMap(
                    places = uiState.filteredPlaces,
                    filter = uiState.filter,
                    selectedPlace = uiState.selectedPlace,
                    onPlaceSelected = selectPlace,
                    modifier = Modifier.fillMaxSize()
                )

                if (uiState.isLoadingPlaces && uiState.allPlaces.isNotEmpty()) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                    )
                }

                if (searchFocused && uiState.suggestions.isNotEmpty()) {
                    SearchSuggestions(
                        suggestions = uiState.suggestions,
                        onSelect = selectPlace,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }

                if (uiState.isLoadingPlaces && uiState.allPlaces.isEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Loading places...",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                uiState.placesError?.let { error ->
                    ErrorOverlay(
                        error = error,
                        hasExistingData = uiState.allPlaces.isNotEmpty(),
                        onRetry = viewModel::loadPlaces,
                        modifier = Modifier.align(
                            if (uiState.allPlaces.isEmpty()) Alignment.Center else Alignment.BottomCenter
                        )
                    )
                }

                if (!uiState.isLoadingPlaces &&
                    uiState.placesError == null &&
                    uiState.allPlaces.isNotEmpty() &&
                    uiState.filteredPlaces.isEmpty()
                ) {
                    Card(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "No places match the active filters.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = viewModel::clearFilters) {
                                Text("Reset")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDivisionDialog) {
        DivisionPickerDialog(
            divisions = remember(uiState.catalog, uiState.filter.countryCodes) {
                uiState.catalog.divisions(uiState.filter.countryCodes)
            },
            selectedDivision = uiState.filter.administrativeDivision,
            onDismiss = { showDivisionDialog = false },
            onSelect = { division ->
                viewModel.selectAdministrativeDivision(division)
                showDivisionDialog = false
            }
        )
    }

    uiState.selectedPlace?.let { place ->
        ModalBottomSheet(
            onDismissRequest = { viewModel.selectPlace(null) }
        ) {
            PlaceForecastSheetContent(
                place = place,
                isLoading = uiState.isLoadingForecast,
                forecast = uiState.selectedForecast,
                error = uiState.forecastError,
                onRetry = viewModel::retryForecast
            )
        }
    }
}

@Composable
private fun PlaceSearchAndFilterBar(
    filter: PlaceFilter,
    matchingCount: Int,
    totalCount: Int,
    countries: List<FacetCount>,
    onSearchQueryChange: (String) -> Unit,
    onSearchFocusChange: (Boolean) -> Unit,
    onSearchSubmit: () -> Unit,
    onToggleCountry: (String) -> Unit,
    onOpenDivisionPicker: () -> Unit,
    onClearFilters: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        OutlinedTextField(
            value = filter.searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search place or municipality...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (filter.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { onSearchFocusChange(it.isFocused) }
        )

        LazyRow(
            contentPadding = PaddingValues(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                Text(
                    text = if (totalCount > 0) "$matchingCount / $totalCount" else "–",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(end = 4.dp)
                )
            }

            if (countries.size > 1) {
                items(countries, key = { it.value }) { country ->
                    FilterChip(
                        selected = country.value in filter.countryCodes,
                        onClick = { onToggleCountry(country.value) },
                        label = { Text("${country.value} · ${country.count}") }
                    )
                }
            }

            item {
                FilterChip(
                    selected = !filter.administrativeDivision.isNullOrBlank(),
                    onClick = onOpenDivisionPicker,
                    label = {
                        Text(
                            text = filter.administrativeDivision ?: "Municipality",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.LocationCity,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
            }

            if (filter.isActive) {
                item {
                    TextButton(onClick = onClearFilters) {
                        Icon(
                            imageVector = Icons.Default.FilterAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Clear")
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSuggestions(
    suggestions: List<WeatherPlace>,
    onSelect: (WeatherPlace) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column {
            suggestions.forEachIndexed { index, place ->
                if (index > 0) HorizontalDivider()
                ListItem(
                    headlineContent = {
                        Text(place.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    supportingContent = {
                        Text(
                            text = listOf(place.administrativeDivision, place.countryCode)
                                .filter { it.isNotBlank() }
                                .joinToString(" · "),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingContent = { Icon(Icons.Default.Place, contentDescription = null) },
                    modifier = Modifier.clickable { onSelect(place) }
                )
            }
        }
    }
}

@Composable
private fun DivisionPickerDialog(
    divisions: List<FacetCount>,
    selectedDivision: String?,
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(divisions, search) {
        val query = SearchText.normalize(search)
        if (query.isEmpty()) divisions
        else divisions.filter { query in SearchText.normalize(it.value) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Municipality") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Filter municipalities...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                ) {
                    item {
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = "All municipalities",
                                    fontWeight = if (selectedDivision == null) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            modifier = Modifier.clickable { onSelect(null) }
                        )
                    }
                    items(filtered, key = { it.value }) { division ->
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = division.value,
                                    fontWeight = if (division.value == selectedDivision) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            trailingContent = {
                                Text(
                                    text = division.count.toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            modifier = Modifier.clickable { onSelect(division.value) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun ErrorOverlay(
    error: MapError,
    hasExistingData: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val icon = when (error) {
        is MapError.NoInternet -> Icons.Default.WifiOff
        is MapError.ApiFailure -> Icons.Default.CloudOff
    }
    val title = when (error) {
        is MapError.NoInternet -> "No Internet Connection"
        is MapError.ApiFailure -> "Weather API Error"
    }

    if (hasExistingData) {
        Card(
            modifier = modifier.padding(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer
            )
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = error.message,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onRetry) {
                    Text("Retry")
                }
            }
        }
    } else {
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = error.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(onClick = onRetry) {
                    Text("Retry")
                }
            }
        }
    }
}

@Composable
private fun PlaceForecastSheetContent(
    place: WeatherPlace,
    isLoading: Boolean,
    forecast: PlaceForecast?,
    error: MapError?,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp)
    ) {
        Text(
            text = place.name,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        if (place.administrativeDivision.isNotBlank()) {
            Text(
                text = place.administrativeDivision,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = "${place.code} • ${"%.4f".format(place.latitude)}, ${"%.4f".format(place.longitude)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(16.dp))

        when {
            isLoading -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Loading forecast...")
                }
            }
            error != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = error.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = onRetry) {
                        Text("Retry")
                    }
                }
            }
            forecast == null || forecast.timestamps.isEmpty() -> {
                Text(
                    text = "No forecast data available for this place.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            else -> {
                val current = forecast.timestamps.first()
                DetailRow("Condition", "${current.conditionCategory.label} (${current.conditionCode ?: "unknown"})")
                DetailRow("Temperature", current.airTemperature?.let { "$it °C" } ?: "N/A")
                DetailRow("Feels Like", current.feelsLikeTemperature?.let { "$it °C" } ?: "N/A")
                DetailRow("Wind Speed", current.windSpeed?.let { "$it m/s" } ?: "N/A")
                DetailRow("Wind Gust", current.windGust?.let { "$it m/s" } ?: "N/A")
                DetailRow("Humidity", current.relativeHumidity?.let { "$it %" } ?: "N/A")
                DetailRow("Pressure", current.seaLevelPressure?.let { "$it hPa" } ?: "N/A")
                DetailRow("Cloud Cover", current.cloudCover?.let { "$it %" } ?: "N/A")
                DetailRow("Precipitation", current.totalPrecipitation?.let { "$it mm" } ?: "N/A")
                DetailRow("Forecast Time (UTC)", current.forecastTimeUtc)

                val upcoming = forecast.timestamps.drop(1).take(6)
                if (upcoming.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Upcoming",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(upcoming) { item ->
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = item.forecastTimeUtc.takeLast(8).take(5),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    Text(
                                        text = item.airTemperature?.let { "${it}°C" } ?: "N/A",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = item.conditionCategory.label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}
