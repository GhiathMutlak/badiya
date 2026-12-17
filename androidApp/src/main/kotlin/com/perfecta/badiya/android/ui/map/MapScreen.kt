package com.perfecta.badiya.android.ui.map

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.perfecta.badiya.android.R
import com.perfecta.badiya.sdk.MapStyle
import com.perfecta.badiya.sdk.MapLayers
import com.perfecta.badiya.sdk.LocationHub
import com.perfecta.badiya.android.recording.RecordingController
import com.perfecta.badiya.android.ui.Routes
import com.perfecta.badiya.android.ui.appLanguage
import com.perfecta.badiya.android.ui.components.BigButton
import com.perfecta.badiya.android.ui.components.ButtonKind
import com.perfecta.badiya.android.ui.components.ChipRow
import com.perfecta.badiya.android.ui.components.DirectionArrow
import com.perfecta.badiya.android.ui.components.Icon24
import com.perfecta.badiya.android.ui.components.RoundIconButton
import com.perfecta.badiya.android.ui.components.SheetHandle
import com.perfecta.badiya.android.ui.components.ltr
import com.perfecta.badiya.android.ui.distance
import com.perfecta.badiya.android.ui.label
import com.perfecta.badiya.android.ui.theme.Badiya
import com.perfecta.badiya.android.ui.theme.Type
import com.perfecta.badiya.data.PlaceIndexParser
import com.perfecta.badiya.data.SettingsStore
import com.perfecta.badiya.domain.coordinates.CoordinateFormat
import com.perfecta.badiya.domain.coordinates.CoordinateFormatter
import com.perfecta.badiya.domain.coordinates.CoordinateParser
import com.perfecta.badiya.domain.geo.Geo
import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.navigation.Cardinal
import com.perfecta.badiya.domain.packs.PackKind
import com.perfecta.badiya.android.platform.NetworkMonitor
import com.perfecta.badiya.android.platform.OverviewMap
import com.perfecta.badiya.data.PackInstaller
import com.perfecta.badiya.data.SqlPackRepository
import com.perfecta.badiya.domain.packs.MapOffer
import com.perfecta.badiya.domain.packs.MapRegions
import com.perfecta.badiya.domain.packs.RegionInfo
import com.perfecta.badiya.domain.settings.FeatureFlags
import com.perfecta.badiya.domain.packs.PackStatus
import com.perfecta.badiya.domain.places.Place
import com.perfecta.badiya.domain.places.PlaceCategory
import com.perfecta.badiya.domain.places.PlaceKind
import com.perfecta.badiya.domain.places.PlaceQueries
import com.perfecta.badiya.domain.places.PlaceRepository
import com.perfecta.badiya.domain.places.PlaceSource
import com.perfecta.badiya.domain.tracks.TrackState
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Clock

data class Selection(val point: GeoPoint, val name: String, val kind: PlaceKind?, val place: Place?, val sourceText: String?)

class MapViewModel(
    val hub: LocationHub,
    private val places: PlaceRepository,
    private val packs: SqlPackRepository,
    private val store: SettingsStore,
    val recording: RecordingController,
    private val installer: PackInstaller,
    private val flags: FeatureFlags,
    overview: OverviewMap,
    network: NetworkMonitor,
) : ViewModel() {
    val category = MutableStateFlow<PlaceCategory?>(null)
    val layers = MutableStateFlow(MapLayers())
    val selection = MutableStateFlow<Selection?>(null)
    val query = MutableStateFlow("")
    val commands = MutableSharedFlow<CameraCommand>(extraBufferCapacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val parser = CoordinateParser()

    val installed = packs.observeInstalled().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val hasMap: StateFlow<Boolean?> = packs.observeInstalled().map { list -> list.any { it.info.kind == PackKind.BASE && it.status == PackStatus.READY } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val availableKinds = installed.map { l -> l.filter { it.status == PackStatus.READY }.map { it.info.kind }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val catalog = packs.observeCatalog().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val online = network.online
    val overviewPath = overview.path

    /** Catalog packs streamed for regions not on the device, while online and allowed. */
    private val preview = combine(catalog, installed, layers, online) { c, i, l, on ->
        if (c == null || !on || !l.onlinePreview) emptyList() else MapRegions.previewPacks(c.regions, i, flags.proEnabled)
    }.distinctUntilChanged()

    val style: StateFlow<String> = combine(combine(installed, layers, category, ::Triple), overview.path, preview) { (p, l, c), ov, pv ->
        MapStyle.build(p, l, appLanguage(), c, overview = ov, preview = pv)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MapStyle.build(emptyList(), MapLayers(), appLanguage(), null))

    /** Outlines of the regions on the device, tinted on the overview map. */
    val regionsGeoJson: StateFlow<String?> = combine(catalog, installed) { c, i ->
        c?.let { MapStyle.regionsGeoJson(MapRegions.installedRegions(it.regions, i, flags.proEnabled)) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val camera = MutableStateFlow(initialCamera())
    private val dismissed = MutableStateFlow(emptySet<String>())

    /** The region under the map centre whose map is not on the device (MAP-01, PCK-01). */
    val offer: StateFlow<MapOffer?> = combine(combine(catalog, installed, ::Pair), camera, online, dismissed) { (c, i), cam, on, d ->
        if (c == null || cam == null) null
        else MapRegions.offer(c.regions, i, cam.center, cam.zoom, flags.proEnabled, on && layers.value.onlinePreview, d)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val notice = MutableStateFlow<Int?>(null)

    init { viewModelScope.launch { if (catalog.value == null) packs.refreshCatalog() } }

    fun dismissOffer(regionId: String) { dismissed.value += regionId }

    fun download(context: android.content.Context, region: RegionInfo) = viewModelScope.launch {
        val version = (catalog.value ?: packs.refreshCatalog().getOrNull())?.version ?: return@launch
        val free = android.os.StatFs(context.filesDir.path).availableBytes
        val plan = installer.download(region, version, free, flags.proEnabled)
        notice.value = if (plan.fits) null else R.string.not_enough_space
    }

    fun pause(region: RegionInfo) = viewModelScope.launch {
        val byId = installed.value.associateBy { it.info.id }
        region.packs.filter { byId[it.id]?.status == PackStatus.DOWNLOADING }.forEach { installer.cancel(it.id) }
    }

    val allPlaces = places.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val userPlaces = allPlaces.map { l -> l.filter { it.source == PlaceSource.USER } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val results = combine(query, allPlaces, hub.lastFix) { q, all, f ->
        if (q.isBlank()) SearchResults(null, emptyList())
        else SearchResults(parser.parse(q)?.let { it.swapSuggestion ?: it.point }, PlaceQueries.search(PlaceQueries.forLanguage(all, appLanguage()), q, f?.point, limit = 30))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchResults(null, emptyList()))

    private fun initialCamera(): CameraState? = store.getString(CAMERA)?.split(',')?.mapNotNull { it.toDoubleOrNull() }
        ?.takeIf { it.size == 4 }?.let { CameraState(GeoPoint(it[0], it[1]), it[2], it[3]) }
    val initialCamera: CameraState? = initialCamera()

    fun saveCamera(c: CameraState) {
        camera.value = c
        store.putString(CAMERA, "${c.center.lat},${c.center.lon},${c.zoom},${c.bearing}")
    }

    fun select(tap: MapTap?) {
        if (tap == null) { selection.value = null; return }
        viewModelScope.launch {
            val p = tap.placeId?.let { places.get(it) }
            selection.value = if (p != null) Selection(p.point, PlaceQueries.displayName(p, appLanguage()), p.kind, p, null)
            else Selection(tap.point, tap.name ?: "", PlaceIndexParser.refineByName(PlaceIndexParser.kindOf(tap.kind), tap.name ?: ""), null,
                when (tap.source) { "geonames" -> "GeoNames"; "gns" -> "NGA GNS"; else -> "OpenStreetMap" })
        }
    }

    fun selectPlace(p: Place) { selection.value = Selection(p.point, PlaceQueries.displayName(p, appLanguage()), p.kind, p, null); commands.tryEmit(CameraCommand.Focus(p.point, 13.0)) }
    fun selectPoint(p: GeoPoint, name: String) { selection.value = Selection(p, name, null, null, null); commands.tryEmit(CameraCommand.Focus(p, 13.0)) }

    fun toggleFavorite() = viewModelScope.launch {
        val s = selection.value ?: return@launch
        val p = s.place ?: return@launch
        places.setFavorite(p.id, !p.favorite)
        selection.value = s.copy(place = p.copy(favorite = !p.favorite))
    }

    fun markOpened(p: Place) = viewModelScope.launch { places.markOpened(p.id, Clock.System.now()) }

    data class SearchResults(val coordinate: GeoPoint?, val places: List<Place>)

    private companion object { const val CAMERA = "map_camera" }
}

@Composable
fun MapScreen(nav: NavController, focus: GeoPoint?, vm: MapViewModel = koinViewModel()) {
    val style by vm.style.collectAsStateWithLifecycle()
    val fix by vm.hub.fix.collectAsStateWithLifecycle()
    val heading by vm.hub.heading.collectAsStateWithLifecycle()
    val selection by vm.selection.collectAsStateWithLifecycle()
    val category by vm.category.collectAsStateWithLifecycle()
    val userPlaces by vm.userPlaces.collectAsStateWithLifecycle()
    val hasMap by vm.hasMap.collectAsStateWithLifecycle()
    val rec by vm.recording.state.collectAsStateWithLifecycle()
    val offer by vm.offer.collectAsStateWithLifecycle()
    val overviewPath by vm.overviewPath.collectAsStateWithLifecycle()
    val regionsGeoJson by vm.regionsGeoJson.collectAsStateWithLifecycle()
    val notice by vm.notice.collectAsStateWithLifecycle()
    var searching by rememberSaveable { mutableStateOf(false) }
    var showLayers by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val recordingName = stringResource(R.string.default_track_name)

    LaunchedEffect(focus) { if (focus != null) vm.selectPoint(focus, "") }

    Box(Modifier.fillMaxSize().background(Badiya.Land)) {
        BadiyaMap(
            styleJson = style, me = fix, modifier = Modifier.fillMaxSize(), userPlaces = userPlaces, regionsGeoJson = regionsGeoJson,
            navLine = selection?.let { s -> fix?.point?.let { it to s.point } },
            initialCamera = vm.initialCamera, commands = vm.commands,
            onTap = vm::select, onLongPress = { vm.selectPoint(it, "") }, onCamera = vm::saveCamera,
        )
        Text("© OpenStreetMap", style = Type.caption.copy(fontSize = 10.sp, color = Badiya.Ash.copy(alpha = .8f)),
            modifier = Modifier.align(Alignment.BottomStart).padding(8.dp))

        // A night band behind the status bar so the clock and icons stay readable over the map labels.
        Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Badiya.Night, Badiya.Night.copy(alpha = .92f), Color.Transparent)))
            .statusBarsPadding().height(20.dp))
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 12.dp)) {
            Row(
                Modifier.padding(horizontal = 12.dp).fillMaxWidth().height(56.dp).clip(RoundedCornerShape(28.dp)).background(Badiya.Night2)
                    .clickable { searching = true }.padding(start = 18.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icon24.Search, null, tint = Badiya.Ash, modifier = Modifier.size(22.dp))
                Text(stringResource(R.string.map_search_hint), style = Type.body.copy(color = Badiya.Ash), modifier = Modifier.weight(1f))
                RoundIconButton(Icon24.Layers, stringResource(R.string.map_layers), { showLayers = true })
            }
            Spacer(Modifier.height(10.dp))
            ChipRow(
                listOf<Pair<PlaceCategory?, String>>(null to stringResource(R.string.all)) +
                    PlaceCategory.entries.filter { it != PlaceCategory.OTHER }.map { it to it.label() },
                category, { vm.category.value = it }, sand = true, modifier = Modifier.padding(end = 0.dp),
            )
        }

        Column(
            Modifier.align(Alignment.CenterStart).padding(start = 12.dp).width(48.dp).clip(RoundedCornerShape(24.dp)).background(Badiya.Night2)
                .padding(vertical = 4.dp),
        ) {
            RoundIconButton(Icon24.Plus, stringResource(R.string.zoom_in), { vm.commands.tryEmit(CameraCommand.ZoomIn) })
            RoundIconButton(Icon24.Minus, stringResource(R.string.zoom_out), { vm.commands.tryEmit(CameraCommand.ZoomOut) })
            Box(Modifier.padding(horizontal = 10.dp, vertical = 2.dp).fillMaxWidth().height(1.dp).background(Badiya.Track))
            RoundIconButton(Icon24.Navigation, stringResource(R.string.north_up), { vm.commands.tryEmit(CameraCommand.North) }, tint = Badiya.SaduLight)
            RoundIconButton(Icon24.Locate, stringResource(R.string.my_location), {
                fix?.point?.let { vm.commands.tryEmit(CameraCommand.Focus(it, 14.0)) }
            }, tint = Badiya.Turquoise)
        }

        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().padding(16.dp)) {
                val recordingNow = rec.state == TrackState.RECORDING || rec.state == TrackState.PAUSED
                Box(
                    Modifier.align(Alignment.CenterStart).size(56.dp).clip(RoundedCornerShape(18.dp)).background(Badiya.Sadu)
                        .clickable {
                            if (!recordingNow) vm.recording.start(recordingName)
                            nav.navigate(Routes.RECORDING)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (recordingNow) Icon24.Tracks else Icon24.Record,
                        stringResource(if (recordingNow) R.string.open_recording else R.string.start_recording),
                        tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(22.dp))
                }
            }
            val o = offer
            if (o != null && selection == null) OfferCard(o, notice, { vm.download(context, o.region) }, { vm.pause(o.region) },
                { vm.dismissOffer(o.region.id) })
            else if (hasMap == false && overviewPath == null && selection == null) NoMapCard { nav.navigate(Routes.PACKS) }
            selection?.let { s -> PlaceSheet(s, fix?.point, heading?.trueDeg, vm, nav, context) }
        }

        if (searching) SearchOverlay(vm, onClose = { searching = false; vm.query.value = "" }) { searching = false }
        if (showLayers) LayersSheet(vm, onClose = { showLayers = false }, onPacks = { showLayers = false; nav.navigate(Routes.PACKS) })
    }
}

/** The region under the map centre is not on the device: offer it, or show its download (MAP-01, PCK-05). */
@Composable
internal fun OfferCard(o: MapOffer, notice: Int?, onDownload: () -> Unit, onPause: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val ar = appLanguage() == com.perfecta.badiya.domain.navigation.Language.AR
    val r = o.region
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Badiya.Night)
            .padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(if (ar) r.nameAr else r.nameEn, style = Type.name)
                (if (ar) r.areasAr else r.areasEn)?.let { Text(it, style = Type.label) }
            }
            RoundIconButton(Icon24.Close, stringResource(R.string.close), onClose, tint = Badiya.Ash)
        }
        if (o.previewOnline) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.clip(RoundedCornerShape(10.dp)).background(Badiya.Sand.copy(alpha = .16f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                Text(stringResource(R.string.online_preview), style = Type.label.copy(color = Badiya.Sand))
            }
        }
        Text(stringResource(if (o.previewOnline) R.string.map_offer_preview else R.string.map_offer_offline),
            style = Type.body.copy(color = Badiya.AshLight), modifier = Modifier.padding(end = 8.dp))
        notice?.let { Text(stringResource(it), style = Type.body.copy(color = Badiya.SaduLight)) }
        if (o.progress.downloading) {
            com.perfecta.badiya.android.ui.components.ProgressLine(o.progress.fraction.toFloat(), color = Badiya.Turquoise)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.downloading_progress, com.perfecta.badiya.android.ui.sizeText(o.progress.doneBytes), com.perfecta.badiya.android.ui.sizeText(o.progress.totalBytes)),
                    style = Type.caption, modifier = Modifier.weight(1f))
                BigButton(stringResource(R.string.pause), onPause, kind = ButtonKind.OUTLINE, height = 44.dp)
            }
        } else {
            BigButton(stringResource(R.string.download_size, com.perfecta.badiya.android.ui.sizeText(o.progress.remainingBytes)), onDownload,
                Modifier.fillMaxWidth().padding(end = 8.dp), icon = Icon24.Download)
        }
    }
}

@Composable
private fun NoMapCard(onPacks: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Badiya.Night).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(stringResource(R.string.no_map_title), style = Type.name)
        Text(stringResource(R.string.no_map_body), style = Type.body.copy(color = Badiya.AshLight))
        BigButton(stringResource(R.string.download_region_map), onPacks, Modifier.fillMaxWidth(), icon = Icon24.Download)
    }
}

@Composable
private fun PlaceSheet(s: Selection, here: GeoPoint?, heading: Double?, vm: MapViewModel, nav: NavController, context: android.content.Context) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Badiya.Night)
            .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SheetHandle()
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(s.name.ifEmpty { stringResource(R.string.dropped_pin) }, style = Type.sheetTitle)
                val kind = s.kind?.takeIf { it != PlaceKind.OTHER }?.label()
                val sub = listOfNotNull(kind, s.sourceText?.let { stringResource(R.string.from_source, it) },
                    s.place?.takeIf { it.source == PlaceSource.USER }?.let { stringResource(R.string.added_by_you) },
                    s.place?.takeIf { it.approximate }?.let { stringResource(R.string.approximate_position) })
                    .joinToString(context.getString(R.string.list_separator))
                if (sub.isNotEmpty()) Text(sub, style = Type.label)
                if (s.name.isEmpty() || s.place == null)
                    Text(ltr(CoordinateFormatter.format(s.point, CoordinateFormat.DECIMAL)), style = Type.label)
            }
            if (s.place != null) RoundIconButton(if (s.place.favorite) Icon24.HeartFilled else Icon24.Heart,
                stringResource(if (s.place.favorite) R.string.remove_favorite else R.string.add_favorite), { vm.toggleFavorite() },
                tint = if (s.place.favorite) Badiya.SaduLight else Badiya.AshLight)
            RoundIconButton(Icon24.Close, stringResource(R.string.close), { vm.select(null) }, tint = Badiya.Ash)
        }
        if (here != null) {
            val b = Geo.bearing(here, s.point)
            val d = distance(Geo.distanceMeters(here, s.point))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DirectionArrow(((b - (heading ?: 0.0)).toFloat()), 26.dp)
                Text("${ltr(d.value)} ${d.unit}", style = Type.number.copy(fontSize = 20.sp))
                Text(Cardinal.of(b).label(), style = Type.bodyLarge.copy(color = Badiya.AshLight))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigButton(stringResource(R.string.go_there), {
                s.place?.let { vm.markOpened(it) }
                nav.navigate(Routes.navigate(s.point, s.name, s.place?.id))
            }, Modifier.weight(2f))
            if (s.place == null) BigButton(stringResource(R.string.save), { nav.navigate(Routes.newPlace(s.point)) }, Modifier.weight(1f), kind = ButtonKind.OUTLINE)
            BigButton(stringResource(R.string.share), {
                val c = CoordinateFormatter.format(s.point, CoordinateFormat.DECIMAL)
                val text = listOf(s.name, c, "https://maps.google.com/?q=${s.point.lat},${s.point.lon}").filter { it.isNotEmpty() }.joinToString("\n")
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
            }, Modifier.weight(1f), kind = ButtonKind.OUTLINE)
        }
        // Any maps app on the phone (geo: URI), for example to send the point to a driver.
        Text(stringResource(R.string.open_in_other_app), style = Type.label.copy(color = Badiya.TurquoiseLight),
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                val label = android.net.Uri.encode(s.name.ifEmpty { CoordinateFormatter.format(s.point, CoordinateFormat.DECIMAL) })
                val uri = android.net.Uri.parse("geo:${s.point.lat},${s.point.lon}?q=${s.point.lat},${s.point.lon}($label)")
                runCatching { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW, uri), null)) }
            }.padding(vertical = 8.dp, horizontal = 4.dp))
    }
}

@Composable
private fun SearchOverlay(vm: MapViewModel, onClose: () -> Unit, onPicked: () -> Unit) {
    val q by vm.query.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val fix by vm.hub.lastFix.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(Modifier.fillMaxSize().background(Badiya.Night).statusBarsPadding()) {
        Row(Modifier.padding(12.dp).fillMaxWidth().height(56.dp).clip(RoundedCornerShape(28.dp)).background(Badiya.Night2).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Icon24.Back, stringResource(R.string.back), onClose)
            Box(Modifier.weight(1f)) {
                if (q.isEmpty()) Text(stringResource(R.string.map_search_hint), style = Type.body.copy(color = Badiya.Ash))
                BasicTextField(q, { vm.query.value = it }, Modifier.fillMaxWidth().focusRequester(focus), singleLine = true,
                    textStyle = Type.body, cursorBrush = SolidColor(Badiya.Turquoise))
            }
            if (q.isNotEmpty()) RoundIconButton(Icon24.Close, stringResource(R.string.clear), { vm.query.value = "" }, tint = Badiya.Ash)
        }
        LazyColumn(Modifier.fillMaxSize()) {
            results.coordinate?.let { p ->
                item {
                    ResultRow(stringResource(R.string.coordinate_result), ltr(CoordinateFormatter.format(p, CoordinateFormat.DECIMAL)), fix?.point, p) {
                        vm.selectPoint(p, ""); onPicked()
                    }
                }
            }
            items(results.places, key = { it.id }) { p ->
                ResultRow(PlaceQueries.displayName(p, appLanguage()), p.kind.label(), fix?.point, p.point) { vm.selectPlace(p); onPicked() }
            }
            if (q.isNotBlank() && results.places.isEmpty() && results.coordinate == null) item {
                Text(stringResource(R.string.no_search_results), style = Type.body.copy(color = Badiya.Ash), modifier = Modifier.padding(20.dp))
            }
        }
    }
}

@Composable
fun ResultRow(title: String, subtitle: String, here: GeoPoint?, at: GeoPoint, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.bodyLarge)
            Text(subtitle, style = Type.caption)
        }
        if (here != null) {
            val d = distance(Geo.distanceMeters(here, at))
            Column(horizontalAlignment = Alignment.End) {
                Text("${ltr(d.value)} ${d.unit}", style = Type.body.copy(fontSize = 16.sp))
                Text(Cardinal.of(Geo.bearing(here, at)).label(), style = Type.caption.copy(color = Badiya.AshLight))
            }
        }
    }
}

@Composable
private fun LayersSheet(vm: MapViewModel, onClose: () -> Unit, onPacks: () -> Unit) {
    val layers by vm.layers.collectAsStateWithLifecycle()
    val kinds by vm.availableKinds.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = .45f)).clickable(onClick = onClose)) {
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(Badiya.Night).clickable(enabled = false) {}.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SheetHandle()
            Text(stringResource(R.string.map_layers), style = Type.name)
            LayerToggle(stringResource(R.string.layer_hillshade), layers.hillshade, PackKind.HILLSHADE in kinds) { vm.layers.value = layers.copy(hillshade = it) }
            LayerToggle(stringResource(R.string.layer_contours), layers.contours, PackKind.CONTOURS in kinds) { vm.layers.value = layers.copy(contours = it) }
            LayerToggle(stringResource(R.string.layer_imagery), layers.imagery, PackKind.IMAGERY in kinds) { vm.layers.value = layers.copy(imagery = it) }
            LayerToggle(stringResource(R.string.layer_online_preview), layers.onlinePreview, true,
                note = stringResource(R.string.layer_online_preview_note)) { vm.layers.value = layers.copy(onlinePreview = it) }
            BigButton(stringResource(R.string.manage_map_packs), onPacks, Modifier.fillMaxWidth().padding(top = 8.dp), kind = ButtonKind.OUTLINE, icon = Icon24.Download)
        }
    }
}

@Composable
private fun LayerToggle(label: String, on: Boolean, available: Boolean, note: String? = null, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = Type.body.copy(color = if (available) Badiya.Star else Badiya.Ash))
            if (!available) Text(stringResource(R.string.layer_not_downloaded), style = Type.caption)
            else note?.let { Text(it, style = Type.caption) }
        }
        Switch(on && available, onChange, enabled = available, colors = SwitchDefaults.colors(
            checkedTrackColor = Badiya.Turquoise, checkedThumbColor = Badiya.TurquoiseInk, uncheckedTrackColor = Badiya.Night2,
            uncheckedThumbColor = Badiya.Ash, uncheckedBorderColor = Badiya.Outline))
    }
}
