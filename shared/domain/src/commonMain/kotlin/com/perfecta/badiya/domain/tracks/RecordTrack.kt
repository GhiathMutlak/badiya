package com.perfecta.badiya.domain.tracks

import com.perfecta.badiya.domain.ports.Fix
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock
import kotlin.time.Instant

data class RecordingState(
    val trackId: String? = null,
    val state: TrackState? = null,
    val stats: TrackStats = TrackStats(),
    val stopCount: Int = 0,
    val lastFix: Fix? = null,
)

/**
 * Records a track. The platform's background service feeds every fix to [onFix];
 * each accepted point is written through the repository before the next is read,
 * so a crash loses at most the fix in flight (TRK-01, TRK-02).
 */
class RecordTrack(
    private val repository: TrackRepository,
    private val clock: Clock = Clock.System,
    private val newId: () -> String,
    private val filter: FixFilter = FixFilter(),
) {
    private val mutex = Mutex()
    private val _state = MutableStateFlow(RecordingState())
    val state: StateFlow<RecordingState> = _state.asStateFlow()

    private var stopDetector = StopDetector()
    private var accumulator = TrackStatsAccumulator()
    private var lastPoint: TrackPoint? = null
    private var nextSeq = 0L
    private var segmentBreak = false
    private var stopCount = 0

    /** Resumes a recording that was running when the process died. */
    suspend fun restore(): Boolean = mutex.withLock {
        val active = repository.activeTrack() ?: return@withLock false
        val points = repository.points(active.id)
        accumulator = TrackStatsAccumulator()
        stopDetector = StopDetector()
        points.forEach { accumulator.add(it); stopDetector.onPoint(it) }
        lastPoint = points.lastOrNull()
        nextSeq = (lastPoint?.seq ?: -1) + 1
        segmentBreak = true // time has passed since the process died
        _state.value = RecordingState(active.id, active.state, accumulator.stats, stopCount)
        true
    }

    suspend fun start(name: String): String = mutex.withLock {
        repository.activeTrack()?.let { return@withLock it.id }
        val id = newId()
        repository.create(id, name, clock.now())
        accumulator = TrackStatsAccumulator(); stopDetector = StopDetector(); lastPoint = null; nextSeq = 0; segmentBreak = false; stopCount = 0
        _state.value = RecordingState(id, TrackState.RECORDING)
        id
    }

    suspend fun onFix(fix: Fix) = mutex.withLock {
        val s = _state.value
        val id = s.trackId ?: return@withLock
        _state.value = s.copy(lastFix = fix)
        if (s.state != TrackState.RECORDING) return@withLock
        val reference = if (segmentBreak) null else lastPoint
        if (filter.check(fix, reference) != FixFilter.Verdict.Accept) return@withLock
        if (segmentBreak) { accumulator.breakSegment(); segmentBreak = false }
        val point = TrackPoint(
            seq = nextSeq++,
            point = fix.point, time = fix.time, altitudeM = fix.altitudeM,
            speedMps = fix.speedMps, accuracyM = fix.accuracyM,
        )
        repository.appendPoint(id, point)
        lastPoint = point
        val stats = accumulator.add(point)
        stopDetector.onPoint(point)?.let { repository.addStop(id, it); stopCount++ }
        if (point.seq % 10 == 0L) repository.updateStats(id, stats)
        _state.value = _state.value.copy(stats = stats, stopCount = stopCount)
    }

    suspend fun pause() = setState(TrackState.PAUSED)
    suspend fun resume() = setState(TrackState.RECORDING)

    suspend fun stop(): String? = mutex.withLock {
        val id = _state.value.trackId ?: return@withLock null
        stopDetector.pending()?.let { repository.addStop(id, it) }
        repository.updateStats(id, accumulator.stats)
        repository.setState(id, TrackState.FINISHED, clock.now())
        _state.value = RecordingState()
        id
    }

    private suspend fun setState(state: TrackState) = mutex.withLock {
        val id = _state.value.trackId ?: return@withLock
        repository.setState(id, state, null)
        // The gap across a pause is not driven distance: start a new segment on resume.
        if (state == TrackState.RECORDING) segmentBreak = true
        _state.value = _state.value.copy(state = state)
    }

    fun elapsedSince(start: Instant): Long = (clock.now() - start).inWholeSeconds
}
