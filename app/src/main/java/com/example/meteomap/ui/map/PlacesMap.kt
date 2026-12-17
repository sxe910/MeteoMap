package com.example.meteomap.ui.map

import android.graphics.RectF
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.meteomap.domain.model.PlaceFilter
import com.example.meteomap.domain.model.WeatherPlace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

private const val STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"

// Fonts the OpenFreeMap glyph server actually serves. Without an explicit textFont
// MapLibre asks for "Open Sans Regular", which this server doesn't provide.
private const val FONT_REGULAR = "Noto Sans Regular"
private const val FONT_BOLD = "Noto Sans Bold"

private const val PLACES_SOURCE_ID = "places"
private const val SELECTED_SOURCE_ID = "selected-place"
private const val POINT_LAYER_ID = "places-points"
private const val CLUSTER_LAYER_ID = "places-clusters"
private const val CLUSTER_COUNT_LAYER_ID = "places-cluster-counts"
private const val LABEL_LAYER_ID = "places-labels"
private const val SELECTED_LAYER_ID = "selected-place-marker"
private const val SELECTED_LABEL_LAYER_ID = "selected-place-label"

private const val CLUSTER_RADIUS = 48
private const val CLUSTER_MAX_ZOOM = 11
private const val LABEL_MIN_ZOOM = 9f
private const val SELECTED_MIN_ZOOM = 10.0
private const val MAX_TAP_ZOOM = 16.0

/** Debounce while typing: rebuild the source / move the camera once typing pauses. */
private const val SOURCE_DEBOUNCE_MS = 200L
private const val CAMERA_DEBOUNCE_MS = 450L
private const val CAMERA_ANIMATION_MS = 700

private val OVERVIEW: CameraPosition = CameraPosition.Builder()
    .target(LatLng(55.1694, 23.8813))
    .zoom(6.3)
    .padding(0.0, 0.0, 0.0, 0.0)
    .build()

private class MapHandles(
    val map: MapLibreMap,
    val placesSource: GeoJsonSource,
    val selectedSource: GeoJsonSource
) {
    var hasShownPlaces = false
}

private data class MapColors(
    val marker: Int,
    val onMarker: Int,
    val selected: Int,
    val label: Int,
    val halo: Int
)

/**
 * Forecast places on a MapLibre map.
 *
 * Why it doesn't flicker:
 *  - ~2,500 places are clustered in the source, so they render as a few dozen counted bubbles
 *    at country zoom instead of thousands of competing pins.
 *  - Markers are CircleLayers, which never take part in symbol collision, so a marker that is on
 *    screen stays on screen while panning. Only name labels collide, and only from zoom 9.
 *  - The source is rebuilt only when the filtered result changes, debounced while typing.
 */
@Composable
internal fun PlacesMap(
    places: List<WeatherPlace>,
    filter: PlaceFilter,
    selectedPlace: WeatherPlace?,
    onPlaceSelected: (WeatherPlace) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val colorScheme = MaterialTheme.colorScheme
    val colors = remember(colorScheme) {
        MapColors(
            marker = colorScheme.primary.toArgb(),
            onMarker = colorScheme.onPrimary.toArgb(),
            selected = colorScheme.tertiary.toArgb(),
            label = android.graphics.Color.parseColor("#1A1C1E"),
            halo = android.graphics.Color.WHITE
        )
    }
    val tapSlopPx = with(density) { 18.dp.toPx() }
    val framePaddingPx = with(density) { 48.dp.roundToPx() }

    val placesByCode = remember(places) { places.associateBy { it.code } }
    val currentPlacesByCode by rememberUpdatedState(placesByCode)
    val currentPlaces by rememberUpdatedState(places)
    val currentOnPlaceSelected by rememberUpdatedState(onPlaceSelected)

    val mapView = remember { MapView(context).apply { onCreate(null) } }
    var handles by remember { mutableStateOf<MapHandles?>(null) }

    MapViewLifecycle(mapView)

    DisposableEffect(mapView) {
        var disposed = false
        mapView.getMapAsync { map ->
            if (disposed) return@getMapAsync
            map.cameraPosition = OVERVIEW
            map.uiSettings.isRotateGesturesEnabled = false
            map.uiSettings.isTiltGesturesEnabled = false

            map.setStyle(Style.Builder().fromUri(STYLE_URL)) { style ->
                if (disposed) return@setStyle
                val placesSource = GeoJsonSource(
                    PLACES_SOURCE_ID,
                    FeatureCollection.fromFeatures(emptyList()),
                    GeoJsonOptions()
                        .withCluster(true)
                        .withClusterRadius(CLUSTER_RADIUS)
                        .withClusterMaxZoom(CLUSTER_MAX_ZOOM)
                )
                val selectedSource = GeoJsonSource(
                    SELECTED_SOURCE_ID,
                    FeatureCollection.fromFeatures(emptyList())
                )
                style.addSource(placesSource)
                style.addSource(selectedSource)
                addPlaceLayers(style, colors)
                handles = MapHandles(map, placesSource, selectedSource)
            }

            map.addOnMapClickListener { latLng ->
                val currentHandles = handles ?: return@addOnMapClickListener false
                handleTap(
                    handles = currentHandles,
                    tap = latLng,
                    slopPx = tapSlopPx,
                    placesByCode = currentPlacesByCode,
                    onPlaceSelected = currentOnPlaceSelected
                )
            }
        }
        onDispose {
            disposed = true
            handles = null
        }
    }

    // Data: push the filtered places into the clustered source.
    LaunchedEffect(handles, places) {
        val h = handles ?: return@LaunchedEffect
        if (h.hasShownPlaces) delay(SOURCE_DEBOUNCE_MS)
        val features = withContext(Dispatchers.Default) { buildPlaceFeatures(places) }
        h.placesSource.setGeoJson(features)
        h.hasShownPlaces = places.isNotEmpty()
    }

    // Camera: frame the results whenever the filter changes.
    var framedFilter by remember { mutableStateOf<PlaceFilter?>(null) }
    LaunchedEffect(handles, filter) {
        val h = handles ?: return@LaunchedEffect
        val previous = framedFilter
        framedFilter = filter
        when {
            // First run for this map: only reframe a filter that survived recreation.
            previous == null -> if (!filter.isActive) return@LaunchedEffect
            previous == filter -> return@LaunchedEffect
            else -> delay(CAMERA_DEBOUNCE_MS)
        }
        h.frame(cameraFrameFor(filter, currentPlaces), framePaddingPx)
    }

    // Selection: highlight above clusters, and bring it into view above the bottom sheet.
    LaunchedEffect(handles, selectedPlace?.code) {
        val h = handles ?: return@LaunchedEffect
        val place = selectedPlace
        h.selectedSource.setGeoJson(
            place?.let { FeatureCollection.fromFeature(placeFeature(it)) }
                ?: FeatureCollection.fromFeatures(emptyList())
        )
        if (place != null) {
            val position = CameraPosition.Builder()
                .target(LatLng(place.latitude, place.longitude))
                .zoom(max(h.map.cameraPosition.zoom, SELECTED_MIN_ZOOM))
                // Keep the marker in the upper part of the map, clear of the sheet.
                .padding(0.0, 0.0, 0.0, mapView.height * 0.45)
                .build()
            h.map.easeCamera(CameraUpdateFactory.newCameraPosition(position), CAMERA_ANIMATION_MS)
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}

/**
 * Forwards the host lifecycle to the MapView and, when the map leaves composition while
 * the Activity is still alive (e.g. logout), unwinds pause → stop → destroy in order,
 * without destroying it twice.
 */
@Composable
private fun MapViewLifecycle(mapView: MapView) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, mapView) {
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
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            val state = lifecycle.currentState
            if (state != Lifecycle.State.DESTROYED) {
                if (state.isAtLeast(Lifecycle.State.RESUMED)) mapView.onPause()
                if (state.isAtLeast(Lifecycle.State.STARTED)) mapView.onStop()
                mapView.onDestroy()
            }
        }
    }
}

private fun addPlaceLayers(style: Style, colors: MapColors) {
    val isCluster = Expression.has("point_count")

    style.addLayer(
        CircleLayer(POINT_LAYER_ID, PLACES_SOURCE_ID)
            .withFilter(Expression.not(isCluster))
            .withProperties(
                PropertyFactory.circleRadius(
                    Expression.interpolate(
                        Expression.linear(), Expression.zoom(),
                        Expression.stop(6, 3.5f),
                        Expression.stop(10, 5f),
                        Expression.stop(14, 7f)
                    )
                ),
                PropertyFactory.circleColor(colors.marker),
                PropertyFactory.circleStrokeColor(colors.halo),
                PropertyFactory.circleStrokeWidth(1.5f)
            )
    )

    style.addLayer(
        CircleLayer(CLUSTER_LAYER_ID, PLACES_SOURCE_ID)
            .withFilter(isCluster)
            .withProperties(
                PropertyFactory.circleRadius(
                    Expression.step(
                        Expression.get("point_count"), Expression.literal(14f),
                        Expression.stop(10, 17f),
                        Expression.stop(50, 21f),
                        Expression.stop(200, 26f)
                    )
                ),
                PropertyFactory.circleColor(colors.marker),
                PropertyFactory.circleOpacity(0.88f),
                PropertyFactory.circleStrokeColor(colors.halo),
                PropertyFactory.circleStrokeWidth(2f)
            )
    )

    // Counts always draw (no collision), so a bubble never loses its number.
    style.addLayer(
        SymbolLayer(CLUSTER_COUNT_LAYER_ID, PLACES_SOURCE_ID)
            .withFilter(isCluster)
            .withProperties(
                PropertyFactory.textField(Expression.toString(Expression.get("point_count"))),
                PropertyFactory.textFont(arrayOf(FONT_BOLD)),
                PropertyFactory.textSize(12f),
                PropertyFactory.textColor(colors.onMarker),
                PropertyFactory.textAllowOverlap(true),
                PropertyFactory.textIgnorePlacement(true)
            )
    )

    // Names only once zoomed in; variable anchors let a label move around its marker
    // instead of disappearing when the default spot is taken.
    style.addLayer(
        SymbolLayer(LABEL_LAYER_ID, PLACES_SOURCE_ID)
            .withFilter(Expression.not(isCluster))
            .withProperties(
                PropertyFactory.textField(Expression.get(PlaceFeatureProps.NAME)),
                PropertyFactory.textFont(arrayOf(FONT_REGULAR)),
                PropertyFactory.textSize(12f),
                PropertyFactory.textColor(colors.label),
                PropertyFactory.textHaloColor(colors.halo),
                PropertyFactory.textHaloWidth(1.5f),
                PropertyFactory.textMaxWidth(8f),
                PropertyFactory.textVariableAnchor(
                    arrayOf(
                        Property.TEXT_ANCHOR_TOP,
                        Property.TEXT_ANCHOR_BOTTOM,
                        Property.TEXT_ANCHOR_LEFT,
                        Property.TEXT_ANCHOR_RIGHT
                    )
                ),
                PropertyFactory.textRadialOffset(0.8f),
                PropertyFactory.textJustify(Property.TEXT_JUSTIFY_AUTO)
            )
            .apply { minZoom = LABEL_MIN_ZOOM }
    )

    style.addLayer(
        CircleLayer(SELECTED_LAYER_ID, SELECTED_SOURCE_ID).withProperties(
            PropertyFactory.circleRadius(9f),
            PropertyFactory.circleColor(colors.selected),
            PropertyFactory.circleStrokeColor(colors.halo),
            PropertyFactory.circleStrokeWidth(3f)
        )
    )

    style.addLayer(
        SymbolLayer(SELECTED_LABEL_LAYER_ID, SELECTED_SOURCE_ID).withProperties(
            PropertyFactory.textField(Expression.get(PlaceFeatureProps.NAME)),
            PropertyFactory.textFont(arrayOf(FONT_BOLD)),
            PropertyFactory.textSize(13f),
            PropertyFactory.textColor(colors.label),
            PropertyFactory.textHaloColor(colors.halo),
            PropertyFactory.textHaloWidth(2f),
            PropertyFactory.textAnchor(Property.TEXT_ANCHOR_TOP),
            PropertyFactory.textOffset(arrayOf(0f, 1.1f)),
            PropertyFactory.textAllowOverlap(true),
            PropertyFactory.textIgnorePlacement(true)
        )
    )
}

/** Picks the marker or cluster nearest the finger within a small touch area. */
private fun handleTap(
    handles: MapHandles,
    tap: LatLng,
    slopPx: Float,
    placesByCode: Map<String, WeatherPlace>,
    onPlaceSelected: (WeatherPlace) -> Unit
): Boolean {
    val map = handles.map
    val tapPoint = map.projection.toScreenLocation(tap)
    val area = RectF(tapPoint.x - slopPx, tapPoint.y - slopPx, tapPoint.x + slopPx, tapPoint.y + slopPx)
    val nearest = map.queryRenderedFeatures(area, SELECTED_LAYER_ID, CLUSTER_LAYER_ID, POINT_LAYER_ID)
        .mapNotNull { feature -> feature.latLng()?.let { feature to it } }
        .minByOrNull { (_, latLng) ->
            val screen = map.projection.toScreenLocation(latLng)
            hypot(screen.x - tapPoint.x, screen.y - tapPoint.y)
        }
        ?: return false

    val (feature, latLng) = nearest
    if (feature.hasProperty("point_count")) {
        val expansionZoom = runCatching { handles.placesSource.getClusterExpansionZoom(feature) }
            .getOrNull()
            ?.toDouble()
            ?: (map.cameraPosition.zoom + 2)
        val position = CameraPosition.Builder()
            .target(latLng)
            .zoom(min(expansionZoom + 0.3, MAX_TAP_ZOOM))
            .build()
        map.easeCamera(CameraUpdateFactory.newCameraPosition(position), 500)
        return true
    }

    val place = feature.getStringProperty(PlaceFeatureProps.CODE)?.let(placesByCode::get)
        ?: return false
    onPlaceSelected(place)
    return true
}

private fun Feature.latLng(): LatLng? =
    (geometry() as? Point)?.let { LatLng(it.latitude(), it.longitude()) }

private fun MapHandles.frame(frame: CameraFrame, paddingPx: Int) {
    val update = when (frame) {
        CameraFrame.Overview -> CameraUpdateFactory.newCameraPosition(OVERVIEW)
        CameraFrame.Stay -> return
        is CameraFrame.Spot -> CameraUpdateFactory.newCameraPosition(
            CameraPosition.Builder()
                .target(LatLng(frame.latitude, frame.longitude))
                .zoom(frame.zoom)
                .padding(0.0, 0.0, 0.0, 0.0)
                .build()
        )
        is CameraFrame.Bounds -> CameraUpdateFactory.newLatLngBounds(
            LatLngBounds.Builder()
                .include(LatLng(frame.box.south, frame.box.west))
                .include(LatLng(frame.box.north, frame.box.east))
                .build(),
            paddingPx
        )
    }
    map.easeCamera(update, CAMERA_ANIMATION_MS)
}
