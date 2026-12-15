package com.perfecta.badiya.android.ui.navigate

import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.perfecta.badiya.android.R
import com.perfecta.badiya.android.platform.LocationHub
import com.perfecta.badiya.android.ui.clock12
import com.perfecta.badiya.android.ui.components.BigButton
import com.perfecta.badiya.android.ui.components.ButtonKind
import com.perfecta.badiya.android.ui.components.DirectionArrow
import com.perfecta.badiya.android.ui.components.Icon24
import com.perfecta.badiya.android.ui.components.LtrText
import com.perfecta.badiya.android.ui.components.ProgressLine
import com.perfecta.badiya.android.ui.components.SheetHandle
import com.perfecta.badiya.android.ui.components.ltr
import com.perfecta.badiya.android.ui.distance
import com.perfecta.badiya.android.ui.label
import com.perfecta.badiya.android.ui.lang
import com.perfecta.badiya.android.ui.map.BadiyaMap
import com.perfecta.badiya.android.ui.map.CameraCommand
import com.perfecta.badiya.android.ui.map.MapViewModel
import com.perfecta.badiya.android.ui.theme.Badiya
import com.perfecta.badiya.android.ui.theme.Type
import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.navigation.Cardinal
import com.perfecta.badiya.domain.navigation.Format
import com.perfecta.badiya.domain.navigation.GoTo
import com.perfecta.badiya.domain.navigation.RelativeDirection
import com.perfecta.badiya.domain.settings.SettingsRepository
import com.perfecta.badiya.domain.tracks.TrackRepository
import com.perfecta.badiya.domain.tracks.Trackback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

data class NavUi(
    val target: GeoPoint,
    val distanceM: Double,
    val bearingDeg: Double,
    val relativeDeg: Double?,
    val relative: RelativeDirection?,
    val etaSeconds: Long?,
    val arrived: Boolean,
    /** Trackback only. */
    val offTrackM: Double? = null,
    val isOffTrack: Boolean = false,
    val progress: Double? = null,
)

/** Straight-line go-to (NAV-01..05) and trackback along a recorded track (TRK-06). */
class NavigateViewModel(val hub: LocationHub, private val tracks: TrackRepository, settings: SettingsRepository) : ViewModel() {
    private val goal = MutableStateFlow<GeoPoint?>(null)
    private val trackback = MutableStateFlow<Trackback?>(null)
    val trackLine = MutableStateFlow<List<GeoPoint>>(emptyList())
    private var start: GeoPoint? = null
    private val offTrackThreshold = MutableStateFlow(100)

    init { viewModelScope.launch { settings.settings.collect { offTrackThreshold.value = it.offTrackAlertM } } }

    fun goTo(p: GeoPoint) { goal.value = p }
    fun backAlong(trackId: String) = viewModelScope.launch {
        val pts = tracks.points(trackId).map { it.point }
        trackLine.value = pts
        if (pts.size >= 2) trackback.value = Trackback(pts, offTrackThreshold.value.toDouble())
    }

    val ui = combine(hub.fix, hub.heading, goal, trackback) { fix, heading, g, tb ->
        val here = fix?.point ?: return@combine null
        if (start == null) start = here
        if (tb != null) {
            val s = tb.status(here)
            val rel = heading?.let { com.perfecta.badiya.domain.geo.Geo.signed(s.bearingToNextDeg - it.trueDeg) }
            val v = fix.speedMps?.takeIf { it > 0.8 } ?: GoTo.WALKING_SPEED_MPS
            NavUi(s.nextTarget, s.remainingM, s.bearingToNextDeg, rel, rel?.let { RelativeDirection.of(it) },
                (s.remainingM / v).toLong(), s.remainingM < 25, s.offTrackM, s.isOffTrack, s.progress)
        } else if (g != null) {
            val s = GoTo(g, start!!).status(here, heading?.trueDeg, fix.speedMps)
            NavUi(g, s.distanceM, s.bearingDeg, s.relativeDeg, s.relative, s.etaSeconds, s.arrived)
        } else null
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun NavigateScreen(nav: NavController, target: GeoPoint?, name: String, trackId: String?, vm: NavigateViewModel = koinViewModel(),
                   mapVm: MapViewModel = koinViewModel()) {
    LaunchedEffect(target, trackId) {
        if (trackId != null) vm.backAlong(trackId) else if (target != null) vm.goTo(target)
    }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val fix by vm.hub.fix.collectAsStateWithLifecycle()
    val style by mapVm.style.collectAsStateWithLifecycle()
    val line by vm.trackLine.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Buzz once when the user leaves the track, and once on arrival (TRK-07).
    LaunchedEffect(ui?.isOffTrack, ui?.arrived) {
        if (ui?.isOffTrack == true || ui?.arrived == true) {
            context.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 300, 150, 300), -1))
        }
    }
    LaunchedEffect(fix?.point != null, ui?.target) {
        val here = fix?.point; val t = ui?.target
        if (here != null && t != null) mapVm.commands.tryEmit(CameraCommand.Fit(here, t))
    }

    Box(Modifier.fillMaxSize().background(Badiya.Land)) {
        BadiyaMap(style, fix, Modifier.fillMaxSize(), navLine = ui?.let { u -> fix?.point?.let { it to u.target } }, track = line,
            initialCamera = mapVm.initialCamera, commands = mapVm.commands)

        val u = ui
        Column(Modifier.statusBarsPadding().padding(12.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(if (u?.isOffTrack == true) Badiya.Sadu else Badiya.Turquoise).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val ink = if (u?.isOffTrack == true) androidx.compose.ui.graphics.Color.White else Badiya.TurquoiseInk
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (u?.relativeDeg != null) DirectionArrow(u.relativeDeg.toFloat(), 44.dp, ink)
                Column(Modifier.weight(1f)) {
                    val title = when {
                        u == null -> stringResource(R.string.waiting_for_gps)
                        u.arrived -> stringResource(R.string.arrived)
                        u.isOffTrack -> stringResource(R.string.off_track, ltr(distance(u.offTrackM ?: 0.0).toString()))
                        u.relative != null -> stringResource(R.string.target_is, u.relative.label())
                        else -> stringResource(R.string.head_towards, Cardinal.of(u.bearingDeg).label())
                    }
                    Text(title, style = Type.bodyLarge.copy(color = ink, fontWeight = FontWeight.SemiBold, fontSize = 17.sp))
                    if (u != null && u.relative == null && !u.arrived) Text(stringResource(R.string.hold_phone_flat), style = Type.label.copy(color = ink))
                    if (trackId != null) Text(stringResource(R.string.trackback_hint), style = Type.label.copy(color = ink))
                }
            }
        }

        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(Badiya.Night).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetHandle()
            if (name.isNotEmpty()) Text(name, style = Type.name)
            if (u != null) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val d = distance(u.distanceM)
                    LtrText(d.value, Type.numberLarge)
                    Text(d.unit, style = Type.bodyLarge.copy(fontSize = 17.sp), modifier = Modifier.padding(bottom = 4.dp))
                    Text(Cardinal.of(u.bearingDeg).label(), style = Type.bodyLarge.copy(color = Badiya.AshLight), modifier = Modifier.padding(start = 8.dp, bottom = 4.dp))
                    Box(Modifier.weight(1f))
                    u.etaSeconds?.let { eta ->
                        Column(horizontalAlignment = Alignment.End) {
                            Text(stringResource(R.string.arrival), style = Type.label.copy(color = Badiya.AshLight))
                            LtrText(clock12(Clock.System.now() + eta.seconds), Type.number)
                            Text(Format.duration(eta, lang()), style = Type.caption)
                        }
                    }
                }
                u.progress?.let { ProgressLine(it.toFloat(), color = Badiya.Turquoise) }
            }
            Text(stringResource(R.string.straight_line_warning), style = Type.caption.copy(color = Badiya.Sand))
            BigButton(stringResource(R.string.end_navigation), { nav.popBackStack() }, Modifier.fillMaxWidth(), kind = ButtonKind.DANGER,
                height = 56.dp, icon = Icon24.Close)
        }
    }
}
