package com.perfecta.badiya.domain.text

/** Arabic text helpers used by search and by the coordinate parser. */
object ArabicText {
    /** True when the text has at least one Arabic letter. */
    fun hasArabic(s: String?): Boolean = s != null && s.any { it in '\u0600'..'\u06FF' || it in '\u0750'..'\u077F' || it in '\uFB50'..'\uFDFF' || it in '\uFE70'..'\uFEFF' }

    private const val ARABIC_INDIC_ZERO = '٠'
    private const val PERSIAN_ZERO = '۰'

    /** Converts Arabic-Indic and Persian digits and Arabic separators to ASCII. */
    fun normalizeDigits(s: String): String = buildString(s.length) {
        for (c in s) {
            append(
                when (c) {
                    in '٠'..'٩' -> '0' + (c - ARABIC_INDIC_ZERO)
                    in '۰'..'۹' -> '0' + (c - PERSIAN_ZERO)
                    '٫' -> '.' // Arabic decimal separator
                    '٬', '،' -> ',' // Arabic thousands separator, Arabic comma
                    '؛' -> ';'
                    else -> c
                }
            )
        }
    }

    /**
     * Folds text for search: removes diacritics and tatweel, unifies alef, ya, ta marbuta
     * and hamza carriers, lower-cases Latin, and collapses spaces.
     */
    fun fold(s: String): String {
        val out = StringBuilder(s.length)
        for (c in normalizeDigits(s)) {
            when (c) {
                in 'ً'..'ٟ', 'ٰ', 'ـ' -> Unit // tashkeel, superscript alef, tatweel
                'آ', 'أ', 'إ', 'ٱ' -> out.append('ا') // آ أ إ ٱ -> ا
                'ى' -> out.append('ي') // ى -> ي
                'ة' -> out.append('ه') // ة -> ه
                'ؤ' -> out.append('و') // ؤ -> و
                'ئ' -> out.append('ي') // ئ -> ي
                else -> out.append(c.lowercaseChar())
            }
        }
        return out.toString().trim().replace(Regex("\\s+"), " ")
    }

    fun containsArabic(s: String): Boolean = s.any { it in '؀'..'ۿ' }
}
