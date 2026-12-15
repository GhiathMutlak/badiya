package com.perfecta.badiya.domain.coordinates

import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.text.ArabicText

enum class ParsedFrom { DECIMAL, DMS, DDM, UTM, LINK }

/**
 * A coordinate found in user text.
 * [swapSuggestion] is set when the point falls outside the app's region but the
 * swapped order falls inside it: the UI offers the swapped point as a one-tap fix.
 */
data class ParsedCoordinate(
    val point: GeoPoint,
    val from: ParsedFrom,
    val matchedText: String,
    val swapSuggestion: GeoPoint? = null,
)

/** Bounding box of the area the app serves, used to spot swapped coordinates. */
data class Region(val minLat: Double, val minLon: Double, val maxLat: Double, val maxLon: Double) {
    fun contains(p: GeoPoint) = p.lat in minLat..maxLat && p.lon in minLon..maxLon

    companion object {
        /** Arabian Peninsula and Jordan. */
        val ARABIA = Region(minLat = 12.0, minLon = 34.0, maxLat = 33.5, maxLon = 60.5)
    }
}

/**
 * Finds coordinates in free text: WhatsApp messages, map links, Garmin notes.
 * Accepts Arabic-Indic digits, Arabic separators, hemisphere letters and the
 * compact Garmin form "29 22 615 039 34 149".
 */
class CoordinateParser(private val region: Region = Region.ARABIA) {

    fun parse(text: String): ParsedCoordinate? = parseAll(text).firstOrNull()

    fun parseAll(text: String): List<ParsedCoordinate> {
        val s = normalize(text)
        val found = mutableListOf<ParsedCoordinate>()
        val taken = mutableListOf<IntRange>()
        fun add(range: IntRange, lat: Double, lon: Double, from: ParsedFrom, hemisphereGiven: Boolean = false) {
            if (taken.any { it.first <= range.last && range.first <= it.last }) return
            val c = build(lat, lon, from, s.substring(range), hemisphereGiven) ?: return
            taken += range
            found += c
        }

        LINK_AT.findAll(s).forEach { m -> add(m.range, m.d(1), m.d(2), ParsedFrom.LINK, true) }
        LINK_QUERY.findAll(s).forEach { m -> add(m.range, m.d(2), m.d(3), ParsedFrom.LINK, true) }
        GEO_URI.findAll(s).forEach { m -> add(m.range, m.d(1), m.d(2), ParsedFrom.LINK, true) }

        UTM_RE.findAll(s).forEach { m ->
            val zone = m.groupValues[1].toInt()
            if (zone in 1..60) {
                val u = UtmCoordinate(zone, m.groupValues[2].uppercase()[0], m.d(3), m.d(4))
                val p = runCatching { Utm.toLatLon(u) }.getOrNull()
                if (p != null && !taken.any { it.first <= m.range.last && m.range.first <= it.last }) {
                    taken += m.range; found += ParsedCoordinate(p, ParsedFrom.UTM, m.value)
                }
            }
        }

        SYMBOL_PAIR.findAll(s).forEach { m ->
            val a = component(m.groupValues[1], m.groupValues[2], m.groupValues[3], m.groupValues[4], m.groupValues[5])
            val b = component(m.groupValues[6], m.groupValues[7], m.groupValues[8], m.groupValues[9], m.groupValues[10])
            if (a != null && b != null) {
                val from = if (m.groupValues[4].isNotEmpty() || m.groupValues[9].isNotEmpty()) ParsedFrom.DMS else ParsedFrom.DDM
                val (lat, lon, given) = assign(a, b)
                add(m.range, lat, lon, from, given)
            }
        }

        SIX_NUMBERS.findAll(s).forEach { m ->
            val g = (1..6).map { m.groupValues[it] }
            val compactGarmin = g[2].length == 3 && g[5].length == 3 && !g[2].contains('.') && g[2].toInt() > 59
            val lat: Double; val lon: Double; val from: ParsedFrom
            if (compactGarmin) {
                lat = g[0].toDouble() + (g[1].toDouble() + g[2].toDouble() / 1000) / 60
                lon = g[3].toDouble() + (g[4].toDouble() + g[5].toDouble() / 1000) / 60
                from = ParsedFrom.DDM
            } else {
                if (g[1].toDouble() >= 60 || g[2].toDouble() >= 60 || g[4].toDouble() >= 60 || g[5].toDouble() >= 60) return@forEach
                lat = g[0].toDouble() + g[1].toDouble() / 60 + g[2].toDouble() / 3600
                lon = g[3].toDouble() + g[4].toDouble() / 60 + g[5].toDouble() / 3600
                from = ParsedFrom.DMS
            }
            add(m.range, lat, lon, from)
        }

        FOUR_NUMBERS.findAll(s).forEach { m ->
            val g = (1..4).map { m.groupValues[it].toDouble() }
            if (g[1] < 60 && g[3] < 60) add(m.range, g[0] + g[1] / 60, g[2] + g[3] / 60, ParsedFrom.DDM)
        }

        DECIMAL_PAIR.findAll(s).forEach { m ->
            val h1 = m.groupValues[1] + m.groupValues[3]
            val h2 = m.groupValues[4] + m.groupValues[6]
            val a = Comp(m.d(2), h1.firstOrNull()?.uppercaseChar())
            val b = Comp(m.d(5), h2.firstOrNull()?.uppercaseChar())
            val (lat, lon, given) = assign(a, b)
            add(m.range, lat, lon, ParsedFrom.DECIMAL, given)
        }

        return found.sortedBy { text.indexOf(it.matchedText).let { i -> if (i < 0) Int.MAX_VALUE else i } }
    }

    private data class Comp(val value: Double, val hemisphere: Char?)

    private fun component(h1: String, deg: String, min: String, sec: String, h2: String): Comp? {
        val d = deg.toDoubleOrNull() ?: return null
        val m = min.toDoubleOrNull() ?: 0.0
        val sc = sec.toDoubleOrNull() ?: 0.0
        if (m >= 60 || sc >= 60) return null
        return Comp(d + m / 60 + sc / 3600, (h1 + h2).firstOrNull()?.uppercaseChar())
    }

    /** Uses hemisphere letters when present; otherwise the first number is latitude. */
    private fun assign(a: Comp, b: Comp): Triple<Double, Double, Boolean> {
        fun signed(c: Comp) = if (c.hemisphere == 'S' || c.hemisphere == 'W') -c.value else c.value
        return when {
            a.hemisphere in LON_LETTERS || b.hemisphere in LAT_LETTERS -> Triple(signed(b), signed(a), true)
            a.hemisphere != null || b.hemisphere != null -> Triple(signed(a), signed(b), true)
            else -> Triple(a.value, b.value, false)
        }
    }

    private fun build(lat: Double, lon: Double, from: ParsedFrom, matched: String, hemisphereGiven: Boolean): ParsedCoordinate? {
        val direct = point(lat, lon)
        val swapped = point(lon, lat)
        return when {
            direct == null && swapped == null -> null
            direct == null -> ParsedCoordinate(swapped!!, from, matched)
            hemisphereGiven -> ParsedCoordinate(direct, from, matched)
            !region.contains(direct) && swapped != null && region.contains(swapped) ->
                ParsedCoordinate(direct, from, matched, swapSuggestion = swapped)
            else -> ParsedCoordinate(direct, from, matched)
        }
    }

    private fun point(lat: Double, lon: Double): GeoPoint? =
        if (lat in -90.0..90.0 && lon in -180.0..180.0) GeoPoint(lat, lon) else null

    private fun MatchResult.d(i: Int) = groupValues[i].toDouble()

    companion object {
        private val LAT_LETTERS = setOf('N', 'S')
        private val LON_LETTERS = setOf('E', 'W')

        internal fun normalize(text: String): String = ArabicText.normalizeDigits(text)
            .replace(Regex("[º˚]"), "°")
            .replace(Regex("[′’‘´`]"), "'")
            .replace(Regex("[″”“]|''"), "\"")

        private val LINK_AT = Regex("""@(-?\d{1,2}\.\d+),\s*(-?\d{1,3}\.\d+)""")
        private val LINK_QUERY = Regex("""[?&](q|ll|query|destination|center|daddr|sll)=(-?\d{1,2}\.\d+)(?:,|%2C)\s*(-?\d{1,3}\.\d+)""", RegexOption.IGNORE_CASE)
        private val GEO_URI = Regex("""geo:(-?\d{1,2}\.\d+),(-?\d{1,3}\.\d+)""", RegexOption.IGNORE_CASE)
        private val UTM_RE = Regex("""\b(\d{1,2})\s?([C-HJ-NP-Xc-hj-np-x])\s+(\d{6}(?:\.\d+)?)\s*m?E?\s+(\d{7}(?:\.\d+)?)\s*m?N?\b""")
        private const val HEMI = """([NSEWnsew])?"""
        private const val COMP = """$HEMI\s*(\d{1,3}(?:\.\d+)?)\s*°\s*(?:(\d{1,2}(?:\.\d+)?)\s*'\s*)?(?:(\d{1,2}(?:\.\d+)?)\s*"\s*)?$HEMI"""
        private val SYMBOL_PAIR = Regex("""$COMP\s*[,;/]?\s*$COMP""")
        private val SIX_NUMBERS = Regex("""(?<![\d.])(\d{1,3})[ :]+(\d{1,2})[ :]+(\d{1,3}(?:\.\d+)?)\s*[,;/]?\s*(\d{1,3})[ :]+(\d{1,2})[ :]+(\d{1,3}(?:\.\d+)?)(?![\d.])""")
        private val FOUR_NUMBERS = Regex("""(?<![\d.])(\d{1,3})[ :]+(\d{1,2}\.\d+)\s*[,;/]\s*(\d{1,3})[ :]+(\d{1,2}\.\d+)(?![\d.])""")
        private const val DEC = """(-?\d{1,3}\.\d{2,})"""
        private val DECIMAL_PAIR = Regex("""(?<![\d.])([NSEWnsew])?\s*$DEC\s*([NSEWnsew])?\s*[,;/ ]\s*([NSEWnsew])?\s*$DEC\s*([NSEWnsew])?(?![\d.])""")
    }
}
