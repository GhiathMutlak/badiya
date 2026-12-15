package com.perfecta.badiya.data

import com.perfecta.badiya.domain.car.ParkedCar
import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.places.Place
import com.perfecta.badiya.domain.places.PlaceKind
import com.perfecta.badiya.domain.places.PlaceSource
import com.perfecta.badiya.domain.ports.Fix
import com.perfecta.badiya.domain.tracks.RecordTrack
import com.perfecta.badiya.domain.tracks.TrackState
import com.perfecta.badiya.domain.geo.Geo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class RepositoryTest {
    private val t0 = Instant.fromEpochSeconds(1_800_000_000)
    private object Fixed : Clock { override fun now() = Instant.fromEpochSeconds(1_800_000_000) }

    @Test fun recordingSurvivesAProcessRestart() = runTest {
        val db = inMemoryDatabase()
        val repo = SqlTrackRepository(db, Dispatchers.Unconfined)
        val first = RecordTrack(repo, Fixed, { "trip" })
        first.start("رحلة")
        var p = GeoPoint(24.9, 46.9)
        repeat(5) { i -> p = Geo.destination(p, 0.0, 40.0); first.onFix(Fix(p, t0 + (i * 5 + 5).seconds, 5.0, null, 8.0, null)) }

        // A new process: the recorder is rebuilt from the database.
        val second = RecordTrack(repo, Fixed, { "other" })
        assertTrue(second.restore())
        repeat(3) { i -> p = Geo.destination(p, 0.0, 40.0); second.onFix(Fix(p, t0 + (40 + i * 5).seconds, 5.0, null, 8.0, null)) }
        second.stop()

        assertEquals((0L..7L).toList(), repo.points("trip").map { it.seq })
        assertEquals(TrackState.FINISHED, repo.observeTrack("trip").first()!!.state)
        repo.delete("trip")
        assertTrue(repo.points("trip").isEmpty())
    }

    @Test fun placesAndCar() = runTest {
        val db = inMemoryDatabase()
        val places = SqlPlaceRepository(db, Dispatchers.Unconfined)
        places.upsert(Place("a", "روضة نورة", kind = PlaceKind.RAWDA, point = GeoPoint(25.1, 46.8), source = PlaceSource.USER, createdAt = t0))
        places.setFavorite("a", true)
        val all = places.observeAll().first()
        assertTrue(all.single().favorite)
        places.replaceFromPack(PlaceSource.OSM, "r/landmarks-index", listOf(
            Place("r/landmarks-index:1", "x", kind = PlaceKind.WELL, point = GeoPoint(25.0, 46.0), source = PlaceSource.OSM,
                sourceId = "r/landmarks-index:1", createdAt = t0)))
        assertEquals(2, places.observeAll().first().size)
        places.replaceFromPack(PlaceSource.OSM, "r/landmarks-index", emptyList())
        assertEquals(1, places.observeAll().first().size)

        val car = SqlCarRepository(db, Dispatchers.Unconfined)
        car.save(ParkedCar(GeoPoint(24.0, 46.0), 6.0, t0))
        assertEquals(24.0, car.observe().first()!!.point.lat)
        car.clear()
        assertNull(car.observe().first())
    }

    @Test fun hijriUmmAlQura() {
        // 16 December 2026 = 7 Rajab 1448 (Umm al-Qura)
        val h = JavaHijriCalendar().toHijri(LocalDate(2026, 12, 16))
        assertEquals(1448, h.year); assertEquals(7, h.month)
        assertTrue(h.day in 6..8, "day ${h.day}")
    }
}
