package com.perfecta.badiya.android

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.work.Configuration
import com.perfecta.badiya.android.platform.FusedLocationSource
import com.perfecta.badiya.android.platform.NetworkMonitor
import com.perfecta.badiya.android.platform.OverviewMap
import com.perfecta.badiya.sdk.LocationHub
import com.perfecta.badiya.android.platform.SensorHeadingSource
import com.perfecta.badiya.android.platform.WorkManagerPackDownloader
import com.perfecta.badiya.android.recording.RecordingController
import com.perfecta.badiya.android.ui.appViewModels
import com.perfecta.badiya.domain.ports.HeadingSource
import com.perfecta.badiya.domain.ports.LocationSource
import com.perfecta.badiya.domain.ports.PackDownloader
import com.perfecta.badiya.domain.settings.FeatureFlags
import com.perfecta.badiya.sdk.AppConfig
import com.perfecta.badiya.sdk.androidDataModule
import com.perfecta.badiya.sdk.sharedModule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.dsl.module
import org.maplibre.android.MapLibre
import java.io.File

class BadiyaApp : Application(), Configuration.Provider {
    /** Lives as long as the process; used for work that must not die with a screen. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setMinimumLoggingLevel(android.util.Log.WARN).build()

    override fun onCreate() {
        super.onCreate()
        // MapLibre must be initialised before any MapView is created. Maps come from local PMTiles
        // files, or from the pack catalog for an online preview; no tile server or API key is used.
        MapLibre.getInstance(this)
        createChannels()
        val config = AppConfig(
            catalogUrl = BuildConfig.CATALOG_URL,
            packsDir = File(filesDir, "packs").apply { mkdirs() }.absolutePath,
            flags = FeatureFlags(proEnabled = BuildConfig.PRO_ENABLED),
        )
        startKoin {
            androidContext(this@BadiyaApp)
            modules(
                androidDataModule(this@BadiyaApp),
                sharedModule(config),
                module {
                    single { appScope }
                    single<LocationSource> { FusedLocationSource(this@BadiyaApp) }
                    single<HeadingSource> { SensorHeadingSource(this@BadiyaApp, get()) }
                    single<PackDownloader> { WorkManagerPackDownloader(this@BadiyaApp) }
                    single { LocationHub(get(), get(), appScope) }
                    single { RecordingController(this@BadiyaApp, get(), get(), appScope) }
                    single { OverviewMap(this@BadiyaApp, appScope) }
                    single { NetworkMonitor(this@BadiyaApp) }
                },
                appViewModels,
            )
        }
    }

    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_RECORDING, getString(R.string.channel_recording), NotificationManager.IMPORTANCE_LOW)
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_DOWNLOADS, getString(R.string.channel_downloads), NotificationManager.IMPORTANCE_LOW)
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERTS, getString(R.string.channel_alerts), NotificationManager.IMPORTANCE_HIGH)
        )
    }

    companion object {
        const val CHANNEL_RECORDING = "recording"
        const val CHANNEL_DOWNLOADS = "downloads"
        const val CHANNEL_ALERTS = "alerts"
    }
}
