package com.perfecta.badiya.android.ui.sky

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.perfecta.badiya.android.R
import com.perfecta.badiya.sdk.LocationHub
import com.perfecta.badiya.android.ui.compass.DEFAULT_POINT
import com.perfecta.badiya.android.ui.components.ScreenHeader
import com.perfecta.badiya.android.ui.components.SheetHandle
import com.perfecta.badiya.android.ui.components.Stat
import com.perfecta.badiya.android.ui.label
import com.perfecta.badiya.android.ui.lang
import com.perfecta.badiya.android.ui.theme.Badiya
import com.perfecta.badiya.android.ui.theme.ReadexPro
import com.perfecta.badiya.android.ui.theme.ReemKufi
import com.perfecta.badiya.android.ui.theme.Type
import com.perfecta.badiya.domain.almanac.HorizontalPosition
import com.perfecta.badiya.domain.almanac.Sky
import com.perfecta.badiya.domain.almanac.Star
import com.perfecta.badiya.domain.navigation.Cardinal
import com.perfecta.badiya.domain.navigation.Language
import kotlinx.coroutines.delay
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.time.Clock

class SkyViewModel(val hub: LocationHub) : ViewModel()

/** Tonight's sky with Arabic star names, turning with the phone (SKY-06). */
@Composable
fun SkyScreen(onBack: () -> Unit, vm: SkyViewModel = koinViewModel()) {
    val last by vm.hub.lastFix.collectAsStateWithLifecycle()
    val heading by vm.hub.heading.collectAsStateWithLifecycle()
    var now by remember { mutableStateOf(Clock.System.now()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = Clock.System.now() } }
    val observer = last?.point ?: DEFAULT_POINT
    val stars = remember(observer, now) { Sky.visibleStars(observer, now) }
    var picked by remember { mutableStateOf<Pair<Star, HorizontalPosition>?>(stars.firstOrNull { it.first.nameEn == "Pleiades" } ?: stars.firstOrNull()) }
    val measurer = rememberTextMeasurer()
    val ar = lang() == Language.AR
    val rotation = -(heading?.trueDeg ?: 0.0)
    val letters = listOf(0 to stringResource(R.string.letter_n), 90 to stringResource(R.string.letter_e),
        180 to stringResource(R.string.letter_s), 270 to stringResource(R.string.letter_w))
    val desc = stringResource(R.string.sky_description, stars.size)

    Column(Modifier.fillMaxSize().background(Badiya.Sky).statusBarsPadding()) {
        ScreenHeader(stringResource(R.string.sky_tonight), onBack)
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Canvas(Modifier.padding(12.dp).fillMaxWidth().aspectRatio(1f).semantics { contentDescription = desc }
                .pointerInput(stars, rotation) {
                    detectTapGestures { tap ->
                        val r = size.width / 2f; val c = Offset(r, r)
                        picked = stars.minByOrNull { (_, pos) -> (project(pos, rotation, c, r) - tap).getDistance() }
                            ?.takeIf { (_, pos) -> (project(pos, rotation, c, r) - tap).getDistance() < 60f } ?: picked
                    }
                }) {
                val r = size.minDimension / 2; val c = center
                drawCircle(Badiya.Night, r, c)
                drawCircle(Badiya.Hairline, r, c, style = Stroke(1.5f))
                listOf(30.0, 60.0).forEach { alt -> drawCircle(Badiya.Hairline.copy(alpha = .6f), (r * (90 - alt) / 90).toFloat(), c, style = Stroke(1f)) }
                letters.forEach { (az, l) ->
                    val p = project(HorizontalPosition(-4.0, az.toDouble()), rotation, c, r)
                    val lay = measurer.measure(l, TextStyle(fontFamily = ReemKufi, fontSize = 14.sp, color = if (az == 0) Badiya.SaduLight else Badiya.Ash))
                    drawText(lay, topLeft = p - Offset(lay.size.width / 2f, lay.size.height / 2f))
                }
                val byName = stars.associate { it.first.nameEn to it.second }
                Sky.LINES.forEach { (a, b) ->
                    val pa = byName[a]; val pb = byName[b]
                    if (pa != null && pb != null) drawLine(Badiya.Outline, project(pa, rotation, c, r), project(pb, rotation, c, r), 1.2f)
                }
                val taken = mutableListOf<androidx.compose.ui.geometry.Rect>()
                // Brightest first, so a crowded patch keeps its best-known names.
                (stars.filter { it.first == picked?.first } + stars.filter { it.first != picked?.first }).forEach { (s, pos) ->
                    val p = project(pos, rotation, c, r)
                    val radius = (6.5 - s.magnitude * 1.6).coerceIn(1.5, 7.5).toFloat()
                    val isPicked = picked?.first == s
                    drawCircle(if (isPicked) Badiya.Sand else Badiya.Star, radius, p)
                    if (isPicked) drawCircle(Badiya.Sand, radius + 8, p, style = Stroke(1.5f))
                    if (s.magnitude < 1.0 || isPicked || s.nameEn == "Polaris" || s.nameEn == "Pleiades") {
                        val lay = measurer.measure(if (ar) s.nameAr else s.nameEn,
                            TextStyle(fontFamily = ReadexPro, fontSize = 11.sp, color = if (isPicked) Badiya.Sand else Badiya.AshLight))
                        val at = Offset((p.x - lay.size.width / 2f).coerceIn(0f, size.width - lay.size.width), p.y + radius + 4)
                        val box = androidx.compose.ui.geometry.Rect(at, androidx.compose.ui.geometry.Size(lay.size.width.toFloat(), lay.size.height.toFloat()))
                        if (isPicked || taken.none { it.overlaps(box) }) { drawText(lay, topLeft = at); taken += box }
                    }
                }
            }
        }
        picked?.let { (s, pos) ->
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Badiya.Night)
                .navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetHandle()
                Text(if (ar) s.nameAr else s.nameEn, style = Type.sheetTitle.copy(fontSize = 30.sp, color = Badiya.Sand))
                if (ar && s.noteAr != null) Text(s.noteAr!!, style = Type.body.copy(color = Badiya.AshLight))
                Row(Modifier.fillMaxWidth()) {
                    Stat(stringResource(R.string.altitude), "${pos.altitudeDeg.roundToInt()}°", null, Modifier.weight(1f))
                    Stat(stringResource(R.string.azimuth), "${pos.azimuthDeg.roundToInt()}°", null, Modifier.weight(1f))
                    Stat(stringResource(R.string.magnitude), "${s.magnitude}", null, Modifier.weight(1f))
                }
                Text(stringResource(R.string.look_towards, Cardinal.of(pos.azimuthDeg).label(), altitudeWord(pos.altitudeDeg)), style = Type.label.copy(color = Badiya.Sand))
            }
        }
    }
}

@Composable
private fun altitudeWord(alt: Double) = stringResource(when {
    alt > 65 -> R.string.alt_overhead
    alt > 30 -> R.string.alt_high
    else -> R.string.alt_low
})

/** Zenith at the centre, horizon at the rim; the direction the phone faces is at the top. Never mirrored. */
private fun project(pos: HorizontalPosition, rotationDeg: Double, c: Offset, r: Float): Offset {
    val d = r * (90 - pos.altitudeDeg) / 90
    val a = Math.toRadians(pos.azimuthDeg + rotationDeg - 90)
    return Offset((c.x + d * cos(a)).toFloat(), (c.y + d * sin(a)).toFloat())
}

@Suppress("unused") private fun keep() = hypot(0.0, 0.0)
