package com.perfecta.badiya.domain.navigation

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class Language { AR, EN }
enum class Units { METRIC, IMPERIAL }

/** A number and its unit, kept apart so screens can style them separately. */
data class Quantity(val value: String, val unit: String) {
    override fun toString() = "$value $unit"
}

/** Formats distances, speeds and durations the same way on both platforms. */
object Format {
    fun distance(meters: Double, lang: Language = Language.AR, units: Units = Units.METRIC): Quantity {
        if (units == Units.IMPERIAL) {
            val feet = meters * 3.28084
            return if (feet < 1000) Quantity(feet.roundToInt().toString(), if (lang == Language.AR) "قدم" else "ft")
            else Quantity(oneDecimalOrInt(meters / 1609.344), if (lang == Language.AR) "ميل" else "mi")
        }
        return if (meters < 1000) Quantity((meters / 10).roundToInt().times(10).toString(), if (lang == Language.AR) "م" else "m")
        else Quantity(oneDecimalOrInt(meters / 1000.0), if (lang == Language.AR) "كم" else "km")
    }

    fun speed(metersPerSecond: Double, lang: Language = Language.AR, units: Units = Units.METRIC): Quantity =
        if (units == Units.IMPERIAL) Quantity((metersPerSecond * 2.23694).roundToInt().toString(), if (lang == Language.AR) "ميل/س" else "mph")
        else Quantity((metersPerSecond * 3.6).roundToInt().toString(), if (lang == Language.AR) "كم/س" else "km/h")

    /** Download and storage sizes with Western digits (the platforms' formatters use Arabic-Indic digits in Arabic). */
    fun size(bytes: Long, lang: Language = Language.AR): Quantity {
        val ar = lang == Language.AR
        val b = bytes.coerceAtLeast(0)
        return when {
            b < 1_000_000 -> Quantity(((b + 999) / 1000).coerceAtLeast(if (b > 0) 1 else 0).toString(), if (ar) "كيلوبايت" else "KB")
            b < 1_000_000_000 -> Quantity(((b + 500_000) / 1_000_000).toString(), if (ar) "ميغابايت" else "MB")
            else -> Quantity(oneDecimalOrInt(b / 1e9).removeSuffix(".0"), if (ar) "غيغابايت" else "GB")
        }
    }

    /** h:mm:ss for elapsed time. */
    fun clock(totalSeconds: Long): String {
        val s = abs(totalSeconds)
        val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
        return "$h:${m.toString().padStart(2, '0')}:${sec.toString().padStart(2, '0')}"
    }

    /** Rough durations: "6 دقائق", "1 س 20 د". */
    fun duration(totalSeconds: Long, lang: Language = Language.AR): String {
        val minutes = ((totalSeconds + 59) / 60).coerceAtLeast(1)
        if (minutes < 60) return if (lang == Language.AR) "$minutes ${arabicMinutes(minutes)}" else "$minutes min"
        val h = minutes / 60; val m = minutes % 60
        return if (lang == Language.AR) (if (m == 0L) "$h س" else "$h س $m د") else (if (m == 0L) "$h h" else "$h h $m min")
    }

    private fun arabicMinutes(n: Long) = when {
        n == 1L -> "دقيقة"
        n == 2L -> "دقيقتان"
        n in 3..10 -> "دقائق"
        else -> "دقيقة"
    }

    private fun oneDecimalOrInt(v: Double): String =
        if (v >= 100) v.roundToLong().toString() else ((v * 10).roundToLong() / 10.0).let {
            if (it == it.toLong().toDouble()) "${it.toLong()}.0" else it.toString()
        }
}
