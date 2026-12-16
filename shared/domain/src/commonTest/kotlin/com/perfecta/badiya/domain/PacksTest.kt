package com.perfecta.badiya.domain

import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.packs.PackPlanner
import com.perfecta.badiya.domain.packs.RegionInfo
import kotlin.test.Test
import kotlin.test.assertEquals

class PacksTest {
    private fun r(id: String, vararg b: Double) = RegionInfo(id, id, id, b.toList(), emptyList())
    private val regions = listOf(
        r("sa", 34.4, 16.3, 55.7, 32.2), r("ae", 51.5, 22.6, 56.4, 26.1), r("bh", 50.3, 25.5, 50.9, 26.4),
        r("qa", 50.7, 24.4, 51.7, 26.2), r("om", 51.9, 16.6, 59.9, 26.4), r("jo", 34.9, 29.1, 39.3, 33.4),
    )

    @Test fun picksTheCountryTheUserIsIn() {
        assertEquals("bh", PackPlanner.nearestRegion(regions, GeoPoint(26.22, 50.58))?.id)   // Manama
        assertEquals("ae", PackPlanner.nearestRegion(regions, GeoPoint(25.20, 55.27))?.id)   // Dubai
        assertEquals("jo", PackPlanner.nearestRegion(regions, GeoPoint(31.95, 35.93))?.id)   // Amman
        assertEquals("sa", PackPlanner.nearestRegion(regions, GeoPoint(24.71, 46.68))?.id)   // Riyadh
        assertEquals("om", PackPlanner.nearestRegion(regions, GeoPoint(23.59, 58.41))?.id)   // Muscat
    }

    @Test fun outsideEveryBoxTakesTheClosest() {
        assertEquals("om", PackPlanner.nearestRegion(regions, GeoPoint(20.0, 62.0))?.id)
    }
}
