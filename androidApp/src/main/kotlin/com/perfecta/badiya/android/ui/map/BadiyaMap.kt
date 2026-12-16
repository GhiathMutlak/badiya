package com.perfecta.badiya.android.ui.map

import android.graphics.PointF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.sdk.MapStyle
import com.perfecta.badiya.domain.places.Place
import com.perfecta.badiya.domain.ports.Fix
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

sealed interface CameraCommand {
    data class Focus(val point: GeoPoint, val zoom: Double? = null) : CameraCommand
    data class Fit(val a: GeoPoint, val b: GeoPoint) : CameraCommand
    data object ZoomIn : CameraCommand
    data object ZoomOut : CameraCommand
    data object North : CameraCommand
}

/** A tapped feature: a place in the database, or one from a map pack. */
data class MapTap(val point: GeoPoint, val name: String?, val kind: String?, val placeId: String?, val source: String?)

data class CameraState(val center: GeoPoint, val zoom: Double, val bearing: Double)

private fun GeoPoint.ll() = LatLng(lat, lon)
private fun GeoPoint.pt() = Point.fromLngLat(lon, lat)

@Composable
fun BadiyaMap(
    styleJson: String,
    me: Fix?,
    modifier: Modifier = Modifier,
    userPlaces: List<Place> = emptyList(),
    regionsGeoJson: String? = null,
    navLine: Pair<GeoPoint, GeoPoint>? = null,
    track: List<GeoPoint> = emptyList(),
    initialCamera: CameraState? = null,
    commands: Flow<CameraCommand> = emptyFlow(),
    onTap: (MapTap?) -> Unit = {},
    onLongPress: (GeoPoint) -> Unit = {},
    onCamera: (CameraState) -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val mapView = remember { MapView(context).apply { onCreate(null) } }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    val tap by rememberUpdatedState(onTap)
    val longPress by rememberUpdatedState(onLongPress)
    val camera by rememberUpdatedState(onCamera)

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> {}
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); mapView.onStop(); mapView.onDestroy() }
    }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { m ->
            m.uiSettings.isCompassEnabled = false
            m.uiSettings.isLogoEnabled = false
            m.uiSettings.isAttributionEnabled = false
            m.uiSettings.isRotateGesturesEnabled = true
            m.setMinZoomPreference(3.0)
            m.setMaxZoomPreference(17.5)
            m.cameraPosition = CameraPosition.Builder()
                // First launch with no fix: the whole Gulf on the overview map.
                .target((initialCamera?.center ?: me?.point ?: GeoPoint(24.0, 48.0)).ll())
                .zoom(initialCamera?.zoom ?: if (me != null) 11.0 else 4.5).bearing(initialCamera?.bearing ?: 0.0).build()
            m.addOnMapClickListener { ll ->
                val screen: PointF = m.projection.toScreenLocation(ll)
                val ids = m.style?.layers?.map { it.id }?.filter { id -> MapStyle.TAPPABLE.any { id.startsWith(it) } }.orEmpty()
                val hit = if (ids.isEmpty()) null else m.queryRenderedFeatures(
                    android.graphics.RectF(screen.x - 24, screen.y - 24, screen.x + 24, screen.y + 24), *ids.toTypedArray()).firstOrNull()
                tap(hit?.let { f ->
                    val p = (f.geometry() as? Point)?.let { GeoPoint(it.latitude(), it.longitude()) } ?: GeoPoint(ll.latitude, ll.longitude)
                    fun prop(k: String) = if (f.hasProperty(k) && !f.getProperty(k).isJsonNull) f.getStringProperty(k) else null
                    MapTap(p, prop("name_ar") ?: prop("name:ar") ?: prop("name"), prop("kind") ?: prop("class"), prop("place_id"), prop("source"))
                })
                true
            }
            m.addOnMapLongClickListener { ll -> longPress(GeoPoint(ll.latitude, ll.longitude)); true }
            m.addOnCameraIdleListener {
                val c = m.cameraPosition
                c.target?.let { camera(CameraState(GeoPoint(it.latitude, it.longitude), c.zoom, c.bearing)) }
            }
            map = m
        }
    }

    LaunchedEffect(map, styleJson) {
        val m = map ?: return@LaunchedEffect
        style = null
        m.setStyle(Style.Builder().fromJson(styleJson)) { style = it }
    }

    LaunchedEffect(style, me) {
        val s = style ?: return@LaunchedEffect
        s.getSourceAs<GeoJsonSource>(MapStyle.ME)?.setGeoJson(
            if (me == null) FeatureCollection.fromFeatures(emptyList())
            else FeatureCollection.fromFeature(Feature.fromGeometry(me.point.pt()).apply { addNumberProperty("acc", me.accuracyM) }))
    }
    LaunchedEffect(style, regionsGeoJson) {
        val s = style ?: return@LaunchedEffect
        regionsGeoJson?.let { s.getSourceAs<GeoJsonSource>(MapStyle.REGIONS)?.setGeoJson(it) }
    }
    LaunchedEffect(style, userPlaces) {
        val s = style ?: return@LaunchedEffect
        s.getSourceAs<GeoJsonSource>(MapStyle.USER_PLACES)?.setGeoJson(FeatureCollection.fromFeatures(userPlaces.map { p ->
            Feature.fromGeometry(p.point.pt()).apply {
                addStringProperty("name", p.name); addStringProperty("place_id", p.id); addStringProperty("kind", p.kind.name.lowercase())
                addStringProperty("source", "user")
            }
        }))
    }
    LaunchedEffect(style, navLine) {
        val s = style ?: return@LaunchedEffect
        s.getSourceAs<GeoJsonSource>(MapStyle.NAV)?.setGeoJson(FeatureCollection.fromFeatures(navLine?.let { (a, b) ->
            listOf(Feature.fromGeometry(LineString.fromLngLats(listOf(a.pt(), b.pt()))), Feature.fromGeometry(b.pt()))
        } ?: emptyList()))
    }
    LaunchedEffect(style, track) {
        val s = style ?: return@LaunchedEffect
        s.getSourceAs<GeoJsonSource>(MapStyle.TRACK)?.setGeoJson(FeatureCollection.fromFeatures(
            if (track.size < 2) emptyList() else listOf(Feature.fromGeometry(LineString.fromLngLats(track.map { it.pt() })))))
    }
    LaunchedEffect(map, commands) {
        val m = map ?: return@LaunchedEffect
        commands.collect { c ->
            when (c) {
                is CameraCommand.Focus -> m.animateCamera(if (c.zoom != null) CameraUpdateFactory.newLatLngZoom(c.point.ll(), c.zoom)
                    else CameraUpdateFactory.newLatLng(c.point.ll()))
                is CameraCommand.Fit -> m.animateCamera(CameraUpdateFactory.newLatLngBounds(
                    LatLngBounds.Builder().include(c.a.ll()).include(c.b.ll()).build(), 120))
                CameraCommand.ZoomIn -> m.animateCamera(CameraUpdateFactory.zoomIn())
                CameraCommand.ZoomOut -> m.animateCamera(CameraUpdateFactory.zoomOut())
                CameraCommand.North -> m.animateCamera(CameraUpdateFactory.bearingTo(0.0))
            }
        }
    }

    AndroidView({ mapView }, modifier)
}
