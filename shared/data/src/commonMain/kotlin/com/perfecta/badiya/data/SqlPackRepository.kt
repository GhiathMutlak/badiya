package com.perfecta.badiya.data

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.perfecta.badiya.data.db.BadiyaDatabase
import com.perfecta.badiya.domain.packs.Catalog
import com.perfecta.badiya.domain.packs.InstalledPack
import com.perfecta.badiya.domain.packs.PackInfo
import com.perfecta.badiya.domain.packs.PackKind
import com.perfecta.badiya.domain.packs.PackRepository
import com.perfecta.badiya.domain.packs.PackStatus
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import com.perfecta.badiya.data.db.Pack as PackRow

class SqlPackRepository(
    private val db: BadiyaDatabase,
    private val client: CatalogClient,
    private val cache: SettingsStore,
    private val io: CoroutineDispatcher = ioDispatcher,
) : PackRepository {
    private val catalog = MutableStateFlow(cache.getString(CATALOG_KEY)?.let { runCatching { CatalogParser.parse(it) }.getOrNull() })

    override fun observeCatalog(): Flow<Catalog?> = catalog.asStateFlow()
    fun observeCatalogValue(): Catalog? = catalog.value

    override suspend fun refreshCatalog(): Result<Catalog> = client.fetch().map { text ->
        cache.putString(CATALOG_KEY, text)
        CatalogParser.parse(text).also { catalog.value = it }
    }

    override fun observeInstalled(): Flow<List<InstalledPack>> = db.packQueries.allPacks().asFlow().mapToList(io).mapRows(::installedOf)

    /** Records a pack before its download starts, so progress survives a restart. */
    suspend fun register(info: PackInfo, version: String): Unit = withContext(io) {
        val existing = db.packQueries.packById(info.id).executeAsOneOrNull()
        with(info) {
            db.packQueries.upsertPack(id, regionId, kind.raw, if (pro) 1 else 0, license, attribution, url, bytes, sha256,
                PackStatus.DOWNLOADING.name, 0, existing?.local_path, version)
        }
    }

    suspend fun installedNow(): List<InstalledPack> = withContext(io) { db.packQueries.allPacks().executeAsList().map(::installedOf) }

    suspend fun get(packId: String): InstalledPack? = withContext(io) { db.packQueries.packById(packId).executeAsOneOrNull()?.let(::installedOf) }

    override suspend fun setStatus(packId: String, status: PackStatus, downloadedBytes: Long, localPath: String?): Unit = withContext(io) {
        db.packQueries.setPackStatus(status.name, downloadedBytes, localPath, packId)
    }

    override suspend fun remove(packId: String): Unit = withContext(io) { db.packQueries.deletePack(packId) }

    private fun installedOf(r: PackRow) = InstalledPack(
        PackInfo(r.id, r.region_id, PackKind.of(r.kind), r.pro != 0L, r.license, r.attribution, r.url, r.bytes, r.sha256),
        PackStatus.valueOf(r.status), r.downloaded_bytes, r.local_path, r.version,
    )

    private companion object { const val CATALOG_KEY = "catalog_json" }
}
