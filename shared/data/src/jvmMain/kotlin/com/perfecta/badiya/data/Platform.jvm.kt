package com.perfecta.badiya.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.perfecta.badiya.data.db.BadiyaDatabase
import com.perfecta.badiya.domain.ports.HijriCalendar
import com.perfecta.badiya.domain.ports.HijriDate
import kotlinx.datetime.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

/** In-memory database for tests and tools. */
fun inMemoryDatabase(): BadiyaDatabase =
    createDatabase(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { BadiyaDatabase.Schema.create(it) })

/** java.time's Hijrah calendar is Umm al-Qura. */
class JavaHijriCalendar : HijriCalendar {
    override fun toHijri(date: LocalDate): HijriDate {
        val h = HijrahDate.from(java.time.LocalDate.of(date.year, date.month.ordinal + 1, date.day))
        return HijriDate(h.get(ChronoField.YEAR), h.get(ChronoField.MONTH_OF_YEAR), h.get(ChronoField.DAY_OF_MONTH))
    }
}
