package com.perfecta.badiya.domain

import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.places.Place
import com.perfecta.badiya.domain.places.PlaceKind
import com.perfecta.badiya.domain.places.PlaceQueries
import com.perfecta.badiya.domain.places.PlaceSource
import com.perfecta.badiya.domain.rain.NearestRain
import com.perfecta.badiya.domain.rain.RainGrid
import com.perfecta.badiya.domain.rain.RainPeriod
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class PlacesAndRainTest {
    private val t = Instant.fromEpochSeconds(0)
    private fun place(id: String, name: String, lat: Double, lon: Double) =
        Place(id, name, kind = PlaceKind.RAWDA, point = GeoPoint(lat, lon), source = PlaceSource.OSM, createdAt = t)

    private val places = listOf(
        place("1", "روضة خريم", 25.38, 47.27),
        place("2", "روضة نورة", 25.10, 46.80),
        place("3", "خريمة", 24.0, 45.0),
        place("4", "Al Khafs", 24.9, 46.7),
    )

    @Test fun searchIgnoresTaMarbutaAndDiacritics() {
        val r = PlaceQueries.search(places, "روضه خُريم")
        assertEquals("1", r.first().id)
    }

    @Test fun searchRanksPrefixOfWord() {
        val r = PlaceQueries.search(places, "خريم")
        assertEquals(listOf("1", "3").toSet(), r.map { it.id }.toSet())
    }

    @Test fun nearbySortedByDistance() {
        val r = PlaceQueries.nearby(places, GeoPoint(24.9, 46.7))
        assertEquals("4", r.first().place.id)
    }

    @Test fun rainAreasGroupAndSort() {
        val mm = FloatArray(16)
        val days = IntArray(16) { -1 }
        mm[0] = 10f; mm[1] = 5f; days[0] = 2; days[1] = 3 // north-west blob
        mm[15] = 20f; days[15] = 1 // south-east cell
        val grid = RainGrid(46.0, 24.0, 0.25, 4, 4, mm, days, RainPeriod.WEEK, "2026-12-16")
        val areas = NearestRain.find(grid, GeoPoint(24.1, 46.9))
        assertEquals(2, areas.size)
        assertEquals(20.0, areas.first().totalMm, 0.01)
        assertEquals(15.0, areas[1].totalMm, 0.01)
        assertEquals(2, areas[1].daysAgo)
    }

    @Test fun arabicReadersSeeOnlyArabicNames() {
        val t = kotlin.time.Instant.fromEpochSeconds(0)
        fun pl(id: String, name: String, ar: String? = null, src: com.perfecta.badiya.domain.places.PlaceSource = com.perfecta.badiya.domain.places.PlaceSource.GEONAMES) =
            com.perfecta.badiya.domain.places.Place(id, name, ar, null, com.perfecta.badiya.domain.places.PlaceKind.WADI,
                com.perfecta.badiya.domain.geo.GeoPoint(24.0, 46.0), src, createdAt = t)
        val all = listOf(pl("1", "Wādī Siday‘ Abū Ghadīr"), pl("2", "Wadi ad Dasm", "وادي الدسم"), pl("3", "وادي حنيفة"),
            pl("4", "My camp", src = com.perfecta.badiya.domain.places.PlaceSource.USER))
        val ar = com.perfecta.badiya.domain.places.PlaceQueries.forLanguage(all, com.perfecta.badiya.domain.navigation.Language.AR)
        assertEquals(listOf("2", "3", "4"), ar.map { it.id })
        assertEquals(4, com.perfecta.badiya.domain.places.PlaceQueries.forLanguage(all, com.perfecta.badiya.domain.navigation.Language.EN).size)
        assertEquals("وادي الدسم", com.perfecta.badiya.domain.places.PlaceQueries.displayName(all[1], com.perfecta.badiya.domain.navigation.Language.AR))
        assertEquals("Wadi ad Dasm", com.perfecta.badiya.domain.places.PlaceQueries.displayName(all[1], com.perfecta.badiya.domain.navigation.Language.EN))
    }
}
