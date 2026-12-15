package com.perfecta.badiya.domain.coordinates

import com.perfecta.badiya.domain.geo.GeoPoint
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToLong

enum class CoordinateFormat { DECIMAL, DMS, DDM, UTM }

/** Formats a point in each supported notation. Output is always left-to-right ASCII. */
object CoordinateFormatter {
    fun format(p: GeoPoint, format: CoordinateFormat): String = when (format) {
        CoordinateFormat.DECIMAL -> "${fixed(p.lat, 5)}, ${fixed(p.lon, 5)}"
        CoordinateFormat.DMS -> "${dms(p.lat, 'N', 'S')} ${dms(p.lon, 'E', 'W')}"
        CoordinateFormat.DDM -> "${ddm(p.lat, 'N', 'S', 2)} ${ddm(p.lon, 'E', 'W', 3)}"
        CoordinateFormat.UTM -> Utm.fromLatLon(p).let {
            "${it.zone}${it.band} ${it.easting.roundToLong()} ${it.northing.roundToLong()}"
        }
    }

    fun all(p: GeoPoint): Map<CoordinateFormat, String> = CoordinateFormat.entries.associateWith { format(p, it) }

    private fun dms(v: Double, pos: Char, neg: Char): String {
        var totalSeconds = (abs(v) * 3600).roundToLong()
        val d = totalSeconds / 3600; totalSeconds %= 3600
        val m = totalSeconds / 60; val s = totalSeconds % 60
        return "$d°${pad2(m)}′${pad2(s)}″${if (v >= 0) pos else neg}"
    }

    private fun ddm(v: Double, pos: Char, neg: Char, degWidth: Int): String {
        val a = abs(v)
        var d = floor(a).toLong()
        var thousandths = ((a - d) * 60_000).roundToLong()
        if (thousandths >= 60_000) { d += 1; thousandths -= 60_000 }
        val minutes = "${pad2(thousandths / 1000)}.${(thousandths % 1000).toString().padStart(3, '0')}"
        return "${if (v >= 0) pos else neg}${d.toString().padStart(degWidth, '0')}°$minutes′"
    }

    private fun pad2(n: Long) = n.toString().padStart(2, '0')

    internal fun fixed(v: Double, decimals: Int): String {
        var factor = 1L; repeat(decimals) { factor *= 10 }
        val scaled = (abs(v) * factor).roundToLong()
        val whole = scaled / factor
        val frac = (scaled % factor).toString().padStart(decimals, '0')
        return "${if (v < 0 && scaled != 0L) "-" else ""}$whole.$frac"
    }
}
