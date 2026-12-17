package com.example.meteomap.ui.map

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Thermostat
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.meteomap.R
import com.example.meteomap.domain.model.WeatherConditionCategory
import com.example.meteomap.domain.model.WeatherFilter
import com.example.meteomap.domain.model.WeatherStation
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.utils.BitmapUtils
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import kotlin.math.roundToInt

private const val OPENFREEMAP_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
private const val STATIONS_SOURCE_ID = "weather-stations-source"
private const val STATIONS_LAYER_ID = "weather-stations-layer"
private const val PIN_ICON_ID = "weather-station-pin"
private const val PROP_STATION_CODE = "stationCode"
private const val PROP_LABEL = "label"
private val LITHUANIA_CENTER = LatLng(55.1694, 23.8813)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    userEmail: String,
    viewModel: MapViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showTempDialog by remember { mutableStateOf(false) }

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
                        onClick = viewModel::loadStations,
                        enabled = !uiState.isLoading
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh stations")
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
            FilterBar(
                filter = uiState.filter,
                matchingCount = uiState.filteredStations.size,
                totalCount = uiState.allStations.size,
                onConditionSelected = viewModel::selectConditionFilter,
                onOpenTempFilter = { showTempDialog = true },
                onClearFilters = viewModel::clearFilters
            )

            if (uiState.isLoading && uiState.allStations.isNotEmpty()) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Box(modifier = Modifier.fillMaxSize()) {
                MapLibreStationsMap(
                    stations = uiState.filteredStations,
                    onStationSelected = viewModel::selectStation,
                    modifier = Modifier.fillMaxSize()
                )

                // Initial full-screen loading overlay
                if (uiState.isLoading && uiState.allStations.isEmpty()) {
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
                                text = "Loading weather stations...",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                // Error overlay when no cached stations are available (or banner if stations exist)
                uiState.error?.let { error ->
                    ErrorOverlay(
                        error = error,
                        hasExistingData = uiState.allStations.isNotEmpty(),
                        onRetry = viewModel::loadStations,
                        modifier = Modifier.align(
                            if (uiState.allStations.isEmpty()) Alignment.Center else Alignment.BottomCenter
                        )
                    )
                }

                // Empty filter state
                if (!uiState.isLoading &&
                    uiState.error == null &&
                    uiState.allStations.isNotEmpty() &&
                    uiState.filteredStations.isEmpty()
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
                                text = "No stations match the active filters.",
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

    if (showTempDialog) {
        TemperatureFilterDialog(
            currentMin = uiState.filter.minTemperature,
            currentMax = uiState.filter.maxTemperature,
            onDismiss = { showTempDialog = false },
            onApply = { min, max ->
                viewModel.setTemperatureRange(min, max)
                showTempDialog = false
            }
        )
    }

    uiState.selectedStation?.let { station ->
        ModalBottomSheet(
            onDismissRequest = { viewModel.selectStation(null) }
        ) {
            StationDetailsSheetContent(station = station)
        }
    }
}

@Composable
private fun MapLibreStationsMap(
    stations: List<WeatherStation>,
    onStationSelected: (WeatherStation) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentStations by rememberUpdatedState(stations)
    val currentOnStationSelected by rememberUpdatedState(onStationSelected)

    val mapView = remember {
        MapView(context).apply {
            onCreate(null)
        }
    }
    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var geoJsonSource by remember { mutableStateOf<GeoJsonSource?>(null) }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDestroy()
        }
    }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { map ->
            mapLibreMap = map
            map.cameraPosition = CameraPosition.Builder()
                .target(LITHUANIA_CENTER)
                .zoom(6.6)
                .build()

            map.setStyle(Style.Builder().fromUri(OPENFREEMAP_STYLE_URL)) { style ->
                ResourcesCompat.getDrawable(context.resources, R.drawable.ic_weather_pin, null)
                    ?.let { drawable ->
                        BitmapUtils.getBitmapFromDrawable(drawable)?.let { bitmap ->
                            style.addImage(PIN_ICON_ID, bitmap)
                        }
                    }

                val source = GeoJsonSource(STATIONS_SOURCE_ID, buildFeatureCollection(currentStations))
                style.addSource(source)
                geoJsonSource = source

                val symbolLayer = SymbolLayer(STATIONS_LAYER_ID, STATIONS_SOURCE_ID).withProperties(
                    PropertyFactory.iconImage(PIN_ICON_ID),
                    PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                    PropertyFactory.iconAllowOverlap(true),
                    PropertyFactory.iconIgnorePlacement(true),
                    PropertyFactory.textField(Expression.get(PROP_LABEL)),
                    PropertyFactory.textSize(11f),
                    PropertyFactory.textOffset(arrayOf(0f, 0.4f)),
                    PropertyFactory.textAnchor(Property.TEXT_ANCHOR_TOP),
                    PropertyFactory.textColor(AndroidColor.parseColor("#1A1C1E")),
                    PropertyFactory.textHaloColor(AndroidColor.WHITE),
                    PropertyFactory.textHaloWidth(1.5f),
                    PropertyFactory.textOptional(true)
                )
                style.addLayer(symbolLayer)
            }

            map.addOnMapClickListener { latLng ->
                val screenPoint = map.projection.toScreenLocation(latLng)
                val features = map.queryRenderedFeatures(screenPoint, STATIONS_LAYER_ID)
                val tappedCode = features.firstOrNull()?.getStringProperty(PROP_STATION_CODE)
                val matchedStation = currentStations.firstOrNull { it.code == tappedCode }
                if (matchedStation != null) {
                    currentOnStationSelected(matchedStation)
                    true
                } else {
                    false
                }
            }
        }
    }

    LaunchedEffect(stations, geoJsonSource, mapLibreMap) {
        geoJsonSource?.setGeoJson(buildFeatureCollection(stations))
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier
    )
}

private fun buildFeatureCollection(stations: List<WeatherStation>): FeatureCollection {
    val features = stations.map { station ->
        val tempLabel = station.latestObservation?.airTemperature?.let { "${it}°C" } ?: "N/A"
        Feature.fromGeometry(Point.fromLngLat(station.longitude, station.latitude)).apply {
            addStringProperty(PROP_STATION_CODE, station.code)
            addStringProperty(PROP_LABEL, "${station.name}\n$tempLabel")
        }
    }
    return FeatureCollection.fromFeatures(features)
}

@Composable
private fun FilterBar(
    filter: WeatherFilter,
    matchingCount: Int,
    totalCount: Int,
    onConditionSelected: (WeatherConditionCategory) -> Unit,
    onOpenTempFilter: () -> Unit,
    onClearFilters: () -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (totalCount > 0) {
            item {
                Text(
                    text = "$matchingCount/$totalCount",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(end = 4.dp)
                )
            }
        }

        item {
            val tempActive = filter.minTemperature != null || filter.maxTemperature != null
            val tempText = if (tempActive) {
                val minText = filter.minTemperature?.roundToInt()?.toString() ?: "-30"
                val maxText = filter.maxTemperature?.roundToInt()?.toString() ?: "40"
                "${minText}°..${maxText}°C"
            } else {
                "Temp"
            }
            FilterChip(
                selected = tempActive,
                onClick = onOpenTempFilter,
                label = { Text(tempText) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Thermostat,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
        }

        items(WeatherConditionCategory.entries) { category ->
            FilterChip(
                selected = filter.conditionCategory == category,
                onClick = { onConditionSelected(category) },
                label = { Text(category.label) }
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

@Composable
private fun TemperatureFilterDialog(
    currentMin: Double?,
    currentMax: Double?,
    onDismiss: () -> Unit,
    onApply: (Double?, Double?) -> Unit
) {
    val minBound = -30f
    val maxBound = 40f
    var sliderRange by remember {
        mutableStateOf(
            (currentMin?.toFloat() ?: minBound)..(currentMax?.toFloat() ?: maxBound)
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Temperature Range") },
        text = {
            Column {
                Text(
                    text = "${sliderRange.start.roundToInt()}°C to ${sliderRange.endInclusive.roundToInt()}°C",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(12.dp))
                RangeSlider(
                    value = sliderRange,
                    onValueChange = { sliderRange = it },
                    valueRange = minBound..maxBound
                )
            }
        },
        dismissButton = {
            TextButton(onClick = { onApply(null, null) }) {
                Text("Reset")
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val min = if (sliderRange.start <= minBound + 0.5f) null else sliderRange.start.roundToInt().toDouble()
                    val max = if (sliderRange.endInclusive >= maxBound - 0.5f) null else sliderRange.endInclusive.roundToInt().toDouble()
                    onApply(min, max)
                }
            ) {
                Text("Apply")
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
private fun StationDetailsSheetContent(station: WeatherStation) {
    val obs = station.latestObservation
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp)
    ) {
        Text(
            text = station.name,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Code: ${station.code} • ${"%.4f".format(station.latitude)}, ${"%.4f".format(station.longitude)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(16.dp))

        if (obs == null) {
            Text(
                text = "No recent observation data available for this station.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            DetailRow("Condition", "${obs.conditionCategory.label} (${obs.conditionCode ?: "unknown"})")
            DetailRow("Temperature", obs.airTemperature?.let { "$it °C" } ?: "N/A")
            DetailRow("Feels Like", obs.feelsLikeTemperature?.let { "$it °C" } ?: "N/A")
            DetailRow("Wind Speed", obs.windSpeed?.let { "$it m/s" } ?: "N/A")
            DetailRow("Wind Gust", obs.windGust?.let { "$it m/s" } ?: "N/A")
            DetailRow("Humidity", obs.relativeHumidity?.let { "$it %" } ?: "N/A")
            DetailRow("Pressure", obs.seaLevelPressure?.let { "$it hPa" } ?: "N/A")
            DetailRow("Cloud Cover", obs.cloudCover?.let { "$it %" } ?: "N/A")
            DetailRow("Precipitation", obs.precipitation?.let { "$it mm" } ?: "N/A")
            DetailRow("Observed (UTC)", obs.observationTimeUtc)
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
