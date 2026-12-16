package com.perfecta.badiya.android.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import com.perfecta.badiya.domain.almanac.Prayer
import com.perfecta.badiya.domain.almanac.YearSpan
import com.perfecta.badiya.domain.navigation.Cardinal
import com.perfecta.badiya.domain.navigation.Format
import com.perfecta.badiya.domain.navigation.Language
import com.perfecta.badiya.domain.navigation.Quantity
import com.perfecta.badiya.domain.navigation.RelativeDirection
import com.perfecta.badiya.domain.places.PlaceCategory
import com.perfecta.badiya.domain.places.PlaceKind
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import java.util.Locale
import kotlin.time.Instant

/** UI language follows the app locale (APP-01). */
fun appLanguage(locale: Locale = Locale.getDefault()): Language = if (locale.language == "ar") Language.AR else Language.EN

@Composable @ReadOnlyComposable
fun lang(): Language = appLanguage(LocalConfiguration.current.locales[0])

@Composable @ReadOnlyComposable fun Cardinal.label() = if (lang() == Language.AR) arabic else english
@Composable @ReadOnlyComposable fun RelativeDirection.label() = if (lang() == Language.AR) arabic else english
@Composable @ReadOnlyComposable fun PlaceKind.label() = if (lang() == Language.AR) arabic else english
@Composable @ReadOnlyComposable fun PlaceCategory.label() = if (lang() == Language.AR) arabic else english
@Composable @ReadOnlyComposable fun Prayer.label() = if (lang() == Language.AR) arabic else english
@Composable @ReadOnlyComposable fun YearSpan.label() = if (lang() == Language.AR) name else nameEn

@Composable @ReadOnlyComposable fun distance(m: Double): Quantity = Format.distance(m, lang())
@Composable @ReadOnlyComposable fun speed(mps: Double): Quantity = Format.speed(mps, lang())
/** Download sizes with Western digits; Android's own formatter writes Arabic-Indic digits in Arabic. */
@Composable @ReadOnlyComposable fun sizeText(bytes: Long): String = Format.size(bytes, lang()).let { "⁦${it.value}⁩ ${it.unit}" }

private val AR_MONTHS = listOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")
private val EN_MONTHS = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")

@Composable @ReadOnlyComposable
fun gregorian(d: LocalDate): String =
    if (lang() == Language.AR) "${d.day} ${AR_MONTHS[d.month.ordinal]} ${d.year}" else "${d.day} ${EN_MONTHS[d.month.ordinal]} ${d.year}"

/** 12-hour clock without AM/PM, as used across the design ("2:51"). */
fun clock12(t: Instant, zone: TimeZone = TimeZone.currentSystemDefault()): String {
    val l = t.toLocalDateTime(zone)
    val h = (l.hour % 12).let { if (it == 0) 12 else it }
    return "$h:${l.minute.toString().padStart(2, '0')}"
}

private val HIJRI_EN = listOf("Muharram", "Safar", "Rabi' al-Awwal", "Rabi' al-Akhir", "Jumada al-Ula", "Jumada al-Akhirah",
    "Rajab", "Sha'ban", "Ramadan", "Shawwal", "Dhu al-Qa'dah", "Dhu al-Hijjah")

@Composable @ReadOnlyComposable
fun hijri(h: com.perfecta.badiya.domain.ports.HijriDate, withYear: Boolean = true): String {
    val month = if (lang() == Language.AR) h.monthNameArabic else HIJRI_EN[h.month - 1]
    return if (withYear) "${h.day} $month ${h.year}" else "${h.day} $month"
}

@Composable @ReadOnlyComposable
fun weekday(t: com.perfecta.badiya.domain.almanac.Today): String =
    if (lang() == Language.AR) t.weekdayAr else t.date.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
