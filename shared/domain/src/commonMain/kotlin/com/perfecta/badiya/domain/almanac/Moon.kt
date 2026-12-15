package com.perfecta.badiya.domain.almanac

import com.perfecta.badiya.domain.geo.Geo
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.time.Instant

enum class MoonPhase(val arabic: String, val english: String) {
    NEW("محاق", "New moon"),
    WAXING_CRESCENT("هلال أول الشهر", "Waxing crescent"),
    FIRST_QUARTER("تربيع أول", "First quarter"),
    WAXING_GIBBOUS("أحدب متزايد", "Waxing gibbous"),
    FULL("بدر", "Full moon"),
    WANING_GIBBOUS("أحدب متناقص", "Waning gibbous"),
    LAST_QUARTER("تربيع ثانٍ", "Last quarter"),
    WANING_CRESCENT("هلال آخر الشهر", "Waning crescent"),
}

data class MoonInfo(val ageDays: Double, val illumination: Double, val phase: MoonPhase, val mansion: String, val mansionIndex: Int, val daysToNewMoon: Double)

object Moon {
    const val SYNODIC_MONTH = 29.530588853
    private const val REFERENCE_NEW_MOON_JD = 2451550.26

    /** The 28 lunar mansions, from الشرطان. Pending expert review. */
    val MANSIONS = listOf(
        "الشرطان", "البطين", "الثريا", "الدبران", "الهقعة", "الهنعة", "الذراع", "النثرة",
        "الطرف", "الجبهة", "الزبرة", "الصرفة", "العواء", "السماك", "الغفر", "الزبانى",
        "الإكليل", "القلب", "الشولة", "النعائم", "البلدة", "سعد الذابح", "سعد بلع", "سعد السعود",
        "سعد الأخبية", "الفرغ المقدم", "الفرغ المؤخر", "الرشاء",
    )

    /** Tropical longitude where the first mansion begins today (the stars of الشرطان, shifted by precession). */
    const val MANSION_ORIGIN_DEG = 25.0

    fun at(t: Instant): MoonInfo {
        val jd = Astro.julianDay(t)
        val age = ((jd - REFERENCE_NEW_MOON_JD) % SYNODIC_MONTH).let { if (it < 0) it + SYNODIC_MONTH else it }
        val illumination = (1 - cos(2 * PI * age / SYNODIC_MONTH)) / 2
        val phase = when {
            age < 1.0 || age > SYNODIC_MONTH - 1.0 -> MoonPhase.NEW
            age < 6.4 -> MoonPhase.WAXING_CRESCENT
            age < 8.4 -> MoonPhase.FIRST_QUARTER
            age < 13.8 -> MoonPhase.WAXING_GIBBOUS
            age < 15.8 -> MoonPhase.FULL
            age < 21.1 -> MoonPhase.WANING_GIBBOUS
            age < 23.1 -> MoonPhase.LAST_QUARTER
            else -> MoonPhase.WANING_CRESCENT
        }
        val lon = Astro.moonLongitude(jd)
        val idx = floor(Geo.normalize(lon - MANSION_ORIGIN_DEG) / (360.0 / 28)).toInt() % 28
        return MoonInfo(age, illumination, phase, MANSIONS[idx], idx, SYNODIC_MONTH - age)
    }
}
