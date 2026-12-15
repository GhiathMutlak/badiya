package com.perfecta.badiya.android

import com.perfecta.badiya.android.ui.map.MapLayers
import com.perfecta.badiya.android.ui.map.MapStyle
import com.perfecta.badiya.domain.navigation.Language
import com.perfecta.badiya.domain.packs.InstalledPack
import com.perfecta.badiya.domain.packs.PackInfo
import com.perfecta.badiya.domain.packs.PackKind
import com.perfecta.badiya.domain.packs.PackStatus
import com.perfecta.badiya.domain.places.PlaceCategory
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapStyleTest {
    private fun pack(kind: PackKind, status: PackStatus = PackStatus.READY) = InstalledPack(
        PackInfo("riyadh-east/${kind.raw}", "riyadh-east", kind, false, "ODbL-1.0", "© OpenStreetMap contributors", "https://x", 1, "00"),
        status, 1, "/data/packs/2026.12/riyadh-east/${kind.raw}.pmtiles", "2026.12")

    @Test fun buildsAnOfflineStyleWithUniqueLayers() {
        val packs = PackKind.entries.filter { it != PackKind.UNKNOWN }.map { pack(it) } + pack(PackKind.BASE, PackStatus.DOWNLOADING).let {
            it.copy(info = it.info.copy(id = "other/base", regionId = "other"))
        }
        for (cat in listOf(null) + PlaceCategory.entries) {
            val json = Json.parseToJsonElement(MapStyle.build(packs, MapLayers(imagery = true), Language.AR, cat)).jsonObject
            val ids = json["layers"]!!.jsonArray.map { it.jsonObject["id"]!!.jsonPrimitive.content }
            assertEquals(ids.size, ids.toSet().size)
            val sources = json["sources"]!!.jsonObject
            // Index packs and unfinished downloads never become map sources.
            assertTrue(sources.keys.none { it.contains("index") || it.contains("other") })
            assertTrue(sources["pack-riyadh-east-base"]!!.jsonObject["url"]!!.jsonPrimitive.content.startsWith("pmtiles://file:///data/"))
            assertTrue(json["glyphs"]!!.jsonPrimitive.content.startsWith("asset://"))
        }
    }
}
