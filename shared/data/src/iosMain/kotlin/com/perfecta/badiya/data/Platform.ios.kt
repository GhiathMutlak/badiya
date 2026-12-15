package com.perfecta.badiya.data

import app.cash.sqldelight.driver.native.NativeSqliteDriver
import com.perfecta.badiya.data.db.BadiyaDatabase
import com.perfecta.badiya.domain.ports.HijriCalendar
import com.perfecta.badiya.domain.ports.HijriDate
import com.russhwolf.settings.NSUserDefaultsSettings
import com.russhwolf.settings.Settings
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import kotlinx.datetime.LocalDate
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarIdentifierGregorian
import platform.Foundation.NSCalendarIdentifierIslamicUmmAlQura
import platform.Foundation.NSCalendarUnitDay
import platform.Foundation.NSCalendarUnitMonth
import platform.Foundation.NSCalendarUnitYear
import platform.Foundation.NSDateComponents
import platform.Foundation.NSTimeZone
import platform.Foundation.NSUserDefaults
import platform.Foundation.timeZoneWithName

fun iosDatabase(): BadiyaDatabase = createDatabase(NativeSqliteDriver(BadiyaDatabase.Schema, "badiya.db"))

fun iosSettings(): Settings = NSUserDefaultsSettings(NSUserDefaults.standardUserDefaults)

fun iosHttpClient(): HttpClient = HttpClient(Darwin)

class FoundationHijriCalendar : HijriCalendar {
    override fun toHijri(date: LocalDate): HijriDate {
        val utc = NSTimeZone.timeZoneWithName("UTC")!!
        val greg = NSCalendar(calendarIdentifier = NSCalendarIdentifierGregorian)!!.apply { timeZone = utc }
        val comps = NSDateComponents().apply { year = date.year.toLong(); month = (date.month.ordinal + 1).toLong(); day = date.day.toLong(); hour = 12L }
        val nsDate = greg.dateFromComponents(comps)!!
        val hijri = NSCalendar(calendarIdentifier = NSCalendarIdentifierIslamicUmmAlQura)!!.apply { timeZone = utc }
        val h = hijri.components(NSCalendarUnitYear or NSCalendarUnitMonth or NSCalendarUnitDay, fromDate = nsDate)
        return HijriDate(h.year.toInt(), h.month.toInt(), h.day.toInt())
    }
}
