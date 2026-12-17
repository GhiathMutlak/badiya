@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.perfecta.badiya.sdk

import com.perfecta.badiya.data.FoundationHijriCalendar
import com.perfecta.badiya.data.PackInstaller
import com.perfecta.badiya.data.SettingsStore
import com.perfecta.badiya.data.SqlPackRepository
import com.perfecta.badiya.data.SqlPlaceRepository
import com.perfecta.badiya.data.iosDatabase
import com.perfecta.badiya.data.iosHttpClient
import com.perfecta.badiya.data.iosSettings
import com.perfecta.badiya.domain.almanac.GetToday
import com.perfecta.badiya.domain.car.CarRepository
import com.perfecta.badiya.domain.car.ParkedCar
import com.perfecta.badiya.domain.coordinates.CoordinateFormat
import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.navigation.Language
import com.perfecta.badiya.domain.packs.PackPlanner
import com.perfecta.badiya.domain.places.Place
import com.perfecta.badiya.domain.places.PlaceFilter
import com.perfecta.badiya.domain.places.PlaceKind
import com.perfecta.badiya.domain.places.PlaceQueries
import com.perfecta.badiya.domain.places.PlaceSource
import com.perfecta.badiya.domain.ports.HeadingSource
import com.perfecta.badiya.domain.ports.HijriCalendar
import com.perfecta.badiya.domain.ports.LocationSource
import com.perfecta.badiya.domain.ports.PackDownloader
import com.perfecta.badiya.domain.settings.FeatureFlags
import com.perfecta.badiya.domain.tracks.RecordTrack
import com.perfecta.badiya.domain.tracks.TrackRepository
import com.perfecta.badiya.domain.tracks.TrackState
import com.perfecta.badiya.domain.tracks.Trackback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import org.koin.core.Koin
import org.koin.core.context.startKoin
import org.koin.dsl.module
import platform.Foundation.NSFileManager
import platform.Foundation.NSLocale
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSUserDomainMask
import platform.Foundation.preferredLanguages
import kotlin.time.Clock

/**
 * Entry point for Swift. Call [start] once from the App; everything else is
 * read from here. Suspend functions and flows reach Swift through SKIE.
 */
object BadiyaSdk {
    private var koin: Koin? = null
    private val k get() = checkNotNull(koin) { "Call BadiyaSdk.start first" }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var recordingJob: Job? = null

    val language: Language
        get() = if ((NSLocale.preferredLanguages.firstOrNull() as? String)?.startsWith("ar") != false) Language.AR else Language.EN
    val isArabic: Boolean get() = language == Language.AR
    val ui: Presenters get() = Presenters(language)

    fun start(catalogUrl: String, proEnabled: Boolean) {
        if (koin != null) return
        val support = (NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true).first() as String)
        val packsDir = "$support/packs"
        NSFileManager.defaultManager.createDirectoryAtPath(packsDir, withIntermediateDirectories = true, attributes = null, error = null)
        val location = IosLocation()
        koin = startKoin {
            modules(
                module {
                    single { iosDatabase() }
                    single { iosSettings() }
                    single { iosHttpClient() }
                    single<HijriCalendar> { FoundationHijriCalendar() }
                    single { location }
                    single<LocationSource> { location }
                    single<HeadingSource> { location }
                    single<PackDownloader> { IosPackDownloader({ get() }, { get() }, scope) }
                    single { LocationHub(get(), get(), scope) }
                },
                sharedModule(AppConfig(catalogUrl, packsDir, FeatureFlags(proEnabled))),
            )
        }.koin
        scope.launch { if (recorder.restore() && recorder.state.value.state == TrackState.RECORDING) listen() }
    }

    private val location: IosLocation get() = k.get()
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /**
     * Calls [onEach] on the main thread with every value of [flow] until the
     * returned [Watch] is cancelled. Plain callbacks keep Swift free of Flow types.
     */
    private fun <T> watch(flow: Flow<T>, onEach: (T) -> Unit): Watch = Watch(mainScope.launch { flow.collect { onEach(it) } })

    fun watchLocation(onEach: (LocationState) -> Unit) = watch(locationFlow, onEach)
    fun watchHeading(onEach: (HeadingUi) -> Unit) = watch(headingFlow, onEach)
    fun watchGpsQuality(onEach: (String) -> Unit) = watch(gpsQuality, onEach)
    fun watchRecording(onEach: (RecordingUi) -> Unit) = watch(recordingFlow, onEach)
    fun watchOnboarding(onEach: (Flag) -> Unit) = watch(onboardingDone, onEach)
    fun watchPlaces(filterId: String, query: String, onEach: (List<PlaceRowUi>) -> Unit) = watch(nearbyPlaces(filterId, query), onEach)
    fun watchHasMap(onEach: (Flag) -> Unit) = watch(hasMap, onEach)
    fun watchMapStyle(hillshade: Boolean, contours: Boolean, imagery: Boolean, onlinePreview: Boolean, glyphsDir: String, onEach: (String) -> Unit) =
        watch(mapStyle(hillshade, contours, imagery, onlinePreview, glyphsDir), onEach)
    fun watchTrackLine(trackId: String, onEach: (List<GeoPoint>) -> Unit) = watch(trackLine(trackId), onEach)
    fun watchCar(onEach: (CarState) -> Unit) = watch(carFlow, onEach)
    fun watchTracks(onEach: (List<TrackRowUi>) -> Unit) = watch(tracksFlow, onEach)
    fun watchTrackStats(trackId: String, onEach: (TrackStatsState) -> Unit) = watch(trackStats(trackId), onEach)
    fun watchRegions(onEach: (List<RegionUi>) -> Unit) = watch(regionsFlow, onEach)
    fun watchAttributions(onEach: (List<String>) -> Unit) = watch(attributions, onEach)
    val hub: LocationHub get() = k.get()
    val tracks: TrackRepository get() = k.get()
    val places: SqlPlaceRepository get() = k.get()
    val car: CarRepository get() = k.get()
    val settings: SettingsStore get() = k.get()
    val packs: SqlPackRepository get() = k.get()
    val installer: PackInstaller get() = k.get()
    val recorder: RecordTrack get() = k.get()
    private val getToday: GetToday get() = k.get()
    private val flags: FeatureFlags get() = k.get()

    val locationAuthorized: StateFlow<Boolean> get() = location.authorized

    /** Flows shaped for SwiftUI: no nullable primitives, no Kotlin enums to switch on. */
    val gpsQuality: Flow<String> get() = hub.quality.map { it.name.lowercase() }
    val headingFlow: Flow<HeadingUi> get() = hub.heading.map { h -> HeadingUi(h?.trueDeg ?: 0.0, h != null) }
    val locationFlow: Flow<LocationState> get() = hub.fix.map { f -> LocationState(f?.let { ui.location(it, settings.settings.value.coordinateFormat) }) }
    val recordingFlow: Flow<RecordingUi> get() = recorder.state.map { s ->
        RecordingUi(s.trackId, s.state == TrackState.RECORDING, s.state == TrackState.PAUSED, ui.distance(s.stats.distanceM), s.stopCount)
    }
    val onboardingDone: Flow<Flag> get() = settings.settings.map { Flag(it.onboardingDone) }
    val tracksFlow: Flow<List<TrackRowUi>> get() = tracks.observeTracks().map { l -> l.map { ui.track(it) } }
    fun trackLine(trackId: String): Flow<List<GeoPoint>> = tracks.observePoints(trackId).map { l -> l.map { it.point } }
    fun kindLabel(kind: PlaceKind): String = if (isArabic) kind.arabic else kind.english
    fun cardinalOf(bearing: Double): String = ui.cardinal(bearing)
    fun distanceText(meters: Double): String = ui.distance(meters).text
    /** Sizes with Western digits (ByteCountFormatter writes Arabic-Indic digits in Arabic). */
    fun sizeText(bytes: Long): String = com.perfecta.badiya.domain.navigation.Format.size(bytes, language).toString()
    fun distanceBetween(aLat: Double, aLon: Double, bLat: Double, bLon: Double): Double =
        com.perfecta.badiya.domain.geo.Geo.distanceMeters(GeoPoint(aLat, aLon), GeoPoint(bLat, bLon))
    fun bearingBetween(aLat: Double, aLon: Double, bLat: Double, bLon: Double): Double =
        com.perfecta.badiya.domain.geo.Geo.bearing(GeoPoint(aLat, aLon), GeoPoint(bLat, bLon))
    fun trackStats(trackId: String): Flow<TrackStatsState> = tracks.observeTrack(trackId).map { t ->
        TrackStatsState(t?.let { TrackStatsUi(it.name, ui.distance(it.stats.distanceM), ui.clockText(it.stats.elapsedSeconds), ui.speed(it.stats.averageMovingSpeedMps),
            ui.speed(it.stats.maxSpeedMps), it.stats.ascentM.toInt(), it.stats.descentM.toInt()) })
    }
    suspend fun exportGpx(trackId: String): String {
        val t = tracks.points(trackId)
        val name = tracks.observeTrack(trackId).first()?.name ?: "Badiya"
        return com.perfecta.badiya.domain.tracks.Gpx.write(name, t)
    }
    fun renameTrack(id: String, name: String) = scope.launch { tracks.rename(id, name) }
    fun deleteTrack(id: String) = scope.launch { tracks.delete(id) }

    /** Trackback status for the navigation screen, or null without a fix. */
    fun trackbackUi(tb: Trackback): TrackbackUi? {
        val f = hub.fix.value ?: return null
        val s = tb.status(f.point)
        val heading = hub.heading.value?.trueDeg
        return TrackbackUi(ui.distance(s.remainingM), s.bearingToNextDeg, ui.cardinal(s.bearingToNextDeg),
            heading?.let { s.bearingToNextDeg - it } ?: s.bearingToNextDeg, heading != null, s.isOffTrack, ui.distance(s.offTrackM), s.progress,
            s.remainingM < 25, s.nextTarget.lat, s.nextTarget.lon)
    }
    fun requestLocationPermission() = location.requestPermission()

    // ---- Screen data -------------------------------------------------------

    /** Today for the compass and calendar; uses central Riyadh until the first fix. */
    fun today(): TodayUi {
        val p = hub.lastFix.value?.point ?: GeoPoint(24.7136, 46.6753)
        return ui.today(getToday(Clock.System.now(), p, TimeZone.currentSystemDefault()))
    }

    fun visibleStars(): List<StarUi> = ui.stars(hub.lastFix.value?.point ?: GeoPoint(24.7136, 46.6753), Clock.System.now())

    fun locationText(): LocationUi? = hub.lastFix.value?.let { ui.location(it, settings.settings.value.coordinateFormat) }

    /** [filterId] is a PlaceFilter name: ALL, MINE, FAVORITES or RECENT. */
    fun nearbyPlaces(filterId: String, query: String): Flow<List<PlaceRowUi>> = nearbyPlaces(PlaceFilter.valueOf(filterId), query)

    private fun nearbyPlaces(filter: PlaceFilter, query: String): Flow<List<PlaceRowUi>> =
        combine(places.observeAll(), hub.lastFix) { everything, fix ->
            val all = PlaceQueries.forLanguage(everything, language)
            val here = fix?.point
            val rows = when {
                query.isNotBlank() -> PlaceQueries.search(all.filter { PlaceQueries.matches(it, filter) }, query, here, 200).map { p ->
                    com.perfecta.badiya.domain.places.NearbyPlace(p,
                        here?.let { com.perfecta.badiya.domain.geo.Geo.distanceMeters(it, p.point) } ?: 0.0,
                        here?.let { com.perfecta.badiya.domain.geo.Geo.bearing(it, p.point) } ?: 0.0)
                }
                here != null -> PlaceQueries.nearby(all, here, filter, 300)
                else -> all.filter { PlaceQueries.matches(it, filter) }.take(300).map { com.perfecta.badiya.domain.places.NearbyPlace(it, 0.0, 0.0) }
            }
            rows.map { ui.placeRow(it, here != null) }
        }

    fun guidance(lat: Double, lon: Double, startLat: Double, startLon: Double): GuidanceUi? {
        val f = hub.fix.value ?: hub.lastFix.value ?: return null
        return ui.guidance(GeoPoint(lat, lon), GeoPoint(startLat, startLon), f, hub.heading.value?.trueDeg, null)
    }

    fun carUi(c: ParkedCar): CarUi = ui.car(c, hub.fix.value ?: hub.lastFix.value, hub.heading.value?.trueDeg)
    val carFlow: Flow<CarState> get() = car.observe().map { CarState(it) }
    fun saveCarHere() = scope.launch {
        val f = hub.fix.value ?: hub.lastFix.value ?: return@launch
        val rec = recorder.state.value
        car.save(ParkedCar(f.point, f.accuracyM, Clock.System.now(), trackId = rec.trackId?.takeIf { rec.state != TrackState.FINISHED }))
    }
    fun clearCar() = scope.launch { car.clear() }

    fun parseCoordinates(text: String): CoordsUi? = ui.coords(text)
    fun formats(lat: Double, lon: Double): List<FormatUi> = ui.formats(GeoPoint(lat, lon))

    fun savePlace(id: String?, name: String, kindId: String, lat: Double, lon: Double, notes: String) = scope.launch {
        val kind = PlaceKind.valueOf(kindId)
        val existing = id?.let { places.get(it) }
        val p = existing?.copy(name = name, kind = kind, point = GeoPoint(lat, lon), notes = notes.ifBlank { null })
            ?: Place(newId(), name, kind = kind, point = GeoPoint(lat, lon), source = PlaceSource.USER, notes = notes.ifBlank { null }, createdAt = Clock.System.now())
        places.upsert(p)
    }
    fun deletePlace(id: String) = scope.launch { places.delete(id) }
    fun toggleFavorite(id: String) = scope.launch { places.get(id)?.let { places.setFavorite(it.id, !it.favorite) } }

    /** [glyphsDir] is the bundle folder holding glyphs/<font>/<range>.pbf. */
    fun mapStyle(hillshade: Boolean, contours: Boolean, imagery: Boolean, onlinePreview: Boolean, glyphsDir: String): Flow<String> =
        combine(packs.observeInstalled(), packs.observeCatalog(), overviewPath, online) { installed, cat, ov, on ->
            val preview = if (cat == null || !on || !onlinePreview) emptyList()
                else com.perfecta.badiya.domain.packs.MapRegions.previewPacks(cat.regions, installed, flags.proEnabled)
            MapStyle.build(installed, MapLayers(hillshade, contours, imagery, onlinePreview), language, null,
                "file://$glyphsDir/{fontstack}/{range}.pbf", overview = ov, preview = preview)
        }.distinctUntilChanged()

    val hasMap: Flow<Flag> get() = packs.observeInstalled().map { l -> Flag(
        l.any { it.info.kind == com.perfecta.badiya.domain.packs.PackKind.BASE && it.status == com.perfecta.badiya.domain.packs.PackStatus.READY }) }

    /** Kind ids and labels for the place editor; Swift passes the id back to [savePlace]. */
    val placeKindIds: List<String> get() = PlaceKind.entries.filter { it != PlaceKind.CAR }.map { it.name }
    fun kindLabelOf(id: String): String = kindLabel(PlaceKind.valueOf(id))


    // ---- Recording (background location while it runs) ----------------------

    fun startRecording(name: String) = scope.launch { recorder.start(name); listen() }
    fun pauseRecording() = scope.launch { recorder.pause(); stopListening() }
    fun resumeRecording() = scope.launch { recorder.resume(); listen() }
    fun stopRecording(done: (String?) -> Unit) = scope.launch { val id = recorder.stop(); stopListening(); done(id) }

    private fun listen() {
        if (recordingJob?.isActive == true) return
        location.setBackground(true)
        recordingJob = scope.launch { location.fixes.collect { recorder.onFix(it) } }
    }

    private fun stopListening() {
        recordingJob?.cancel(); recordingJob = null
        location.setBackground(false)
    }

    // ---- Trackback --------------------------------------------------------

    /** Callback forms of the suspend functions below, for Swift. */
    fun loadTrackback(trackId: String, done: (Trackback?) -> Unit) { mainScope.launch { done(trackback(trackId)) } }
    fun loadGpx(trackId: String, done: (String) -> Unit) { mainScope.launch { done(exportGpx(trackId)) } }

    suspend fun trackback(trackId: String): Trackback? {
        val pts = tracks.points(trackId).map { it.point }
        return if (pts.size >= 2) Trackback(pts, settings.settings.value.offTrackAlertM.toDouble()) else null
    }

    // ---- Packs -----------------------------------------------------------

    fun refreshCatalog() = scope.launch { packs.refreshCatalog() }

    /** Regions with their download state, for the packs screen, grouped by country. */
    val regionsFlow: Flow<List<RegionUi>> get() = combine(packs.observeCatalog(), packs.observeInstalled(), hub.lastFix) { cat, installed, fix ->
        ui.regions(cat?.regions.orEmpty(), installed, flags.proEnabled, fix?.point)
    }

    // ---- Map: overview, online preview, download offer -----------------------

    private val overviewPath = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    private val online = kotlinx.coroutines.flow.MutableStateFlow(false)
    private val camera = kotlinx.coroutines.flow.MutableStateFlow<Pair<GeoPoint, Double>?>(null)
    private val dismissed = kotlinx.coroutines.flow.MutableStateFlow(emptySet<String>())

    /** Path of the overview map in the app bundle, or null when the build has none. */
    fun setOverviewPath(path: String?) { overviewPath.value = path }
    fun setOnline(on: Boolean) { online.value = on }
    fun setCamera(lat: Double, lon: Double, zoom: Double) { camera.value = GeoPoint(lat, lon) to zoom }
    fun dismissOffer(regionId: String) { dismissed.value += regionId }
    fun pauseRegion(regionId: String) = scope.launch {
        val region = packs.observeCatalogValue()?.regions?.firstOrNull { it.id == regionId } ?: return@launch
        val ids = packs.installedNow().filter { it.status == com.perfecta.badiya.domain.packs.PackStatus.DOWNLOADING }.map { it.info.id }.toSet()
        region.packs.filter { it.id in ids }.forEach { installer.cancel(it.id) }
    }

    val offerFlow: Flow<OfferState> get() = combine(combine(packs.observeCatalog(), packs.observeInstalled(), ::Pair), camera, online, dismissed) { (c, i), cam, on, d ->
        val o = if (c == null || cam == null) null
            else com.perfecta.badiya.domain.packs.MapRegions.offer(c.regions, i, cam.first, cam.second, flags.proEnabled, on, d)
        OfferState(o?.let { ui.offer(it) })
    }
    fun watchOffer(onEach: (OfferState) -> Unit) = watch(offerFlow, onEach)

    /** Outlines of the regions on the device, as GeoJSON for the map's "regions" source. */
    val regionsGeoJson: Flow<String> get() = combine(packs.observeCatalog(), packs.observeInstalled()) { c, i ->
        MapStyle.regionsGeoJson(com.perfecta.badiya.domain.packs.MapRegions.installedRegions(c?.regions.orEmpty(), i, flags.proEnabled))
    }
    fun watchRegionsGeoJson(onEach: (String) -> Unit) = watch(regionsGeoJson, onEach)

    val attributions: Flow<List<String>> get() = packs.observeCatalog().map { c ->
        c?.regions.orEmpty().flatMap { it.packs }.map { "${it.attribution} (${it.license})" }.distinct()
    }
    fun downloadNearestOr(regionId: String?, freeBytes: Long) = scope.launch {
        val catalog = packs.refreshCatalog().getOrNull() ?: return@launch
        val region = catalog.regions.firstOrNull { it.id == regionId } ?: PackPlanner.nearestRegion(catalog.regions, hub.lastFix.value?.point) ?: return@launch
        installer.download(region, catalog.version, freeBytes, flags.proEnabled)
    }
    fun removeRegion(regionId: String) = scope.launch {
        packs.observeCatalogValue()?.regions?.firstOrNull { it.id == regionId }?.packs?.forEach { installer.remove(it.id) }
    }

    fun setOnboardingDone() = scope.launch { settings.update { it.copy(onboardingDone = true) } }
    /** [formatId] is a CoordinateFormat name: DECIMAL, DMS, DDM or UTM. */
    fun setCoordinateFormat(formatId: String) = scope.launch { settings.update { it.copy(coordinateFormat = CoordinateFormat.valueOf(formatId)) } }
    val coordinateFormatId: String get() = settings.settings.value.coordinateFormat.name
}

class Watch internal constructor(private val job: Job) {
    fun cancel() = job.cancel()
}

data class LocationState(val location: LocationUi?)
data class CarState(val car: ParkedCar?)
data class TrackStatsState(val stats: TrackStatsUi?)
