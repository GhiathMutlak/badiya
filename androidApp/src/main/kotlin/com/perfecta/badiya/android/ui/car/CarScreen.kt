package com.perfecta.badiya.android.ui.car

import android.content.ClipData
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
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
import com.perfecta.badiya.android.ui.clock12
import com.perfecta.badiya.android.ui.components.BigButton
import com.perfecta.badiya.android.ui.components.ButtonKind
import com.perfecta.badiya.android.ui.components.Card
import com.perfecta.badiya.android.ui.components.DirectionArrow
import com.perfecta.badiya.android.ui.components.EmptyState
import com.perfecta.badiya.android.ui.components.GpsChip
import com.perfecta.badiya.android.ui.components.Icon24
import com.perfecta.badiya.android.ui.components.LtrText
import com.perfecta.badiya.android.ui.components.RoundIconButton
import com.perfecta.badiya.android.ui.components.ScreenHeader
import com.perfecta.badiya.android.ui.components.ltr
import com.perfecta.badiya.android.ui.distance
import com.perfecta.badiya.android.ui.label
import com.perfecta.badiya.android.ui.lang
import com.perfecta.badiya.android.ui.theme.Badiya
import com.perfecta.badiya.android.ui.theme.Type
import com.perfecta.badiya.domain.car.CarRepository
import com.perfecta.badiya.domain.car.ParkedCar
import com.perfecta.badiya.domain.car.carGuidance
import com.perfecta.badiya.domain.coordinates.CoordinateFormat
import com.perfecta.badiya.domain.coordinates.CoordinateFormatter
import com.perfecta.badiya.domain.navigation.Format
import com.perfecta.badiya.domain.tracks.TrackState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.roundToInt
import kotlin.time.Clock

class CarViewModel(val hub: LocationHub, private val cars: CarRepository, val recording: RecordingController) : ViewModel() {
    val car = cars.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun saveHere() = viewModelScope.launch {
        val f = hub.fix.value ?: hub.lastFix.value ?: return@launch
        val rec = recording.state.value
        cars.save(ParkedCar(f.point, f.accuracyM, Clock.System.now(),
            trackId = rec.trackId?.takeIf { rec.state != TrackState.FINISHED }))
    }

    fun clear() = viewModelScope.launch { cars.clear() }
}

/** Where is my car (CAR-01..04). */
@Composable
fun CarScreen(nav: NavController, vm: CarViewModel = koinViewModel()) {
    val car by vm.car.collectAsStateWithLifecycle()
    val fix by vm.hub.fix.collectAsStateWithLifecycle()
    val heading by vm.hub.heading.collectAsStateWithLifecycle()
    val quality by vm.hub.quality.collectAsStateWithLifecycle()
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader(stringResource(R.string.my_car), { nav.popBackStack() }) { GpsChip(quality, fix?.accuracyM); Box(Modifier.size(8.dp)) }
        val c = car
        if (c == null) {
            EmptyState(stringResource(R.string.no_car_title), stringResource(R.string.no_car_body),
                stringResource(R.string.save_car_here), onAction = { vm.saveHere() })
            return@Column
        }
        val here = fix?.point
        val g = here?.let { carGuidance(c, it, heading?.trueDeg) }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(g?.goTo?.relative?.let { stringResource(R.string.car_is, it.label()) } ?: stringResource(R.string.hold_phone_flat),
                style = Type.bodyLarge.copy(color = Badiya.AshLight), modifier = Modifier.align(Alignment.CenterHorizontally))
            Box(Modifier.size(260.dp).align(Alignment.CenterHorizontally), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(Badiya.Night2)
                    drawCircle(Badiya.Hairline, style = Stroke(2.dp.toPx()), radius = size.minDimension / 2 - 12.dp.toPx())
                    drawCircle(Badiya.Turquoise.copy(alpha = .12f), radius = size.minDimension / 2 - 40.dp.toPx(), center = Offset(size.width / 2, size.height / 2))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    DirectionArrow((g?.goTo?.relativeDeg ?: 0.0).toFloat(), 96.dp, if (g?.goTo?.relativeDeg != null) Badiya.Turquoise else Badiya.Ash)
                    if (g != null) {
                        val d = distance(g.goTo.distanceM)
                        Text("${ltr(d.value)} ${d.unit}", style = Type.numberLarge)
                    }
                }
            }
            if (g != null) Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.direction), style = Type.caption)
                    Text(g.goTo.cardinal.label(), style = Type.name.copy(fontWeight = FontWeight.Medium))
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.walking), style = Type.caption)
                    Text(stringResource(R.string.about_x, Format.duration(g.walkingSeconds, lang())), style = Type.name.copy(fontWeight = FontWeight.Medium))
                }
            }
            Card(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(R.string.saved_at, ltr(clock12(c.savedAt)), ltr("${c.accuracyM.roundToInt()}")), style = Type.label.copy(color = Badiya.AshLight))
                        val text = CoordinateFormatter.format(c.point, CoordinateFormat.DECIMAL)
                        LtrText(text, Type.bodyLarge)
                    }
                    RoundIconButton(Icon24.Copy, stringResource(R.string.copy_coordinates), {
                        scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("car", CoordinateFormatter.format(c.point, CoordinateFormat.DECIMAL)))) }
                    }, tint = Badiya.AshLight)
                    RoundIconButton(Icon24.Navigation, stringResource(R.string.go_there), { nav.navigate(Routes.navigate(c.point, "")) }, tint = Badiya.Turquoise)
                }
            }
            c.trackId?.let { tid ->
                Card(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.walked_since_car), style = Type.label.copy(color = Badiya.AshLight), modifier = Modifier.weight(1f))
                        BigButton(stringResource(R.string.back_on_your_steps), { nav.navigate(Routes.trackback(tid)) }, height = 40.dp)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigButton(stringResource(R.string.save_car_again), { vm.saveHere() }, Modifier.weight(2f), kind = ButtonKind.QUIET, height = 56.dp)
            BigButton(stringResource(R.string.delete), { vm.clear() }, Modifier.weight(1f), kind = ButtonKind.DANGER, height = 56.dp)
        }
    }
}
