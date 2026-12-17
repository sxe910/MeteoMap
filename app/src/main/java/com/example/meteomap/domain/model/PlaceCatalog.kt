package com.example.meteomap.domain.model

import java.text.Collator
import java.text.Normalizer
import java.util.Locale

/** Case- and accent-insensitive search keys, so "siauliai" finds "Šiauliai". */
object SearchText {
    private val combiningMarks = Regex("\\p{Mn}+")

    fun normalize(text: String): String =
        combiningMarks.replace(Normalizer.normalize(text, Normalizer.Form.NFD), "")
            .lowercase(Locale.ROOT)
            .trim()
}

/** A place with its search keys computed once, not on every keystroke. */
class IndexedPlace(val place: WeatherPlace) {
    val nameKey: String = SearchText.normalize(place.name)
    val divisionKey: String = SearchText.normalize(place.administrativeDivision)
}

data class PlaceFilter(
    val searchQuery: String = "",
    val administrativeDivision: String? = null,
    /** Empty means every country. */
    val countryCodes: Set<String> = emptySet()
) {
    val isActive: Boolean
        get() = searchQuery.isNotBlank() ||
            !administrativeDivision.isNullOrBlank() ||
            countryCodes.isNotEmpty()

    fun matches(place: WeatherPlace): Boolean =
        matches(IndexedPlace(place), SearchText.normalize(searchQuery))

    internal fun matchesArea(place: WeatherPlace): Boolean {
        if (countryCodes.isNotEmpty() && place.countryCode !in countryCodes) return false
        if (!administrativeDivision.isNullOrBlank() &&
            !place.administrativeDivision.equals(administrativeDivision, ignoreCase = true)
        ) {
            return false
        }
        return true
    }

    internal fun matches(entry: IndexedPlace, normalizedQuery: String): Boolean {
        if (!matchesArea(entry.place)) return false
        if (normalizedQuery.isEmpty()) return true
        return normalizedQuery in entry.nameKey || normalizedQuery in entry.divisionKey
    }
}

data class FacetCount(val value: String, val count: Int)

/**
 * The full list of forecast places with pre-built search keys. Filtering ~2,500
 * places against it is cheap enough to run on every keystroke.
 */
class PlaceCatalog(val places: List<WeatherPlace>) {

    private val entries: List<IndexedPlace> = places.map(::IndexedPlace)
    private val collator: Collator = Collator.getInstance(Locale.forLanguageTag("lt"))

    /** Countries with place counts, largest first. */
    val countries: List<FacetCount> = places
        .groupingBy { it.countryCode }
        .eachCount()
        .filterKeys { it.isNotBlank() }
        .map { (code, count) -> FacetCount(code, count) }
        .sortedWith(compareByDescending<FacetCount> { it.count }.thenBy { it.value })

    /** Municipalities (optionally limited to [countryCodes]) with counts, alphabetical. */
    fun divisions(countryCodes: Set<String> = emptySet()): List<FacetCount> = places
        .asSequence()
        .filter { countryCodes.isEmpty() || it.countryCode in countryCodes }
        .map { it.administrativeDivision }
        .filter { it.isNotBlank() }
        .groupingBy { it }
        .eachCount()
        .map { (name, count) -> FacetCount(name, count) }
        .sortedWith { a, b -> collator.compare(a.value, b.value) }

    fun filter(filter: PlaceFilter): List<WeatherPlace> {
        if (!filter.isActive) return places
        val query = SearchText.normalize(filter.searchQuery)
        return entries.filter { filter.matches(it, query) }.map { it.place }
    }

    /**
     * Best matches for the search box within the current country/municipality:
     * exact name, then name prefix, then word prefix ("akm" → "Naujoji Akmenė"),
     * then anywhere in the name, then municipality matches.
     */
    fun suggestions(filter: PlaceFilter, limit: Int = DEFAULT_SUGGESTION_LIMIT): List<WeatherPlace> {
        val query = SearchText.normalize(filter.searchQuery)
        if (query.isEmpty()) return emptyList()
        return entries.asSequence()
            .filter { filter.matches(it, query) }
            .map { it to rank(it, query) }
            .sortedWith(
                compareBy<Pair<IndexedPlace, Int>> { it.second }
                    .thenBy { it.first.place.name.length }
                    .thenComparator { a, b -> collator.compare(a.first.place.name, b.first.place.name) }
            )
            .take(limit)
            .map { it.first.place }
            .toList()
    }

    private fun rank(entry: IndexedPlace, query: String): Int {
        val name = entry.nameKey
        return when {
            name == query -> 0
            name.startsWith(query) -> 1
            name.split(' ', '-').any { it.startsWith(query) } -> 2
            query in name -> 3
            else -> 4
        }
    }

    companion object {
        const val DEFAULT_SUGGESTION_LIMIT = 6
        val EMPTY = PlaceCatalog(emptyList())
    }
}
