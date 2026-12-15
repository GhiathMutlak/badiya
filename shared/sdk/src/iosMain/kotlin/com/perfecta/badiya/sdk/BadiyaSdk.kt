package com.perfecta.badiya.sdk

import com.perfecta.badiya.data.FoundationHijriCalendar
import com.perfecta.badiya.data.PackInstaller
import com.perfecta.badiya.data.SqlPackRepository
import com.perfecta.badiya.data.iosDatabase
import com.perfecta.badiya.data.iosHttpClient
import com.perfecta.badiya.data.iosSettings
import com.perfecta.badiya.domain.almanac.GetToday
import com.perfecta.badiya.domain.car.CarRepository
import com.perfecta.badiya.domain.coordinates.CoordinateParser
import com.perfecta.badiya.domain.places.PlaceRepository
import com.perfecta.badiya.domain.ports.HeadingSource
import com.perfecta.badiya.domain.ports.HijriCalendar
import com.perfecta.badiya.domain.ports.LocationSource
import com.perfecta.badiya.domain.ports.PackDownloader
import com.perfecta.badiya.domain.settings.SettingsRepository
import com.perfecta.badiya.domain.tracks.RecordTrack
import com.perfecta.badiya.domain.tracks.TrackRepository
import org.koin.core.Koin
import org.koin.core.context.startKoin
import org.koin.dsl.module

/** Entry point for Swift: start once from the App, then read the shared objects. */
object BadiyaSdk {
    private var koin: Koin? = null
    private val k get() = checkNotNull(koin) { "Call BadiyaSdk.start first" }

    fun start(config: AppConfig, location: LocationSource, heading: HeadingSource, downloader: PackDownloader) {
        if (koin != null) return
        koin = startKoin {
            modules(
                module {
                    single { iosDatabase() }
                    single { iosSettings() }
                    single { iosHttpClient() }
                    single<HijriCalendar> { FoundationHijriCalendar() }
                    single { location }
                    single { heading }
                    single { downloader }
                },
                sharedModule(config),
            )
        }.koin
    }

    val tracks: TrackRepository get() = k.get()
    val places: PlaceRepository get() = k.get()
    val car: CarRepository get() = k.get()
    val settings: SettingsRepository get() = k.get()
    val packs: SqlPackRepository get() = k.get()
    val installer: PackInstaller get() = k.get()
    val recorder: RecordTrack get() = k.get()
    val today: GetToday get() = k.get()
    val location: LocationSource get() = k.get()
    val heading: HeadingSource get() = k.get()
    fun coordinateParser(): CoordinateParser = k.get()
}
