package com.perfecta.badiya.domain.car

import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.navigation.GoTo
import com.perfecta.badiya.domain.navigation.GoToStatus
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

data class ParkedCar(
    val point: GeoPoint,
    val accuracyM: Double,
    val savedAt: Instant,
    /** The track being recorded when the car was saved, and its point index at that moment. */
    val trackId: String? = null,
    val fromSeq: Long? = null,
)

interface CarRepository {
    fun observe(): Flow<ParkedCar?>
    suspend fun save(car: ParkedCar)
    suspend fun clear()
}

data class CarGuidance(val car: ParkedCar, val goTo: GoToStatus, val walkingSeconds: Long)

/** Where is my car, from here (CAR-02, CAR-03). */
fun carGuidance(car: ParkedCar, user: GeoPoint, headingDeg: Double?): CarGuidance {
    val status = GoTo(car.point, user).status(user, headingDeg, null, GoTo.WALKING_SPEED_MPS)
    return CarGuidance(car, status, status.etaSeconds ?: 0)
}
