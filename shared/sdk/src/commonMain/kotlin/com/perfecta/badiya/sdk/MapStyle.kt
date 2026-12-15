package com.perfecta.badiya.sdk

import com.perfecta.badiya.domain.navigation.Language
import com.perfecta.badiya.domain.packs.InstalledPack
import com.perfecta.badiya.domain.packs.PackKind
import com.perfecta.badiya.domain.packs.PackStatus
import com.perfecta.badiya.domain.places.PlaceCategory
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

data class MapLayers(val hillshade: Boolean = true, val contours: Boolean = true, val imagery: Boolean = false)

/**
 * Builds the dark "ليل البادية" MapLibre style from the packs on the device.
 * Every source is a local PMTiles file; glyphs ship in the APK, so the map
 * needs no network at all (MAP-01, NFR-01).
 */
object MapStyle {
    const val ME = "me"
    const val USER_PLACES = "user-places"
    const val NAV = "nav"
    const val TRACK = "track"
    /** Layer id prefixes that can be tapped to open a place. */
    val TAPPABLE = listOf("landmarks-", "gazetteer-", "user-places-")

    private const val FONT = "Noto Sans Regular"
    private const val FONT_BOLD = "Noto Sans Medium"

    private fun s(v: String) = JsonPrimitive(v)
    private fun arr(vararg e: Any): JsonArray = buildJsonArray {
        e.forEach { add(when (it) { is JsonElement -> it; is String -> JsonPrimitive(it); is Number -> JsonPrimitive(it); is Boolean -> JsonPrimitive(it); else -> error("$it") }) }
    }

    private fun name(lang: Language) = if (lang == Language.AR)
        arr("coalesce", arr("get", "name_ar"), arr("get", "name:ar"), arr("get", "name"), arr("get", "name_en"))
    else arr("coalesce", arr("get", "name_en"), arr("get", "name:en"), arr("get", "name:latin"), arr("get", "name"))

    /** [glyphs] is where the label fonts ship: an APK asset on Android, a bundle folder on iOS. */
    const val ANDROID_GLYPHS = "asset://glyphs/{fontstack}/{range}.pbf"

    fun build(packs: List<InstalledPack>, layers: MapLayers, lang: Language, category: PlaceCategory?, glyphs: String = ANDROID_GLYPHS): String {
        val ready = packs.filter { it.status == PackStatus.READY && it.localPath != null && it.info.kind.isMapLayer }
        fun sourcesOf(kind: PackKind) = ready.filter { it.info.kind == kind }
        val obj = buildJsonObject {
            put("version", 8)
            put("name", "Badiya Night")
            put("glyphs", glyphs)
            putJsonObject("sources") {
                ready.forEach { p ->
                    putJsonObject(srcId(p)) {
                        val raster = p.info.kind == PackKind.HILLSHADE || p.info.kind == PackKind.IMAGERY
                        put("type", if (raster) "raster" else "vector")
                        put("url", "pmtiles://file://${p.localPath}")
                        if (raster) put("tileSize", 256)
                        put("attribution", p.info.attribution)
                    }
                }
                listOf(ME, USER_PLACES, NAV, TRACK).forEach { id ->
                    putJsonObject(id) { put("type", "geojson"); putJsonObject("data") { put("type", "FeatureCollection"); putJsonArray("features") {} } }
                }
            }
            putJsonArray("layers") {
                add(layer("background", "background", null, paint = mapOf("background-color" to s("#1A2440"))))
                if (layers.imagery) sourcesOf(PackKind.IMAGERY).forEach { p ->
                    add(layer("imagery-${p.info.regionId}", "raster", srcId(p), paint = mapOf("raster-opacity" to JsonPrimitive(0.85), "raster-saturation" to JsonPrimitive(-0.3))))
                }
                if (layers.hillshade && !layers.imagery) sourcesOf(PackKind.HILLSHADE).forEach { p ->
                    add(layer("hillshade-${p.info.regionId}", "raster", srcId(p), paint = mapOf("raster-opacity" to JsonPrimitive(0.22))))
                }
                sourcesOf(PackKind.BASE).forEach { p -> addAll(baseLayers(srcId(p), p.info.regionId, lang, layers.imagery)) }
                if (layers.contours) sourcesOf(PackKind.CONTOURS).forEach { p ->
                    val src = srcId(p)
                    add(layer("contours-${p.info.regionId}", "line", src, "contours",
                        paint = mapOf("line-color" to s("#2A3556"), "line-width" to JsonPrimitive(0.8)), minzoom = 11))
                    add(layer("contours-label-${p.info.regionId}", "symbol", src, "contours", minzoom = 13,
                        filter = arr("==", arr("%", arr("to-number", arr("get", "ele")), 100), 0),
                        layout = mapOf("symbol-placement" to s("line"), "text-field" to arr("to-string", arr("get", "ele")),
                            "text-font" to arr(FONT), "text-size" to JsonPrimitive(10)),
                        paint = mapOf("text-color" to s("#5A6788"), "text-halo-color" to s("#1A2440"), "text-halo-width" to JsonPrimitive(1))))
                }
                sourcesOf(PackKind.GAZETTEER).forEach { p -> addAll(placeLayers("gazetteer", srcId(p), "gazetteer", p.info.regionId, lang, category, approximate = true)) }
                sourcesOf(PackKind.LANDMARKS).forEach { p -> addAll(placeLayers("landmarks", srcId(p), "landmarks", p.info.regionId, lang, category, approximate = false)) }
                // Live layers, drawn above the map data.
                add(layer("track-line", "line", TRACK, paint = mapOf("line-color" to s("#C4402A"), "line-width" to JsonPrimitive(4)),
                    layout = mapOf("line-cap" to s("round"), "line-join" to s("round"))))
                add(layer("nav-line", "line", NAV, paint = mapOf("line-color" to s("#4CC2B0"), "line-width" to JsonPrimitive(3),
                    "line-dasharray" to arr(0.3, 2.5)), layout = mapOf("line-cap" to s("round")), filter = arr("==", arr("geometry-type"), "LineString")))
                add(layer("nav-target", "circle", NAV, filter = arr("==", arr("geometry-type"), "Point"),
                    paint = mapOf("circle-radius" to JsonPrimitive(9), "circle-color" to s("#4CC2B0"), "circle-stroke-color" to s("#121B33"), "circle-stroke-width" to JsonPrimitive(3))))
                add(layer("user-places-dot", "circle", USER_PLACES, paint = mapOf("circle-radius" to JsonPrimitive(6),
                    "circle-color" to s("#F0A08F"), "circle-stroke-color" to s("#121B33"), "circle-stroke-width" to JsonPrimitive(2))))
                add(layer("user-places-label", "symbol", USER_PLACES, layout = mapOf("text-field" to arr("get", "name"),
                    "text-font" to arr(FONT_BOLD), "text-size" to JsonPrimitive(12), "text-offset" to arr(0, 1.2), "text-anchor" to s("top")),
                    paint = mapOf("text-color" to s("#F0A08F"), "text-halo-color" to s("#121B33"), "text-halo-width" to JsonPrimitive(1.2))))
                add(layer("me-accuracy", "circle", ME, paint = mapOf(
                    // About 0.034 m per pixel at zoom 22 near 25°N.
                    "circle-radius" to arr("interpolate", arr("exponential", 2), arr("zoom"), 0, 0, 22, arr("/", arr("get", "acc"), 0.0338)),
                    "circle-color" to s("#4CC2B0"), "circle-opacity" to JsonPrimitive(0.12))))
                add(layer("me-dot", "circle", ME, paint = mapOf("circle-radius" to JsonPrimitive(8), "circle-color" to s("#EEF0F5"),
                    "circle-stroke-color" to s("#4CC2B0"), "circle-stroke-width" to JsonPrimitive(4))))
            }
        }
        return obj.toString()
    }

    private fun srcId(p: InstalledPack) = "pack-${p.info.id.replace('/', '-')}"

    private fun layer(
        id: String, type: String, source: String?, sourceLayer: String? = null,
        paint: Map<String, JsonElement> = emptyMap(), layout: Map<String, JsonElement> = emptyMap(),
        filter: JsonElement? = null, minzoom: Int? = null,
    ): JsonObject = buildJsonObject {
        put("id", id); put("type", type)
        source?.let { put("source", it) }
        sourceLayer?.let { put("source-layer", it) }
        minzoom?.let { put("minzoom", it) }
        filter?.let { put("filter", it) }
        if (paint.isNotEmpty()) put("paint", JsonObject(paint))
        if (layout.isNotEmpty()) put("layout", JsonObject(layout))
    }

    /** OpenMapTiles schema, as written by Planetiler. */
    private fun baseLayers(src: String, region: String, lang: Language, overImagery: Boolean): List<JsonObject> = buildList {
        fun id(x: String) = "$x-$region"
        if (!overImagery) {
            add(layer(id("sand"), "fill", src, "landcover", filter = arr("in", arr("get", "class"), arr("literal", arr("sand", "rock", "bare_rock"))),
                paint = mapOf("fill-color" to s("#1E2846"))))
            add(layer(id("green"), "fill", src, "landcover", filter = arr("in", arr("get", "class"), arr("literal", arr("grass", "wood", "farmland", "wetland"))),
                paint = mapOf("fill-color" to s("#1F3A3A"), "fill-opacity" to JsonPrimitive(0.9))))
            add(layer(id("landuse"), "fill", src, "landuse", filter = arr("in", arr("get", "class"), arr("literal", arr("residential", "commercial", "industrial"))),
                paint = mapOf("fill-color" to s("#222C4A"))))
        }
        add(layer(id("water"), "fill", src, "water", paint = mapOf("fill-color" to s("#1D3556"))))
        add(layer(id("waterway"), "line", src, "waterway", paint = mapOf("line-color" to s("#24486A"),
            "line-width" to arr("interpolate", arr("linear"), arr("zoom"), 8, 1, 14, 5))))
        add(layer(id("road-minor"), "line", src, "transportation",
            filter = arr("in", arr("get", "class"), arr("literal", arr("minor", "service", "tertiary"))),
            paint = mapOf("line-color" to s("#4A5678"), "line-width" to arr("interpolate", arr("linear"), arr("zoom"), 10, 0.6, 15, 3))))
        add(layer(id("track"), "line", src, "transportation", filter = arr("in", arr("get", "class"), arr("literal", arr("track", "path"))),
            paint = mapOf("line-color" to s("#A8916A"), "line-width" to arr("interpolate", arr("linear"), arr("zoom"), 10, 1, 15, 2.5),
                "line-dasharray" to arr(3.5, 2.5))))
        add(layer(id("road-major"), "line", src, "transportation",
            filter = arr("in", arr("get", "class"), arr("literal", arr("motorway", "trunk", "primary", "secondary"))),
            paint = mapOf("line-color" to s("#6E7A97"), "line-width" to arr("interpolate", arr("linear"), arr("zoom"), 6, 1, 14, 5))))
        add(layer(id("road-name"), "symbol", src, "transportation_name", minzoom = 11, layout = mapOf("symbol-placement" to s("line"),
            "text-field" to name(lang), "text-font" to arr(FONT), "text-size" to JsonPrimitive(11)),
            paint = mapOf("text-color" to s("#9AA3BA"), "text-halo-color" to s("#1A2440"), "text-halo-width" to JsonPrimitive(1.2))))
        add(layer(id("water-name"), "symbol", src, "waterway", minzoom = 11, layout = mapOf("symbol-placement" to s("line"),
            "text-field" to name(lang), "text-font" to arr(FONT), "text-size" to JsonPrimitive(12)),
            paint = mapOf("text-color" to s("#7FA6C2"), "text-halo-color" to s("#1A2440"), "text-halo-width" to JsonPrimitive(1.2))))
        add(layer(id("peak"), "symbol", src, "mountain_peak", minzoom = 10, layout = mapOf("text-field" to name(lang),
            "text-font" to arr(FONT), "text-size" to JsonPrimitive(11), "text-offset" to arr(0, 0.6), "text-anchor" to s("top")),
            paint = mapOf("text-color" to s("#C9B48E"), "text-halo-color" to s("#1A2440"), "text-halo-width" to JsonPrimitive(1.2))))
        add(layer(id("place"), "symbol", src, "place", layout = mapOf("text-field" to name(lang), "text-font" to arr(FONT_BOLD),
            "text-size" to arr("match", arr("get", "class"), "city", 16, "town", 14, 12)),
            paint = mapOf("text-color" to s("#EEF0F5"), "text-halo-color" to s("#1A2440"), "text-halo-width" to JsonPrimitive(1.4))))
    }

    private val CATEGORY_KINDS = mapOf(
        PlaceCategory.RAWDAS to listOf("rawda", "meadow"),
        PlaceCategory.WATER to listOf("well", "spring", "water", "oasis"),
        PlaceCategory.WADIS to listOf("wadi", "shaib", "valley"),
        PlaceCategory.CAMPS to listOf("camp"),
        PlaceCategory.MOUNTAINS to listOf("mountain", "peak", "hill", "dune", "ridge", "plateau"),
    )

    private fun placeLayers(prefix: String, src: String, sourceLayer: String, region: String, lang: Language, category: PlaceCategory?, approximate: Boolean): List<JsonObject> {
        val kindColor = arr("match", arr("get", "kind"),
            arr("well", "spring", "water", "oasis"), "#7FA6C2",
            arr("wadi", "shaib", "valley"), "#7FA6C2",
            arr("mountain", "peak", "hill", "ridge", "plateau", "dune"), "#C9B48E",
            arr("camp"), "#F0A08F",
            arr("historic"), "#D9C29A",
            "#C9CEDC")
        // Rawdas are mostly named, not tagged; match them by name too.
        val isRawda = arr("any", arr("==", arr("get", "kind"), "rawda"),
            arr("==", arr("slice", arr("coalesce", arr("get", "name_ar"), arr("get", "name"), ""), 0, 4), "روضة"))
        val filter: JsonElement? = when (category) {
            null -> null
            PlaceCategory.RAWDAS -> isRawda
            PlaceCategory.OTHER -> null
            else -> arr("in", arr("get", "kind"), arr("literal", JsonArray(CATEGORY_KINDS.getValue(category).map(::s))))
        }
        return listOf(
            layer("$prefix-dot-$region", "circle", src, sourceLayer, filter = filter, minzoom = if (approximate) 10 else 8, paint = mapOf(
                "circle-radius" to JsonPrimitive(if (approximate) 3.5 else 5),
                "circle-color" to kindColor, "circle-stroke-color" to s("#121B33"), "circle-stroke-width" to JsonPrimitive(1.5),
                "circle-opacity" to JsonPrimitive(if (approximate) 0.7 else 1.0))),
            layer("$prefix-label-$region", "symbol", src, sourceLayer, filter = filter, minzoom = if (approximate) 11 else 9, layout = mapOf(
                "text-field" to name(lang), "text-font" to arr(FONT_BOLD), "text-size" to JsonPrimitive(if (approximate) 11 else 12),
                "text-offset" to arr(0, 0.9), "text-anchor" to s("top"), "text-max-width" to JsonPrimitive(8)),
                paint = mapOf("text-color" to (if (approximate) s("#9AA3BA") else s("#EEF0F5")), "text-halo-color" to s("#121B33"),
                    "text-halo-width" to JsonPrimitive(1.4))),
        )
    }
}
