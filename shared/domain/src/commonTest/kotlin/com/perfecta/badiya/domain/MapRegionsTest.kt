package com.perfecta.badiya.domain

import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.packs.InstalledPack
import com.perfecta.badiya.domain.packs.MapRegions
import com.perfecta.badiya.domain.packs.PackInfo
import com.perfecta.badiya.domain.packs.PackKind
import com.perfecta.badiya.domain.packs.PackStatus
import com.perfecta.badiya.domain.packs.RegionInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MapRegionsTest {
    private fun pack(region: String, kind: PackKind, bytes: Long = 100, pro: Boolean = false) =
        PackInfo("$region/${kind.raw}", region, kind, pro, "ODbL-1.0", "OSM", "https://h/$region--${kind.raw}.pmtiles", bytes, "a".repeat(64))

    private fun packs(id: String) = listOf(pack(id, PackKind.BASE, 300), pack(id, PackKind.GAZETTEER, 50),
        pack(id, PackKind.HILLSHADE, 200), pack(id, PackKind.IMAGERY, 999, pro = true))

    // Central Saudi Arabia as a pentagon cut off in the north-west of its box, and Bahrain as a box.
    private val central = RegionInfo("sa-c", "وسط السعودية", "Central", listOf(41.0, 18.0, 51.0, 29.0), packs("sa-c"),
        country = "sa", countryNameAr = "السعودية", countryNameEn = "Saudi Arabia", areasAr = "الرياض، القصيم",
        polygon = listOf(listOf(listOf(GeoPoint(18.0, 41.0), GeoPoint(18.0, 51.0), GeoPoint(29.0, 51.0), GeoPoint(29.0, 45.0),
            GeoPoint(22.0, 41.0), GeoPoint(18.0, 41.0)))))
    private val east = RegionInfo("sa-e", "شرق السعودية", "East", listOf(44.0, 17.0, 55.7, 28.6), packs("sa-e"),
        country = "sa", countryNameAr = "السعودية", countryNameEn = "Saudi Arabia")
    private val bahrain = RegionInfo("bh", "البحرين", "Bahrain", listOf(50.3, 25.5, 50.9, 26.4), packs("bh"))
    private val regions = listOf(central, east, bahrain)
    private val riyadh = GeoPoint(24.71, 46.68)

    private fun ready(p: PackInfo) = InstalledPack(p, PackStatus.READY, p.bytes, "/x/${p.id}", "2026.12")

    @Test fun outlineDecidesNotTheBox() {
        assertEquals("sa-c", MapRegions.at(regions, riyadh)?.id)
        // Inside central's box but outside its outline, and in no other region.
        assertNull(MapRegions.at(regions, GeoPoint(28.0, 41.5)))
        // Bahrain is inside the east box too; the smaller region wins.
        assertEquals("bh", MapRegions.at(regions, GeoPoint(26.22, 50.58))?.id)
        assertNull(MapRegions.at(regions, GeoPoint(10.0, 10.0)))
    }

    @Test fun offersTheRegionUnderTheCameraWhenItsMapIsMissing() {
        val offer = assertNotNull(MapRegions.offer(regions, emptyList(), riyadh, 10.0, proEnabled = false, online = true))
        assertEquals("sa-c", offer.region.id)
        assertEquals(550, offer.progress.totalBytes)          // Pro imagery left out while Pro is off
        assertTrue(offer.previewOnline)
        assertFalse(MapRegions.offer(regions, emptyList(), riyadh, 10.0, false, online = false)!!.previewOnline)
    }

    @Test fun noOfferWhenZoomedOutOrInstalledOrDismissed() {
        assertNull(MapRegions.offer(regions, emptyList(), riyadh, 6.0, false, true))
        assertNull(MapRegions.offer(regions, listOf(ready(central.packs[0])), riyadh, 10.0, false, true))
        assertNull(MapRegions.offer(regions, emptyList(), riyadh, 10.0, false, true, dismissed = setOf("sa-c")))
    }

    @Test fun aRunningDownloadKeepsShowingItsProgress() {
        val base = central.packs[0]
        val installing = listOf(InstalledPack(base, PackStatus.DOWNLOADING, 150, null, "2026.12"))
        val offer = assertNotNull(MapRegions.offer(regions, installing, riyadh, 10.0, false, true, dismissed = setOf("sa-c")))
        assertTrue(offer.progress.downloading)
        assertFalse(offer.previewOnline)
        assertEquals(150, offer.progress.doneBytes)
    }

    @Test fun previewSkipsInstalledRegionsAndTerrain() {
        val p = MapRegions.previewPacks(regions, listOf(ready(bahrain.packs[0])), proEnabled = false)
        assertEquals(setOf("sa-c/base", "sa-c/gazetteer", "sa-e/base", "sa-e/gazetteer"), p.map { it.id }.toSet())
        assertEquals(listOf("bh"), MapRegions.installedRegions(regions, listOf(ready(bahrain.packs[0])), false).map { it.id })
    }

    @Test fun groupsPartsUnderTheirCountryWithMineFirst() {
        val groups = MapRegions.byCountry(regions, GeoPoint(26.22, 50.58))
        assertEquals(listOf("bh", "sa"), groups.map { it.country })
        assertEquals(listOf("sa-c", "sa-e"), groups[1].regions.map { it.id })
        assertEquals("السعودية", groups[1].nameAr)
        assertTrue(central.isPartOfCountry)
        assertFalse(bahrain.isPartOfCountry)
    }

    @Test fun progressSeesUpdates() {
        val base = central.packs[0]
        val old = InstalledPack(base.copy(sha256 = "b".repeat(64)), PackStatus.READY, base.bytes, "/x", "2026.11")
        val all = central.packs.filter { !it.pro }.map { if (it.id == base.id) old else ready(it) }
        val p = MapRegions.progress(central, all.associateBy { it.info.id }, false)
        assertTrue(p.complete && p.hasMap && p.updateAvailable)
        assertEquals(1.0, p.fraction)
    }

    @Test fun sizesUseWesternDigits() {
        val f = com.perfecta.badiya.domain.navigation.Format
        assertEquals("245 ميغابايت", f.size(245_000_000).toString())
        assertEquals("1.2 GB", f.size(1_174_900_000, com.perfecta.badiya.domain.navigation.Language.EN).toString())
        assertEquals("2 غيغابايت", f.size(2_000_000_000).toString())
        assertEquals("9 كيلوبايت", f.size(8_200).toString())
        assertEquals("0 KB", f.size(0, com.perfecta.badiya.domain.navigation.Language.EN).toString())
    }
}
