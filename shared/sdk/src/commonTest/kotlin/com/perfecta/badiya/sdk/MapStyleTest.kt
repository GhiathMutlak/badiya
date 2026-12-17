package com.perfecta.badiya.sdk

import com.perfecta.badiya.domain.navigation.Language
import com.perfecta.badiya.domain.packs.InstalledPack
import com.perfecta.badiya.domain.packs.PackInfo
import com.perfecta.badiya.domain.packs.PackKind
import com.perfecta.badiya.domain.packs.PackStatus
import com.perfecta.badiya.domain.packs.RegionInfo
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MapStyleTest {
    private fun pack(kind: PackKind, status: PackStatus = PackStatus.READY) = InstalledPack(
        PackInfo("riyadh-east/${kind.raw}", "riyadh-east", kind, false, "ODbL-1.0", "© OpenStreetMap contributors", "https://x", 1, "00"),
        status, 1, "/data/packs/2026.12/riyadh-east/${kind.raw}.pmtiles", "2026.12")

    @Test fun overviewBelowRegionsAndOnlinePreview() {
        val remote = PackInfo("sa-c/base", "sa-c", PackKind.BASE, false, "ODbL-1.0", "OSM", "https://h/sa-c--base.pmtiles", 1, "00")
        val json = Json.parseToJsonElement(MapStyle.build(listOf(pack(PackKind.BASE)), MapLayers(), Language.AR, null,
            overview = "/data/overview.pmtiles", preview = listOf(remote))).jsonObject
        val sources = json["sources"]!!.jsonObject
        assertEquals("pmtiles://file:///data/overview.pmtiles", sources["overview"]!!.jsonObject["url"]!!.jsonPrimitive.content)
        assertEquals("pmtiles://https://h/sa-c--base.pmtiles", sources["pack-sa-c-base"]!!.jsonObject["url"]!!.jsonPrimitive.content)
        val layers = json["layers"]!!.jsonArray.map { it.jsonObject }
        fun z(id: String, key: String) = layers.first { it["id"]!!.jsonPrimitive.content == id }[key]?.jsonPrimitive?.content
        assertEquals("9", z("water-overview", "maxzoom"))        // the overview stops where regions start
        assertEquals("9", z("water-riyadh-east", "minzoom"))
        assertEquals("11", z("road-name-riyadh-east", "minzoom"))  // a layer's own higher minzoom is kept
        assertTrue(layers.none { it["id"]!!.jsonPrimitive.content == "road-name-overview" })
        val ids = layers.map { it["id"]!!.jsonPrimitive.content }
        assertTrue(ids.indexOf("regions-fill") < ids.indexOf("water-riyadh-east"))
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test fun regionOutlinesAsGeoJson() {
        val box = RegionInfo("bh", "البحرين", "Bahrain", listOf(50.3, 25.5, 50.9, 26.4), emptyList())
        val fc = Json.parseToJsonElement(MapStyle.regionsGeoJson(listOf(box))).jsonObject
        val ring = fc["features"]!!.jsonArray[0].jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray[0].jsonArray[0].jsonArray
        assertEquals(5, ring.size)
        assertEquals("50.3", ring[0].jsonArray[0].jsonPrimitive.content)   // [lon, lat]
    }

    @Test fun arabicMapShowsOnlyArabicGazetteerNames() {
        fun gazetteerFilter(lang: Language) = Json.parseToJsonElement(MapStyle.build(listOf(pack(PackKind.GAZETTEER)), MapLayers(), lang, null))
            .jsonObject["layers"]!!.jsonArray.map { it.jsonObject }.first { it["id"]!!.jsonPrimitive.content == "gazetteer-label-riyadh-east" }["filter"]
        assertEquals("""["all",["==",["geometry-type"],"Point"],["has","name_ar"]]""", gazetteerFilter(Language.AR).toString())
        assertEquals("""["==",["geometry-type"],"Point"]""", gazetteerFilter(Language.EN).toString())
    }
}
