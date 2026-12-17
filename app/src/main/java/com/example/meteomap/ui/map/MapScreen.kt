package com.example.meteomap.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Storm
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.meteomap.domain.model.FacetCount
import com.example.meteomap.domain.model.ForecastTimestamp
import com.example.meteomap.domain.model.PlaceFilter
import com.example.meteomap.domain.model.PlaceForecast
import com.example.meteomap.domain.model.SearchText
import com.example.meteomap.domain.model.WeatherPlace
import com.example.meteomap.ui.theme.TemperatureStyle
import com.example.meteomap.ui.theme.asDegrees
import com.example.meteomap.ui.theme.countryFlag
import com.example.meteomap.ui.theme.localHour
import com.example.meteomap.ui.theme.weatherGradient
import com.example.meteomap.ui.theme.weatherIcon
import com.example.meteomap.ui.theme.weatherLabel
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    userEmail: String,
    viewModel: MapViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    var showDivisionPicker by remember { mutableStateOf(false) }
    var searchFocused by remember { mutableStateOf(false) }

    val selectPlace: (WeatherPlace) -> Unit = { place ->
        focusManager.clearFocus()
        viewModel.selectPlace(place)
    }

    // The map fills the whole screen; every control floats above it.
    Box(modifier = Modifier.fillMaxSize()) {
        PlacesMap(
            places = uiState.filteredPlaces,
            filter = uiState.filter,
            selectedPlace = uiState.selectedPlace,
            onPlaceSelected = selectPlace,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 8.dp)
        ) {
            SearchPill(
                query = uiState.filter.searchQuery,
                isLoading = uiState.isLoadingPlaces,
                userEmail = userEmail,
                onQueryChange = viewModel::onSearchQueryChange,
                onFocusChange = { searchFocused = it },
                onSubmit = { focusManager.clearFocus() },
                onRefresh = viewModel::loadPlaces,
                onSignOut = viewModel::signOut,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            if (searchFocused && uiState.suggestions.isNotEmpty()) {
                SearchSuggestions(
                    suggestions = uiState.suggestions,
                    onSelect = selectPlace,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            } else if (uiState.allPlaces.isNotEmpty()) {
                FilterRow(
                    filter = uiState.filter,
                    matchingCount = uiState.filteredPlaces.size,
                    countries = uiState.catalog.countries,
                    onToggleCountry = viewModel::toggleCountry,
                    onOpenDivisionPicker = { showDivisionPicker = true },
                    onClearFilters = viewModel::clearFilters
                )
            }
        }

        if (uiState.isLoadingPlaces && uiState.allPlaces.isEmpty()) {
            FullScreenMessage {
                CircularProgressIndicator()
            }
        }

        uiState.placesError?.let { error ->
            if (uiState.allPlaces.isEmpty()) {
                FullScreenMessage {
                    StatusIcon(error.icon)
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = error.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(24.dp))
                    RetryButton(onClick = viewModel::loadPlaces)
                }
            } else {
                BottomBanner(
                    icon = error.icon,
                    text = error.message,
                    actionIcon = Icons.Filled.Refresh,
                    actionDescription = "Retry",
                    onAction = viewModel::loadPlaces,
                    isError = true,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }

        if (!uiState.isLoadingPlaces &&
            uiState.placesError == null &&
            uiState.allPlaces.isNotEmpty() &&
            uiState.filteredPlaces.isEmpty()
        ) {
            BottomBanner(
                icon = Icons.Filled.SearchOff,
                text = "No matches",
                actionIcon = Icons.Filled.FilterAltOff,
                actionDescription = "Clear filters",
                onAction = viewModel::clearFilters,
                isError = false,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    if (showDivisionPicker) {
        DivisionPickerSheet(
            divisions = remember(uiState.catalog, uiState.filter.countryCodes) {
                uiState.catalog.divisions(uiState.filter.countryCodes)
            },
            selectedDivision = uiState.filter.administrativeDivision,
            onDismiss = { showDivisionPicker = false },
            onSelect = { division ->
                viewModel.selectAdministrativeDivision(division)
                showDivisionPicker = false
            }
        )
    }

    uiState.selectedPlace?.let { place ->
        ModalBottomSheet(
            onDismissRequest = { viewModel.selectPlace(null) },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            PlaceForecastSheetContent(
                place = place,
                isLoading = uiState.isLoadingForecast,
                forecast = uiState.selectedForecast,
                error = uiState.forecastError,
                history = uiState.history,
                onRetry = viewModel::retryForecast,
                onRetryHistory = viewModel::retryHistory
            )
        }
    }
}

private val MapError.icon: ImageVector
    get() = when (this) {
        is MapError.NoInternet -> Icons.Filled.WifiOff
        is MapError.ApiFailure -> Icons.Filled.CloudOff
    }

// ---------------------------------------------------------------------------------------------
// Top controls
// ---------------------------------------------------------------------------------------------

@Composable
private fun SearchPill(
    query: String,
    isLoading: Boolean,
    userEmail: String,
    onQueryChange: (String) -> Unit,
    onFocusChange: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    onRefresh: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Search places") },
                leadingIcon = {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.Search, contentDescription = null)
                    }
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    focusedLeadingIconColor = MaterialTheme.colorScheme.primary
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { onFocusChange(it.isFocused) }
            )

            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        Icons.Filled.AccountCircle,
                        contentDescription = "Account",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    shape = MaterialTheme.shapes.medium
                ) {
                    if (userEmail.isNotBlank()) {
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .widthIn(max = 240.dp)
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                        HorizontalDivider()
                    }
                    DropdownMenuItem(
                        text = { Text("Refresh") },
                        leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                        enabled = !isLoading,
                        onClick = {
                            menuOpen = false
                            onRefresh()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Log out") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onSignOut()
                        }
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
        }
    }
}

@Composable
private fun FilterRow(
    filter: PlaceFilter,
    matchingCount: Int,
    countries: List<FacetCount>,
    onToggleCountry: (String) -> Unit,
    onOpenDivisionPicker: () -> Unit,
    onClearFilters: () -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item(key = "count") {
            MapPill(
                selected = false,
                onClick = null,
                description = "$matchingCount places shown"
            ) {
                Icon(
                    Icons.Filled.Place,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text("%,d".format(matchingCount), style = MaterialTheme.typography.labelLarge)
            }
        }

        if (countries.size > 1) {
            items(countries, key = { "country-${it.value}" }) { country ->
                MapPill(
                    selected = country.value in filter.countryCodes,
                    onClick = { onToggleCountry(country.value) },
                    description = "Country ${country.value}"
                ) {
                    Text(countryFlag(country.value), style = MaterialTheme.typography.titleMedium)
                }
            }
        }

        item(key = "division") {
            val division = filter.administrativeDivision
            MapPill(
                selected = !division.isNullOrBlank(),
                onClick = onOpenDivisionPicker,
                description = division ?: "Choose municipality"
            ) {
                Icon(Icons.Filled.LocationCity, contentDescription = null, modifier = Modifier.size(18.dp))
                if (!division.isNullOrBlank()) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = division,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 160.dp)
                    )
                }
            }
        }

        if (filter.isActive) {
            item(key = "clear") {
                MapPill(selected = false, onClick = onClearFilters, description = "Clear filters") {
                    Icon(
                        Icons.Filled.FilterAltOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/** Small floating pill used for every map control, so they all look like one family. */
@Composable
private fun MapPill(
    selected: Boolean,
    onClick: (() -> Unit)?,
    description: String,
    content: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = if (selected) colors.primary else colors.surface,
        contentColor = if (selected) colors.onPrimary else colors.onSurface,
        shadowElevation = 3.dp,
        modifier = Modifier.semantics { contentDescription = description }
    ) {
        Row(
            modifier = Modifier
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .heightIn(min = 36.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            content()
        }
    }
}

@Composable
private fun SearchSuggestions(
    suggestions: List<WeatherPlace>,
    onSelect: (WeatherPlace) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
            suggestions.forEach { place ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(place) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            place.name,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (place.administrativeDivision.isNotBlank()) {
                            Text(
                                place.administrativeDivision,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(countryFlag(place.countryCode), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DivisionPickerSheet(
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Municipality") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = Color.Transparent,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                item(key = "all") {
                    DivisionRow(
                        icon = Icons.Filled.Public,
                        label = "All",
                        count = null,
                        selected = selectedDivision == null,
                        onClick = { onSelect(null) }
                    )
                }
                items(filtered, key = { it.value }) { division ->
                    DivisionRow(
                        icon = Icons.Filled.LocationCity,
                        label = division.value,
                        count = division.count,
                        selected = division.value == selectedDivision,
                        onClick = { onSelect(division.value) }
                    )
                }
            }
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }
}

@Composable
private fun DivisionRow(
    icon: ImageVector,
    label: String,
    count: Int?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(if (selected) colors.primaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (selected) colors.primary else colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(14.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected) colors.onPrimaryContainer else colors.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(Icons.Filled.Check, contentDescription = "Selected", tint = colors.primary)
        } else if (count != null) {
            Text(
                count.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Status overlays
// ---------------------------------------------------------------------------------------------

@Composable
private fun FullScreenMessage(content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(40.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            content()
        }
    }
}

@Composable
private fun StatusIcon(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(88.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.errorContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(40.dp))
    }
}

@Composable
private fun RetryButton(onClick: () -> Unit) {
    Button(onClick = onClick, shape = CircleShape) {
        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Retry")
    }
}

@Composable
private fun BottomBanner(
    icon: ImageVector,
    text: String,
    actionIcon: ImageVector,
    actionDescription: String,
    onAction: () -> Unit,
    isError: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = colors.surface,
        shadowElevation = 6.dp,
        modifier = modifier
            .navigationBarsPadding()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (isError) colors.error else colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 240.dp)
            )
            Spacer(Modifier.width(8.dp))
            FilledTonalIconButton(onClick = onAction) {
                Icon(actionIcon, contentDescription = actionDescription)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Forecast sheet
// ---------------------------------------------------------------------------------------------

@Composable
private fun PlaceForecastSheetContent(
    place: WeatherPlace,
    isLoading: Boolean,
    forecast: PlaceForecast?,
    error: MapError?,
    history: HistoryState,
    onRetry: () -> Unit,
    onRetryHistory: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
    ) {
        Text(
            text = place.name,
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(countryFlag(place.countryCode), style = MaterialTheme.typography.bodyMedium)
            if (place.administrativeDivision.isNotBlank()) {
                Spacer(Modifier.width(6.dp))
                Text(
                    text = place.administrativeDivision,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        when {
            isLoading -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }

            error != null -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                StatusIcon(error.icon)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = error.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                RetryButton(onClick = onRetry)
            }

            forecast == null || forecast.timestamps.isEmpty() -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Filled.CloudOff,
                    contentDescription = "No forecast available",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(48.dp)
                )
            }

            else -> {
                val now = forecast.timestamps.first()
                WeatherHero(now)
                Spacer(Modifier.height(16.dp))
                MetricsGrid(now)
                Spacer(Modifier.height(24.dp))
                Text("Next 24 hours", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                HourlyStrip(forecast.timestamps.take(25))
                Spacer(Modifier.height(24.dp))
                TrendSection(history = history, forecast = forecast.timestamps, onRetry = onRetryHistory)
            }
        }
    }
}

@Composable
private fun WeatherHero(now: ForecastTimestamp) {
    val label = weatherLabel(now.conditionCode)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(weatherGradient(now.conditionCategory))
            .padding(horizontal = 24.dp, vertical = 20.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "$label, ${now.airTemperature.asDegrees()}, " +
                    "feels like ${now.feelsLikeTemperature.asDegrees()}"
            }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = now.airTemperature.asDegrees(),
                    style = TemperatureStyle,
                    color = Color.White
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Thermostat,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Feels like ${now.feelsLikeTemperature.asDegrees()}",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
            Icon(
                imageVector = weatherIcon(now.conditionCode),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(96.dp)
            )
        }
    }
}

@Composable
private fun MetricsGrid(now: ForecastTimestamp) {
    val wind = now.windSpeed?.roundToInt()
    val gust = now.windGust?.roundToInt()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricTile(
                icon = Icons.Filled.Air,
                label = "Wind",
                value = wind?.toString() ?: "–",
                unit = "m/s",
                description = "Wind ${wind ?: "unknown"} metres per second",
                windDirection = now.windDirection,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                icon = Icons.Filled.Storm,
                label = "Gusts",
                value = gust?.toString() ?: "–",
                unit = "m/s",
                description = "Gusts ${gust ?: "unknown"} metres per second",
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                icon = Icons.Filled.WaterDrop,
                label = "Humidity",
                value = now.relativeHumidity?.toString() ?: "–",
                unit = "%",
                description = "Humidity ${now.relativeHumidity ?: "unknown"} percent",
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricTile(
                icon = Icons.Filled.Umbrella,
                label = "Rain",
                value = now.totalPrecipitation?.let { if (it == 0.0) "0" else "%.1f".format(it) } ?: "–",
                unit = "mm",
                description = "Precipitation ${now.totalPrecipitation ?: "unknown"} millimetres",
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                icon = Icons.Filled.Cloud,
                label = "Cloud cover",
                value = now.cloudCover?.toString() ?: "–",
                unit = "%",
                description = "Cloud cover ${now.cloudCover ?: "unknown"} percent",
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                icon = Icons.Filled.Compress,
                label = "Pressure",
                value = now.seaLevelPressure?.roundToInt()?.toString() ?: "–",
                unit = "hPa",
                description = "Pressure ${now.seaLevelPressure?.roundToInt() ?: "unknown"} hectopascals",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    unit: String,
    description: String,
    modifier: Modifier = Modifier,
    windDirection: Int? = null
) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(vertical = 14.dp)
            .semantics(mergeDescendants = true) { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            if (windDirection != null) {
                // meteo.lt gives where the wind comes FROM; the arrow shows where it blows.
                Icon(
                    Icons.Filled.Navigation,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .size(16.dp)
                        .rotate(windDirection + 180f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.width(2.dp))
            Text(
                unit,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 3.dp)
            )
        }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HourlyStrip(hours: List<ForecastTimestamp>) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(hours) { index, hour ->
            val isNow = index == 0
            val colors = MaterialTheme.colorScheme
            Column(
                modifier = Modifier
                    .width(60.dp)
                    .clip(CircleShape)
                    .then(
                        if (isNow) Modifier.background(colors.primary)
                        else Modifier.border(1.dp, colors.outlineVariant, CircleShape)
                    )
                    .padding(vertical = 14.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "${if (isNow) "Now" else localHour(hour.forecastTimeUtc)}, " +
                            "${weatherLabel(hour.conditionCode)}, ${hour.airTemperature.asDegrees()}"
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val content = if (isNow) colors.onPrimary else colors.onSurface
                Text(
                    text = if (isNow) "Now" else localHour(hour.forecastTimeUtc),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isNow) content else colors.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Icon(
                    weatherIcon(hour.conditionCode),
                    contentDescription = null,
                    tint = if (isNow) content else colors.primary,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = hour.airTemperature.asDegrees(),
                    style = MaterialTheme.typography.titleMedium,
                    color = content
                )
            }
        }
    }
}
