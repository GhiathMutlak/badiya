package com.perfecta.badiya.domain.coordinates

import com.perfecta.badiya.domain.geo.Geo
import com.perfecta.badiya.domain.geo.GeoPoint
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

data class UtmCoordinate(val zone: Int, val band: Char, val easting: Double, val northing: Double) {
    val isNorthern: Boolean get() = band >= 'N'
}

/** WGS84 UTM conversion (Snyder's series), sub-metre accurate inside a zone. */
object Utm {
    private const val A = 6_378_137.0
    private const val F = 1 / 298.257223563
    private const val K0 = 0.9996
    private val E2 = F * (2 - F)
    private val EP2 = E2 / (1 - E2)
    private const val BANDS = "CDEFGHJKLMNPQRSTUVWXX"

    fun zoneOf(p: GeoPoint): Int {
        var zone = floor((p.lon + 180.0) / 6.0).toInt() + 1
        if (p.lat >= 56.0 && p.lat < 64.0 && p.lon >= 3.0 && p.lon < 12.0) zone = 32
        if (p.lat >= 72.0 && p.lat < 84.0) zone = when {
            p.lon >= 0.0 && p.lon < 9.0 -> 31
            p.lon >= 9.0 && p.lon < 21.0 -> 33
            p.lon >= 21.0 && p.lon < 33.0 -> 35
            p.lon >= 33.0 && p.lon < 42.0 -> 37
            else -> zone
        }
        return zone.coerceIn(1, 60)
    }

    fun bandOf(lat: Double): Char = BANDS[floor((lat.coerceIn(-80.0, 84.0) + 80.0) / 8.0).toInt().coerceIn(0, 20)]

    fun fromLatLon(p: GeoPoint): UtmCoordinate {
        val zone = zoneOf(p)
        val lon0 = Geo.toRad((zone - 1) * 6.0 - 180.0 + 3.0)
        val phi = Geo.toRad(p.lat)
        val n = A / sqrt(1 - E2 * sin(phi).pow(2))
        val t = tan(phi).pow(2)
        val c = EP2 * cos(phi).pow(2)
        val a = cos(phi) * (Geo.toRad(p.lon) - lon0)
        val e4 = E2 * E2; val e6 = e4 * E2
        val m = A * ((1 - E2 / 4 - 3 * e4 / 64 - 5 * e6 / 256) * phi -
            (3 * E2 / 8 + 3 * e4 / 32 + 45 * e6 / 1024) * sin(2 * phi) +
            (15 * e4 / 256 + 45 * e6 / 1024) * sin(4 * phi) -
            (35 * e6 / 3072) * sin(6 * phi))
        val easting = K0 * n * (a + (1 - t + c) * a.pow(3) / 6 +
            (5 - 18 * t + t * t + 72 * c - 58 * EP2) * a.pow(5) / 120) + 500_000.0
        var northing = K0 * (m + n * tan(phi) * (a * a / 2 + (5 - t + 9 * c + 4 * c * c) * a.pow(4) / 24 +
            (61 - 58 * t + t * t + 600 * c - 330 * EP2) * a.pow(6) / 720))
        if (p.lat < 0) northing += 10_000_000.0
        return UtmCoordinate(zone, bandOf(p.lat), easting, northing)
    }

    fun toLatLon(u: UtmCoordinate): GeoPoint {
        val x = u.easting - 500_000.0
        val y = if (u.isNorthern) u.northing else u.northing - 10_000_000.0
        val lon0 = Geo.toRad((u.zone - 1) * 6.0 - 180.0 + 3.0)
        val e4 = E2 * E2; val e6 = e4 * E2
        val m = y / K0
        val mu = m / (A * (1 - E2 / 4 - 3 * e4 / 64 - 5 * e6 / 256))
        val e1 = (1 - sqrt(1 - E2)) / (1 + sqrt(1 - E2))
        val phi1 = mu + (3 * e1 / 2 - 27 * e1.pow(3) / 32) * sin(2 * mu) +
            (21 * e1 * e1 / 16 - 55 * e1.pow(4) / 32) * sin(4 * mu) +
            (151 * e1.pow(3) / 96) * sin(6 * mu) + (1097 * e1.pow(4) / 512) * sin(8 * mu)
        val n1 = A / sqrt(1 - E2 * sin(phi1).pow(2))
        val t1 = tan(phi1).pow(2)
        val c1 = EP2 * cos(phi1).pow(2)
        val r1 = A * (1 - E2) / (1 - E2 * sin(phi1).pow(2)).pow(1.5)
        val d = x / (n1 * K0)
        val lat = phi1 - (n1 * tan(phi1) / r1) * (d * d / 2 - (5 + 3 * t1 + 10 * c1 - 4 * c1 * c1 - 9 * EP2) * d.pow(4) / 24 +
            (61 + 90 * t1 + 298 * c1 + 45 * t1 * t1 - 252 * EP2 - 3 * c1 * c1) * d.pow(6) / 720)
        val lon = lon0 + (d - (1 + 2 * t1 + c1) * d.pow(3) / 6 +
            (5 - 2 * c1 + 28 * t1 - 3 * c1 * c1 + 8 * EP2 + 24 * t1 * t1) * d.pow(5) / 120) / cos(phi1)
        return GeoPoint(Geo.toDeg(lat), Geo.signed(Geo.toDeg(lon)))
    }
}
