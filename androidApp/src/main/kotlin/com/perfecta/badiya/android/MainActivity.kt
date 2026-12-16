package com.perfecta.badiya.android

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.perfecta.badiya.android.recording.RecordingController
import com.perfecta.badiya.android.ui.BadiyaRoot
import com.perfecta.badiya.android.ui.theme.BadiyaTheme
import com.perfecta.badiya.domain.settings.SettingsRepository
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {
    private val recording: RecordingController by inject()
    private val settings: SettingsRepository by inject()

    /** Text, link or GPX handed to the app by another app; consumed by the UI once. */
    val incoming = mutableStateOf<Incoming?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        recording.restoreIfNeeded()
        handle(intent)
        lifecycleScope.launch {
            settings.settings.collect { s ->
                if (s.keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        setContent { BadiyaTheme { BadiyaRoot(incoming) } }
    }

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(localized(newBase))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        incoming.value = when {
            intent == null -> null
            intent.action == ACTION_OPEN_RECORDING -> Incoming.OpenRecording
            intent.action == ACTION_OPEN_MAP -> Incoming.OpenMap
            intent.action == Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)?.let { Incoming.Text(it) }
            intent.action == Intent.ACTION_VIEW && intent.scheme == "geo" -> Incoming.Text(intent.dataString.orEmpty())
            intent.action == Intent.ACTION_VIEW && intent.data != null -> Incoming.Gpx(intent.data!!)
            else -> null
        }
    }

    sealed interface Incoming {
        data object OpenRecording : Incoming
        data object OpenMap : Incoming
        data class Text(val text: String) : Incoming
        data class Gpx(val uri: android.net.Uri) : Incoming
    }

    companion object {
        const val ACTION_OPEN_RECORDING = "com.perfecta.badiya.OPEN_RECORDING"
        const val ACTION_OPEN_MAP = "com.perfecta.badiya.OPEN_MAP"
    }
}
