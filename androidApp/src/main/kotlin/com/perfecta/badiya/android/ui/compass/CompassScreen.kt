package com.perfecta.badiya.android.ui.compass

import android.content.ClipData
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.perfecta.badiya.android.R
import com.perfecta.badiya.android.platform.LocationHub
import com.perfecta.badiya.android.ui.Routes
import com.perfecta.badiya.android.ui.clock12
import com.perfecta.badiya.android.ui.components.BigButton
import com.perfecta.badiya.android.ui.components.ButtonKind
import com.perfecta.badiya.android.ui.components.GpsChip
import com.perfecta.badiya.android.ui.components.Hairline
import com.perfecta.badiya.android.ui.components.Icon24
import com.perfecta.badiya.android.ui.components.LtrText
import com.perfecta.badiya.android.ui.components.ProgressLine
import com.perfecta.badiya.android.ui.components.RoundIconButton
import com.perfecta.badiya.android.ui.components.ltr
import com.perfecta.badiya.android.ui.gregorian
import com.perfecta.badiya.android.ui.hijri
import com.perfecta.badiya.android.ui.label
import com.perfecta.badiya.android.ui.theme.Badiya
import com.perfecta.badiya.android.ui.theme.ReadexPro
import com.perfecta.badiya.android.ui.theme.ReemKufi
import com.perfecta.badiya.android.ui.theme.Type
import com.perfecta.badiya.android.ui.weekday
import com.perfecta.badiya.domain.almanac.Anwa
import com.perfecta.badiya.domain.almanac.GetToday
import com.perfecta.badiya.domain.almanac.Prayer
import com.perfecta.badiya.domain.almanac.Today
import com.perfecta.badiya.domain.coordinates.CoordinateFormatter
import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.navigation.Cardinal
import com.perfecta.badiya.domain.navigation.Format
import com.perfecta.badiya.domain.navigation.Qibla
import com.perfecta.badiya.domain.settings.SettingsRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.time.Clock
import kotlin.time.Instant

/** Used until the first fix, so the calendar still shows (central Riyadh). */
val DEFAULT_POINT = GeoPoint(24.7136, 46.6753)

class CompassViewModel(val hub: LocationHub, private val getToday: GetToday, settings: SettingsRepository) : ViewModel() {
    val now = MutableStateFlow(Clock.System.now())
    val settings = settings.settings

    /** Coarse position (about 10 km) so the almanac is not recomputed on every fix. */
    private val coarse = hub.lastFix.map { f -> f?.point?.let { GeoPoint((it.lat * 10).roundToInt() / 10.0, (it.lon * 10).roundToInt() / 10.0) } }
        .distinctUntilChanged()

    val today: StateFlow<Today?> = combine(coarse, now.map { it.epochSeconds / 60 }.distinctUntilChanged()) { p, _ ->
        getToday(Clock.System.now(), p ?: DEFAULT_POINT, TimeZone.currentSystemDefault())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch { while (isActive) { now.value = Clock.System.now(); delay(1_000) } }
    }
}

@Composable
fun CompassScreen(nav: NavController, vm: CompassViewModel = koinViewModel()) {
    val fix by vm.hub.fix.collectAsStateWithLifecycle()
    val last by vm.hub.lastFix.collectAsStateWithLifecycle()
    val heading by vm.hub.heading.collectAsStateWithLifecycle()
    val quality by vm.hub.quality.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle(initialValue = null)
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val here = fix?.point ?: last?.point

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp).height(64.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.tab_compass), style = Type.screenTitle, modifier = Modifier.weight(1f))
            GpsChip(quality, fix?.accuracyM)
            RoundIconButton(Icon24.Settings, stringResource(R.string.settings), { nav.navigate(Routes.SETTINGS) }, tint = Badiya.AshLight)
        }
        today?.let { t ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${weekday(t)} ${hijri(t.hijri, withYear = false)}", style = Type.name)
                    Text(gregorian(t.date), style = Type.label)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(R.string.tali), style = Type.label.copy(color = Badiya.Sand))
                    Text(t.tali.span.label(), style = Type.name.copy(color = Badiya.Sand))
                }
            }
        }

        val headingDeg = heading?.trueDeg
        val qibla = here?.let { Qibla.bearing(it) }
        CompassDial(headingDeg, qibla, today?.let { Anwa.TAWALI.spans.indexOf(it.tali.span) } ?: 0,
            Modifier.padding(top = 8.dp).size(300.dp).align(Alignment.CenterHorizontally))

        today?.let { t -> PrayerCard(t, now) }

        today?.let { t ->
            Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    Text(t.season.span.label(), style = Type.body, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.day_x_of_y, ltr("${t.season.dayNumber}"), ltr("${t.season.lengthDays}")), style = Type.body.copy(color = Badiya.Ash))
                }
                ProgressLine(t.season.progress.toFloat())
            }
        }

        Hairline(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                val coords = here?.let { CoordinateFormatter.format(it, settings?.coordinateFormat ?: com.perfecta.badiya.domain.coordinates.CoordinateFormat.DECIMAL) }
                LtrText(coords ?: "—", Type.bodyLarge.copy(fontWeight = FontWeight.Medium, fontSize = 17.sp))
                val alt = (fix ?: last)?.altitudeM
                if (alt != null) Text(stringResource(R.string.altitude_m, ltr("${alt.roundToInt()}")), style = Type.caption)
            }
            if (here != null) {
                val text = CoordinateFormatter.format(here, com.perfecta.badiya.domain.coordinates.CoordinateFormat.DECIMAL)
                RoundIconButton(Icon24.Copy, stringResource(R.string.copy_coordinates), {
                    scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("coordinates", text))) }
                }, tint = Badiya.AshLight)
                RoundIconButton(Icon24.Share, stringResource(R.string.share_location), {
                    val msg = context.getString(R.string.share_location_text, text, "https://maps.google.com/?q=${here.lat},${here.lon}")
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, msg), null))
                }, tint = Badiya.AshLight)
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigButton(stringResource(R.string.save_this_location), { here?.let { nav.navigate(Routes.newPlace(it)) } },
                Modifier.weight(3f), kind = ButtonKind.RECORD, icon = Icon24.SavePin, enabled = here != null)
            BigButton(stringResource(R.string.my_car), { nav.navigate(Routes.CAR) }, Modifier.weight(2f), kind = ButtonKind.OUTLINE, icon = Icon24.Car)
        }
    }
}

@Composable
private fun PrayerCard(t: Today, now: Instant) {
    val next = t.prayers.next(now)
    Column(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp)
            .then(Modifier.padding(0.dp)),
    ) {
        com.perfecta.badiya.android.ui.components.Card(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    if (next != null) {
                        Text(stringResource(R.string.prayer_in, next.first.label()), style = Type.body, modifier = Modifier.weight(1f))
                        LtrText(Format.clock((next.second - now).inWholeSeconds), Type.number.copy(color = Badiya.Sand))
                    } else {
                        Text(stringResource(R.string.prayers_done_today), style = Type.body, modifier = Modifier.weight(1f))
                    }
                }
                val first = t.prayers[Prayer.FAJR]; val lastP = t.prayers[Prayer.ISHA]
                val progress = ((now - first) / (lastP - first)).toFloat().coerceIn(0f, 1f)
                Box(Modifier.fillMaxWidth()) {
                    ProgressLine(progress, Modifier.padding(top = 4.dp, start = 6.dp, end = 6.dp), track = Badiya.Track, height = 2.dp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Prayer.entries.forEach { p ->
                            val time = t.prayers[p]
                            val isNext = next?.first == p
                            val past = time <= now
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Canvas(Modifier.size(10.dp)) {
                                    when {
                                        isNext -> { drawCircle(Badiya.Night); drawCircle(Badiya.Sand, style = Stroke(2.dp.toPx())) }
                                        past -> drawCircle(Badiya.Sand)
                                        else -> drawCircle(Badiya.Track)
                                    }
                                }
                                val c = if (isNext) Badiya.Star else Badiya.Ash
                                val w = if (isNext) FontWeight.SemiBold else FontWeight.Normal
                                Text(p.label(), style = Type.caption.copy(fontSize = 11.sp, color = c, fontWeight = w))
                                LtrText(clock12(time), Type.caption.copy(fontSize = 11.sp, color = c, fontWeight = w))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The dial: an outer ring of the 28 anwa' with today's tali' lit under the pointer,
 * and an inner card that turns with the phone (letters ش ق ج غ, qibla mark).
 */
@Composable
fun CompassDial(headingDeg: Double?, qiblaDeg: Double?, taliIndex: Int, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val headingText = headingDeg?.let { "${it.roundToInt() % 360}°" } ?: "—"
    val cardinal = headingDeg?.let { Cardinal.of(it) }
    val cardinalLabel = cardinal?.label().orEmpty()
    val n = stringResource(R.string.letter_n); val e = stringResource(R.string.letter_e)
    val s = stringResource(R.string.letter_s); val w = stringResource(R.string.letter_w)
    val desc = stringResource(R.string.compass_description, headingText, cardinalLabel)
    Canvas(modifier.semantics { contentDescription = desc }) {
        val unit = size.minDimension / 300f
        val c = center
        // Anwa' ring: 28 segments, current one centred at the top.
        val ringR = 140 * unit; val ringW = 14 * unit
        val seg = 360f / 28
        for (i in 0 until 28) {
            val start = -90f - seg / 2 + (i - taliIndex) * seg + 0.6f
            drawArc(if (i == taliIndex) Badiya.Sand else Badiya.Hairline, start, seg - 1.2f, false,
                topLeft = Offset(c.x - ringR, c.y - ringR), size = androidx.compose.ui.geometry.Size(2 * ringR, 2 * ringR),
                style = Stroke(ringW))
        }
        // Fixed pointer.
        drawPath(Path().apply {
            moveTo(c.x, 18 * unit); lineTo(c.x - 7 * unit, 31 * unit); lineTo(c.x + 7 * unit, 31 * unit); close()
        }, Badiya.Turquoise)
        drawCircle(Badiya.Night2, 116 * unit, c)
        rotate(-(headingDeg ?: 0.0).toFloat(), c) {
            for (d in 0 until 360 step 5) {
                val major = d % 30 == 0
                val r1 = (if (major) 103 else 107) * unit; val r2 = 113 * unit
                val a = Math.toRadians(d - 90.0)
                drawLine(if (major) Badiya.Ash else Badiya.Outline,
                    Offset(c.x + r1 * cos(a).toFloat(), c.y + r1 * sin(a).toFloat()),
                    Offset(c.x + r2 * cos(a).toFloat(), c.y + r2 * sin(a).toFloat()), strokeWidth = (if (major) 2f else 1.2f) * unit)
            }
            listOf(0 to n, 90 to e, 180 to s, 270 to w).forEach { (deg, letter) ->
                val a = Math.toRadians(deg - 90.0); val r = 88 * unit
                val style = androidx.compose.ui.text.TextStyle(fontFamily = ReemKufi, fontWeight = if (deg == 0) FontWeight.Bold else FontWeight.SemiBold,
                    fontSize = ((if (deg == 0) 20 else 17) * unit / density).sp, color = if (deg == 0) Badiya.SaduLight else Badiya.AshLight)
                val layout = measurer.measure(letter, style)
                val p = Offset(c.x + r * cos(a).toFloat(), c.y + r * sin(a).toFloat())
                rotate(deg.toFloat(), p) { drawText(layout, topLeft = p - Offset(layout.size.width / 2f, layout.size.height / 2f)) }
            }
            if (qiblaDeg != null) drawQibla(qiblaDeg, unit, c)
        }
        drawCircle(Badiya.Night, 62 * unit, c)
        val big = measurer.measure(headingText, androidx.compose.ui.text.TextStyle(fontFamily = ReadexPro, fontWeight = FontWeight.SemiBold,
            fontSize = (40 * unit / density).sp, color = Badiya.Star))
        drawText(big, topLeft = Offset(c.x - big.size.width / 2f, c.y - big.size.height * 0.75f))
        if (cardinalLabel.isNotEmpty()) {
            val small = measurer.measure(cardinalLabel, androidx.compose.ui.text.TextStyle(fontFamily = ReadexPro, fontSize = (14 * unit / density).sp, color = Badiya.Ash))
            drawText(small, topLeft = Offset(c.x - small.size.width / 2f, c.y + 14 * unit))
        }
    }
}

private fun DrawScope.drawQibla(deg: Double, unit: Float, c: Offset) {
    val a = Math.toRadians(deg - 90.0); val r = 68 * unit + 18 * unit
    val p = Offset(c.x + r * cos(a).toFloat(), c.y + r * sin(a).toFloat())
    rotate(deg.toFloat(), p) {
        drawRect(Badiya.Star, topLeft = p - Offset(9 * unit, 9 * unit), size = androidx.compose.ui.geometry.Size(18 * unit, 18 * unit))
        drawRect(Badiya.Sand, topLeft = p - Offset(9 * unit, 4 * unit), size = androidx.compose.ui.geometry.Size(18 * unit, 3 * unit))
    }
}

@Suppress("unused") private val keepColor = Color.Unspecified
