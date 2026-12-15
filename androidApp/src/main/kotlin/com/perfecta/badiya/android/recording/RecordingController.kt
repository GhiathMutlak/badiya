package com.perfecta.badiya.android.recording

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.perfecta.badiya.domain.tracks.RecordTrack
import com.perfecta.badiya.domain.tracks.RecordingState
import com.perfecta.badiya.domain.tracks.TrackState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Starts and stops recording; the service does the listening (TRK-01..03). */
class RecordingController(
    private val context: Context,
    private val recorder: RecordTrack,
    @Suppress("unused") private val location: com.perfecta.badiya.android.platform.LocationHub,
    private val scope: CoroutineScope,
) {
    val state: StateFlow<RecordingState> get() = recorder.state

    /** Picks up a recording that was running when the process died. */
    fun restoreIfNeeded() = scope.launch {
        if (recorder.restore() && recorder.state.value.state == TrackState.RECORDING) startService()
    }

    fun start(name: String) = scope.launch {
        recorder.start(name)
        startService()
    }

    fun pause() = scope.launch { recorder.pause() }
    fun resume() = scope.launch { recorder.resume(); startService() }

    /** Finishes and returns the track id through [onDone]. */
    fun stop(onDone: (String?) -> Unit = {}) = scope.launch {
        val id = recorder.stop()
        context.stopService(Intent(context, RecordingService::class.java))
        onDone(id)
    }

    private fun startService() {
        ContextCompat.startForegroundService(context, Intent(context, RecordingService::class.java))
    }
}
