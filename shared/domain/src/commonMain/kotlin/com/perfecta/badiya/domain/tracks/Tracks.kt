package com.perfecta.badiya.domain.tracks

import com.perfecta.badiya.domain.geo.Geo
import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.ports.Fix
import kotlinx.coroutines.flow.Flow
import kotlin.math.abs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

enum class TrackState { RECORDING, PAUSED, FINISHED }

data class TrackPoint(
    val seq: Long,
    val point: GeoPoint,
    val time: Instant,
    val altitudeM: Double?,
    val speedMps: Double?,
    val accuracyM: Double,
)

data class TrackStop(val start: Instant, val end: Instant, val point: GeoPoint) {
    val duration: Duration get() = end - start
}

data class Track(
    val id: String,
    val name: String,
    val startedAt: Instant,
    val endedAt: Instant?,
    val state: TrackState,
    val stats: TrackStats,
)

data class TrackStats(
    val distanceM: Double = 0.0,
    val movingSeconds: Long = 0,
    val elapsedSeconds: Long = 0,
    val maxSpeedMps: Double = 0.0,
    val ascentM: Double = 0.0,
    val descentM: Double = 0.0,
    val minAltitudeM: Double? = null,
    val maxAltitudeM: Double? = null,
) {
    val averageMovingSpeedMps: Double get() = if (movingSeconds > 0) distanceM / movingSeconds else 0.0
}

interface TrackRepository {
    fun observeTracks(): Flow<List<Track>>
    fun observeTrack(id: String): Flow<Track?>
    fun observePoints(trackId: String): Flow<List<TrackPoint>>
    fun observeStops(trackId: String): Flow<List<TrackStop>>
    suspend fun activeTrack(): Track?
    suspend fun create(id: String, name: String, startedAt: Instant): Track
    /** Must persist before returning: this is the zero-lost-tracks guarantee. */
    suspend fun appendPoint(trackId: String, point: TrackPoint)
    suspend fun lastPoint(trackId: String): TrackPoint?
    suspend fun points(trackId: String): List<TrackPoint>
    suspend fun addStop(trackId: String, stop: TrackStop)
    suspend fun updateStats(trackId: String, stats: TrackStats)
    suspend fun setState(trackId: String, state: TrackState, endedAt: Instant?)
    suspend fun rename(trackId: String, name: String)
    suspend fun delete(trackId: String)
}

/** Rejects fixes that would corrupt distance and speed. */
class FixFilter(
    private val maxAccuracyM: Double = 50.0,
    private val maxSpeedMps: Double = 70.0,
    private val minMoveM: Double = 3.0,
) {
    sealed interface Verdict {
        data object Accept : Verdict
        data class Reject(val reason: String) : Verdict
    }

    fun check(fix: Fix, previous: TrackPoint?): Verdict {
        if (fix.accuracyM > maxAccuracyM) return Verdict.Reject("inaccurate")
        if (previous == null) return Verdict.Accept
        val dt = (fix.time - previous.time).inWholeMilliseconds / 1000.0
        if (dt <= 0) return Verdict.Reject("out of order")
        val d = Geo.distanceMeters(previous.point, fix.point)
        if (d / dt > maxSpeedMps) return Verdict.Reject("jump")
        if (d < minMoveM && d < fix.accuracyM / 2 && dt < 30) return Verdict.Reject("no movement")
        return Verdict.Accept
    }
}

/** Detects stops: staying within [radiusM] for at least [minDuration]. */
class StopDetector(
    private val radiusM: Double = 30.0,
    private val minDuration: Duration = 5.minutes,
) {
    private var anchor: TrackPoint? = null
    private var lastInside: TrackPoint? = null

    /** Feed points in order; returns a stop when the user leaves a place they stayed at long enough. */
    fun onPoint(p: TrackPoint): TrackStop? {
        val a = anchor
        if (a == null) { anchor = p; lastInside = p; return null }
        return if (Geo.distanceMeters(a.point, p.point) <= radiusM) {
            lastInside = p; null
        } else {
            val end = lastInside ?: a
            val stop = if (end.time - a.time >= minDuration) TrackStop(a.time, end.time, a.point) else null
            anchor = p; lastInside = p
            stop
        }
    }

    /** A stop still in progress, for when recording ends while stationary. */
    fun pending(): TrackStop? {
        val a = anchor ?: return null
        val end = lastInside ?: return null
        return if (end.time - a.time >= minDuration) TrackStop(a.time, end.time, a.point) else null
    }

    fun reset() { anchor = null; lastInside = null }
}

/** Incremental statistics; altitude changes under [climbThresholdM] are treated as noise. */
class TrackStatsAccumulator(
    initial: TrackStats = TrackStats(),
    private val movingSpeedMps: Double = 0.5,
    private val climbThresholdM: Double = 4.0,
) {
    var stats: TrackStats = initial
        private set
    private var last: TrackPoint? = null
    private var altRef: Double? = null

    /** The next point starts a new segment: no distance or time is added across the gap. */
    fun breakSegment() { last = null }

    fun add(p: TrackPoint): TrackStats {
        val prev = last
        var s = stats
        if (prev != null) {
            val d = Geo.distanceMeters(prev.point, p.point)
            val dt = ((p.time - prev.time).inWholeMilliseconds / 1000.0).coerceAtLeast(0.0)
            val v = p.speedMps ?: if (dt > 0) d / dt else 0.0
            s = s.copy(
                distanceM = s.distanceM + d,
                elapsedSeconds = s.elapsedSeconds + dt.toLong(),
                movingSeconds = s.movingSeconds + if (v >= movingSpeedMps) dt.toLong() else 0,
                maxSpeedMps = maxOf(s.maxSpeedMps, v),
            )
        }
        p.altitudeM?.let { alt ->
            s = s.copy(
                minAltitudeM = s.minAltitudeM?.let { minOf(it, alt) } ?: alt,
                maxAltitudeM = s.maxAltitudeM?.let { maxOf(it, alt) } ?: alt,
            )
            val ref = altRef
            if (ref == null) altRef = alt
            else if (abs(alt - ref) >= climbThresholdM) {
                s = if (alt > ref) s.copy(ascentM = s.ascentM + (alt - ref)) else s.copy(descentM = s.descentM + (ref - alt))
                altRef = alt
            }
        }
        last = p
        stats = s
        return s
    }

    companion object {
        fun of(points: List<TrackPoint>): TrackStats {
            val acc = TrackStatsAccumulator()
            points.forEach { acc.add(it) }
            return acc.stats
        }
    }
}

/** Elevation profile samples: cumulative distance against altitude. */
fun elevationProfile(points: List<TrackPoint>): List<Pair<Double, Double>> {
    var d = 0.0
    var prev: TrackPoint? = null
    return points.mapNotNull { p ->
        prev?.let { d += Geo.distanceMeters(it.point, p.point) }
        prev = p
        p.altitudeM?.let { d to it }
    }
}
