package com.perfecta.badiya.domain.packs

import com.perfecta.badiya.domain.geo.GeoPoint
import kotlinx.coroutines.flow.Flow

enum class PackKind(val raw: String, val isMapLayer: Boolean) {
    BASE("base", true), LANDMARKS("landmarks", true), GAZETTEER("gazetteer", true),
    CONTOURS("contours", true), HILLSHADE("hillshade", true), IMAGERY("imagery", true),
    /** GeoJSON copies of the place layers, imported into the database for offline search (PLC-02). */
    LANDMARKS_INDEX("landmarks-index", false), GAZETTEER_INDEX("gazetteer-index", false),
    UNKNOWN("unknown", false);

    companion object {
        fun of(raw: String) = entries.firstOrNull { it.raw == raw.lowercase() } ?: UNKNOWN
    }
}

data class PackInfo(
    val id: String,
    val regionId: String,
    val kind: PackKind,
    val pro: Boolean,
    val license: String,
    val attribution: String,
    val url: String,
    val bytes: Long,
    val sha256: String,
)

data class RegionInfo(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    /** west, south, east, north */
    val bbox: List<Double>,
    val packs: List<PackInfo>,
) {
    fun contains(p: GeoPoint) = p.lon in bbox[0]..bbox[2] && p.lat in bbox[1]..bbox[3]
    val center: GeoPoint get() = GeoPoint((bbox[1] + bbox[3]) / 2, (bbox[0] + bbox[2]) / 2)
    /** Box size in square degrees, used to prefer the most specific region. */
    val boxArea: Double get() = (bbox[2] - bbox[0]) * (bbox[3] - bbox[1])
}

data class Catalog(val version: String, val generatedAt: String, val regions: List<RegionInfo>)

enum class PackStatus { AVAILABLE, DOWNLOADING, PAUSED, READY, FAILED }

data class InstalledPack(
    val info: PackInfo,
    val status: PackStatus,
    val downloadedBytes: Long,
    val localPath: String?,
    val version: String,
)

interface PackRepository {
    suspend fun refreshCatalog(): Result<Catalog>
    fun observeCatalog(): Flow<Catalog?>
    fun observeInstalled(): Flow<List<InstalledPack>>
    suspend fun setStatus(packId: String, status: PackStatus, downloadedBytes: Long = 0, localPath: String? = null)
    suspend fun remove(packId: String)
}

/** Decides what to download for a region and whether it fits (PCK-02, PCK-03). */
object PackPlanner {
    data class Plan(val packs: List<PackInfo>, val totalBytes: Long, val fits: Boolean)

    fun plan(region: RegionInfo, freeBytes: Long, proEnabled: Boolean, installedIds: Set<String>): Plan {
        val wanted = region.packs.filter { it.kind != PackKind.UNKNOWN && (!it.pro || proEnabled) && it.id !in installedIds }
        val total = wanted.sumOf { it.bytes }
        // Keep 200 MB free for the system and track recording.
        return Plan(wanted, total, total + 200L * 1024 * 1024 <= freeBytes)
    }

    fun nearestRegion(regions: List<RegionInfo>, user: GeoPoint?): RegionInfo? {
        if (user == null) return regions.firstOrNull()
        // Country boxes overlap (Bahrain and Jordan lie inside Saudi Arabia's box): the smallest box that contains the user wins.
        return regions.filter { it.contains(user) }.minByOrNull { it.boxArea }
            ?: regions.minByOrNull { com.perfecta.badiya.domain.geo.Geo.distanceMeters(it.center, user) }
    }
}
