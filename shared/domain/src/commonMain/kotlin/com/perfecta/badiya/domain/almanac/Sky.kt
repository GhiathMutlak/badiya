package com.perfecta.badiya.domain.almanac

import com.perfecta.badiya.domain.geo.Geo
import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.navigation.Cardinal
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.time.Instant

/** A bright star with its traditional Arabic name; J2000 coordinates. */
data class Star(val nameAr: String, val nameEn: String, val raHours: Double, val decDeg: Double, val magnitude: Double, val noteAr: String? = null)

data class HorizontalPosition(val altitudeDeg: Double, val azimuthDeg: Double) {
    val cardinal: Cardinal get() = Cardinal.of(azimuthDeg)
    val visible: Boolean get() = altitudeDeg > 0
}

object Sky {
    private fun ra(h: Int, m: Int, s: Double) = h + m / 60.0 + s / 3600.0
    private fun dec(d: Int, m: Int, s: Int) = (if (d < 0) -1 else 1) * (kotlin.math.abs(d) + m / 60.0 + s / 3600.0)

    val STARS: List<Star> = listOf(
        Star("الشعرى اليمانية", "Sirius", ra(6, 45, 8.9), dec(-16, 42, 58), -1.46, "ألمع نجوم السماء، طلوعها فجراً يشتد معه الحر"),
        Star("سهيل", "Canopus", ra(6, 23, 57.1), dec(-52, 41, 44), -0.74, "طلوعه في أواخر الصيف إيذان بانكسار الحر"),
        Star("السماك الرامح", "Arcturus", ra(14, 15, 39.7), dec(19, 10, 57), -0.05),
        Star("النسر الواقع", "Vega", ra(18, 36, 56.3), dec(38, 47, 1), 0.03),
        Star("العيوق", "Capella", ra(5, 16, 41.4), dec(45, 59, 53), 0.08),
        Star("رجل الجوزاء", "Rigel", ra(5, 14, 32.3), dec(-8, 12, 6), 0.13),
        Star("الشعرى الشامية", "Procyon", ra(7, 39, 18.1), dec(5, 13, 30), 0.34, "أحد الكلبين، أختها الشعرى اليمانية"),
        Star("منكب الجوزاء", "Betelgeuse", ra(5, 55, 10.3), dec(7, 24, 25), 0.5),
        Star("آخر النهر", "Achernar", ra(1, 37, 42.8), dec(-57, 14, 12), 0.46),
        Star("النسر الطائر", "Altair", ra(19, 50, 47.0), dec(8, 52, 6), 0.77),
        Star("الدبران", "Aldebaran", ra(4, 35, 55.2), dec(16, 30, 33), 0.85, "يتبع الثريا، ومنه اسمه"),
        Star("قلب العقرب", "Antares", ra(16, 29, 24.4), dec(-26, 25, 55), 1.06),
        Star("السماك الأعزل", "Spica", ra(13, 25, 11.6), dec(-11, 9, 41), 0.98),
        Star("رأس التوأم المؤخر", "Pollux", ra(7, 45, 18.9), dec(28, 1, 34), 1.14),
        Star("فم الحوت", "Fomalhaut", ra(22, 57, 39.0), dec(-29, 37, 20), 1.16),
        Star("ذنب الدجاجة", "Deneb", ra(20, 41, 25.9), dec(45, 16, 49), 1.25),
        Star("قلب الأسد", "Regulus", ra(10, 8, 22.3), dec(11, 58, 2), 1.35),
        Star("رأس التوأم المقدم", "Castor", ra(7, 34, 35.9), dec(31, 53, 18), 1.58),
        Star("الثريا", "Pleiades", ra(3, 47, 29.0), dec(24, 6, 18), 1.6, "عنقود نجمي يسمى النجم عند العرب، طلوعها فجراً يعلن القيظ"),
        Star("الجدي", "Polaris", ra(2, 31, 49.1), dec(89, 15, 51), 1.98, "ثابت في الشمال، دليل السراة"),
        Star("سرة الفرس", "Alpheratz", ra(0, 8, 23.3), dec(29, 5, 26), 2.06),
        Star("الدبّ", "Dubhe", ra(11, 3, 43.7), dec(61, 45, 3), 1.79),
        Star("المرزم", "Bellatrix", ra(5, 25, 7.9), dec(6, 20, 59), 1.64),
        Star("النطاق", "Alnilam", ra(5, 36, 12.8), dec(-1, 12, 7), 1.69),
        Star("المنطقة الغربية", "Mintaka", ra(5, 32, 0.4), dec(0, -17, 57), 2.23),
        Star("المنطقة الشرقية", "Alnitak", ra(5, 40, 45.5), dec(-1, 56, 34), 1.77),
    )

    /** Constellation lines as pairs of star English names. */
    val LINES: List<Pair<String, String>> = listOf(
        "Betelgeuse" to "Alnitak", "Bellatrix" to "Mintaka", "Mintaka" to "Alnilam", "Alnilam" to "Alnitak",
        "Alnitak" to "Rigel", "Betelgeuse" to "Bellatrix", "Castor" to "Pollux",
    )

    fun position(star: Star, observer: GeoPoint, t: Instant): HorizontalPosition =
        position(star.raHours, star.decDeg, observer, t)

    fun position(raHours: Double, decDeg: Double, observer: GeoPoint, t: Instant): HorizontalPosition {
        val lst = Geo.normalize(Astro.gmstDeg(Astro.julianDay(t)) + observer.lon)
        val h = Geo.toRad(Geo.normalize(lst - raHours * 15.0))
        val phi = Geo.toRad(observer.lat); val d = Geo.toRad(decDeg)
        val alt = asin(sin(phi) * sin(d) + cos(phi) * cos(d) * cos(h))
        val az = atan2(-sin(h) * cos(d), cos(phi) * sin(d) - sin(phi) * cos(d) * cos(h))
        return HorizontalPosition(Geo.toDeg(alt), Geo.normalize(Geo.toDeg(az)))
    }

    fun visibleStars(observer: GeoPoint, t: Instant): List<Pair<Star, HorizontalPosition>> =
        STARS.map { it to position(it, observer, t) }.filter { it.second.visible }.sortedBy { it.first.magnitude }
}
