package com.perfecta.badiya.domain.geo

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** A WGS84 position in decimal degrees. */
data class GeoPoint(val lat: Double, val lon: Double) {
    init {
        require(lat in -90.0..90.0) { "latitude out of range: $lat" }
        require(lon in -180.0..180.0) { "longitude out of range: $lon" }
    }
}

/** Spherical-earth geodesy, accurate to ~0.5% which is plenty for desert navigation. */
object Geo {
    const val EARTH_RADIUS_M = 6_371_008.8

    fun toRad(deg: Double) = deg * PI / 180.0
    fun toDeg(rad: Double) = rad * 180.0 / PI

    /** Normalises any angle to [0, 360). */
    fun normalize(deg: Double): Double {
        val d = deg % 360.0
        return if (d < 0) d + 360.0 else d
    }

    /** Normalises an angle to (-180, 180]. */
    fun signed(deg: Double): Double {
        val d = normalize(deg)
        return if (d > 180.0) d - 360.0 else d
    }

    fun distanceMeters(a: GeoPoint, b: GeoPoint): Double {
        val dLat = toRad(b.lat - a.lat)
        val dLon = toRad(b.lon - a.lon)
        val h = sin(dLat / 2).let { it * it } +
            cos(toRad(a.lat)) * cos(toRad(b.lat)) * sin(dLon / 2).let { it * it }
        return 2 * EARTH_RADIUS_M * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    /** Initial great-circle bearing from [a] to [b], degrees clockwise from true north. */
    fun bearing(a: GeoPoint, b: GeoPoint): Double {
        val p1 = toRad(a.lat); val p2 = toRad(b.lat)
        val dl = toRad(b.lon - a.lon)
        val y = sin(dl) * cos(p2)
        val x = cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl)
        return normalize(toDeg(atan2(y, x)))
    }

    fun destination(from: GeoPoint, bearingDeg: Double, distanceM: Double): GeoPoint {
        val d = distanceM / EARTH_RADIUS_M
        val b = toRad(bearingDeg)
        val p1 = toRad(from.lat); val l1 = toRad(from.lon)
        val p2 = asin(sin(p1) * cos(d) + cos(p1) * sin(d) * cos(b))
        val l2 = l1 + atan2(sin(b) * sin(d) * cos(p1), cos(d) - sin(p1) * sin(p2))
        return GeoPoint(toDeg(p2), signed(toDeg(l2)))
    }

    /**
     * Signed distance of [p] from the great circle through [start] -> [end].
     * Positive means [p] is to the right of the line of travel.
     */
    fun crossTrackMeters(start: GeoPoint, end: GeoPoint, p: GeoPoint): Double {
        val d13 = distanceMeters(start, p) / EARTH_RADIUS_M
        val t13 = toRad(bearing(start, p))
        val t12 = toRad(bearing(start, end))
        return asin(sin(d13) * sin(t13 - t12)) * EARTH_RADIUS_M
    }

    /** Distance from [p] to the segment [a]-[b] (clamped to the ends). */
    fun distanceToSegmentMeters(a: GeoPoint, b: GeoPoint, p: GeoPoint): Double {
        val ab = distanceMeters(a, b)
        if (ab < 1e-6) return distanceMeters(a, p)
        val ap = distanceMeters(a, p)
        val angle = toRad(Geo.signed(bearing(a, p) - bearing(a, b)))
        val along = ap * cos(angle)
        return when {
            along <= 0 -> ap
            along >= ab -> distanceMeters(b, p)
            else -> abs(crossTrackMeters(a, b, p))
        }
    }

    fun pathLengthMeters(points: List<GeoPoint>): Double =
        points.zipWithNext().sumOf { (a, b) -> distanceMeters(a, b) }
}
