@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.perfecta.badiya.android.ui.recording

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.perfecta.badiya.android.R
import com.perfecta.badiya.android.platform.LocationHub
import com.perfecta.badiya.android.recording.RecordingController
import com.perfecta.badiya.android.ui.Routes
import com.perfecta.badiya.android.ui.components.BigButton
import com.perfecta.badiya.android.ui.components.ButtonKind
import com.perfecta.badiya.android.ui.components.Icon24
import com.perfecta.badiya.android.ui.components.LtrText
import com.perfecta.badiya.android.ui.components.SheetHandle
import com.perfecta.badiya.android.ui.components.Stat
import com.perfecta.badiya.android.ui.distance
import com.perfecta.badiya.android.ui.map.BadiyaMap
import com.perfecta.badiya.android.ui.map.CameraCommand
import com.perfecta.badiya.android.ui.map.MapViewModel
import com.perfecta.badiya.android.ui.speed
import com.perfecta.badiya.android.ui.theme.Badiya
import com.perfecta.badiya.android.ui.theme.Type
import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.navigation.Format
import com.perfecta.badiya.domain.tracks.TrackRepository
import com.perfecta.badiya.domain.tracks.TrackState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.roundToInt
import kotlin.time.Clock

class RecordingViewModel(val hub: LocationHub, val controller: RecordingController, tracks: TrackRepository) : ViewModel() {
    val track = controller.state.map { it.trackId }.flatMapLatest { id -> if (id == null) emptyFlow() else tracks.observeTrack(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val line = controller.state.map { it.trackId }.flatMapLatest { id ->
        if (id == null) emptyFlow() else tracks.observePoints(id).map { pts -> pts.map { it.point } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList<GeoPoint>())
}

@Composable
fun RecordingScreen(nav: NavController, vm: RecordingViewModel = koinViewModel(), mapVm: MapViewModel = koinViewModel()) {
    val state by vm.controller.state.collectAsStateWithLifecycle()
    val track by vm.track.collectAsStateWithLifecycle()
    val line by vm.line.collectAsStateWithLifecycle()
    val fix by vm.hub.fix.collectAsStateWithLifecycle()
    val style by mapVm.style.collectAsStateWithLifecycle()
    var now by remember { mutableStateOf(Clock.System.now()) }
    LaunchedEffect(Unit) { while (true) { now = Clock.System.now(); delay(1_000) } }
    LaunchedEffect(fix?.point) { fix?.point?.let { mapVm.commands.tryEmit(CameraCommand.Focus(it)) } }

    val paused = state.state == TrackState.PAUSED
    val elapsed = track?.let { (now - it.startedAt).inWholeSeconds } ?: 0

    Box(Modifier.fillMaxSize().background(Badiya.Land)) {
        BadiyaMap(style, fix, Modifier.fillMaxSize(), track = line, initialCamera = mapVm.initialCamera, commands = mapVm.commands)
        Row(Modifier.statusBarsPadding().padding(12.dp).clip(RoundedCornerShape(24.dp)).background(Badiya.Night2).height(48.dp)
            .padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(if (paused) Badiya.Sand else Badiya.Sadu))
            Text(stringResource(if (paused) R.string.recording_paused else R.string.recording_now), style = Type.body)
            LtrText(Format.clock(elapsed), Type.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
            fix?.let { LtrText("±${it.accuracyM.roundToInt()} m", Type.label.copy(color = Badiya.TurquoiseLight)) }
        }
        IconButton({ nav.popBackStack() }, Modifier.statusBarsPadding().padding(12.dp).align(Alignment.TopEnd).size(48.dp).clip(CircleShape).background(Badiya.Night2)) {
            Icon(Icon24.Close, stringResource(R.string.close), tint = Badiya.Star)
        }

        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(Badiya.Night).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SheetHandle()
            val stats = state.stats
            Row(Modifier.fillMaxWidth()) {
                val d = distance(stats.distanceM)
                Stat(stringResource(R.string.distance), d.value, d.unit, Modifier.weight(1f))
                val v = speed(fix?.speedMps ?: 0.0)
                Stat(stringResource(R.string.speed), v.value, v.unit, Modifier.weight(1f))
                Stat(stringResource(R.string.altitude), fix?.altitudeM?.roundToInt()?.toString() ?: "—", stringResource(R.string.unit_m), Modifier.weight(1f))
            }
            Row {
                Text(androidx.compose.ui.res.pluralStringResource(R.plurals.stops, state.stopCount, state.stopCount),
                    style = Type.label.copy(color = Badiya.Sand), modifier = Modifier.weight(1f))
                Text(stringResource(R.string.continues_screen_off), style = Type.label)
            }
            if (state.state == null) {
                BigButton(stringResource(R.string.start_recording), { vm.controller.start(nav.context.getString(R.string.default_track_name)) },
                    Modifier.fillMaxWidth(), kind = ButtonKind.RECORD, height = 56.dp, icon = Icon24.Record)
            } else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(Badiya.Night2), contentAlignment = Alignment.Center) {
                    IconButton({ if (paused) vm.controller.resume() else vm.controller.pause() }) {
                        Icon(if (paused) Icon24.Play else Icon24.Pause, stringResource(if (paused) R.string.resume else R.string.pause), tint = Badiya.Star)
                    }
                }
                BigButton(stringResource(R.string.mark_here), { fix?.point?.let { nav.navigate(Routes.newPlace(it)) } },
                    Modifier.weight(1f), kind = ButtonKind.OUTLINE, height = 56.dp, icon = Icon24.Flag)
                BigButton(stringResource(R.string.finish_and_save), {
                    vm.controller.stop { id -> if (id != null) nav.navigate(Routes.track(id)) { popUpTo(Routes.RECORDING) { inclusive = true } } }
                }, Modifier.weight(1.3f), kind = ButtonKind.RECORD, height = 56.dp)
            }
        }
    }
}
