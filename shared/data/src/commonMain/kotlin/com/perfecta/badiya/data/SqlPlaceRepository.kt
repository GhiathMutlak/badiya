package com.perfecta.badiya.data

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.perfecta.badiya.data.db.BadiyaDatabase
import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.places.Place
import com.perfecta.badiya.domain.places.PlaceKind
import com.perfecta.badiya.domain.places.PlaceRepository
import com.perfecta.badiya.domain.places.PlaceSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlin.time.Instant
import com.perfecta.badiya.data.db.Place as PlaceRow

class SqlPlaceRepository(private val db: BadiyaDatabase, private val io: CoroutineDispatcher = ioDispatcher) : PlaceRepository {
    private val q get() = db.placeQueries

    override fun observeAll(): Flow<List<Place>> = q.allPlaces().asFlow().mapToList(io).mapRows(::placeOf)
    override suspend fun get(id: String): Place? = withContext(io) { q.placeById(id).executeAsOneOrNull()?.let(::placeOf) }
    override suspend fun upsert(place: Place): Unit = withContext(io) { insert(place) }
    override suspend fun delete(id: String): Unit = withContext(io) { q.deletePlace(id) }
    override suspend fun setFavorite(id: String, favorite: Boolean): Unit = withContext(io) { q.setFavorite(if (favorite) 1 else 0, id) }
    override suspend fun markOpened(id: String, at: Instant): Unit = withContext(io) { q.markOpened(at.toEpochMilliseconds(), id) }

    /** Replaces every place a pack brought in, in one transaction (PCK-04). */
    suspend fun replaceFromPack(source: PlaceSource, packPrefix: String, places: List<Place>): Unit = withContext(io) {
        db.transaction {
            q.deleteBySource(source.name, "$packPrefix:%")
            places.forEach(::insert)
        }
    }

    private fun insert(p: Place) = q.upsert(
        p.id, p.name, p.nameAr, p.nameEn, p.kind.name, p.point.lat, p.point.lon, p.source.name, p.sourceId,
        p.verifiedAt?.toEpochMilliseconds(), p.notes, p.color, if (p.favorite) 1 else 0, p.createdAt.toEpochMilliseconds(),
        p.openedAt?.toEpochMilliseconds(), if (p.approximate) 1 else 0,
    )

    private fun placeOf(r: PlaceRow) = Place(
        id = r.id, name = r.name, nameAr = r.name_ar, nameEn = r.name_en,
        kind = runCatching { PlaceKind.valueOf(r.kind) }.getOrDefault(PlaceKind.OTHER),
        point = GeoPoint(r.lat, r.lon), source = PlaceSource.valueOf(r.source), sourceId = r.source_id,
        verifiedAt = r.verified_at?.let(Instant::fromEpochMilliseconds), notes = r.notes, color = r.color,
        favorite = r.favorite != 0L, createdAt = Instant.fromEpochMilliseconds(r.created_at),
        openedAt = r.opened_at?.let(Instant::fromEpochMilliseconds), approximate = r.approximate != 0L,
    )
}
