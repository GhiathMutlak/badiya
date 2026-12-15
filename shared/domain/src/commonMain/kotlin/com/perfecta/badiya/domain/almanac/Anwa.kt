package com.perfecta.badiya.domain.almanac

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * A named span of the year that starts on the same Gregorian day every year.
 * Day numbers are 1-based: "اليوم 3 من 13".
 */
data class YearSpan(val name: String, val nameEn: String, val startMonth: Int, val startDay: Int)

data class SpanPosition(val span: YearSpan, val start: LocalDate, val dayNumber: Int, val lengthDays: Int, val next: YearSpan, val nextStart: LocalDate) {
    val daysUntilNext: Int get() = lengthDays - dayNumber + 1
    val progress: Double get() = dayNumber.toDouble() / lengthDays
}

/** Finds where a date falls in a cyclic table of yearly spans. */
class YearCycle(val spans: List<YearSpan>) {
    fun at(date: LocalDate): SpanPosition {
        val starts = (date.year - 1..date.year + 1).flatMap { y ->
            spans.mapIndexed { i, s -> Triple(i, s, LocalDate(y, s.startMonth, s.startDay)) }
        }.sortedBy { it.third }
        val idx = starts.indexOfLast { it.third <= date }
        val (i, span, start) = starts[idx]
        val nextStart = starts[idx + 1].third
        val next = spans[(i + 1) % spans.size]
        return SpanPosition(span, start, start.daysUntil(date) + 1, start.daysUntil(nextStart), next, nextStart)
    }

    /** Days from [date] until [span] next begins (0 on its first day). */
    fun daysUntil(date: LocalDate, span: YearSpan): Int {
        val thisYear = LocalDate(date.year, span.startMonth, span.startDay)
        val start = if (thisYear >= date) thisYear else LocalDate(date.year + 1, span.startMonth, span.startDay)
        return date.daysUntil(start)
    }
}

/**
 * Traditional Gulf calendar tables. NOTE: pending review by a local expert
 * before release (SRS 6.3); dates follow the common Najdi reckoning.
 */
object Anwa {
    /** The 28 tawali' (الطوالع), each about 13 days; الصرفة has 14. */
    val TAWALI = YearCycle(listOf(
        YearSpan("الشرطان", "Al-Sharatan", 5, 12), YearSpan("البطين", "Al-Butain", 5, 25),
        YearSpan("الثريا", "Al-Thurayya", 6, 7), YearSpan("الدبران", "Al-Dabaran", 6, 20),
        YearSpan("الهقعة", "Al-Haq'a", 7, 3), YearSpan("الهنعة", "Al-Han'a", 7, 16),
        YearSpan("الذراع", "Al-Dhira'", 7, 29), YearSpan("النثرة", "Al-Nathra", 8, 11),
        YearSpan("الطرف", "Al-Tarf", 8, 24), YearSpan("الجبهة", "Al-Jabha", 9, 6),
        YearSpan("الزبرة", "Al-Zubra", 9, 19), YearSpan("الصرفة", "Al-Sarfa", 10, 2),
        YearSpan("العواء", "Al-Awwa", 10, 16), YearSpan("السماك", "Al-Simak", 10, 29),
        YearSpan("الغفر", "Al-Ghafr", 11, 11), YearSpan("الزبانى", "Al-Zubana", 11, 24),
        YearSpan("الإكليل", "Al-Iklil", 12, 7), YearSpan("القلب", "Al-Qalb", 12, 20),
        YearSpan("الشولة", "Al-Shawla", 1, 2), YearSpan("النعائم", "Al-Na'aim", 1, 15),
        YearSpan("البلدة", "Al-Balda", 1, 28), YearSpan("سعد الذابح", "Sa'd al-Dhabih", 2, 10),
        YearSpan("سعد بلع", "Sa'd Bula'", 2, 23), YearSpan("سعد السعود", "Sa'd al-Su'ud", 3, 8),
        YearSpan("سعد الأخبية", "Sa'd al-Akhbiya", 3, 21), YearSpan("الفرغ المقدم", "Al-Fargh al-Muqaddam", 4, 3),
        YearSpan("الفرغ المؤخر", "Al-Fargh al-Mu'akhkhar", 4, 16), YearSpan("الرشاء", "Al-Rasha", 4, 29),
    ))

    /** Traditional seasons used to plan trips. */
    val SEASONS = YearCycle(listOf(
        YearSpan("الوسم", "Al-Wasm", 10, 16),
        YearSpan("المربعانية", "Al-Murabba'aniya", 12, 7),
        YearSpan("الشبط", "Al-Shabt", 1, 16),
        YearSpan("العقارب", "Al-Aqarib", 2, 11),
        YearSpan("الحميمين", "Al-Hamimain", 3, 22),
        YearSpan("الذراعين", "Al-Dhira'ain", 4, 17),
        YearSpan("الكنة", "Al-Kinna", 5, 13),
        YearSpan("القيظ", "Al-Qaiz", 6, 7),
        YearSpan("الصفري", "Al-Safari", 8, 24),
    ))

    /** Astronomical seasons, starting on their usual dates. */
    val ASTRONOMICAL = YearCycle(listOf(
        YearSpan("الربيع", "Spring", 3, 20), YearSpan("الصيف", "Summer", 6, 21),
        YearSpan("الخريف", "Autumn", 9, 22), YearSpan("الشتاء", "Winter", 12, 21),
    ))

    /** Suhail (Canopus) rises over central Arabia around 24 August. */
    val SUHAIL = YearSpan("طلوع سهيل", "Suhail rising", 8, 24)

    /** Day N of the Durur, counted in tens from Suhail's rising (SKY-04). */
    fun durur(date: LocalDate): Int {
        val thisYear = LocalDate(date.year, 8, 24)
        val start = if (date >= thisYear) thisYear else LocalDate(date.year - 1, 8, 24)
        return start.daysUntil(date) + 1
    }

    @Suppress("unused") private fun touch(d: LocalDate) = d.plus(DatePeriod(days = 1)).minus(DatePeriod(days = 1))
}
