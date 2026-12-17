package com.perfecta.badiya.sdk

import com.perfecta.badiya.domain.navigation.Language
import com.perfecta.badiya.domain.packs.InstalledPack
import com.perfecta.badiya.domain.packs.MapRegions
import com.perfecta.badiya.domain.packs.PackInfo
import com.perfecta.badiya.domain.packs.PackKind
import com.perfecta.badiya.domain.packs.RegionInfo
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

/** [onlinePreview]: stream regions that are not downloaded while the phone is online. */
data class MapLayers(val hillshade: Boolean = true, val contours: Boolean = true, val imagery: Boolean = false, val onlinePreview: Boolean = true)

/**
 * Builds the dark "ليل البادية" MapLibre style from the packs on the device.
 * Every source is a local PMTiles file; glyphs ship in the APK, so the map
 * needs no network at all (MAP-01, NFR-01).
 *
 * Layers, bottom to top:
 * - the bundled overview map (zoom 0 to [MapRegions.OVERVIEW_MAX_ZOOM]), with the
 *   regions on the device tinted, so the map is never empty;
 * - each region's packs from that zoom up: on the device, or streamed from the
 *   catalog for an online preview of a region that is not downloaded;
 * - live layers (track, navigation line, saved places, me).
 */
object MapStyle {
    const val ME = "me"
    const val REGIONS = "regions"
    const val OVERVIEW = "overview"
    const val USER_PLACES = "user-places"
    const val NAV = "nav"
    const val TRACK = "track"
    /** Layer id prefixes that can be tapped to open a place. */
    val TAPPABLE = listOf("landmarks-", "gazetteer-", "user-places-", "park-label-")

    private const val FONT = "Noto Sans Regular"
    private const val FONT_BOLD = "Noto Sans Medium"

    private fun s(v: String) = JsonPrimitive(v)
    private fun arr(vararg e: Any): JsonArray = buildJsonArray {
        e.forEach { add(when (it) { is JsonElement -> it; is String -> JsonPrimitive(it); is Number -> JsonPrimitive(it); is Boolean -> JsonPrimitive(it); else -> error("$it") }) }
    }

    /**
     * In Arabic only Arabic-script names are drawn (name:nonlatin is the local name when it is not in
     * Latin letters); a feature with only a Latin name gets no label rather than a transliteration.
     */
    private fun name(lang: Language) = if (lang == Language.AR)
        arr("coalesce", arr("get", "name_ar"), arr("get", "name:ar"), arr("get", "name:nonlatin"), "")
    else arr("coalesce", arr("get", "name_en"), arr("get", "name:en"), arr("get", "name:latin"), arr("get", "name"))

    /** [glyphs] is where the label fonts ship: an APK asset on Android, a bundle folder on iOS. */
    const val ANDROID_GLYPHS = "asset://glyphs/{fontstack}/{range}.pbf"

    /**
     * [overview] is the local path of the bundled overview map, if the app has one.
     * [preview] are catalog packs to stream for regions not on the device (online only).
     */
    fun build(
        packs: List<InstalledPack>, layers: MapLayers, lang: Language, category: PlaceCategory?, glyphs: String = ANDROID_GLYPHS,
        overview: String? = null, preview: List<PackInfo> = emptyList(),
    ): String {
        val streamed = preview.filter { it.kind.isMapLayer }.map { InstalledPack(it, PackStatus.READY, 0, it.url, "preview") }
        val ready = packs.filter { it.status == PackStatus.READY && it.localPath != null && it.info.kind.isMapLayer } + streamed
        fun sourcesOf(kind: PackKind) = ready.filter { it.info.kind == kind }
        // With an overview map below, region base maps start where it stops.
        val baseMin = if (overview != null) MapRegions.OVERVIEW_MAX_ZOOM.toInt() else null
        val obj = buildJsonObject {
            put("version", 8)
            put("name", "Badiya Night")
            put("glyphs", glyphs)
            putJsonObject("sources") {
                ready.forEach { p ->
                    putJsonObject(srcId(p)) {
                        val raster = p.info.kind == PackKind.HILLSHADE || p.info.kind == PackKind.IMAGERY
                        put("type", if (raster) "raster" else "vector")
                        put("url", urlOf(p.localPath!!))
                        if (raster) put("tileSize", 256)
                        put("attribution", p.info.attribution)
                    }
                }
                if (overview != null) putJsonObject(OVERVIEW) {
                    put("type", "vector"); put("url", urlOf(overview)); put("attribution", "© OpenStreetMap contributors")
                }
                listOf(ME, USER_PLACES, NAV, TRACK, REGIONS).forEach { id ->
                    putJsonObject(id) { put("type", "geojson"); putJsonObject("data") { put("type", "FeatureCollection"); putJsonArray("features") {} } }
                }
            }
            putJsonArray("layers") {
                add(layer("background", "background", null, paint = mapOf("background-color" to s("#1A2440"))))
                if (overview != null) {
                    val top = MapRegions.OVERVIEW_MAX_ZOOM.toInt()
                    addAll(baseLayers(OVERVIEW, "overview", lang, overImagery = false, maxzoom = top))
                    // Regions already on the device, tinted on the overview.
                    add(layer("regions-fill", "fill", REGIONS, maxzoom = top,
                        paint = mapOf("fill-color" to s("#4CC2B0"), "fill-opacity" to JsonPrimitive(0.10))))
                    add(layer("regions-line", "line", REGIONS, maxzoom = top,
                        paint = mapOf("line-color" to s("#4CC2B0"), "line-opacity" to JsonPrimitive(0.5), "line-width" to JsonPrimitive(1))))
                }
                if (layers.imagery) sourcesOf(PackKind.IMAGERY).forEach { p ->
                    add(layer("imagery-${p.info.regionId}", "raster", srcId(p), paint = mapOf("raster-opacity" to JsonPrimitive(0.85), "raster-saturation" to JsonPrimitive(-0.3))))
                }
                if (layers.hillshade && !layers.imagery) sourcesOf(PackKind.HILLSHADE).forEach { p ->
                    add(layer("hillshade-${p.info.regionId}", "raster", srcId(p), paint = mapOf("raster-opacity" to JsonPrimitive(0.22))))
                }
                sourcesOf(PackKind.BASE).forEach { p -> addAll(baseLayers(srcId(p), p.info.regionId, lang, layers.imagery, minzoom = baseMin)) }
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

    /** A local file, or a remote URL for an online preview (MapLibre reads it with range requests). */
    private fun urlOf(path: String) = if (path.startsWith("https://") || path.startsWith("http://")) "pmtiles://$path" else "pmtiles://file://$path"

    /** GeoJSON for the [REGIONS] source: the outlines (or boxes) of the regions on the device. */
    fun regionsGeoJson(regions: List<RegionInfo>): String = buildJsonObject {
        put("type", "FeatureCollection")
        putJsonArray("features") {
            regions.forEach { r ->
                add(buildJsonObject {
                    put("type", "Feature")
                    putJsonObject("properties") { put("id", r.id) }
                    putJsonObject("geometry") {
                        put("type", "MultiPolygon")
                        val polys = r.polygon ?: listOf(listOf(listOf(
                            com.perfecta.badiya.domain.geo.GeoPoint(r.bbox[1], r.bbox[0]), com.perfecta.badiya.domain.geo.GeoPoint(r.bbox[1], r.bbox[2]),
                            com.perfecta.badiya.domain.geo.GeoPoint(r.bbox[3], r.bbox[2]), com.perfecta.badiya.domain.geo.GeoPoint(r.bbox[3], r.bbox[0]),
                            com.perfecta.badiya.domain.geo.GeoPoint(r.bbox[1], r.bbox[0]))))
                        putJsonArray("coordinates") {
                            polys.forEach { rings -> add(buildJsonArray { rings.forEach { ring -> add(buildJsonArray { ring.forEach { pt -> add(arr(pt.lon, pt.lat)) } }) } }) }
                        }
                    }
                })
            }
        }
    }.toString()

    private fun layer(
        id: String, type: String, source: String?, sourceLayer: String? = null,
        paint: Map<String, JsonElement> = emptyMap(), layout: Map<String, JsonElement> = emptyMap(),
        filter: JsonElement? = null, minzoom: Int? = null, maxzoom: Int? = null,
    ): JsonObject = buildJsonObject {
        put("id", id); put("type", type)
        source?.let { put("source", it) }
        sourceLayer?.let { put("source-layer", it) }
        minzoom?.let { put("minzoom", it) }
        maxzoom?.let { put("maxzoom", it) }
        filter?.let { put("filter", it) }
        if (paint.isNotEmpty()) put("paint", JsonObject(paint))
        if (layout.isNotEmpty()) put("layout", JsonObject(layout))
    }

    /** OpenMapTiles schema, as written by Planetiler. */
    private fun baseLayers(src: String, region: String, lang: Language, overImagery: Boolean, minzoom: Int? = null, maxzoom: Int? = null): List<JsonObject> =
        baseLayerList(src, region, lang, overImagery).map { l ->
            if (minzoom == null && maxzoom == null) l else JsonObject(l.toMutableMap().apply {
                val own = (get("minzoom") as? JsonPrimitive)?.content?.toIntOrNull()
                if (minzoom != null) put("minzoom", JsonPrimitive(maxOf(minzoom, own ?: 0)))
                if (maxzoom != null) put("maxzoom", JsonPrimitive(maxzoom))
            })
        }.filter { l ->
            // Drop layers that could never show, e.g. road names (zoom 11+) on the overview.
            val lo = (l["minzoom"] as? JsonPrimitive)?.content?.toIntOrNull() ?: 0
            val hi = (l["maxzoom"] as? JsonPrimitive)?.content?.toIntOrNull() ?: 24
            lo < hi
        }

    private fun baseLayerList(src: String, region: String, lang: Language, overImagery: Boolean): List<JsonObject> = buildList {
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
        // Nature reserves and protected areas: a dashed edge and a tappable name.
        add(layer(id("park-line"), "line", src, "park", minzoom = 6, filter = arr("==", arr("geometry-type"), "Polygon"),
            paint = mapOf("line-color" to s("#3A476A"), "line-width" to JsonPrimitive(1), "line-dasharray" to arr(2, 2))))
        add(layer(id("boundary-province"), "line", src, "boundary",
            filter = arr("all", arr("==", arr("get", "admin_level"), 4), arr("!=", arr("get", "maritime"), 1)),
            paint = mapOf("line-color" to s("#4A5678"), "line-width" to JsonPrimitive(0.8), "line-dasharray" to arr(3, 2))))
        add(layer(id("boundary-country"), "line", src, "boundary",
            filter = arr("all", arr("==", arr("get", "admin_level"), 2), arr("!=", arr("get", "maritime"), 1)),
            paint = mapOf("line-color" to s("#6E7A97"), "line-width" to arr("interpolate", arr("linear"), arr("zoom"), 3, 0.8, 10, 1.6))))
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
        add(layer(id("park-label"), "symbol", src, "park", minzoom = 7, filter = arr("==", arr("geometry-type"), "Point"),
            layout = mapOf("text-field" to name(lang), "text-font" to arr(FONT), "text-size" to JsonPrimitive(11), "text-max-width" to JsonPrimitive(8)),
            paint = mapOf("text-color" to s("#9AA3BA"), "text-halo-color" to s("#1A2440"), "text-halo-width" to JsonPrimitive(1.2))))
        add(layer(id("place"), "symbol", src, "place", layout = mapOf("text-field" to name(lang), "text-font" to arr(FONT_BOLD),
            "text-size" to arr("match", arr("get", "class"), "country", 15, "state", 12, "city", 16, "town", 14, 12)),
            paint = mapOf("text-color" to arr("match", arr("get", "class"), arr("country", "state"), "#C9CEDC", "#EEF0F5"),
                "text-halo-color" to s("#1A2440"), "text-halo-width" to JsonPrimitive(1.4))))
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
        val byCategory: JsonElement? = when (category) {
            null -> null
            PlaceCategory.RAWDAS -> isRawda
            PlaceCategory.OTHER -> null
            else -> arr("in", arr("get", "kind"), arr("literal", JsonArray(CATEGORY_KINDS.getValue(category).map(::s))))
        }
        // Older packs kept wadis and sand areas as lines and polygons, which a circle layer draws
        // at every vertex: only points are drawn, one per place.
        val isPoint = arr("==", arr("geometry-type"), "Point")
        // On the Arabic map, names that exist only in Latin letters are left out: a transliteration
        // is no help to the reader, and the place stays searchable. Unnamed landmarks (a well) keep their dot.
        val arabicName = if (lang == Language.AR) arr("has", "name_ar") else null
        fun all(vararg f: JsonElement?): JsonElement = listOfNotNull(*f).let { if (it.size == 1) it[0] else arr("all", *it.toTypedArray()) }
        val dotFilter = all(isPoint, byCategory, if (approximate) arabicName else null)
        val labelFilter = all(isPoint, byCategory, arabicName)
        return listOf(
            layer("$prefix-dot-$region", "circle", src, sourceLayer, filter = dotFilter, minzoom = if (approximate) 10 else 8, paint = mapOf(
                "circle-radius" to JsonPrimitive(if (approximate) 3.5 else 5),
                "circle-color" to kindColor, "circle-stroke-color" to s("#121B33"), "circle-stroke-width" to JsonPrimitive(1.5),
                "circle-opacity" to JsonPrimitive(if (approximate) 0.7 else 1.0))),
            layer("$prefix-label-$region", "symbol", src, sourceLayer, filter = labelFilter, minzoom = if (approximate) 11 else 9, layout = mapOf(
                "text-field" to name(lang), "text-font" to arr(FONT_BOLD), "text-size" to JsonPrimitive(if (approximate) 11 else 12),
                "text-offset" to arr(0, 0.9), "text-anchor" to s("top"), "text-max-width" to JsonPrimitive(8)),
                paint = mapOf("text-color" to (if (approximate) s("#9AA3BA") else s("#EEF0F5")), "text-halo-color" to s("#121B33"),
                    "text-halo-width" to JsonPrimitive(1.4))),
        )
    }
}
