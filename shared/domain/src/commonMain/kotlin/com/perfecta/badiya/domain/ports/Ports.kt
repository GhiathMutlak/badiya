package com.perfecta.badiya.domain.ports

import com.perfecta.badiya.domain.geo.GeoPoint
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/** One GNSS fix, as delivered by the platform. */
data class Fix(
    val point: GeoPoint,
    val time: Instant,
    val accuracyM: Double,
    val altitudeM: Double? = null,
    val speedMps: Double? = null,
    val bearingDeg: Double? = null,
)

/** Implemented natively: Fused Location Provider on Android, Core Location on iOS. */
interface LocationSource {
    val fixes: Flow<Fix>
    /** The most recent fix even if old; null if none since install. */
    suspend fun lastKnown(): Fix?
}

data class Heading(val trueDeg: Double, val accuracy: HeadingAccuracy)
enum class HeadingAccuracy { HIGH, MEDIUM, LOW, UNRELIABLE }

/** Implemented natively from the rotation-vector sensor or CLHeading. */
interface HeadingSource {
    val headings: Flow<Heading>
}

data class HijriDate(val year: Int, val month: Int, val day: Int) {
    val monthNameArabic: String get() = HIJRI_MONTHS_AR[month - 1]
    companion object {
        val HIJRI_MONTHS_AR = listOf(
            "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
            "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة",
        )
    }
}

/** Umm al-Qura calendar, delegated to the platform's own implementation. */
interface HijriCalendar {
    fun toHijri(date: LocalDate): HijriDate
}

/** Downloads a pack file; implemented with WorkManager / background URLSession. */
interface PackDownloader {
    fun enqueue(packId: String, url: String, sha256: String, bytes: Long)
    fun cancel(packId: String)
}
