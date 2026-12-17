package com.perfecta.badiya.sdk

import com.perfecta.badiya.domain.almanac.Anwa
import com.perfecta.badiya.domain.almanac.Prayer
import com.perfecta.badiya.domain.almanac.SpanPosition
import com.perfecta.badiya.domain.almanac.Today
import com.perfecta.badiya.domain.car.ParkedCar
import com.perfecta.badiya.domain.car.carGuidance
import com.perfecta.badiya.domain.coordinates.CoordinateFormat
import com.perfecta.badiya.domain.coordinates.CoordinateFormatter
import com.perfecta.badiya.domain.coordinates.CoordinateParser
import com.perfecta.badiya.domain.geo.Geo
import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.navigation.Cardinal
import com.perfecta.badiya.domain.navigation.Format
import com.perfecta.badiya.domain.navigation.GoTo
import com.perfecta.badiya.domain.navigation.Language
import com.perfecta.badiya.domain.places.NearbyPlace
import com.perfecta.badiya.domain.places.PlaceSource
import com.perfecta.badiya.domain.ports.Fix
import com.perfecta.badiya.domain.tracks.Track
import com.perfecta.badiya.domain.tracks.TrackState
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Instant

/*
 * Screen models for the iOS app: plain strings and numbers, ready to draw.
 * Swift only lays them out, so every rule (wording, rounding, ordering) is
 * shared and tested here.
 */

data class SpanUi(val name: String, val day: Int, val length: Int, val progress: Double, val nextName: String, val daysToNext: Int)
data class PrayerUi(val name: String, val time: String, val isNext: Boolean, val isPast: Boolean)

data class TodayUi(
    val weekday: String,
    val hijri: String,
    val hijriShort: String,
    val gregorian: String,
    val tali: SpanUi,
    val taliIndex: Int,
    val season: SpanUi,
    val astronomical: SpanUi,
    val prayers: List<PrayerUi>,
    val nextPrayerName: String?,
    /** Epoch seconds of the next prayer, for the countdown; 0 after Isha. */
    val nextPrayerAt: Long,
    /** From Fajr (0) to Isha (1). */
    val dayProgress: Double,
    val moonPhase: String,
    val moonMansion: String,
    val moonIlluminationPct: Int,
    val daysToNewMoon: Int,
    val dururDay: Int,
    val daysToSuhail: Int,
)

data class LocationUi(val coordinates: String, val altitude: String?, val accuracy: String, val lat: Double, val lon: Double)
data class DistanceUi(val value: String, val unit: String) { val text: String get() = "$value $unit" }

data class PlaceRowUi(
    val id: String, val name: String, val subtitle: String, val isMine: Boolean,
    val distance: DistanceUi?, val cardinal: String?, val bearing: Double, val lat: Double, val lon: Double,
)

data class GuidanceUi(
    val distance: DistanceUi, val bearing: Double, val cardinal: String,
    /** Turn of the arrow on screen: bearing minus heading; equals the bearing when there is no compass. */
    val arrowDeg: Double, val hasHeading: Boolean, val relative: String?,
    val eta: String?, val arrivalClock: String?, val arrived: Boolean,
)

data class CarUi(val savedAt: String, val accuracyM: Int, val coordinates: String, val lat: Double, val lon: Double, val trackId: String?, val guidance: GuidanceUi?, val walking: String?)
/** A boolean that crosses to Swift without boxing. */
data class Flag(val on: Boolean)
data class HeadingUi(val degrees: Double, val available: Boolean)
data class RecordingUi(val trackId: String?, val recording: Boolean, val paused: Boolean, val distance: DistanceUi, val stops: Int) {
    val active: Boolean get() = recording || paused
}
data class TrackStatsUi(val name: String, val distance: DistanceUi, val duration: String, val averageSpeed: DistanceUi, val maxSpeed: DistanceUi, val ascentM: Int, val descentM: Int)
data class TrackbackUi(
    val remaining: DistanceUi, val bearing: Double, val cardinal: String, val arrowDeg: Double, val hasHeading: Boolean,
    val offTrack: Boolean, val offBy: DistanceUi, val progress: Double, val arrived: Boolean, val nextLat: Double, val nextLon: Double,
)
data class StarUi(val name: String, val altitude: Double, val azimuth: Double, val magnitude: Double, val labelAlways: Boolean)
/** A region on the packs screen. Regions come grouped by country; [countryName] is set on parts of a split country. */
data class RegionUi(
    val id: String, val name: String, val totalBytes: Long, val doneBytes: Long, val ready: Boolean, val downloading: Boolean,
    val failed: Boolean, val anyReady: Boolean, val areas: String = "", val countryId: String = id, val countryName: String = "",
    val updateAvailable: Boolean = false, val here: Boolean = false,
)
/** The map's download offer for the region under its centre (see MapRegions.offer). */
data class OfferUi(
    val regionId: String, val name: String, val areas: String, val previewOnline: Boolean, val downloading: Boolean,
    val fraction: Double, val doneBytes: Long, val totalBytes: Long, val remainingBytes: Long,
)
data class OfferState(val offer: OfferUi?)
data class FormatUi(val label: String, val value: String)
data class CoordsUi(val lat: Double, val lon: Double, val swapLat: Double, val swapLon: Double, val hasSwap: Boolean, val formats: List<FormatUi>)
data class TrackRowUi(val id: String, val name: String, val date: String, val distance: DistanceUi, val duration: String, val recording: Boolean)

class Presenters(private val lang: Language, private val zone: TimeZone = TimeZone.currentSystemDefault()) {
    private val ar = lang == Language.AR

    fun distance(m: Double): DistanceUi = Format.distance(m, lang).let { DistanceUi(it.value, it.unit) }
    fun speed(mps: Double): DistanceUi = Format.speed(mps, lang).let { DistanceUi(it.value, it.unit) }
    fun clockText(seconds: Long): String = Format.clock(seconds)
    fun durationText(seconds: Long): String = Format.duration(seconds, lang)
    fun cardinal(bearing: Double): String = Cardinal.of(bearing).let { if (ar) it.arabic else it.english }

    fun clock12(t: Instant): String {
        val l = t.toLocalDateTime(zone)
        val h = (l.hour % 12).let { if (it == 0) 12 else it }
        return "$h:${l.minute.toString().padStart(2, '0')}"
    }

    fun gregorian(d: LocalDate): String = "${d.day} ${(if (ar) AR_MONTHS else EN_MONTHS)[d.month.ordinal]} ${d.year}"

    private fun span(p: SpanPosition) = SpanUi(if (ar) p.span.name else p.span.nameEn, p.dayNumber, p.lengthDays, p.progress,
        if (ar) p.next.name else p.next.nameEn, p.daysUntilNext)

    fun today(t: Today, now: Instant = Clock.System.now()): TodayUi {
        val next = t.prayers.next(now)
        val first = t.prayers[Prayer.FAJR]; val last = t.prayers[Prayer.ISHA]
        val month = if (ar) t.hijri.monthNameArabic else HIJRI_EN[t.hijri.month - 1]
        return TodayUi(
            weekday = if (ar) t.weekdayAr else t.date.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() },
            hijri = "${t.hijri.day} $month ${t.hijri.year}",
            hijriShort = "${t.hijri.day} $month",
            gregorian = gregorian(t.date),
            tali = span(t.tali), taliIndex = Anwa.TAWALI.spans.indexOf(t.tali.span),
            season = span(t.season), astronomical = span(t.astronomicalSeason),
            prayers = Prayer.entries.map { p ->
                PrayerUi(if (ar) p.arabic else p.english, clock12(t.prayers[p]), next?.first == p, t.prayers[p] <= now)
            },
            nextPrayerName = next?.first?.let { if (ar) it.arabic else it.english },
            nextPrayerAt = next?.second?.epochSeconds ?: 0,
            dayProgress = ((now - first) / (last - first)).coerceIn(0.0, 1.0),
            moonPhase = if (ar) t.moon.phase.arabic else t.moon.phase.english,
            moonMansion = t.moon.mansion,
            moonIlluminationPct = (t.moon.illumination * 100).roundToInt(),
            daysToNewMoon = t.moon.daysToNewMoon.toInt(),
            dururDay = t.dururDay,
            daysToSuhail = t.daysToSuhail,
        )
    }

    fun location(f: Fix, format: CoordinateFormat): LocationUi = LocationUi(
        CoordinateFormatter.format(f.point, format), f.altitudeM?.roundToInt()?.toString(), "±${f.accuracyM.roundToInt()} m", f.point.lat, f.point.lon)

    fun placeRow(r: NearbyPlace, hasFix: Boolean): PlaceRowUi {
        val p = r.place
        val kind = if (ar) p.kind.arabic else p.kind.english
        val subtitle = when {
            p.source == PlaceSource.USER -> if (ar) "أضفته أنت" else "Added by you"
            p.approximate -> kind + (if (ar) "، موقع تقريبي" else ", approximate position")
            else -> kind
        }
        return PlaceRowUi(p.id, com.perfecta.badiya.domain.places.PlaceQueries.displayName(p, if (ar) Language.AR else Language.EN), subtitle, p.source == PlaceSource.USER,
            if (hasFix) distance(r.distanceM) else null, if (hasFix) cardinal(r.bearingDeg) else null, r.bearingDeg, p.point.lat, p.point.lon)
    }

    fun guidance(target: GeoPoint, start: GeoPoint, fix: Fix, headingDeg: Double?, fallbackSpeedMps: Double?): GuidanceUi {
        val s = GoTo(target, start).status(fix.point, headingDeg, fix.speedMps, fallbackSpeedMps)
        return GuidanceUi(
            distance(s.distanceM), s.bearingDeg, cardinal(s.bearingDeg), s.relativeDeg ?: s.bearingDeg, s.relativeDeg != null,
            s.relative?.let { if (ar) it.arabic else it.english },
            s.etaSeconds?.let { durationText(it) }, s.etaSeconds?.let { clock12(Clock.System.now() + kotlin.time.Duration.parse("${it}s")) },
            s.arrived,
        )
    }

    fun car(c: ParkedCar, fix: Fix?, headingDeg: Double?): CarUi {
        val g = fix?.let { carGuidance(c, it.point, headingDeg) }
        return CarUi(clock12(c.savedAt), c.accuracyM.roundToInt(), CoordinateFormatter.format(c.point, CoordinateFormat.DECIMAL),
            c.point.lat, c.point.lon, c.trackId,
            fix?.let { guidance(c.point, it.point, it, headingDeg, GoTo.WALKING_SPEED_MPS) },
            g?.let { durationText(it.walkingSeconds) })
    }

    fun coords(text: String, parser: CoordinateParser = CoordinateParser()): CoordsUi? {
        val r = parser.parse(text) ?: return null
        val swap = r.swapSuggestion
        return CoordsUi(r.point.lat, r.point.lon, swap?.lat ?: 0.0, swap?.lon ?: 0.0, swap != null, formats(swap ?: r.point))
    }

    fun formats(p: GeoPoint): List<FormatUi> = CoordinateFormat.entries.map { f ->
        FormatUi(when (f) {
            CoordinateFormat.DECIMAL -> if (ar) "عشري" else "Decimal"
            CoordinateFormat.DMS -> if (ar) "بالثواني" else "Degrees, minutes, seconds"
            CoordinateFormat.DDM -> if (ar) "قارمن" else "Garmin"
            CoordinateFormat.UTM -> "UTM"
        }, CoordinateFormatter.format(p, f))
    }

    fun track(t: Track): TrackRowUi = TrackRowUi(t.id, t.name, gregorian(t.startedAt.toLocalDateTime(zone).date), distance(t.stats.distanceM),
        durationText(t.stats.elapsedSeconds), t.state != TrackState.FINISHED)

    fun bearingBetween(a: GeoPoint, b: GeoPoint) = Geo.bearing(a, b)

    fun offer(o: com.perfecta.badiya.domain.packs.MapOffer): OfferUi = OfferUi(
        o.region.id, if (ar) o.region.nameAr else o.region.nameEn, (if (ar) o.region.areasAr else o.region.areasEn).orEmpty(),
        o.previewOnline, o.progress.downloading, o.progress.fraction, o.progress.doneBytes, o.progress.totalBytes, o.progress.remainingBytes,
    )

    /** Regions in packs-screen order: by country (the one holding [here] first), parts of a country together. */
    fun regions(
        regions: List<com.perfecta.badiya.domain.packs.RegionInfo>, installed: List<com.perfecta.badiya.domain.packs.InstalledPack>,
        proEnabled: Boolean, here: GeoPoint?,
    ): List<RegionUi> {
        val byId = installed.associateBy { it.info.id }
        val mine = here?.let { com.perfecta.badiya.domain.packs.MapRegions.at(regions, it) }
        return com.perfecta.badiya.domain.packs.MapRegions.byCountry(regions, here).flatMap { g ->
            g.regions.sortedByDescending { it == mine }.map { r ->
                val p = com.perfecta.badiya.domain.packs.MapRegions.progress(r, byId, proEnabled)
                RegionUi(r.id, if (ar) r.nameAr else r.nameEn, p.totalBytes, p.doneBytes, p.complete, p.downloading, p.failed, p.anyReady,
                    areas = (if (ar) r.areasAr else r.areasEn).orEmpty(), countryId = g.country,
                    countryName = if (g.regions.size > 1) (if (ar) g.nameAr else g.nameEn) else "",
                    updateAvailable = p.updateAvailable, here = r == mine)
            }
        }
    }

    fun stars(observer: GeoPoint, now: Instant): List<StarUi> = com.perfecta.badiya.domain.almanac.Sky.visibleStars(observer, now).map { (s, pos) ->
        StarUi(if (ar) s.nameAr else s.nameEn, pos.altitudeDeg, pos.azimuthDeg, s.magnitude, s.nameEn == "Polaris" || s.nameEn == "Pleiades")
    }

    companion object {
        private val AR_MONTHS = listOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")
        private val EN_MONTHS = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
        private val HIJRI_EN = listOf("Muharram", "Safar", "Rabi' al-Awwal", "Rabi' al-Akhir", "Jumada al-Ula", "Jumada al-Akhirah",
            "Rajab", "Sha'ban", "Ramadan", "Shawwal", "Dhu al-Qa'dah", "Dhu al-Hijjah")
    }
}
