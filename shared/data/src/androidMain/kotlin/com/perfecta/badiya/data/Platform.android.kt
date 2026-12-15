package com.perfecta.badiya.data

import android.content.Context
import android.icu.util.IslamicCalendar
import android.icu.util.ULocale
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import androidx.sqlite.db.SupportSQLiteDatabase
import com.perfecta.badiya.data.db.BadiyaDatabase
import com.perfecta.badiya.domain.ports.HijriCalendar
import com.perfecta.badiya.domain.ports.HijriDate
import com.russhwolf.settings.Settings
import com.russhwolf.settings.SharedPreferencesSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.datetime.LocalDate
import java.util.Calendar
import java.util.TimeZone

fun androidDatabase(context: Context): BadiyaDatabase = createDatabase(
    AndroidSqliteDriver(BadiyaDatabase.Schema, context, "badiya.db", callback = object : AndroidSqliteDriver.Callback(BadiyaDatabase.Schema) {
        override fun onOpen(db: SupportSQLiteDatabase) {
            db.setForeignKeyConstraintsEnabled(true)
            // Write-ahead logging: a point is durable once the insert returns (TRK-02).
            db.enableWriteAheadLogging()
        }
    })
)

fun androidSettings(context: Context): Settings =
    SharedPreferencesSettings(context.getSharedPreferences("badiya", Context.MODE_PRIVATE))

fun androidHttpClient(): HttpClient = HttpClient(OkHttp)

/** Umm al-Qura calendar from ICU (API 24+). */
class IcuHijriCalendar : HijriCalendar {
    override fun toHijri(date: LocalDate): HijriDate {
        val cal = IslamicCalendar(ULocale("ar@calendar=islamic-umalqura"))
        cal.calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
        cal.timeZone = android.icu.util.TimeZone.getTimeZone("UTC")
        val greg = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear(); set(date.year, date.month.ordinal, date.day, 12, 0)
        }
        cal.timeInMillis = greg.timeInMillis
        return HijriDate(cal.get(IslamicCalendar.YEAR), cal.get(IslamicCalendar.MONTH) + 1, cal.get(IslamicCalendar.DAY_OF_MONTH))
    }
}
