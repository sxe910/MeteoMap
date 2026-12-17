package com.example.meteomap.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceCatalogTest {

    private fun place(code: String, name: String, division: String, country: String = "LT") =
        WeatherPlace(
            code = code,
            name = name,
            administrativeDivision = division,
            countryCode = country,
            latitude = 55.0,
            longitude = 24.0
        )

    private val siauliai = place("siauliai", "Šiauliai", "Šiaulių miesto savivaldybė")
    private val akmene = place("akmene", "Akmenė", "Akmenės rajono savivaldybė")
    private val naujojiAkmene = place("naujoji-akmene", "Naujoji Akmenė", "Akmenės rajono savivaldybė")
    private val kuziai = place("kuziai", "Kužiai", "Šiaulių rajono savivaldybė")
    private val riga = place("riga", "Rīga", "Rīga", country = "LV")

    private val catalog = PlaceCatalog(listOf(siauliai, akmene, naujojiAkmene, kuziai, riga))

    @Test
    fun `normalize strips Lithuanian and Latvian accents and case`() {
        assertEquals("siauliai", SearchText.normalize("Šiauliai"))
        assertEquals("ezerelis", SearchText.normalize("Ežerėlis"))
        assertEquals("ukmerge", SearchText.normalize("  UKMERGĖ "))
        assertEquals("riga", SearchText.normalize("Rīga"))
    }

    @Test
    fun `search without accents finds accented names and municipalities`() {
        val byName = catalog.filter(PlaceFilter(searchQuery = "siaul"))
        // Šiauliai by name, Kužiai through "Šiaulių rajono savivaldybė".
        assertEquals(setOf("siauliai", "kuziai"), byName.map { it.code }.toSet())
    }

    @Test
    fun `country and municipality filters combine with search`() {
        assertEquals(listOf("riga"), catalog.filter(PlaceFilter(countryCodes = setOf("LV"))).map { it.code })

        val inAkmene = PlaceFilter(administrativeDivision = "Akmenės rajono savivaldybė", searchQuery = "naujoji")
        assertEquals(listOf("naujoji-akmene"), catalog.filter(inAkmene).map { it.code })
    }

    @Test
    fun `inactive filter returns every place`() {
        assertEquals(5, catalog.filter(PlaceFilter()).size)
        assertFalse(PlaceFilter().isActive)
        assertTrue(PlaceFilter(countryCodes = setOf("LT")).isActive)
    }

    @Test
    fun `suggestions rank exact, then prefix, then word prefix, then municipality`() {
        val ranked = catalog.suggestions(PlaceFilter(searchQuery = "akmene"))
        // "Akmenė" exact, "Naujoji Akmenė" word prefix; both are also in Akmenės municipality.
        assertEquals(listOf("akmene", "naujoji-akmene"), ranked.map { it.code })

        val municipalityOnly = catalog.suggestions(PlaceFilter(searchQuery = "siauliu"))
        assertEquals(setOf("siauliai", "kuziai"), municipalityOnly.map { it.code }.toSet())
    }

    @Test
    fun `suggestions respect the limit and are empty for a blank query`() {
        assertTrue(catalog.suggestions(PlaceFilter(searchQuery = "  ")).isEmpty())
        assertEquals(1, catalog.suggestions(PlaceFilter(searchQuery = "a"), limit = 1).size)
    }

    @Test
    fun `facets count places per country and municipality`() {
        assertEquals(listOf(FacetCount("LT", 4), FacetCount("LV", 1)), catalog.countries)

        val lvDivisions = catalog.divisions(setOf("LV"))
        assertEquals(listOf(FacetCount("Rīga", 1)), lvDivisions)

        val akmenes = catalog.divisions().first { it.value == "Akmenės rajono savivaldybė" }
        assertEquals(2, akmenes.count)
    }
}
