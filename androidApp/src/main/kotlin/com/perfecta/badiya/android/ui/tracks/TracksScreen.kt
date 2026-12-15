package com.perfecta.badiya.android.ui.tracks

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.perfecta.badiya.android.R
import com.perfecta.badiya.android.ui.Routes
import com.perfecta.badiya.android.ui.components.BigButton
import com.perfecta.badiya.android.ui.components.ButtonKind
import com.perfecta.badiya.android.ui.components.EmptyState
import com.perfecta.badiya.android.ui.components.Hairline
import com.perfecta.badiya.android.ui.components.Icon24
import com.perfecta.badiya.android.ui.components.RoundIconButton
import com.perfecta.badiya.android.ui.components.ScreenHeader
import com.perfecta.badiya.android.ui.components.Stat
import com.perfecta.badiya.android.ui.components.ltr
import com.perfecta.badiya.android.ui.distance
import com.perfecta.badiya.android.ui.gregorian
import com.perfecta.badiya.android.ui.lang
import com.perfecta.badiya.android.ui.speed
import com.perfecta.badiya.android.ui.theme.Badiya
import com.perfecta.badiya.android.ui.theme.Type
import com.perfecta.badiya.domain.navigation.Format
import com.perfecta.badiya.domain.places.Place
import com.perfecta.badiya.domain.places.PlaceKind
import com.perfecta.badiya.domain.places.PlaceRepository
import com.perfecta.badiya.domain.places.PlaceSource
import com.perfecta.badiya.domain.tracks.Gpx
import com.perfecta.badiya.domain.tracks.GpxWaypoint
import com.perfecta.badiya.domain.tracks.Track
import com.perfecta.badiya.domain.tracks.TrackPoint
import com.perfecta.badiya.domain.tracks.TrackRepository
import com.perfecta.badiya.domain.tracks.TrackState
import com.perfecta.badiya.domain.tracks.TrackStatsAccumulator
import com.perfecta.badiya.domain.tracks.elevationProfile
import com.perfecta.badiya.sdk.newId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel
import java.io.File
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

class TracksViewModel(private val tracks: TrackRepository, private val places: PlaceRepository) : ViewModel() {
    val all = tracks.observeTracks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val message = kotlinx.coroutines.flow.MutableStateFlow<Int?>(null)

    /** Imports a GPX file as finished tracks plus waypoints as the user's places (TRK-08). */
    fun import(context: Context, uri: Uri) = viewModelScope.launch {
        val xml = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }.getOrNull() }
        val doc = xml?.let { runCatching { Gpx.read(it) }.getOrNull() }
        if (doc == null || (doc.tracks.all { it.points.isEmpty() } && doc.waypoints.isEmpty())) { message.value = R.string.gpx_import_failed; return@launch }
        val now = Clock.System.now()
        doc.tracks.filter { it.points.size >= 2 }.forEach { t ->
            val id = newId()
            val start = t.points.first().time ?: now
            tracks.create(id, t.name ?: context.getString(R.string.imported_track), start)
            val pts = t.points.mapIndexed { i, w -> TrackPoint(i.toLong(), w.point, w.time ?: (start + i.seconds), w.elevation, null, 10.0) }
            pts.forEach { tracks.appendPoint(id, it) }
            tracks.updateStats(id, TrackStatsAccumulator.of(pts))
            tracks.setState(id, TrackState.FINISHED, pts.last().time)
        }
        doc.waypoints.forEach { w ->
            places.upsert(Place(newId(), w.name ?: context.getString(R.string.imported_point), kind = PlaceKind.OTHER, point = w.point,
                source = PlaceSource.USER, createdAt = now))
        }
        message.value = R.string.gpx_imported
    }

    fun track(id: String) = tracks.observeTrack(id)
    fun points(id: String) = tracks.observePoints(id)
    fun rename(id: String, name: String) = viewModelScope.launch { tracks.rename(id, name) }
    fun delete(id: String, done: () -> Unit) = viewModelScope.launch { tracks.delete(id); done() }

    fun export(context: Context, t: Track) = viewModelScope.launch {
        val pts = tracks.points(t.id)
        val file = withContext(Dispatchers.IO) {
            File(context.cacheDir, "exports").apply { mkdirs() }.resolve("${t.name.replace(Regex("[^\\p{L}\\p{N} _-]"), "_")}.gpx")
                .apply { writeText(Gpx.write(t.name, pts, emptyList<GpxWaypoint>())) }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/gpx+xml")
            .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null))
    }
}

@Composable
fun TracksScreen(nav: NavController, importUri: String?, vm: TracksViewModel = koinViewModel()) {
    val tracks by vm.all.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { vm.import(context, it) } }
    LaunchedEffect(importUri) { importUri?.let { vm.import(context, Uri.parse(it)) } }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader(stringResource(R.string.my_tracks), { nav.popBackStack() }) {
            RoundIconButton(Icon24.Upload, stringResource(R.string.import_gpx), { picker.launch(arrayOf("*/*")) }, tint = Badiya.AshLight)
        }
        message?.let { Text(stringResource(it), style = Type.label.copy(color = Badiya.Sand), modifier = Modifier.padding(horizontal = 20.dp)) }
        val list = tracks ?: return@Column
        if (list.isEmpty()) EmptyState(stringResource(R.string.no_tracks_title), stringResource(R.string.no_tracks_body))
        else LazyColumn(Modifier.fillMaxSize()) {
            items(list, key = { it.id }) { t ->
                Column(Modifier.fillMaxWidth().clickable { nav.navigate(Routes.track(t.id)) }) {
                    Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(t.name, style = Type.bodyLarge)
                            val date = t.startedAt.toLocalDateTime(TimeZone.currentSystemDefault()).date
                            val sub = if (t.state == TrackState.FINISHED) gregorian(date) else stringResource(R.string.recording_now)
                            Text(sub, style = Type.caption.copy(color = if (t.state == TrackState.FINISHED) Badiya.Ash else Badiya.SaduLight))
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            val d = distance(t.stats.distanceM)
                            Text("${ltr(d.value)} ${d.unit}", style = Type.body.copy(fontSize = 16.sp))
                            Text(Format.duration(t.stats.elapsedSeconds, lang()), style = Type.caption)
                        }
                    }
                    Hairline(Modifier.padding(start = 20.dp))
                }
            }
        }
    }
}

@Composable
fun TrackDetailScreen(nav: NavController, id: String, vm: TracksViewModel = koinViewModel()) {
    val track by remember(id) { vm.track(id) }.collectAsStateWithLifecycle(initialValue = null)
    val points by remember(id) { vm.points(id) }.collectAsStateWithLifecycle(initialValue = emptyList())
    var renaming by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val t = track
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader(t?.name ?: "", { nav.popBackStack() }) {
            RoundIconButton(Icon24.Edit, stringResource(R.string.rename), { renaming = true }, tint = Badiya.AshLight)
        }
        if (t == null) return@Column
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            val s = t.stats
            Row(Modifier.fillMaxWidth()) {
                val d = distance(s.distanceM)
                Stat(stringResource(R.string.distance), d.value, d.unit, Modifier.weight(1f))
                Stat(stringResource(R.string.duration), Format.clock(s.elapsedSeconds), null, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth()) {
                val v = speed(s.averageMovingSpeedMps)
                Stat(stringResource(R.string.average_speed), v.value, v.unit, Modifier.weight(1f))
                val m = speed(s.maxSpeedMps)
                Stat(stringResource(R.string.max_speed), m.value, m.unit, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth()) {
                Stat(stringResource(R.string.ascent), "${s.ascentM.toInt()}", stringResource(R.string.unit_m), Modifier.weight(1f))
                Stat(stringResource(R.string.descent), "${s.descentM.toInt()}", stringResource(R.string.unit_m), Modifier.weight(1f))
            }
            val profile = remember(points) { elevationProfile(points) }
            if (profile.size > 2) {
                Text(stringResource(R.string.elevation_profile), style = Type.label)
                Canvas(Modifier.fillMaxWidth().height(120.dp)) {
                    val maxX = profile.last().first.coerceAtLeast(1.0)
                    val minY = profile.minOf { it.second }; val maxY = profile.maxOf { it.second }.coerceAtLeast(minY + 10)
                    val path = Path()
                    profile.forEachIndexed { i, (x, y) ->
                        val o = Offset((x / maxX * size.width).toFloat(), (size.height - (y - minY) / (maxY - minY) * size.height).toFloat())
                        if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
                    }
                    drawPath(path, Badiya.Sand, style = Stroke(2.dp.toPx()))
                }
            }
            Text(stringResource(R.string.track_safety_note), style = Type.caption.copy(color = Badiya.Sand))
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BigButton(stringResource(R.string.back_along_track), { nav.navigate(Routes.trackback(t.id)) }, Modifier.fillMaxWidth(),
                icon = Icon24.Trackback, height = 56.dp, enabled = points.size >= 2)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton(stringResource(R.string.export_gpx), { vm.export(context, t) }, Modifier.weight(1f), kind = ButtonKind.OUTLINE, icon = Icon24.Share)
                BigButton(stringResource(R.string.delete), { confirmDelete = true }, Modifier.weight(1f), kind = ButtonKind.DANGER)
            }
        }
    }
    if (renaming && t != null) {
        var name by remember { mutableStateOf(t.name) }
        AlertDialog({ renaming = false }, containerColor = Badiya.Night2,
            title = { Text(stringResource(R.string.rename)) },
            text = { OutlinedTextField(name, { name = it }, singleLine = true) },
            confirmButton = { TextButton({ vm.rename(t.id, name.trim()); renaming = false }, enabled = name.isNotBlank()) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton({ renaming = false }) { Text(stringResource(R.string.cancel)) } })
    }
    if (confirmDelete && t != null) {
        AlertDialog({ confirmDelete = false }, containerColor = Badiya.Night2,
            title = { Text(stringResource(R.string.delete_track_title)) },
            text = { Text(stringResource(R.string.delete_track_body)) },
            confirmButton = { TextButton({ vm.delete(t.id) { nav.popBackStack() } }) { Text(stringResource(R.string.delete), color = Badiya.SaduLight) } },
            dismissButton = { TextButton({ confirmDelete = false }) { Text(stringResource(R.string.cancel)) } })
    }
    @Suppress("unused") val unused = emptyFlow<Unit>()
}
