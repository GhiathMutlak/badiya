package com.perfecta.badiya.sdk

import com.perfecta.badiya.data.CatalogClient
import com.perfecta.badiya.data.PackFiles
import com.perfecta.badiya.data.PackInstaller
import com.perfecta.badiya.data.SettingsStore
import com.perfecta.badiya.data.SqlCarRepository
import com.perfecta.badiya.data.SqlPackRepository
import com.perfecta.badiya.data.SqlPlaceRepository
import com.perfecta.badiya.data.SqlTrackRepository
import com.perfecta.badiya.domain.almanac.GetToday
import com.perfecta.badiya.domain.almanac.PrayerTimesCalculator
import com.perfecta.badiya.domain.car.CarRepository
import com.perfecta.badiya.domain.coordinates.CoordinateParser
import com.perfecta.badiya.domain.packs.PackRepository
import com.perfecta.badiya.domain.places.PlaceRepository
import com.perfecta.badiya.domain.settings.FeatureFlags
import com.perfecta.badiya.domain.settings.SettingsRepository
import com.perfecta.badiya.domain.tracks.RecordTrack
import com.perfecta.badiya.domain.tracks.TrackRepository
import okio.FileSystem
import okio.Path.Companion.toPath
import org.koin.core.module.Module
import org.koin.dsl.module
import kotlin.random.Random

/** Where the app reads its catalog. Set per build; see SRS 3.4. */
data class AppConfig(
    val catalogUrl: String,
    val packsDir: String,
    val flags: FeatureFlags = FeatureFlags(),
)

/**
 * Shared wiring. Each platform module must provide: BadiyaDatabase, Settings,
 * HttpClient, HijriCalendar, PackDownloader, LocationSource and HeadingSource.
 */
fun sharedModule(config: AppConfig): Module = module {
    single { config }
    single { config.flags }
    single { SettingsStore(get()) }
    single<SettingsRepository> { get<SettingsStore>() }
    single { SqlTrackRepository(get()) }
    single<TrackRepository> { get<SqlTrackRepository>() }
    single { SqlPlaceRepository(get()) }
    single<PlaceRepository> { get<SqlPlaceRepository>() }
    single<CarRepository> { SqlCarRepository(get()) }
    single { CatalogClient(get(), config.catalogUrl) }
    single { SqlPackRepository(get(), get(), get()) }
    single<PackRepository> { get<SqlPackRepository>() }
    single { PackFiles(FileSystem.SYSTEM, config.packsDir.toPath()) }
    single { PackInstaller(get(), get(), get(), get()) }
    single { RecordTrack(get(), newId = ::newId) }
    single { PrayerTimesCalculator() }
    single { GetToday(get(), get()) }
    factory { CoordinateParser() }
}

fun newId(): String {
    val bytes = Random.nextBytes(16)
    return bytes.joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
}
