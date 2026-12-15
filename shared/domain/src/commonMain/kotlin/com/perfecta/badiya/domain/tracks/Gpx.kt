package com.perfecta.badiya.domain.tracks

import com.perfecta.badiya.domain.geo.GeoPoint
import kotlin.time.Instant

data class GpxWaypoint(val point: GeoPoint, val name: String?, val elevation: Double?, val time: Instant?)
data class GpxTrack(val name: String?, val points: List<GpxWaypoint>)
data class GpxDocument(val tracks: List<GpxTrack>, val waypoints: List<GpxWaypoint>)

/** GPX 1.1 writer and a tolerant reader for files from Garmin, OsmAnd and other apps. */
object Gpx {
    fun write(name: String, points: List<TrackPoint>, waypoints: List<GpxWaypoint> = emptyList()): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
        append("""<gpx version="1.1" creator="Badiya" xmlns="http://www.topografix.com/GPX/1/1">""").append('\n')
        waypoints.forEach { w ->
            append("""  <wpt lat="${w.point.lat}" lon="${w.point.lon}">""")
            w.elevation?.let { append("<ele>$it</ele>") }
            w.time?.let { append("<time>$it</time>") }
            w.name?.let { append("<name>${escape(it)}</name>") }
            append("</wpt>\n")
        }
        append("  <trk><name>${escape(name)}</name><trkseg>\n")
        points.forEach { p ->
            append("""    <trkpt lat="${p.point.lat}" lon="${p.point.lon}">""")
            p.altitudeM?.let { append("<ele>$it</ele>") }
            append("<time>${p.time}</time>")
            append("</trkpt>\n")
        }
        append("  </trkseg></trk>\n</gpx>\n")
    }

    fun read(xml: String): GpxDocument {
        val waypoints = WPT.findAll(xml).map { parsePoint(it.groupValues[1], it.groupValues[2], it.groupValues[3]) }.toList()
        val tracks = TRK.findAll(xml).map { trk ->
            val body = trk.groupValues[1]
            val name = NAME.find(body.substringBefore("<trkseg"))?.groupValues?.get(1)?.let(::unescape)
            GpxTrack(name, TRKPT.findAll(body).map { parsePoint(it.groupValues[1], it.groupValues[2], it.groupValues[3]) }.toList())
        }.toList()
        val routes = RTE.findAll(xml).map { rte ->
            val body = rte.groupValues[1]
            GpxTrack(NAME.find(body)?.groupValues?.get(1)?.let(::unescape),
                RTEPT.findAll(body).map { parsePoint(it.groupValues[1], it.groupValues[2], it.groupValues[3]) }.toList())
        }.toList()
        return GpxDocument(tracks + routes, waypoints)
    }

    private fun parsePoint(attrs: String, attrs2: String, inner: String): GpxWaypoint {
        val all = "$attrs $attrs2"
        val lat = LAT.find(all)!!.groupValues[1].toDouble()
        val lon = LON.find(all)!!.groupValues[1].toDouble()
        return GpxWaypoint(
            GeoPoint(lat, lon),
            NAME.find(inner)?.groupValues?.get(1)?.let(::unescape),
            ELE.find(inner)?.groupValues?.get(1)?.trim()?.toDoubleOrNull(),
            TIME.find(inner)?.groupValues?.get(1)?.trim()?.let { runCatching { Instant.parse(it) }.getOrNull() },
        )
    }

    private fun escape(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    private fun unescape(s: String): String {
        val t = s.trim()
        if (t.startsWith("<![CDATA[")) return t.removePrefix("<![CDATA[").removeSuffix("]]>")
        return t.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&")
    }

    private val OPTS = setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    private fun point(tag: String) = Regex("""<$tag\b([^>]*?)(/?)>(?:((?:(?!<$tag\b).)*?)</$tag>)?""", OPTS)
    private val WPT = Regex("""<wpt\b([^>]*?)()>(.*?)</wpt>""", OPTS)
    private val TRKPT = point("trkpt")
    private val RTEPT = point("rtept")
    private val TRK = Regex("""<trk\b[^>]*>(.*?)</trk>""", OPTS)
    private val RTE = Regex("""<rte\b[^>]*>(.*?)</rte>""", OPTS)
    private val NAME = Regex("""<name>(.*?)</name>""", OPTS)
    private val ELE = Regex("""<ele>(.*?)</ele>""", OPTS)
    private val TIME = Regex("""<time>(.*?)</time>""", OPTS)
    private val LAT = Regex("""lat\s*=\s*["']([-0-9.eE+]+)["']""")
    private val LON = Regex("""lon\s*=\s*["']([-0-9.eE+]+)["']""")
}
