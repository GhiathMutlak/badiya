package com.perfecta.badiya.domain.almanac

import com.perfecta.badiya.domain.geo.Geo
import com.perfecta.badiya.domain.geo.GeoPoint
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

enum class Prayer(val arabic: String, val english: String) {
    FAJR("الفجر", "Fajr"), SUNRISE("الشروق", "Sunrise"), DHUHR("الظهر", "Dhuhr"),
    ASR("العصر", "Asr"), MAGHRIB("المغرب", "Maghrib"), ISHA("العشاء", "Isha"),
}

data class PrayerSchedule(val date: LocalDate, val times: Map<Prayer, Instant>) {
    operator fun get(p: Prayer): Instant = times.getValue(p)

    /** The next prayer after [now] today, or null after Isha. */
    fun next(now: Instant): Pair<Prayer, Instant>? =
        Prayer.entries.map { it to get(it) }.firstOrNull { it.second > now }
}

/**
 * Umm al-Qura method: Fajr at the sun 18.5° below the horizon, Isha 90 minutes
 * after Maghrib (120 in Ramadan), Asr when a shadow equals its object plus the noon shadow.
 */
class PrayerTimesCalculator(
    private val fajrAngle: Double = 18.5,
    private val ishaIntervalMinutes: Int = 90,
) {
    fun compute(date: LocalDate, location: GeoPoint, zone: TimeZone, ramadan: Boolean = false): PrayerSchedule {
        val midnightUtc = date.atStartOfDayIn(TimeZone.UTC)
        val jd0 = Astro.julianDay(midnightUtc)

        fun noonUt(jd: Double): Double = 12.0 - location.lon / 15.0 - Astro.sun(jd).equationOfTimeHours

        // Iterate: sun position at the event's own time.
        fun event(angle: Double, beforeNoon: Boolean): Double {
            var t = noonUt(jd0 + 0.5)
            repeat(3) {
                val jd = jd0 + t / 24.0
                val sun = Astro.sun(jd)
                val ha = hourAngle(angle, location.lat, sun.declinationDeg) ?: return Double.NaN
                val noon = 12.0 - location.lon / 15.0 - sun.equationOfTimeHours
                t = if (beforeNoon) noon - ha else noon + ha
            }
            return t
        }

        val dhuhr = noonUt(jd0 + noonUt(jd0 + 0.5) / 24.0)
        val sunrise = event(-0.833, true)
        val maghrib = event(-0.833, false)
        val fajr = event(-fajrAngle, true)
        val decAtNoon = Astro.sun(jd0 + dhuhr / 24.0).declinationDeg
        val asrAngle = Geo.toDeg(atan(1.0 / (1.0 + tan(Geo.toRad(abs(location.lat - decAtNoon))))))
        val asr = event(asrAngle, false)

        fun at(hoursUt: Double): Instant = midnightUtc + (hoursUt * 60.0).minutes
        val maghribInstant = at(maghrib)
        val times = mapOf(
            Prayer.FAJR to at(fajr).roundToMinute(),
            Prayer.SUNRISE to at(sunrise).roundToMinute(),
            Prayer.DHUHR to at(dhuhr).roundToMinute(),
            Prayer.ASR to at(asr).roundToMinute(),
            Prayer.MAGHRIB to maghribInstant.roundToMinute(),
            Prayer.ISHA to (maghribInstant + (if (ramadan) 120 else ishaIntervalMinutes).minutes).roundToMinute(),
        )
        return PrayerSchedule(date, times)
    }

    /** Sunset, sunrise and civil twilight for "time left until sunset" (SKY-07). */
    fun sunset(date: LocalDate, location: GeoPoint, zone: TimeZone): Instant =
        compute(date, location, zone)[Prayer.MAGHRIB]

    private fun hourAngle(altitudeDeg: Double, latDeg: Double, decDeg: Double): Double? {
        val phi = Geo.toRad(latDeg); val d = Geo.toRad(decDeg)
        val cosH = (sin(Geo.toRad(altitudeDeg)) - sin(phi) * sin(d)) / (cos(phi) * cos(d))
        if (cosH < -1 || cosH > 1) return null
        return Geo.toDeg(acos(cosH)) / 15.0
    }

    private fun Instant.roundToMinute(): Instant {
        val ms = toEpochMilliseconds()
        return Instant.fromEpochMilliseconds(((ms + 30_000) / 60_000) * 60_000)
    }

    @Suppress("unused")
    private fun localNoon(date: LocalDate, zone: TimeZone) = date.atTime(LocalTime(12, 0)).toInstant(zone)
}
