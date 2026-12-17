package com.perfecta.badiya.android.ui.places

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.perfecta.badiya.android.ui.appLanguage
import com.perfecta.badiya.android.R
import com.perfecta.badiya.sdk.LocationHub
import com.perfecta.badiya.android.ui.Routes
import com.perfecta.badiya.android.ui.components.ChipRow
import com.perfecta.badiya.android.ui.components.DirectionArrow
import com.perfecta.badiya.android.ui.components.EmptyState
import com.perfecta.badiya.android.ui.components.Hairline
import com.perfecta.badiya.android.ui.components.Icon24
import com.perfecta.badiya.android.ui.components.RoundIconButton
import com.perfecta.badiya.android.ui.components.ltr
import com.perfecta.badiya.android.ui.distance
import com.perfecta.badiya.android.ui.label
import com.perfecta.badiya.android.ui.theme.Badiya
import com.perfecta.badiya.android.ui.theme.Type
import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.navigation.Cardinal
import com.perfecta.badiya.domain.places.NearbyPlace
import com.perfecta.badiya.domain.places.PlaceFilter
import com.perfecta.badiya.domain.places.PlaceQueries
import com.perfecta.badiya.domain.places.PlaceRepository
import com.perfecta.badiya.domain.places.PlaceSource
import com.perfecta.badiya.domain.geo.Geo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import org.koin.compose.viewmodel.koinViewModel

class PlacesViewModel(val hub: LocationHub, places: PlaceRepository) : ViewModel() {
    val filter = MutableStateFlow(PlaceFilter.ALL)
    val query = MutableStateFlow("")

    val rows = combine(places.observeAll(), hub.lastFix, filter, query) { everything, fix, f, q ->
        // In Arabic, places known only by a Latin transliteration are not listed.
        val all = PlaceQueries.forLanguage(everything, appLanguage())
        val here = fix?.point
        val list = if (q.isNotBlank()) PlaceQueries.search(all.filter { PlaceQueries.matches(it, f) }, q, here, 200)
            .map { p -> NearbyPlace(p, here?.let { Geo.distanceMeters(it, p.point) } ?: 0.0, here?.let { Geo.bearing(it, p.point) } ?: 0.0) }
        else if (here != null) PlaceQueries.nearby(all, here, f, 300)
        else all.filter { PlaceQueries.matches(it, f) }.take(300).map { NearbyPlace(it, 0.0, 0.0) }
        if (f == PlaceFilter.RECENT) list.sortedByDescending { it.place.openedAt } else list
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun PlacesScreen(nav: NavController, vm: PlacesViewModel = koinViewModel()) {
    val rows by vm.rows.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val q by vm.query.collectAsStateWithLifecycle()
    val fix by vm.hub.lastFix.collectAsStateWithLifecycle()
    val heading by vm.hub.heading.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.tab_places), style = Type.screenTitle, modifier = Modifier.weight(1f))
            RoundIconButton(Icon24.Tracks, stringResource(R.string.my_tracks), { nav.navigate(Routes.TRACKS) }, tint = Badiya.AshLight)
            RoundIconButton(Icon24.Edit, stringResource(R.string.enter_coordinates), { nav.navigate(Routes.coords()) }, tint = Badiya.AshLight)
            fix?.let { f -> RoundIconButton(Icon24.Plus, stringResource(R.string.add_place_here), { nav.navigate(Routes.newPlace(f.point)) }, tint = Badiya.Turquoise) }
        }
        Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(52.dp).clip(RoundedCornerShape(26.dp)).background(Badiya.Night2)
            .padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icon24.Search, null, tint = Badiya.Ash, modifier = Modifier.size(22.dp))
            Box(Modifier.weight(1f)) {
                if (q.isEmpty()) Text(stringResource(R.string.places_search_hint), style = Type.body.copy(color = Badiya.Ash))
                BasicTextField(q, { vm.query.value = it }, Modifier.fillMaxWidth(), singleLine = true, textStyle = Type.body,
                    cursorBrush = SolidColor(Badiya.Turquoise))
            }
        }
        ChipRow(
            listOf(PlaceFilter.ALL to stringResource(R.string.all), PlaceFilter.MINE to stringResource(R.string.my_places),
                PlaceFilter.FAVORITES to stringResource(R.string.favorites), PlaceFilter.RECENT to stringResource(R.string.recent)),
            filter, { vm.filter.value = it }, Modifier.padding(vertical = 12.dp),
        )
        if (fix != null && q.isBlank()) Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
            Text(stringResource(R.string.nearest_first), style = Type.label.copy(color = Badiya.AshLight), modifier = Modifier.weight(1f))
            Text(stringResource(R.string.sorted_by_location), style = Type.label.copy(color = Badiya.Sand))
        }
        val list = rows
        when {
            list == null -> {}
            list.isEmpty() -> EmptyState(
                stringResource(if (q.isBlank()) R.string.no_places_title else R.string.no_search_results),
                stringResource(if (q.isBlank()) R.string.no_places_body else R.string.no_search_results_body),
                action = if (q.isBlank()) stringResource(R.string.download_region_map) else null, onAction = { nav.navigate(Routes.PACKS) })
            else -> LazyColumn(Modifier.fillMaxSize()) {
                items(list, key = { it.place.id }) { r -> PlaceRow(r, fix != null, heading?.trueDeg) { nav.navigate(Routes.mapFocus(r.place.point)) } }
            }
        }
    }
}

@Composable
private fun PlaceRow(r: NearbyPlace, hasFix: Boolean, heading: Double?, onClick: () -> Unit) {
    val p = r.place
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(PlaceQueries.displayName(p, appLanguage()), style = Type.bodyLarge)
                val (text, color) = when {
                    p.source == PlaceSource.USER -> stringResource(R.string.added_by_you) to Badiya.SaduLight
                    p.approximate -> "${p.kind.label()}${stringResource(R.string.list_separator)}${stringResource(R.string.approximate_position)}" to Badiya.Ash
                    else -> p.kind.label() to Badiya.Ash
                }
                Text(text, style = Type.caption.copy(color = color))
            }
            if (hasFix) {
                Column(horizontalAlignment = Alignment.End) {
                    val d = distance(r.distanceM)
                    Text("${ltr(d.value)} ${d.unit}", style = Type.body.copy(fontSize = 16.sp))
                    Text(Cardinal.of(r.bearingDeg).label(), style = Type.caption.copy(color = Badiya.AshLight))
                }
                DirectionArrow((r.bearingDeg - (heading ?: 0.0)).toFloat(), 22.dp, if (heading != null) Badiya.Turquoise else Badiya.Ash)
            }
        }
        Hairline(Modifier.padding(start = 20.dp))
    }
}

@Suppress("unused") private fun keep(p: GeoPoint) = p
