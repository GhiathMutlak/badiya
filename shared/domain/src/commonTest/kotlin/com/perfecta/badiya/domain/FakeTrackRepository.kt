package com.perfecta.badiya.domain

import com.perfecta.badiya.domain.tracks.Track
import com.perfecta.badiya.domain.tracks.TrackPoint
import com.perfecta.badiya.domain.tracks.TrackRepository
import com.perfecta.badiya.domain.tracks.TrackState
import com.perfecta.badiya.domain.tracks.TrackStats
import com.perfecta.badiya.domain.tracks.TrackStop
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlin.time.Instant

class FakeTrackRepository : TrackRepository {
    val tracks = mutableMapOf<String, Track>()
    private val pts = mutableMapOf<String, MutableList<TrackPoint>>()
    private val stops = mutableMapOf<String, MutableList<TrackStop>>()
    private val tick = MutableStateFlow(0)
    private fun bump() { tick.value++ }

    override fun observeTracks(): Flow<List<Track>> = tick.map { tracks.values.toList() }
    override fun observeTrack(id: String): Flow<Track?> = tick.map { tracks[id] }
    override fun observePoints(id: String): Flow<List<TrackPoint>> = tick.map { pts[id].orEmpty().toList() }
    override fun observeStops(id: String): Flow<List<TrackStop>> = tick.map { stops[id].orEmpty().toList() }
    override suspend fun activeTrack(): Track? = tracks.values.firstOrNull { it.state == TrackState.RECORDING || it.state == TrackState.PAUSED }
    override suspend fun create(id: String, name: String, startedAt: Instant): Track =
        Track(id, name, startedAt, null, TrackState.RECORDING, TrackStats()).also { tracks[id] = it; bump() }
    override suspend fun appendPoint(trackId: String, point: TrackPoint) { pts.getOrPut(trackId) { mutableListOf() } += point; bump() }
    override suspend fun lastPoint(trackId: String): TrackPoint? = pts[trackId]?.lastOrNull()
    override suspend fun points(trackId: String): List<TrackPoint> = pts[trackId].orEmpty().toList()
    override suspend fun addStop(trackId: String, stop: TrackStop) { stops.getOrPut(trackId) { mutableListOf() } += stop; bump() }
    override suspend fun updateStats(trackId: String, stats: TrackStats) { tracks[trackId] = tracks.getValue(trackId).copy(stats = stats); bump() }
    override suspend fun setState(trackId: String, state: TrackState, endedAt: Instant?) {
        tracks[trackId] = tracks.getValue(trackId).copy(state = state, endedAt = endedAt ?: tracks.getValue(trackId).endedAt); bump()
    }
    override suspend fun rename(trackId: String, name: String) { tracks[trackId] = tracks.getValue(trackId).copy(name = name); bump() }
    override suspend fun delete(trackId: String) { tracks.remove(trackId); pts.remove(trackId); bump() }
}
