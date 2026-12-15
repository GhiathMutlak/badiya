package com.perfecta.badiya.android.recording

import android.app.Notification
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.perfecta.badiya.android.BadiyaApp
import com.perfecta.badiya.android.MainActivity
import com.perfecta.badiya.android.R
import com.perfecta.badiya.domain.navigation.Format
import com.perfecta.badiya.domain.ports.LocationSource
import com.perfecta.badiya.domain.tracks.RecordTrack
import com.perfecta.badiya.domain.tracks.TrackState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/**
 * Foreground location service that records while the screen is off (TRK-03).
 * Started only by the user; shows a persistent notification with pause and stop.
 */
class RecordingService : LifecycleService() {
    private val recorder: RecordTrack by inject()
    private val location: LocationSource by inject()
    private var listening: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(), type)
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "badiya:recording").apply { setReferenceCounted(false); acquire(12 * 60 * 60 * 1000L) }

        lifecycleScope.launch {
            recorder.state.map { it.state }.distinctUntilChanged().collect { state ->
                when (state) {
                    TrackState.RECORDING -> listen()
                    TrackState.PAUSED -> { listening?.cancel(); listening = null }
                    TrackState.FINISHED, null -> { stopSelf(); return@collect }
                }
            }
        }
        lifecycleScope.launch {
            recorder.state.collect {
                try { NotificationManagerCompat.from(this@RecordingService).notify(NOTIFICATION_ID, notification()) } catch (_: SecurityException) { }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_PAUSE -> lifecycleScope.launch { recorder.pause() }
            ACTION_RESUME -> lifecycleScope.launch { recorder.resume() }
            ACTION_STOP -> lifecycleScope.launch { recorder.stop(); stopSelf() }
        }
        return START_STICKY
    }

    private fun listen() {
        if (listening?.isActive == true) return
        listening = lifecycleScope.launch { location.fixes.collect { recorder.onFix(it) } }
    }

    override fun onDestroy() {
        wakeLock?.takeIf { it.isHeld }?.release()
        super.onDestroy()
    }

    private fun notification(): Notification {
        val s = recorder.state.value
        val paused = s.state == TrackState.PAUSED
        val distance = Format.distance(s.stats.distanceM).toString()
        val open = PendingIntent.getActivity(this, 0,
            Intent(this, MainActivity::class.java).setAction(MainActivity.ACTION_OPEN_RECORDING),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        fun action(a: String, req: Int) = PendingIntent.getService(this, req,
            Intent(this, RecordingService::class.java).setAction(a), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Builder(this, BadiyaApp.CHANNEL_RECORDING)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(if (paused) R.string.recording_paused else R.string.recording_now))
            .setContentText(getString(R.string.recording_notification_text, distance))
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, getString(if (paused) R.string.resume else R.string.pause), action(if (paused) ACTION_RESUME else ACTION_PAUSE, 1))
            .addAction(0, getString(R.string.finish_and_save), action(ACTION_STOP, 2))
            .build()
    }

    companion object {
        const val NOTIFICATION_ID = 41
        const val ACTION_PAUSE = "pause"; const val ACTION_RESUME = "resume"; const val ACTION_STOP = "stop"
    }
}
