package com.perfecta.badiya.domain.tracks

import com.perfecta.badiya.domain.geo.Geo
import com.perfecta.badiya.domain.geo.GeoPoint

data class TrackbackStatus(
    /** Distance still to go along the track back to its start. */
    val remainingM: Double,
    val totalM: Double,
    /** Shortest distance from the user to the track. */
    val offTrackM: Double,
    val isOffTrack: Boolean,
    /** The point on the track to head for. */
    val nextTarget: GeoPoint,
    val bearingToNextDeg: Double,
) {
    val progress: Double get() = if (totalM > 0) ((totalM - remainingM) / totalM).coerceIn(0.0, 1.0) else 0.0
}

/** Guides the user back along a recorded path to its first point (TRK-06, CAR-04). */
class Trackback(points: List<GeoPoint>, private val offTrackThresholdM: Double = 100.0) {
    // Walk from the newest point to the oldest.
    private val path = points.reversed()
    private val cumulative: DoubleArray = DoubleArray(path.size).also { c ->
        for (i in 1 until path.size) c[i] = c[i - 1] + Geo.distanceMeters(path[i - 1], path[i])
    }
    val totalM: Double get() = cumulative.lastOrNull() ?: 0.0

    fun status(user: GeoPoint): TrackbackStatus {
        require(path.isNotEmpty()) { "empty track" }
        if (path.size == 1) {
            val d = Geo.distanceMeters(user, path[0])
            return TrackbackStatus(d, 0.0, d, d > offTrackThresholdM, path[0], Geo.bearing(user, path[0]))
        }
        var bestIndex = 0
        var bestDist = Double.MAX_VALUE
        for (i in 0 until path.size - 1) {
            val d = Geo.distanceToSegmentMeters(path[i], path[i + 1], user)
            if (d < bestDist) { bestDist = d; bestIndex = i }
        }
        // Aim a little ahead on the path so the arrow leads the user along it.
        val lookAheadM = 60.0
        var target = bestIndex + 1
        while (target < path.size - 1 && cumulative[target] - cumulative[bestIndex] < lookAheadM) target++
        val remaining = (totalM - cumulative[bestIndex]).coerceAtLeast(0.0)
        val goal = if (bestDist > offTrackThresholdM) path[bestIndex] else path[target]
        return TrackbackStatus(remaining, totalM, bestDist, bestDist > offTrackThresholdM, goal, Geo.bearing(user, goal))
    }
}
