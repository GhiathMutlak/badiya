package com.perfecta.badiya.sdk

import com.perfecta.badiya.domain.almanac.GetToday
import com.perfecta.badiya.domain.car.ParkedCar
import com.perfecta.badiya.domain.geo.Geo
import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.navigation.Language
import com.perfecta.badiya.domain.ports.Fix
import com.perfecta.badiya.domain.ports.HijriCalendar
import com.perfecta.badiya.domain.ports.HijriDate
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class PresentersTest {
    private val ar = Presenters(Language.AR, TimeZone.of("Asia/Riyadh"))
    private val here = GeoPoint(24.90333, 46.925)
    private val now = Instant.parse("2026-12-16T09:00:00Z")

    @Test fun todayInArabic() {
        val hijri = object : HijriCalendar { override fun toHijri(date: LocalDate) = HijriDate(1448, 7, 7) }
        val t = ar.today(GetToday(hijri)(now, here, TimeZone.of("Asia/Riyadh")), now)
        assertEquals("الأربعاء", t.weekday)
        assertEquals("7 رجب 1448", t.hijri)
        assertEquals("16 ديسمبر 2026", t.gregorian)
        assertEquals("الإكليل", t.tali.name)
        assertEquals("المربعانية", t.season.name)
        assertEquals(6, t.prayers.size)
        assertEquals("العصر", t.nextPrayerName)
        assertTrue(t.prayers.first().isPast && !t.prayers.last().isPast)
    }

    @Test fun carGuidanceWithoutCompassPointsByBearing() {
        val car = ParkedCar(Geo.destination(here, 225.0, 450.0), 6.0, now)
        val ui = ar.car(car, Fix(here, now, 4.0), null)
        val g = assertNotNull(ui.guidance)
        assertEquals("جنوب غربي", g.cardinal)
        assertEquals("450 م", g.distance.text)
        assertTrue(!g.hasHeading && kotlin.math.abs(g.arrowDeg - 225) < 1)
    }

    @Test fun coordsSwapIsOffered() {
        val c = assertNotNull(ar.coords("46 55 30 , 24 54 12"))
        assertTrue(c.hasSwap)
        assertEquals("24.90333, 46.92500", c.formats.first().value)
    }
}
