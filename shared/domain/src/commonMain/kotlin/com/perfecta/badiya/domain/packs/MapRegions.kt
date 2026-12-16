package com.perfecta.badiya.domain.packs

import com.perfecta.badiya.domain.geo.GeoPoint

/** How far a region's download has got (PCK-04, PCK-05). */
data class RegionProgress(
    val complete: Boolean,
    val downloading: Boolean,
    val failed: Boolean,
    val anyReady: Boolean,
    /** The base map is on the device, so the region's detail shows offline. */
    val hasMap: Boolean,
    val doneBytes: Long,
    val totalBytes: Long,
    val wanted: List<PackInfo>,
    /** The catalog lists a different file (SHA-256) than the one on the device. */
    val updateAvailable: Boolean,
) {
    /** 0..1 */
    val fraction: Double get() = if (totalBytes <= 0) 0.0 else doneBytes.toDouble() / totalBytes
    /** Bytes still to download. */
    val remainingBytes: Long get() = (totalBytes - doneBytes).coerceAtLeast(0)
}

/** A region the map offers to download because the camera is over it and its detail is not on the device. */
data class MapOffer(val region: RegionInfo, val progress: RegionProgress, val previewOnline: Boolean)

/** Countries in the packs list, each with its regions (one, or several parts). */
data class CountryGroup(val country: String, val nameAr: String, val nameEn: String, val regions: List<RegionInfo>)

/**
 * Which regions the map shows, previews or offers, so both apps behave the same.
 *
 * Zoom levels: the bundled overview map draws below [OVERVIEW_MAX_ZOOM]; region
 * packs draw from there up. From [OFFER_MIN_ZOOM] the map offers the region under
 * its centre when that region's base map is not on the device.
 */
object MapRegions {
    const val OVERVIEW_MAX_ZOOM = 9.0
    const val OFFER_MIN_ZOOM = 8.0
    /** Packs streamed for an online preview: the map and the place names; terrain is left out to save data. */
    val PREVIEW_KINDS = setOf(PackKind.BASE, PackKind.LANDMARKS, PackKind.GAZETTEER)

    fun progress(region: RegionInfo, installed: Map<String, InstalledPack>, proEnabled: Boolean): RegionProgress {
        val wanted = region.packs.filter { it.kind != PackKind.UNKNOWN && (!it.pro || proEnabled) }
        val states = wanted.map { installed[it.id] }
        val done = states.sumOf { s ->
            when (s?.status) { PackStatus.READY -> s.info.bytes; PackStatus.DOWNLOADING, PackStatus.PAUSED -> s.downloadedBytes; else -> 0L }
        }
        val complete = wanted.isNotEmpty() && states.all { it?.status == PackStatus.READY }
        return RegionProgress(
            complete = complete,
            downloading = states.any { it?.status == PackStatus.DOWNLOADING },
            failed = states.any { it?.status == PackStatus.FAILED },
            anyReady = states.any { it?.status == PackStatus.READY },
            hasMap = wanted.any { it.kind == PackKind.BASE && installed[it.id]?.status == PackStatus.READY },
            doneBytes = done,
            totalBytes = wanted.sumOf { it.bytes },
            wanted = wanted,
            updateAvailable = complete && wanted.any { installed[it.id]?.info?.sha256 != it.sha256 },
        )
    }

    /** The smallest region that contains [p], or null. */
    fun at(regions: List<RegionInfo>, p: GeoPoint): RegionInfo? = regions.filter { it.contains(p) }.minByOrNull { it.area }

    /**
     * The download to offer for the map centre, or null when there is nothing to offer:
     * zoomed out, outside every region, or the region's map is already on the device.
     */
    fun offer(
        regions: List<RegionInfo>, installed: List<InstalledPack>, center: GeoPoint, zoom: Double,
        proEnabled: Boolean, online: Boolean, dismissed: Set<String> = emptySet(),
    ): MapOffer? {
        if (zoom < OFFER_MIN_ZOOM) return null
        val region = at(regions, center) ?: return null
        val byId = installed.associateBy { it.info.id }
        val progress = progress(region, byId, proEnabled)
        if (progress.hasMap) return null
        // A dismissed offer stays away, but a running download keeps showing its progress.
        if (region.id in dismissed && !progress.downloading) return null
        return MapOffer(region, progress, previewOnline = online && !progress.downloading)
    }

    /**
     * Packs to stream for regions whose map is not on the device, so the map shows them
     * while online. Never cached: the map says so (MAP-01 stays offline-first).
     */
    fun previewPacks(regions: List<RegionInfo>, installed: List<InstalledPack>, proEnabled: Boolean): List<PackInfo> {
        val byId = installed.associateBy { it.info.id }
        return regions.filter { !progress(it, byId, proEnabled).hasMap }
            .flatMap { r -> r.packs.filter { it.kind in PREVIEW_KINDS && (!it.pro || proEnabled) } }
    }

    /** Regions whose base map is on the device, for the highlight on the overview map. */
    fun installedRegions(regions: List<RegionInfo>, installed: List<InstalledPack>, proEnabled: Boolean): List<RegionInfo> {
        val byId = installed.associateBy { it.info.id }
        return regions.filter { progress(it, byId, proEnabled).hasMap }
    }

    /** Countries in catalog order; the country holding [here] first. */
    fun byCountry(regions: List<RegionInfo>, here: GeoPoint?): List<CountryGroup> {
        val groups = regions.groupBy { it.country }.map { (c, rs) ->
            CountryGroup(c, rs.first().countryNameAr, rs.first().countryNameEn, rs)
        }
        val mine = here?.let { at(regions, it) }?.country ?: return groups
        return groups.sortedByDescending { it.country == mine }
    }
}
