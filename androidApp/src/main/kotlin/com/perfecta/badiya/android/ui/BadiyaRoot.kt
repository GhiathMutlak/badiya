package com.perfecta.badiya.android.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.perfecta.badiya.android.MainActivity
import com.perfecta.badiya.android.R
import com.perfecta.badiya.android.ui.calendar.CalendarScreen
import com.perfecta.badiya.android.ui.car.CarScreen
import com.perfecta.badiya.android.ui.compass.CompassScreen
import com.perfecta.badiya.android.ui.components.Icon24
import com.perfecta.badiya.android.ui.coords.CoordsScreen
import com.perfecta.badiya.android.ui.map.MapScreen
import com.perfecta.badiya.android.ui.navigate.NavigateScreen
import com.perfecta.badiya.android.ui.onboarding.OnboardingScreen
import com.perfecta.badiya.android.ui.packs.PacksScreen
import com.perfecta.badiya.android.ui.places.PlaceEditorScreen
import com.perfecta.badiya.android.ui.places.PlacesScreen
import com.perfecta.badiya.android.ui.rain.RainScreen
import com.perfecta.badiya.android.ui.recording.RecordingScreen
import com.perfecta.badiya.android.ui.settings.SettingsScreen
import com.perfecta.badiya.android.ui.sky.SkyScreen
import com.perfecta.badiya.android.ui.theme.Badiya
import com.perfecta.badiya.android.ui.theme.Type
import com.perfecta.badiya.android.ui.tracks.TrackDetailScreen
import com.perfecta.badiya.android.ui.tracks.TracksScreen
import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.settings.SettingsRepository
import org.koin.compose.koinInject
import android.net.Uri

enum class Tab(val route: String, val icon: ImageVector, val label: Int) {
    MAP("map", Icon24.Map, R.string.tab_map),
    PLACES("places", Icon24.Places, R.string.tab_places),
    COMPASS("compass", Icon24.Compass, R.string.tab_compass),
    RAIN("rain", Icon24.Rain, R.string.tab_rain),
    CALENDAR("calendar", Icon24.Moon, R.string.tab_calendar),
}

/** Every destination; helpers build the routes with their arguments. */
object Routes {
    const val NAVIGATE = "navigate?lat={lat}&lon={lon}&name={name}&placeId={placeId}"
    fun navigate(p: GeoPoint, name: String, placeId: String? = null) =
        "navigate?lat=${p.lat}&lon=${p.lon}&name=${Uri.encode(name)}&placeId=${placeId.orEmpty()}"
    const val TRACKBACK = "trackback/{trackId}"
    fun trackback(id: String) = "trackback/$id"
    const val RECORDING = "recording"
    const val CAR = "car"
    const val COORDS = "coords?text={text}"
    fun coords(text: String = "") = "coords?text=${Uri.encode(text)}"
    const val SKY = "sky"
    const val TRACKS = "tracks"
    const val TRACK = "track/{id}"
    fun track(id: String) = "track/$id"
    const val PACKS = "packs"
    const val SETTINGS = "settings"
    const val PLACE_EDIT = "place?id={id}&lat={lat}&lon={lon}"
    fun newPlace(p: GeoPoint) = "place?id=&lat=${p.lat}&lon=${p.lon}"
    fun editPlace(id: String) = "place?id=$id&lat=&lon="
    const val ONBOARDING = "onboarding"
    fun mapFocus(p: GeoPoint) = "map?lat=${p.lat}&lon=${p.lon}"
}

@Composable
fun BadiyaRoot(incoming: MutableState<MainActivity.Incoming?>) {
    val nav = rememberNavController()
    val settings: SettingsRepository = koinInject()
    val s by settings.settings.collectAsStateWithLifecycle(initialValue = null)
    val back by nav.currentBackStackEntryAsState()
    val route = back?.destination?.route?.substringBefore('?')
    val tab = Tab.entries.firstOrNull { it.route == route }

    LaunchedEffect(incoming.value, s?.onboardingDone) {
        if (s?.onboardingDone != true) return@LaunchedEffect
        when (val i = incoming.value) {
            is MainActivity.Incoming.OpenRecording -> nav.navigate(Routes.RECORDING) { launchSingleTop = true }
            is MainActivity.Incoming.OpenMap -> nav.navigate(Tab.MAP.route) { popUpTo(Tab.MAP.route); launchSingleTop = true }
            is MainActivity.Incoming.Text -> nav.navigate(Routes.coords(i.text))
            is MainActivity.Incoming.Gpx -> nav.navigate(Routes.TRACKS + "?import=${Uri.encode(i.uri.toString())}")
            null -> {}
        }
        incoming.value = null
    }

    // The map is the first screen (2026-12-17); the compass is one tap away.
    val start = when (s?.onboardingDone) { null -> null; true -> Tab.MAP.route; false -> Routes.ONBOARDING }
    Column(Modifier.fillMaxSize().background(Badiya.Night)) {
        Box(Modifier.weight(1f)) {
            if (start != null) AppNavHost(nav, start)
        }
        if (tab != null) BottomBar(tab) { t ->
            nav.navigate(t.route) {
                popUpTo(Tab.MAP.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }
}

@Composable
private fun AppNavHost(nav: NavHostController, start: String) {
    val up: () -> Unit = { nav.popBackStack() }
    NavHost(nav, startDestination = start) {
        composable(Routes.ONBOARDING) {
            OnboardingScreen(onDone = { nav.navigate(Tab.MAP.route) { popUpTo(Routes.ONBOARDING) { inclusive = true } } },
                onPacks = { nav.navigate(Routes.PACKS) })
        }
        composable(
            "map?lat={lat}&lon={lon}",
            arguments = listOf(navArgument("lat") { nullable = true; defaultValue = null }, navArgument("lon") { nullable = true; defaultValue = null }),
        ) { e ->
            val focus = e.arguments?.getString("lat")?.toDoubleOrNull()?.let { lat ->
                e.arguments?.getString("lon")?.toDoubleOrNull()?.let { GeoPoint(lat, it) }
            }
            MapScreen(nav, focus)
        }
        composable(Tab.PLACES.route) { PlacesScreen(nav) }
        composable(Tab.COMPASS.route) { CompassScreen(nav) }
        composable(Tab.RAIN.route) { RainScreen(nav) }
        composable(Tab.CALENDAR.route) { CalendarScreen(nav) }
        composable(Routes.NAVIGATE, arguments = listOf(
            navArgument("lat") { type = NavType.StringType }, navArgument("lon") { type = NavType.StringType },
            navArgument("name") { type = NavType.StringType; defaultValue = "" },
            navArgument("placeId") { type = NavType.StringType; defaultValue = "" },
        )) { e ->
            val a = e.arguments!!
            NavigateScreen(nav, target = GeoPoint(a.getString("lat")!!.toDouble(), a.getString("lon")!!.toDouble()),
                name = a.getString("name").orEmpty(), trackId = null)
        }
        composable(Routes.TRACKBACK) { e -> NavigateScreen(nav, target = null, name = "", trackId = e.arguments!!.getString("trackId")) }
        composable(Routes.RECORDING) { RecordingScreen(nav) }
        composable(Routes.CAR) { CarScreen(nav) }
        composable(Routes.COORDS, arguments = listOf(navArgument("text") { defaultValue = "" })) { e ->
            CoordsScreen(nav, e.arguments?.getString("text").orEmpty())
        }
        composable(Routes.SKY) { SkyScreen(onBack = up) }
        composable(Routes.TRACKS + "?import={import}", arguments = listOf(navArgument("import") { nullable = true; defaultValue = null })) { e ->
            TracksScreen(nav, e.arguments?.getString("import"))
        }
        composable(Routes.TRACK) { e -> TrackDetailScreen(nav, e.arguments!!.getString("id")!!) }
        composable(Routes.PACKS) {
            PacksScreen(onBack = up, onOpenMap = { nav.navigate(Tab.MAP.route) { popUpTo(Tab.MAP.route); launchSingleTop = true } })
        }
        composable(Routes.SETTINGS) { SettingsScreen(nav) }
        composable(Routes.PLACE_EDIT, arguments = listOf(
            navArgument("id") { defaultValue = "" }, navArgument("lat") { defaultValue = "" }, navArgument("lon") { defaultValue = "" },
        )) { e ->
            val a = e.arguments!!
            val p = a.getString("lat")?.toDoubleOrNull()?.let { lat -> a.getString("lon")?.toDoubleOrNull()?.let { GeoPoint(lat, it) } }
            PlaceEditorScreen(onBack = up, placeId = a.getString("id")?.takeIf { it.isNotEmpty() }, at = p)
        }
    }
}

@Composable
private fun BottomBar(current: Tab, onSelect: (Tab) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Badiya.Bar).navigationBarsPadding().height(80.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Tab.entries.forEach { t ->
            val selected = t == current
            Column(
                Modifier.weight(1f).clickable(role = Role.Tab) { onSelect(t) }.semantics { this.selected = selected }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    Modifier.width(60.dp).height(32.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (selected) Badiya.Turquoise.copy(alpha = .18f) else androidx.compose.ui.graphics.Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) { Icon(t.icon, null, tint = if (selected) Badiya.Turquoise else Badiya.Ash, modifier = Modifier.size(22.dp)) }
                Text(stringResource(t.label), style = Type.caption.copy(
                    color = if (selected) Badiya.Star else Badiya.Ash, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium))
            }
        }
    }
}

/** Status-bar inset for full-bleed screens. */
fun Modifier.topInset() = this.statusBarsPadding()
