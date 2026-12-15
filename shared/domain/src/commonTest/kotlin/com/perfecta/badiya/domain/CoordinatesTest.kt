package com.perfecta.badiya.domain

import com.perfecta.badiya.domain.coordinates.CoordinateFormat
import com.perfecta.badiya.domain.coordinates.CoordinateFormatter
import com.perfecta.badiya.domain.coordinates.CoordinateParser
import com.perfecta.badiya.domain.coordinates.ParsedFrom
import com.perfecta.badiya.domain.coordinates.Utm
import com.perfecta.badiya.domain.geo.GeoPoint
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CoordinatesTest {
    private val p = GeoPoint(24.90333, 46.92500)
    private val parser = CoordinateParser()

    private fun near(a: GeoPoint, b: GeoPoint, eps: Double = 1e-4) =
        assertTrue(abs(a.lat - b.lat) < eps && abs(a.lon - b.lon) < eps, "$a != $b")

    @Test fun utmMatchesPyproj() {
        val u = Utm.fromLatLon(p)
        assertEquals(38, u.zone); assertEquals('R', u.band)
        assertTrue(abs(u.easting - 694426.68) < 0.5, "E ${u.easting}")
        assertTrue(abs(u.northing - 2755619.36) < 0.5, "N ${u.northing}")
        near(Utm.toLatLon(u), p, 1e-5)
    }

    @Test fun formats() {
        assertEquals("38R 694427 2755619", CoordinateFormatter.format(p, CoordinateFormat.UTM))
        assertEquals("N24°54.200′ E046°55.500′", CoordinateFormatter.format(p, CoordinateFormat.DDM))
        assertTrue(CoordinateFormatter.format(p, CoordinateFormat.DMS).startsWith("24°54′1"))
    }

    @Test fun parsesEveryFormatBack() {
        for (f in CoordinateFormat.entries) {
            val text = CoordinateFormatter.format(p, f)
            val r = assertNotNull(parser.parse(text), "could not parse $f: $text")
            near(r.point, p, 2e-4)
        }
    }

    @Test fun decimalWithArabicDigits() {
        val r = assertNotNull(parser.parse("٢٤٫٧١٣٦، ٤٦٫٦٧٥٣"))
        near(r.point, GeoPoint(24.7136, 46.6753))
    }

    @Test fun googleMapsLink() {
        val r = assertNotNull(parser.parse("https://www.google.com/maps/place/x/@24.7136,46.6753,12z"))
        assertEquals(ParsedFrom.LINK, r.from)
        near(r.point, GeoPoint(24.7136, 46.6753))
    }

    @Test fun swappedDmsSuggestsSwap() {
        val r = assertNotNull(parser.parse("46 55 30 , 24 54 12"))
        val s = assertNotNull(r.swapSuggestion)
        near(s, GeoPoint(24.90333, 46.925))
    }

    @Test fun compactGarmin() {
        val r = assertNotNull(parser.parse("29 22 615 039 34 149"))
        near(r.point, GeoPoint(29 + 22.615 / 60, 39 + 34.149 / 60))
    }

    @Test fun rejectsPlainText() {
        assertNull(parser.parse("روضة خريم"))
        assertNull(parser.parse("call me at 12 30"))
    }
}
