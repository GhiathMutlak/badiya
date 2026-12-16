package com.perfecta.badiya.data

import com.perfecta.badiya.domain.packs.PackKind
import com.perfecta.badiya.domain.places.PlaceKind
import com.perfecta.badiya.domain.places.PlaceSource
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

class CatalogTest {
    private val sample = """
        {"schema": 1, "version": "2026.12", "generated_at": "2026-12-01T00:00:00+00:00",
         "regions": [{"id": "riyadh-east", "name_ar": "شرق الرياض", "name_en": "East of Riyadh",
           "bbox": [46.4, 24.6, 47.8, 25.9], "extra": 1,
           "packs": [
             {"id": "riyadh-east/base", "kind": "base", "pro": false, "license": "ODbL-1.0",
              "attribution": "© OpenStreetMap contributors", "url": "https://x/base.pmtiles", "bytes": 10, "sha256": "ABC"},
             {"id": "riyadh-east/imagery", "kind": "imagery", "pro": true, "license": "x", "attribution": "y",
              "url": "https://x/i.pmtiles", "bytes": 20, "sha256": "def"}]}]}
    """.trimIndent()

    @Test fun parsesPipelineCatalog() {
        val c = CatalogParser.parse(sample)
        assertEquals("2026.12", c.version)
        val r = c.regions.single()
        assertEquals("شرق الرياض", r.nameAr)
        assertEquals(PackKind.BASE, r.packs[0].kind)
        assertEquals("abc", r.packs[0].sha256)
        assertTrue(r.packs[1].pro)
    }

    @Test fun parsesCountriesOutlinesAndOverview() {
        val text = """
            {"schema": 1, "version": "2026.12", "generated_at": "2026-12-17T00:00:00+00:00",
             "overview": {"url": "https://x/overview--overview.pmtiles", "bytes": 7, "sha256": "ABC"},
             "regions": [{"id": "sa-c", "name_ar": "وسط السعودية", "name_en": "Central Saudi Arabia",
               "country": "sa", "country_name_ar": "السعودية", "country_name_en": "Saudi Arabia",
               "areas_ar": "الرياض، القصيم", "areas_en": "Riyadh, Al Qassim",
               "bbox": [41.0, 18.0, 51.0, 29.0],
               "polygon": [[[[41.0, 18.0], [51.0, 18.0], [51.0, 29.0], [45.0, 29.0], [41.0, 22.0], [41.0, 18.0]]]],
               "packs": []}]}
        """.trimIndent()
        val c = CatalogParser.parse(text)
        val r = c.regions.single()
        assertEquals("sa", r.country)
        assertEquals("السعودية", r.countryNameAr)
        assertEquals("الرياض، القصيم", r.areasAr)
        assertEquals(18.0, r.polygon!![0][0][0].lat)          // [lon, lat] read the right way round
        assertTrue(r.contains(com.perfecta.badiya.domain.geo.GeoPoint(24.71, 46.68)))
        assertFalse(r.contains(com.perfecta.badiya.domain.geo.GeoPoint(28.0, 41.5)))
        assertEquals("abc", c.overview!!.sha256)
        // An older catalog without these fields still parses: the region is its own country.
        val old = CatalogParser.parse(sample).regions.single()
        assertEquals("riyadh-east", old.country)
        assertEquals(null, old.polygon)
    }

    @Test fun verifiesSha256() {
        val fs = FakeFileSystem()
        val files = PackFiles(fs, "/packs".toPath())
        val p = files.pathFor("riyadh-east/base", "2026.12")
        fs.createDirectories(p.parent!!)
        fs.write(p) { writeUtf8("hello") }
        assertTrue(files.verify(p, "2CF24DBA5FB0A30E26E83B2AC5B9E29E1B161E5C1FA7425E73043362938B9824", 5))
        assertFalse(files.verify(p, "00", 5))
        assertEquals("/packs/2026.12/riyadh-east/base.pmtiles", p.toString())
    }

    @Test fun parsesPlaceIndex() {
        val gj = """{"type":"FeatureCollection","features":[
            {"type":"Feature","geometry":{"type":"Point","coordinates":[47.27,25.38]},
             "properties":{"kind":"locality","name":"روضة خريم","name_en":"Rawdat Khuraim","source":"osm","source_id":"n123"}},
            {"type":"Feature","geometry":{"type":"Point","coordinates":[46.9,24.9]},
             "properties":{"kind":"well","name":"Bir X","source":"geonames","source_id":"99","approximate":true}},
            {"type":"Feature","geometry":{"type":"Point","coordinates":[46.0,24.0]},"properties":{"kind":"well"}}]}"""
        val places = PlaceIndexParser.parse(gj, "riyadh-east/landmarks-index", Instant.fromEpochSeconds(0))
        assertEquals(2, places.size)
        assertEquals(PlaceKind.RAWDA, places[0].kind)
        assertEquals(25.38, places[0].point.lat)
        assertEquals(PlaceSource.GEONAMES, places[1].source)
        assertTrue(places[1].approximate)
        assertEquals("riyadh-east/landmarks-index:99", places[1].id)
    }
}
