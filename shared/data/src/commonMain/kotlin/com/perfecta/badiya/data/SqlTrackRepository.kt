package com.perfecta.badiya.data

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOneOrNull
import com.perfecta.badiya.data.db.BadiyaDatabase
import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.tracks.Track
import com.perfecta.badiya.domain.tracks.TrackPoint
import com.perfecta.badiya.domain.tracks.TrackRepository
import com.perfecta.badiya.domain.tracks.TrackState
import com.perfecta.badiya.domain.tracks.TrackStats
import com.perfecta.badiya.domain.tracks.TrackStop
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlin.time.Instant
import com.perfecta.badiya.data.db.Track as TrackRow
import com.perfecta.badiya.data.db.Track_point as PointRow
import com.perfecta.badiya.data.db.Track_stop as StopRow

class SqlTrackRepository(private val db: BadiyaDatabase, private val io: CoroutineDispatcher = ioDispatcher) : TrackRepository {
    private val q get() = db.trackQueries

    override fun observeTracks(): Flow<List<Track>> = q.allTracks(::trackOf).asFlow().mapToList(io)
    override fun observeTrack(id: String): Flow<Track?> = q.trackById(id, ::trackOf).asFlow().mapToOneOrNull(io)
    override fun observePoints(trackId: String): Flow<List<TrackPoint>> = q.pointsOf(trackId).asFlow().mapToList(io).mapRows(::pointOf)
    override fun observeStops(trackId: String): Flow<List<TrackStop>> = q.stopsOf(trackId).asFlow().mapToList(io).mapRows(::stopOf)

    override suspend fun activeTrack(): Track? = withContext(io) { q.activeTrack(::trackOf).executeAsOneOrNull() }

    override suspend fun create(id: String, name: String, startedAt: Instant): Track = withContext(io) {
        q.insertTrack(id, name, startedAt.toEpochMilliseconds(), TrackState.RECORDING.name)
        Track(id, name, startedAt, null, TrackState.RECORDING, TrackStats())
    }

    override suspend fun appendPoint(trackId: String, point: TrackPoint): Unit = withContext(io) {
        q.insertPoint(trackId, point.seq, point.point.lat, point.point.lon, point.time.toEpochMilliseconds(),
            point.altitudeM, point.speedMps, point.accuracyM)
    }

    override suspend fun lastPoint(trackId: String): TrackPoint? = withContext(io) { q.lastPoint(trackId).executeAsOneOrNull()?.let(::pointOf) }
    override suspend fun points(trackId: String): List<TrackPoint> = withContext(io) { q.pointsOf(trackId).executeAsList().map(::pointOf) }

    override suspend fun addStop(trackId: String, stop: TrackStop): Unit = withContext(io) {
        q.insertStop(trackId, stop.start.toEpochMilliseconds(), stop.end.toEpochMilliseconds(), stop.point.lat, stop.point.lon)
    }

    override suspend fun updateStats(trackId: String, stats: TrackStats): Unit = withContext(io) {
        with(stats) { q.updateStats(distanceM, movingSeconds, elapsedSeconds, maxSpeedMps, ascentM, descentM, minAltitudeM, maxAltitudeM, trackId) }
    }

    override suspend fun setState(trackId: String, state: TrackState, endedAt: Instant?): Unit = withContext(io) {
        q.setState(state.name, endedAt?.toEpochMilliseconds(), trackId)
    }

    override suspend fun rename(trackId: String, name: String): Unit = withContext(io) { q.rename(name, trackId) }

    override suspend fun delete(trackId: String): Unit = withContext(io) {
        db.transaction { q.deletePoints(trackId); q.deleteStops(trackId); q.deleteTrack(trackId) }
    }

    private fun trackOf(
        id: String, name: String, startedAt: Long, endedAt: Long?, state: String, distance: Double, moving: Long, elapsed: Long,
        maxSpeed: Double, ascent: Double, descent: Double, minAlt: Double?, maxAlt: Double?,
    ) = Track(id, name, Instant.fromEpochMilliseconds(startedAt), endedAt?.let(Instant::fromEpochMilliseconds), TrackState.valueOf(state),
        TrackStats(distance, moving, elapsed, maxSpeed, ascent, descent, minAlt, maxAlt))

    private fun pointOf(r: PointRow) = TrackPoint(r.seq, GeoPoint(r.lat, r.lon), Instant.fromEpochMilliseconds(r.time_ms), r.alt_m, r.speed_mps, r.accuracy_m)
    private fun stopOf(r: StopRow) = TrackStop(Instant.fromEpochMilliseconds(r.start_ms), Instant.fromEpochMilliseconds(r.end_ms), GeoPoint(r.lat, r.lon))

    @Suppress("unused") private fun unused(t: TrackRow) = t
}

internal fun <A, B> Flow<List<A>>.mapRows(f: (A) -> B): Flow<List<B>> = kotlinx.coroutines.flow.flow { collect { emit(it.map(f)) } }
