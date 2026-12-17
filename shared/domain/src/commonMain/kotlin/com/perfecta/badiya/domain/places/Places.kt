package com.perfecta.badiya.domain.places

import com.perfecta.badiya.domain.geo.Geo
import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.navigation.Cardinal
import com.perfecta.badiya.domain.navigation.Language
import com.perfecta.badiya.domain.text.ArabicText
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

enum class PlaceKind(val arabic: String, val english: String) {
    RAWDA("روضة", "Rawda"),
    WELL("بئر", "Well"),
    SPRING("عين", "Spring"),
    WATER("ماء", "Water"),
    WADI("وادٍ", "Wadi"),
    SHAIB("شعيب", "Shaib"),
    DUNE("نفود", "Dunes"),
    MOUNTAIN("جبل", "Mountain"),
    PEAK("قمة", "Peak"),
    CAMP("مخيم", "Camp"),
    CAVE("كهف", "Cave"),
    HISTORIC("أثر", "Historic site"),
    FUEL("وقود", "Fuel"),
    LOCALITY("موقع", "Locality"),
    CAR("السيارة", "Car"),
    OTHER("مكان", "Place");

    /** The chip groups on the map screen (MAP-04). */
    val category: PlaceCategory get() = when (this) {
        RAWDA -> PlaceCategory.RAWDAS
        WELL, SPRING, WATER -> PlaceCategory.WATER
        WADI, SHAIB -> PlaceCategory.WADIS
        CAMP -> PlaceCategory.CAMPS
        MOUNTAIN, PEAK, DUNE -> PlaceCategory.MOUNTAINS
        else -> PlaceCategory.OTHER
    }
}

enum class PlaceCategory(val arabic: String, val english: String) {
    RAWDAS("روضات", "Rawdas"),
    WATER("آبار وموارد", "Wells and water"),
    WADIS("أودية وشعبان", "Wadis"),
    CAMPS("مخيمات", "Camps"),
    MOUNTAINS("جبال ونفود", "Mountains and dunes"),
    OTHER("أخرى", "Other"),
}

enum class PlaceSource { USER, OSM, GEONAMES, CLUB }

data class Place(
    val id: String,
    val name: String,
    val nameAr: String? = null,
    val nameEn: String? = null,
    val kind: PlaceKind,
    val point: GeoPoint,
    val source: PlaceSource,
    val sourceId: String? = null,
    val verifiedAt: Instant? = null,
    val notes: String? = null,
    val color: Long? = null,
    val favorite: Boolean = false,
    val createdAt: Instant,
    val openedAt: Instant? = null,
    /** Gazetteer positions are approximate (GeoNames). */
    val approximate: Boolean = false,
)

data class NearbyPlace(val place: Place, val distanceM: Double, val bearingDeg: Double) {
    val cardinal: Cardinal get() = Cardinal.of(bearingDeg)
}

enum class PlaceFilter { ALL, MINE, FAVORITES, RECENT }

interface PlaceRepository {
    fun observeAll(): Flow<List<Place>>
    suspend fun get(id: String): Place?
    suspend fun upsert(place: Place)
    suspend fun delete(id: String)
    suspend fun setFavorite(id: String, favorite: Boolean)
    suspend fun markOpened(id: String, at: Instant)
}

/** Sorting, filtering and Arabic-aware search over places (PLC-01..03). */
object PlaceQueries {
    /**
     * The places a user reading in [lang] should see. In Arabic, places known only by a Latin
     * transliteration are left out; the user's own places are always kept, whatever their name.
     */
    fun forLanguage(places: List<Place>, lang: Language): List<Place> =
        if (lang != Language.AR) places else places.filter { it.source == PlaceSource.USER || arabicName(it) != null }

    /** The Arabic name to show, if the place has one. */
    fun arabicName(p: Place): String? = p.nameAr?.takeIf(ArabicText::hasArabic) ?: p.name.takeIf(ArabicText::hasArabic)

    /** The name to show in [lang]. */
    fun displayName(p: Place, lang: Language): String =
        if (lang == Language.AR) arabicName(p) ?: p.name else p.nameEn?.takeIf { it.isNotBlank() } ?: p.name

    fun nearby(places: List<Place>, from: GeoPoint, filter: PlaceFilter = PlaceFilter.ALL, limit: Int = 200): List<NearbyPlace> =
        places.asSequence()
            .filter { matches(it, filter) }
            .map { NearbyPlace(it, Geo.distanceMeters(from, it.point), Geo.bearing(from, it.point)) }
            .sortedBy { it.distanceM }
            .take(limit)
            .toList()

    fun matches(p: Place, filter: PlaceFilter) = when (filter) {
        PlaceFilter.ALL -> true
        PlaceFilter.MINE -> p.source == PlaceSource.USER
        PlaceFilter.FAVORITES -> p.favorite
        PlaceFilter.RECENT -> p.openedAt != null
    }

    /** Ranks: exact > prefix of a word > substring; ties broken by distance when known. */
    fun search(places: List<Place>, query: String, from: GeoPoint? = null, limit: Int = 50): List<Place> {
        val q = ArabicText.fold(query)
        if (q.isEmpty()) return emptyList()
        return places.mapNotNull { p ->
            val names = listOfNotNull(p.name, p.nameAr, p.nameEn).map(ArabicText::fold)
            val score = names.maxOf { n ->
                when {
                    n == q -> 3
                    n.startsWith(q) || n.split(' ').any { it.startsWith(q) } -> 2
                    n.contains(q) -> 1
                    else -> 0
                }
            }
            if (score == 0) null else Triple(p, score, from?.let { Geo.distanceMeters(it, p.point) } ?: 0.0)
        }.sortedWith(compareByDescending<Triple<Place, Int, Double>> { it.second }.thenBy { it.third })
            .take(limit).map { it.first }
    }
}
