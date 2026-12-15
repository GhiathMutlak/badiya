package com.perfecta.badiya.android.ui.places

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.perfecta.badiya.android.R
import com.perfecta.badiya.android.ui.components.BigButton
import com.perfecta.badiya.android.ui.components.ButtonKind
import com.perfecta.badiya.android.ui.components.ChipRow
import com.perfecta.badiya.android.ui.components.ScreenHeader
import com.perfecta.badiya.android.ui.label
import com.perfecta.badiya.android.ui.theme.Badiya
import com.perfecta.badiya.android.ui.theme.Type
import com.perfecta.badiya.domain.coordinates.CoordinateFormat
import com.perfecta.badiya.domain.coordinates.CoordinateFormatter
import com.perfecta.badiya.domain.coordinates.CoordinateParser
import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.places.Place
import com.perfecta.badiya.domain.places.PlaceKind
import com.perfecta.badiya.domain.places.PlaceRepository
import com.perfecta.badiya.domain.places.PlaceSource
import com.perfecta.badiya.sdk.newId
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Clock

class PlaceEditorViewModel(private val places: PlaceRepository) : ViewModel() {
    suspend fun load(id: String) = places.get(id)

    fun save(existing: Place?, name: String, kind: PlaceKind, point: GeoPoint, notes: String, done: () -> Unit) = viewModelScope.launch {
        val now = Clock.System.now()
        places.upsert(existing?.copy(name = name, kind = kind, point = point, notes = notes.ifBlank { null })
            ?: Place(newId(), name, kind = kind, point = point, source = PlaceSource.USER, notes = notes.ifBlank { null }, createdAt = now))
        done()
    }

    fun delete(id: String, done: () -> Unit) = viewModelScope.launch { places.delete(id); done() }
}

/** Add or edit one of the user's places (PLC-04, PLC-05). Not on the approved canvas yet; follows its foundations. */
@Composable
fun PlaceEditorScreen(onBack: () -> Unit, placeId: String?, at: GeoPoint?, vm: PlaceEditorViewModel = koinViewModel()) {
    var name by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(PlaceKind.CAMP) }
    var coords by rememberSaveable { mutableStateOf(at?.let { CoordinateFormatter.format(it, CoordinateFormat.DECIMAL) } ?: "") }
    var loaded by rememberSaveable { mutableStateOf(placeId == null) }
    var original by androidx.compose.runtime.remember { mutableStateOf<Place?>(null) }
    LaunchedEffect(placeId) {
        if (placeId != null) vm.load(placeId)?.let { p ->
            original = p
            if (!loaded) { name = p.name; notes = p.notes.orEmpty(); kind = p.kind; coords = CoordinateFormatter.format(p.point, CoordinateFormat.DECIMAL); loaded = true }
        }
    }
    val parsed = CoordinateParser().parse(coords)?.let { it.swapSuggestion ?: it.point }
    val colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Badiya.Turquoise, unfocusedBorderColor = Badiya.Outline, focusedLabelColor = Badiya.Turquoise,
        unfocusedLabelColor = Badiya.Ash, cursorColor = Badiya.Turquoise, focusedTextColor = Badiya.Star, unfocusedTextColor = Badiya.Star)

    Column(Modifier.fillMaxSize().background(Badiya.Night).statusBarsPadding().imePadding()) {
        ScreenHeader(stringResource(if (placeId == null) R.string.new_place else R.string.edit_place), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.place_name)) },
                singleLine = true, textStyle = Type.bodyLarge, colors = colors)
            Text(stringResource(R.string.place_kind), style = Type.label)
            ChipRow(PlaceKind.entries.filter { it != PlaceKind.CAR }.map { it to it.label() }, kind, { kind = it })
            OutlinedTextField(coords, { coords = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.coordinates)) },
                singleLine = true, textStyle = Type.bodyLarge, colors = colors, isError = coords.isNotBlank() && parsed == null,
                supportingText = { if (coords.isNotBlank() && parsed == null) Text(stringResource(R.string.coordinates_not_understood)) })
            OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.notes)) },
                minLines = 3, textStyle = Type.body, colors = colors)
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigButton(stringResource(R.string.save), { parsed?.let { vm.save(original, name.trim(), kind, it, notes.trim(), onBack) } },
                Modifier.weight(2f), enabled = name.isNotBlank() && parsed != null, height = 56.dp)
            if (placeId != null) BigButton(stringResource(R.string.delete), { vm.delete(placeId, onBack) }, Modifier.weight(1f),
                kind = ButtonKind.DANGER, height = 56.dp)
        }
    }
}
