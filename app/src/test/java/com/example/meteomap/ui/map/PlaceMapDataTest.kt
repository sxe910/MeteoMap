package com.example.meteomap.ui.map

import com.example.meteomap.domain.model.PlaceFilter
import com.example.meteomap.domain.model.WeatherPlace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.maplibre.geojson.Point

class PlaceMapDataTest {

    private fun place(code: String, lat: Double, lng: Double) = WeatherPlace(
        code = code,
        name = "Name $code",
        administrativeDivision = "Division",
        countryCode = "LT",
        latitude = lat,
        longitude = lng
    )

    private val vilnius = place("vilnius", 54.687, 25.283)
    private val kaunas = place("kaunas", 54.898, 23.904)

    @Test
    fun `features carry code and name with GeoJSON longitude-latitude order`() {
        val feature = buildPlaceFeatures(listOf(vilnius)).features()!!.single()

        assertEquals("vilnius", feature.getStringProperty(PlaceFeatureProps.CODE))
        assertEquals("Name vilnius", feature.getStringProperty(PlaceFeatureProps.NAME))
        val point = feature.geometry() as Point
        assertEquals(25.283, point.longitude(), 1e-9)
        assertEquals(54.687, point.latitude(), 1e-9)
    }

    @Test
    fun `no filter returns to the overview`() {
        assertEquals(CameraFrame.Overview, cameraFrameFor(PlaceFilter(), listOf(vilnius, kaunas)))
    }

    @Test
    fun `filter with no results leaves the camera alone`() {
        assertEquals(CameraFrame.Stay, cameraFrameFor(PlaceFilter(searchQuery = "zzz"), emptyList()))
    }

    @Test
    fun `single result zooms to that spot`() {
        val frame = cameraFrameFor(PlaceFilter(searchQuery = "vilnius"), listOf(vilnius))

        assertEquals(CameraFrame.Spot(54.687, 25.283, SPOT_ZOOM), frame)
    }

    @Test
    fun `several results are framed by their bounding box`() {
        val frame = cameraFrameFor(PlaceFilter(countryCodes = setOf("LT")), listOf(vilnius, kaunas))

        assertTrue(frame is CameraFrame.Bounds)
        val box = (frame as CameraFrame.Bounds).box
        assertEquals(GeoBox(south = 54.687, west = 23.904, north = 54.898, east = 25.283), box)
    }
}
