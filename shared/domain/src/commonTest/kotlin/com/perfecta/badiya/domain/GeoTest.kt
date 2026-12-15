package com.perfecta.badiya.domain

import com.perfecta.badiya.domain.geo.Geo
import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.navigation.Cardinal
import com.perfecta.badiya.domain.navigation.Format
import com.perfecta.badiya.domain.navigation.GoTo
import com.perfecta.badiya.domain.navigation.Language
import com.perfecta.badiya.domain.navigation.Qibla
import com.perfecta.badiya.domain.navigation.RelativeDirection
import com.perfecta.badiya.domain.text.ArabicText
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GeoTest {
    private val riyadh = GeoPoint(24.7136, 46.6753)

    @Test fun distanceRiyadhToMakkah() {
        val d = Geo.distanceMeters(riyadh, Qibla.KAABA)
        assertTrue(abs(d - 790_300) < 2_000, "was $d")
    }

    @Test fun qiblaFromRiyadhIsWestSouthWest() {
        val b = Qibla.bearing(riyadh)
        assertTrue(b in 240.0..250.0, "was $b")
        assertEquals(Cardinal.SW, Cardinal.of(b).let { if (b > 247.5) Cardinal.W else it })
    }

    @Test fun destinationRoundTrip() {
        val p = Geo.destination(riyadh, 73.0, 12_345.0)
        assertTrue(abs(Geo.distanceMeters(riyadh, p) - 12_345.0) < 0.5)
        assertTrue(abs(Geo.bearing(riyadh, p) - 73.0) < 0.1)
    }

    @Test fun crossTrackSignIsRightPositive() {
        val a = GeoPoint(24.0, 46.0); val b = GeoPoint(25.0, 46.0) // heading north
        val east = GeoPoint(24.5, 46.01)
        assertTrue(Geo.crossTrackMeters(east, a, b) > 0)
    }

    @Test fun cardinalBuckets() {
        assertEquals(Cardinal.N, Cardinal.of(359.0))
        assertEquals(Cardinal.NE, Cardinal.of(30.0))
        assertEquals(Cardinal.E, Cardinal.of(91.0))
        assertEquals(Cardinal.SW, Cardinal.of(225.0))
    }

    @Test fun relativeDirection() {
        assertEquals(RelativeDirection.AHEAD, RelativeDirection.of(5.0))
        assertEquals(RelativeDirection.RIGHT, RelativeDirection.of(90.0))
        assertEquals(RelativeDirection.LEFT, RelativeDirection.of(-90.0))
        assertEquals(RelativeDirection.BEHIND, RelativeDirection.of(180.0))
    }

    @Test fun goToArrives() {
        val target = Geo.destination(riyadh, 10.0, 20.0)
        val s = GoTo(target, riyadh).status(riyadh, null, null, GoTo.WALKING_SPEED_MPS)
        assertTrue(s.arrived)
    }

    @Test fun formatting() {
        assertEquals("850 م", Format.distance(847.0, Language.AR).let { "${it.value} ${it.unit}" })
        assertEquals("12.3 كم", Format.distance(12_340.0, Language.AR).let { "${it.value} ${it.unit}" })
    }

    @Test fun arabicFolding() {
        assertEquals("روضه خريم", ArabicText.fold("رَوْضَة  خُرَيْم"))
        assertEquals("اباالدود", ArabicText.fold("أبا الدود").replace(" ", ""))
        assertEquals("24.71", ArabicText.normalizeDigits("٢٤٫٧١"))
    }
}
