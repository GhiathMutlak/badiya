package com.perfecta.badiya.domain

import com.perfecta.badiya.domain.geo.Geo
import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.ports.Fix
import com.perfecta.badiya.domain.tracks.Gpx
import com.perfecta.badiya.domain.tracks.GpxWaypoint
import com.perfecta.badiya.domain.tracks.RecordTrack
import com.perfecta.badiya.domain.tracks.StopDetector
import com.perfecta.badiya.domain.tracks.Trackback
import com.perfecta.badiya.domain.tracks.TrackPoint
import com.perfecta.badiya.domain.tracks.TrackState
import kotlinx.coroutines.test.runTest
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class TracksTest {
    private val start = GeoPoint(24.9, 46.9)
    private val t0 = Instant.fromEpochSeconds(1_800_000_000)

    private fun fix(p: GeoPoint, sec: Long, speed: Double = 10.0, acc: Double = 5.0) =
        Fix(p, t0 + sec.seconds, acc, 600.0, speed, null)

    private class FixedClock(var now: Instant) : Clock { override fun now() = now }

    @Test fun recordsPersistsAndKeepsSequenceAcrossPause() = runTest {
        val repo = FakeTrackRepository()
        var n = 0
        val rec = RecordTrack(repo, FixedClock(t0), { "t${n++}" })
        val id = rec.start("رحلة")
        var p = start
        for (i in 1..20) { p = Geo.destination(p, 90.0, 50.0); rec.onFix(fix(p, i * 5L)) }
        rec.pause(); rec.resume()
        for (i in 21..30) { p = Geo.destination(p, 90.0, 50.0); rec.onFix(fix(p, i * 5L)) }
        rec.stop()
        val track = repo.tracks.getValue(id)
        val points = repo.points(id)
        assertEquals(30, points.size)
        assertEquals((0L until 30L).toList(), points.map { it.seq })
        assertEquals(TrackState.FINISHED, repo.tracks.getValue(id).state)
        assertTrue(abs(track.stats.distanceM - 1400.0) < 5, "distance ${track.stats.distanceM}")
    }

    @Test fun filterDropsInaccurateFixes() = runTest {
        val repo = FakeTrackRepository()
        val rec = RecordTrack(repo, FixedClock(t0), { "x" })
        rec.start("a")
        rec.onFix(fix(start, 1, acc = 200.0))
        assertEquals(0, repo.points("x").size)
    }

    @Test fun stopDetector() {
        val d = StopDetector()
        var stop = null as Any?
        for (i in 0..40) {
            val p = TrackPoint(i.toLong(), Geo.destination(start, (i * 37 % 360).toDouble(), 5.0), t0 + (i * 10).seconds, null, 0.0, 5.0)
            d.onPoint(p)?.let { stop = it }
        }
        val leave = TrackPoint(41, Geo.destination(start, 0.0, 500.0), t0 + 420.seconds, null, 5.0, 5.0)
        d.onPoint(leave)?.let { stop = it }
        assertTrue(stop != null)
    }

    @Test fun trackbackLeadsHome() {
        val pts = (0..20).map { TrackPoint(it.toLong(), Geo.destination(start, 0.0, it * 100.0), t0 + it.seconds, null, null, 5.0) }
        val tb = Trackback(pts.map { it.point })
        val end = pts.last().point
        val s = tb.status(end)
        assertTrue(abs(s.remainingM - 2000) < 5, "remaining ${s.remainingM}")
        assertTrue(abs(Geo.signed(s.bearingToNextDeg - 180.0)) < 2)
        val off = Geo.destination(pts[10].point, 90.0, 300.0)
        assertTrue(tb.status(off).isOffTrack)
    }

    @Test fun gpxRoundTrip() {
        val pts = (0..4).map { TrackPoint(it.toLong(), Geo.destination(start, 45.0, it * 100.0), t0 + it.seconds, 610.0 + it, null, 5.0) }
        val xml = Gpx.write("رحلة & ليل", pts, listOf(GpxWaypoint(start, "بئر", null, null)))
        val back = Gpx.read(xml)
        assertEquals("رحلة & ليل", back.tracks.single().name)
        assertEquals(5, back.tracks.single().points.size)
        assertEquals("بئر", back.waypoints.single().name)
        assertTrue(abs(back.tracks.single().points[3].point.lat - pts[3].point.lat) < 1e-6)
    }
}
