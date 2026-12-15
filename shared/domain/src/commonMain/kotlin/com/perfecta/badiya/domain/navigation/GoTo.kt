package com.perfecta.badiya.domain.navigation

import com.perfecta.badiya.domain.geo.Geo
import com.perfecta.badiya.domain.geo.GeoPoint
import kotlin.math.roundToLong

data class GoToStatus(
    val distanceM: Double,
    val bearingDeg: Double,
    val cardinal: Cardinal,
    /** Bearing relative to the heading; null when no heading is known. */
    val relativeDeg: Double?,
    val relative: RelativeDirection?,
    /** Positive: the user is right of the line from the start to the target. */
    val crossTrackM: Double,
    val etaSeconds: Long?,
    val arrived: Boolean,
)

/** Straight-line navigation to a target (NAV-02, CAR-02). */
class GoTo(
    val target: GeoPoint,
    private val start: GeoPoint,
    private val arrivalRadiusM: Double = 25.0,
) {
    fun status(user: GeoPoint, headingDeg: Double?, speedMps: Double?, fallbackSpeedMps: Double? = null): GoToStatus {
        val d = Geo.distanceMeters(user, target)
        val b = Geo.bearing(user, target)
        val rel = headingDeg?.let { Geo.signed(b - it) }
        val v = speedMps?.takeIf { it > 0.8 } ?: fallbackSpeedMps
        return GoToStatus(
            distanceM = d,
            bearingDeg = b,
            cardinal = Cardinal.of(b),
            relativeDeg = rel,
            relative = rel?.let { RelativeDirection.of(it) },
            crossTrackM = if (Geo.distanceMeters(start, target) > 1) Geo.crossTrackMeters(start, target, user) else 0.0,
            etaSeconds = v?.let { (d / it).roundToLong() },
            arrived = d <= arrivalRadiusM,
        )
    }

    companion object {
        const val WALKING_SPEED_MPS = 5.0 / 3.6
    }
}

/** Qibla: great-circle bearing and distance to the Kaaba (CMP-02). */
object Qibla {
    val KAABA = GeoPoint(21.422487, 39.826206)
    fun bearing(from: GeoPoint) = Geo.bearing(from, KAABA)
    fun distanceM(from: GeoPoint) = Geo.distanceMeters(from, KAABA)
}
