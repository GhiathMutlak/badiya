package com.perfecta.badiya.domain

import com.perfecta.badiya.domain.almanac.Anwa
import com.perfecta.badiya.domain.almanac.Moon
import com.perfecta.badiya.domain.almanac.MoonPhase
import com.perfecta.badiya.domain.almanac.Prayer
import com.perfecta.badiya.domain.almanac.PrayerTimesCalculator
import com.perfecta.badiya.domain.almanac.Sky
import com.perfecta.badiya.domain.geo.GeoPoint
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

class AlmanacTest {
    private val calc = PrayerTimesCalculator()

    /** Reference values from adhanpy (Umm al-Qura), UTC. */
    private fun check(lat: Double, lon: Double, date: LocalDate, expected: List<String>) {
        val s = calc.compute(date, GeoPoint(lat, lon), TimeZone.UTC)
        Prayer.entries.zip(expected).forEach { (p, hhmm) ->
            val t = s[p].toLocalDateTime(TimeZone.UTC).time
            val mins = t.hour * 60 + t.minute
            val (h, m) = hhmm.split(":").map(String::toInt)
            assertTrue(abs(mins - (h * 60 + m)) <= 2, "$p on $date at $lat,$lon: got $t expected $hhmm")
        }
    }

    @Test fun riyadhWinter() = check(24.7136, 46.6753, LocalDate(2026, 12, 16), listOf("02:07", "03:30", "08:49", "11:47", "14:07", "15:37"))
    @Test fun makkahSolstice() = check(21.4225, 39.8262, LocalDate(2026, 6, 21), listOf("01:11", "02:39", "09:22", "12:42", "16:06", "17:36"))
    @Test fun dohaEquinox() = check(25.2854, 51.5310, LocalDate(2026, 3, 20), listOf("01:20", "02:38", "08:41", "12:08", "14:45", "16:15"))

    @Test fun taliOnKnownDates() {
        val p = Anwa.TAWALI.at(LocalDate(2026, 12, 16))
        assertEquals("الإكليل", p.span.name)
        assertEquals(10, p.dayNumber); assertEquals(13, p.lengthDays)
        assertEquals("القلب", p.next.name)
        val sarfa = Anwa.TAWALI.at(LocalDate(2026, 10, 15))
        assertEquals("الصرفة", sarfa.span.name); assertEquals(14, sarfa.lengthDays)
        assertEquals("الشولة", Anwa.TAWALI.at(LocalDate(2027, 1, 2)).span.name)
    }

    @Test fun seasons() {
        val p = Anwa.SEASONS.at(LocalDate(2026, 12, 16))
        assertEquals("المربعانية", p.span.name)
        assertEquals(10, p.dayNumber); assertEquals(40, p.lengthDays)
        assertEquals("الوسم", Anwa.SEASONS.at(LocalDate(2026, 10, 16)).span.name)
        assertEquals(52, Anwa.SEASONS.at(LocalDate(2026, 11, 1)).lengthDays)
    }

    @Test fun moonFullOn2026Dec24() {
        // Full moon 2026-12-24 01:28 UTC
        val m = Moon.at(Instant.parse("2026-12-24T01:28:00Z"))
        assertEquals(MoonPhase.FULL, m.phase)
        assertTrue(m.illumination > 0.98)
        val n = Moon.at(Instant.parse("2026-12-09T00:52:00Z"))
        assertEquals(MoonPhase.NEW, n.phase)
    }

    @Test fun polarisStaysNorthAtLatitudeHeight() {
        val polaris = Sky.STARS.first { it.nameEn == "Polaris" }
        val obs = GeoPoint(24.7, 46.7)
        for (h in listOf("2026-12-16T18:00:00Z", "2026-12-17T02:00:00Z")) {
            val pos = Sky.position(polaris, obs, Instant.parse(h))
            assertTrue(abs(pos.altitudeDeg - 24.7) < 1.2, "alt ${pos.altitudeDeg}")
            assertTrue(pos.azimuthDeg < 2 || pos.azimuthDeg > 358, "az ${pos.azimuthDeg}")
        }
    }
}
