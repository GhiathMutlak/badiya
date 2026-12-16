package com.perfecta.badiya.android

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.perfecta.badiya.sdk.LocationHub
import com.perfecta.badiya.android.recording.RecordingController
import com.perfecta.badiya.android.ui.appViewModels
import com.perfecta.badiya.android.ui.calendar.CalendarScreen
import com.perfecta.badiya.android.ui.car.CarScreen
import com.perfecta.badiya.android.ui.compass.CompassScreen
import com.perfecta.badiya.android.ui.coords.CoordsScreen
import com.perfecta.badiya.android.ui.onboarding.OnboardingScreen
import com.perfecta.badiya.android.ui.packs.PacksScreen
import com.perfecta.badiya.android.ui.places.PlaceEditorScreen
import com.perfecta.badiya.android.ui.places.PlacesScreen
import com.perfecta.badiya.android.ui.rain.RainScreen
import com.perfecta.badiya.android.ui.settings.SettingsScreen
import com.perfecta.badiya.android.ui.sky.SkyScreen
import com.perfecta.badiya.android.ui.theme.Badiya
import com.perfecta.badiya.android.ui.theme.BadiyaTheme
import com.perfecta.badiya.android.ui.tracks.TrackDetailScreen
import com.perfecta.badiya.android.ui.tracks.TracksScreen
import com.perfecta.badiya.domain.car.CarRepository
import com.perfecta.badiya.domain.car.ParkedCar
import com.perfecta.badiya.domain.geo.Geo
import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.places.Place
import com.perfecta.badiya.domain.places.PlaceKind
import com.perfecta.badiya.domain.places.PlaceRepository
import com.perfecta.badiya.domain.places.PlaceSource
import com.perfecta.badiya.domain.ports.Fix
import com.perfecta.badiya.domain.ports.Heading
import com.perfecta.badiya.domain.ports.HeadingAccuracy
import com.perfecta.badiya.domain.ports.HeadingSource
import com.perfecta.badiya.domain.ports.LocationSource
import com.perfecta.badiya.domain.ports.PackDownloader
import com.perfecta.badiya.domain.tracks.TrackPoint
import com.perfecta.badiya.domain.tracks.TrackRepository
import com.perfecta.badiya.domain.tracks.TrackState
import com.perfecta.badiya.domain.tracks.TrackStatsAccumulator
import com.perfecta.badiya.sdk.AppConfig
import com.perfecta.badiya.sdk.androidDataModule
import com.perfecta.badiya.sdk.sharedModule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.sin
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

val HERE = GeoPoint(24.90333, 46.92500)

class TestApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val fix = Fix(HERE, Clock.System.now(), 4.0, 612.0, 0.0, null)
        startKoin {
            modules(
                androidDataModule(this@TestApp),
                sharedModule(AppConfig("http://127.0.0.1:9/catalog.json", filesDir.absolutePath)),
                module {
                    single<LocationSource> { object : LocationSource {
                        override val fixes: Flow<Fix> = flow { while (true) { emit(fix.copy(time = Clock.System.now())); kotlinx.coroutines.delay(1000) } }
                        override suspend fun lastKnown() = fix
                    } }
                    single<HeadingSource> { object : HeadingSource {
                        override val headings: Flow<Heading> = flow { emit(Heading(312.0, HeadingAccuracy.HIGH)) }
                    } }
                    single<PackDownloader> { object : PackDownloader {
                        override fun enqueue(packId: String, url: String, sha256: String, bytes: Long) {}
                        override fun cancel(packId: String) {}
                    } }
                    single { scope }
                    single { LocationHub(get(), get(), scope) }
                    single { RecordingController(this@TestApp, get(), get(), scope) }
                },
                appViewModels,
            )
        }
    }
}

/**
 * Renders each screen in Arabic on a phone-sized canvas, to compare with the
 * approved design. Run: ./gradlew :androidApp:recordRoborazziDebug
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, sdk = [35], qualifiers = "ar-w390dp-h844dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    @After fun tearDown() { stopKoin() }

    private inline fun <reified T : Any> get(): T = GlobalContext.get().get()

    private fun seed() = runBlocking {
        val places = get<PlaceRepository>()
        val now = Clock.System.now()
        fun at(b: Double, km: Double) = Geo.destination(HERE, b, km * 1000)
        listOf(
            Triple("بئر الثمامة", PlaceKind.WELL, at(40.0, 3.6)), Triple("شعيب الجافورة", PlaceKind.SHAIB, at(88.0, 5.1)),
            Triple("روضة التنهات", PlaceKind.RAWDA, at(5.0, 9.8)), Triple("جبل أبو رخم", PlaceKind.MOUNTAIN, at(272.0, 14.0)),
            Triple("روضة خريم", PlaceKind.RAWDA, at(42.0, 38.4)), Triple("نفود الثويرات", PlaceKind.DUNE, at(315.0, 61.0)),
        ).forEachIndexed { i, (n, k, p) ->
            places.upsert(Place("p$i", n, kind = k, point = p, source = PlaceSource.OSM, createdAt = now))
        }
        places.upsert(Place("mine", "مخيم الشباب", kind = PlaceKind.CAMP, point = at(220.0, 12.4), source = PlaceSource.USER, createdAt = now))
        get<CarRepository>().save(ParkedCar(at(225.0, 0.45), 6.0, now - 40.minutes))
        val tracks = get<TrackRepository>()
        tracks.create("t1", "رحلة روضة خريم", now - 3.minutes * 60)
        val pts = (0..120).map { i ->
            TrackPoint(i.toLong(), Geo.destination(HERE, 40.0 + 10 * sin(i / 10.0), i * 320.0), now - (180 - i).minutes, 600 + 40 * sin(i / 15.0), 9.0, 5.0)
        }
        pts.forEach { tracks.appendPoint("t1", it) }
        tracks.updateStats("t1", TrackStatsAccumulator.of(pts))
        tracks.setState("t1", TrackState.FINISHED, pts.last().time)
    }

    private fun shot(name: String, content: @Composable () -> Unit) {
        seed()
        compose.setContent {
            BadiyaTheme { Box(Modifier.fillMaxSize().background(Badiya.Night)) { content() } }
        }
        repeat(6) { compose.mainClock.advanceTimeBy(500); Thread.sleep(150) }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }

    @Test fun compass() = shot("01-compass") { CompassScreen(rememberNavController()) }
    @Test fun places() = shot("02-places") { PlacesScreen(rememberNavController()) }
    @Test fun car() = shot("03-car") { CarScreen(rememberNavController()) }
    @Test fun coords() = shot("04-coords") { CoordsScreen(rememberNavController(), "نلتقي عند المخيم 46 55 30 , 24 54 12") }
    @Test fun calendar() = shot("05-calendar") { CalendarScreen(rememberNavController()) }
    @Test fun sky() = shot("06-sky") { SkyScreen(onBack = {}) }
    @Test fun rain() = shot("07-rain") { RainScreen(rememberNavController()) }
    @Test fun tracks() = shot("08-tracks") { TracksScreen(rememberNavController(), null) }
    @Test fun trackDetail() = shot("09-track-detail") { TrackDetailScreen(rememberNavController(), "t1") }
    @Test fun packs() = shot("10-packs") { PacksScreen(onBack = {}) }
    @Test fun settings() = shot("11-settings") { SettingsScreen(rememberNavController()) }
    @Test fun onboarding() = shot("12-onboarding") { OnboardingScreen(onDone = {}, onPacks = {}) }
    @Test fun placeEditor() = shot("13-place-editor") { PlaceEditorScreen(onBack = {}, placeId = null, at = HERE) }

    private val central = com.perfecta.badiya.domain.packs.RegionInfo("sa-c", "وسط السعودية", "Central Saudi Arabia",
        listOf(41.0, 18.0, 51.0, 29.0), listOf(com.perfecta.badiya.domain.packs.PackInfo("sa-c/base", "sa-c",
            com.perfecta.badiya.domain.packs.PackKind.BASE, false, "ODbL-1.0", "OSM", "https://x", 245_000_000, "a".repeat(64))),
        country = "sa", countryNameAr = "السعودية", countryNameEn = "Saudi Arabia", areasAr = "الرياض، القصيم", areasEn = "Riyadh, Al Qassim")

    private fun offer(downloaded: Long) = com.perfecta.badiya.domain.packs.MapOffer(central,
        com.perfecta.badiya.domain.packs.MapRegions.progress(central,
            if (downloaded == 0L) emptyMap() else mapOf("sa-c/base" to com.perfecta.badiya.domain.packs.InstalledPack(central.packs[0],
                com.perfecta.badiya.domain.packs.PackStatus.DOWNLOADING, downloaded, null, "2026.12")), false),
        previewOnline = downloaded == 0L)

    @Test fun mapOffer() = shot("14-map-offer") {
        Box(Modifier.fillMaxSize().background(Badiya.Land)) {
            Box(Modifier.align(androidx.compose.ui.Alignment.BottomCenter)) {
                com.perfecta.badiya.android.ui.map.OfferCard(offer(0), null, {}, {}, {})
            }
        }
    }

    @Test fun mapOfferDownloading() = shot("15-map-offer-downloading") {
        Box(Modifier.fillMaxSize().background(Badiya.Land)) {
            Box(Modifier.align(androidx.compose.ui.Alignment.BottomCenter)) {
                com.perfecta.badiya.android.ui.map.OfferCard(offer(118_000_000), null, {}, {}, {})
            }
        }
    }

    @Suppress("unused") private val keep = 0.seconds
}
