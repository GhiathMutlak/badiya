package com.perfecta.badiya.data

import com.perfecta.badiya.domain.packs.InstalledPack
import com.perfecta.badiya.domain.packs.PackKind
import com.perfecta.badiya.domain.packs.PackPlanner
import com.perfecta.badiya.domain.packs.PackStatus
import com.perfecta.badiya.domain.packs.RegionInfo
import com.perfecta.badiya.domain.places.PlaceSource
import com.perfecta.badiya.domain.ports.PackDownloader
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okio.Path.Companion.toPath
import kotlin.time.Clock

/**
 * Downloads a region's packs through the platform downloader, then verifies
 * each file and imports place indexes for offline search (PCK-02..05).
 */
class PackInstaller(
    private val packs: SqlPackRepository,
    private val places: SqlPlaceRepository,
    private val files: PackFiles,
    private val downloader: PackDownloader,
    private val clock: Clock = Clock.System,
    private val io: CoroutineDispatcher = ioDispatcher,
) {
    /** Queues every pack of [region] not yet installed. Returns the plan so the UI can show its size. */
    suspend fun download(region: RegionInfo, version: String, freeBytes: Long, proEnabled: Boolean): PackPlanner.Plan {
        val installed = mutableSetOf<String>()
        region.packs.forEach { p -> if (packs.get(p.id)?.status == PackStatus.READY) installed += p.id }
        val plan = PackPlanner.plan(region, freeBytes, proEnabled, installed)
        if (!plan.fits) return plan
        plan.packs.forEach { info ->
            packs.register(info, version)
            downloader.enqueue(info.id, info.url, info.sha256, info.bytes)
        }
        return plan
    }

    /** Where the platform downloader must write [packId]. */
    fun targetPath(packId: String, version: String): String = files.pathFor(packId, version).toString()

    suspend fun onProgress(packId: String, bytes: Long) = packs.setStatus(packId, PackStatus.DOWNLOADING, bytes)

    /** Called by the platform downloader when a file is complete. Returns true if the pack is ready. */
    suspend fun onDownloaded(packId: String): Boolean = withContext(io) {
        val pack = packs.get(packId) ?: return@withContext false
        val path = files.pathFor(packId, pack.version)
        if (!files.verify(path, pack.info.sha256, pack.info.bytes)) {
            files.delete(path)
            packs.setStatus(packId, PackStatus.FAILED, 0)
            return@withContext false
        }
        importIfIndex(pack, path.toString())
        packs.setStatus(packId, PackStatus.READY, pack.info.bytes, path.toString())
        true
    }

    suspend fun onFailed(packId: String) = packs.setStatus(packId, PackStatus.FAILED, 0)

    suspend fun cancel(packId: String) {
        downloader.cancel(packId)
        packs.setStatus(packId, PackStatus.PAUSED, packs.get(packId)?.downloadedBytes ?: 0)
    }

    /** Deletes a pack's file, its imported places and its row. */
    suspend fun remove(packId: String) = withContext(io) {
        val pack = packs.get(packId) ?: return@withContext
        files.delete(files.pathFor(packId, pack.version))
        if (pack.info.kind == PackKind.LANDMARKS_INDEX) places.replaceFromPack(PlaceSource.OSM, packId, emptyList())
        if (pack.info.kind == PackKind.GAZETTEER_INDEX) places.replaceFromPack(PlaceSource.GEONAMES, packId, emptyList())
        packs.remove(packId)
    }

    private suspend fun importIfIndex(pack: InstalledPack, path: String) {
        val source = when (pack.info.kind) {
            PackKind.LANDMARKS_INDEX -> PlaceSource.OSM
            PackKind.GAZETTEER_INDEX -> PlaceSource.GEONAMES
            else -> return
        }
        val parsed = PlaceIndexParser.parse(files.readText(path.toPath()), pack.info.id, clock.now())
        places.replaceFromPack(source, pack.info.id, parsed)
    }
}
