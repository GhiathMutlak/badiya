package com.perfecta.badiya.data

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToOneOrNull
import com.perfecta.badiya.data.db.BadiyaDatabase
import com.perfecta.badiya.domain.car.CarRepository
import com.perfecta.badiya.domain.car.ParkedCar
import com.perfecta.badiya.domain.geo.GeoPoint
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlin.time.Instant

class SqlCarRepository(private val db: BadiyaDatabase, private val io: CoroutineDispatcher = ioDispatcher) : CarRepository {
    override fun observe(): Flow<ParkedCar?> = db.carQueries.getCar().asFlow().mapToOneOrNull(io).map { r ->
        r?.let { ParkedCar(GeoPoint(it.lat, it.lon), it.accuracy_m, Instant.fromEpochMilliseconds(it.saved_at), it.track_id, it.from_seq) }
    }

    override suspend fun save(car: ParkedCar): Unit = withContext(io) {
        db.carQueries.saveCar(car.point.lat, car.point.lon, car.accuracyM, car.savedAt.toEpochMilliseconds(), car.trackId, car.fromSeq)
    }

    override suspend fun clear(): Unit = withContext(io) { db.carQueries.clearCar() }
}
