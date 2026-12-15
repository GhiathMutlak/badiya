package com.perfecta.badiya.domain.almanac

import com.perfecta.badiya.domain.geo.Geo
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.time.Instant

/** Low-precision astronomy (USNO / Meeus), good to about an arc-minute for the sun. */
object Astro {
    const val J2000 = 2451545.0

    fun julianDay(t: Instant): Double = t.epochSeconds / 86400.0 + t.nanosecondsOfSecond / 86_400e9 + 2440587.5

    fun instantOf(jd: Double): Instant {
        val ms = ((jd - 2440587.5) * 86_400_000.0).toLong()
        return Instant.fromEpochMilliseconds(ms)
    }

    data class SunPosition(val declinationDeg: Double, val equationOfTimeHours: Double, val eclipticLongitudeDeg: Double, val raHours: Double)

    fun sun(jd: Double): SunPosition {
        val d = jd - J2000
        val g = Geo.toRad(Geo.normalize(357.529 + 0.98560028 * d))
        val q = Geo.normalize(280.459 + 0.98564736 * d)
        val l = Geo.toRad(Geo.normalize(q + 1.915 * sin(g) + 0.020 * sin(2 * g)))
        val e = Geo.toRad(23.439 - 0.00000036 * d)
        val ra = Geo.normalize(Geo.toDeg(atan2(cos(e) * sin(l), cos(l)))) / 15.0
        val dec = Geo.toDeg(asin(sin(e) * sin(l)))
        var eqt = q / 15.0 - ra
        while (eqt > 12) eqt -= 24
        while (eqt < -12) eqt += 24
        return SunPosition(dec, eqt, Geo.toDeg(l), ra)
    }

    /** Moon's apparent ecliptic longitude, degrees (about 0.5° accuracy). */
    fun moonLongitude(jd: Double): Double {
        val d = jd - J2000
        val lp = 218.316 + 13.176396 * d
        val mp = Geo.toRad(134.963 + 13.064993 * d)
        val m = Geo.toRad(357.529 + 0.98560028 * d)
        val dd = Geo.toRad(297.850 + 12.190749 * d)
        val f = Geo.toRad(93.272 + 13.229350 * d)
        return Geo.normalize(
            lp + 6.289 * sin(mp) + 1.274 * sin(2 * dd - mp) + 0.658 * sin(2 * dd) +
                0.214 * sin(2 * mp) - 0.186 * sin(m) - 0.114 * sin(2 * f)
        )
    }

    /** Greenwich mean sidereal time, degrees. */
    fun gmstDeg(jd: Double): Double = Geo.normalize(280.46061837 + 360.98564736629 * (jd - J2000))
}
