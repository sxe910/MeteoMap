package com.example.meteomap.ui.map

import com.example.meteomap.domain.model.PlaceFilter
import com.example.meteomap.domain.model.WeatherPlace
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

/** GeoJSON property names shared by the feature builder and the map layers. */
internal object PlaceFeatureProps {
    const val CODE = "code"
    const val NAME = "name"
}

internal fun placeFeature(place: WeatherPlace): Feature =
    Feature.fromGeometry(Point.fromLngLat(place.longitude, place.latitude)).apply {
        addStringProperty(PlaceFeatureProps.CODE, place.code)
        addStringProperty(PlaceFeatureProps.NAME, place.name)
    }

internal fun buildPlaceFeatures(places: List<WeatherPlace>): FeatureCollection =
    FeatureCollection.fromFeatures(places.map(::placeFeature))

/** Lat/lng bounding box of a set of places. */
internal data class GeoBox(
    val south: Double,
    val west: Double,
    val north: Double,
    val east: Double
) {
    val centerLatitude: Double get() = (south + north) / 2
    val centerLongitude: Double get() = (west + east) / 2

    /** Too small to frame as bounds (one place, or a few within ~2 km). */
    val isPoint: Boolean
        get() = north - south < MIN_SPAN_DEGREES && east - west < MIN_SPAN_DEGREES

    companion object {
        private const val MIN_SPAN_DEGREES = 0.02

        fun of(places: List<WeatherPlace>): GeoBox? {
            if (places.isEmpty()) return null
            return GeoBox(
                south = places.minOf { it.latitude },
                west = places.minOf { it.longitude },
                north = places.maxOf { it.latitude },
                east = places.maxOf { it.longitude }
            )
        }
    }
}

/** Where the camera should go after the filter changes. */
internal sealed interface CameraFrame {
    /** No filter: back to the whole-country view. */
    data object Overview : CameraFrame

    /** Filter matches nothing: leave the camera where it is. */
    data object Stay : CameraFrame

    data class Spot(val latitude: Double, val longitude: Double, val zoom: Double) : CameraFrame

    data class Bounds(val box: GeoBox) : CameraFrame
}

internal const val SPOT_ZOOM = 11.0

internal fun cameraFrameFor(filter: PlaceFilter, filteredPlaces: List<WeatherPlace>): CameraFrame {
    if (!filter.isActive) return CameraFrame.Overview
    val box = GeoBox.of(filteredPlaces) ?: return CameraFrame.Stay
    return if (box.isPoint) {
        CameraFrame.Spot(box.centerLatitude, box.centerLongitude, SPOT_ZOOM)
    } else {
        CameraFrame.Bounds(box)
    }
}
