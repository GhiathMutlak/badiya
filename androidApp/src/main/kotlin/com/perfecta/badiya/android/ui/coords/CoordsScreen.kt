package com.perfecta.badiya.android.ui.coords

import android.content.ClipData
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.perfecta.badiya.android.ui.appLanguage
import com.perfecta.badiya.android.R
import com.perfecta.badiya.sdk.LocationHub
import com.perfecta.badiya.android.ui.Routes
import com.perfecta.badiya.android.ui.components.BigButton
import com.perfecta.badiya.android.ui.components.ButtonKind
import com.perfecta.badiya.android.ui.components.Card
import com.perfecta.badiya.android.ui.components.Hairline
import com.perfecta.badiya.android.ui.components.Icon24
import com.perfecta.badiya.android.ui.components.LtrText
import com.perfecta.badiya.android.ui.components.RoundIconButton
import com.perfecta.badiya.android.ui.components.ScreenHeader
import com.perfecta.badiya.android.ui.components.ltr
import com.perfecta.badiya.android.ui.distance
import com.perfecta.badiya.android.ui.theme.Badiya
import com.perfecta.badiya.android.ui.theme.Type
import com.perfecta.badiya.domain.coordinates.CoordinateFormat
import com.perfecta.badiya.domain.coordinates.CoordinateFormatter
import com.perfecta.badiya.domain.coordinates.CoordinateParser
import com.perfecta.badiya.domain.geo.Geo
import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.places.PlaceQueries
import com.perfecta.badiya.domain.places.PlaceRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

class CoordsViewModel(val hub: LocationHub, places: PlaceRepository) : ViewModel() {
    val parser = CoordinateParser()
    val places = places.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

/** Paste anything with a location in it: a message, a link, Garmin or UTM text (CRD-01..05). */
@Composable
fun CoordsScreen(nav: NavController, initial: String, vm: CoordsViewModel = koinViewModel()) {
    var text by rememberSaveable { mutableStateOf(initial) }
    // null: the user has not chosen yet between the typed order and the corrected one.
    var useSwap by rememberSaveable(text) { mutableStateOf<Boolean?>(null) }
    val places by vm.places.collectAsStateWithLifecycle()
    val fix by vm.hub.lastFix.collectAsStateWithLifecycle()
    val parsed = remember(text) { vm.parser.parse(text) }
    val point: GeoPoint? = parsed?.let { p ->
        when {
            p.swapSuggestion == null -> p.point
            useSwap == true -> p.swapSuggestion
            useSwap == false -> p.point
            else -> null
        }
    }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        ScreenHeader(stringResource(R.string.coordinates), { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.paste_hint)) },
                minLines = 3, textStyle = Type.bodyLarge, colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Badiya.Turquoise, unfocusedBorderColor = Badiya.Outline, focusedLabelColor = Badiya.Turquoise,
                    unfocusedLabelColor = Badiya.AshLight, cursorColor = Badiya.Turquoise, focusedTextColor = Badiya.Star, unfocusedTextColor = Badiya.Star),
                trailingIcon = { if (text.isNotEmpty()) RoundIconButton(Icon24.Close, stringResource(R.string.clear), { text = "" }, tint = Badiya.Ash) })

            if (text.isNotBlank() && parsed == null) Text(stringResource(R.string.coordinates_not_understood), style = Type.body.copy(color = Badiya.SaduLight))

            if (parsed?.swapSuggestion != null && useSwap == null) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Badiya.Sand.copy(alpha = .12f)).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.swap_warning), style = Type.body.copy(color = Badiya.SandLight))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BigButton(stringResource(R.string.use_corrected_order), { useSwap = true }, kind = ButtonKind.SAND, height = 40.dp)
                        BigButton(stringResource(R.string.keep_as_typed), { useSwap = false }, kind = ButtonKind.OUTLINE, height = 40.dp)
                    }
                }
            }

            if (point != null) {
                val nearest = PlaceQueries.forLanguage(places, appLanguage()).takeIf { it.isNotEmpty() }?.let { PlaceQueries.nearby(it, point, limit = 1).firstOrNull() }
                Card(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.understood_location), style = Type.label)
                        if (nearest != null && nearest.distanceM < 20_000) Text(stringResource(R.string.near_place, PlaceQueries.displayName(nearest.place, appLanguage())), style = Type.name)
                        fix?.point?.let { here ->
                            val d = distance(Geo.distanceMeters(here, point))
                            Text(stringResource(R.string.from_you, ltr(d.toString())), style = Type.label.copy(color = Badiya.AshLight))
                        }
                    }
                }
                Column {
                    CoordinateFormat.entries.forEach { f ->
                        val v = CoordinateFormatter.format(point, f)
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(when (f) {
                                    CoordinateFormat.DECIMAL -> R.string.fmt_decimal; CoordinateFormat.DMS -> R.string.fmt_dms
                                    CoordinateFormat.DDM -> R.string.fmt_ddm; CoordinateFormat.UTM -> R.string.fmt_utm
                                }), style = Type.caption)
                                LtrText(v, Type.bodyLarge)
                            }
                            RoundIconButton(Icon24.Copy, stringResource(R.string.copy_coordinates), {
                                scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("coordinates", v))) }
                            }, tint = Badiya.AshLight)
                        }
                        Hairline()
                    }
                }
            }
        }
        if (point != null) Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigButton(stringResource(R.string.go_to_it), { nav.navigate(Routes.navigate(point, "")) }, Modifier.weight(2f), height = 56.dp)
            BigButton(stringResource(R.string.save_it), { nav.navigate(Routes.newPlace(point)) }, Modifier.weight(1f), kind = ButtonKind.OUTLINE, height = 56.dp)
        }
    }
}
