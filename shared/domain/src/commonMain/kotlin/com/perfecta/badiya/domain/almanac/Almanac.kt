package com.perfecta.badiya.domain.almanac

import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.ports.HijriCalendar
import com.perfecta.badiya.domain.ports.HijriDate
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

data class Today(
    val date: LocalDate,
    val weekdayAr: String,
    val hijri: HijriDate,
    val tali: SpanPosition,
    val season: SpanPosition,
    val astronomicalSeason: SpanPosition,
    val prayers: PrayerSchedule,
    val moon: MoonInfo,
    val daysToSuhail: Int,
    val dururDay: Int,
)

/** Everything the compass header and the calendar's Today tab show (CMP-03..05, SKY-01). */
class GetToday(private val hijri: HijriCalendar, private val prayers: PrayerTimesCalculator = PrayerTimesCalculator()) {
    operator fun invoke(now: Instant, location: GeoPoint, zone: TimeZone): Today {
        val date = now.toLocalDateTime(zone).date
        val h = hijri.toHijri(date)
        return Today(
            date = date,
            weekdayAr = WEEKDAYS_AR.getValue(date.dayOfWeek),
            hijri = h,
            tali = Anwa.TAWALI.at(date),
            season = Anwa.SEASONS.at(date),
            astronomicalSeason = Anwa.ASTRONOMICAL.at(date),
            prayers = prayers.compute(date, location, zone, ramadan = h.month == 9),
            moon = Moon.at(now),
            daysToSuhail = Anwa.TAWALI.daysUntil(date, Anwa.SUHAIL),
            dururDay = Anwa.durur(date),
        )
    }

    companion object {
        val WEEKDAYS_AR = mapOf(
            DayOfWeek.SATURDAY to "السبت", DayOfWeek.SUNDAY to "الأحد", DayOfWeek.MONDAY to "الاثنين",
            DayOfWeek.TUESDAY to "الثلاثاء", DayOfWeek.WEDNESDAY to "الأربعاء", DayOfWeek.THURSDAY to "الخميس",
            DayOfWeek.FRIDAY to "الجمعة",
        )
    }
}
