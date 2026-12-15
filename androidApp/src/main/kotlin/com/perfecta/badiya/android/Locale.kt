package com.perfecta.badiya.android

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import com.perfecta.badiya.domain.navigation.Language
import java.util.Locale

/** The app's own language choice (APP-01). Android 13+ stores it per app; older versions apply it here. */
fun applyAppLanguage(context: Context, language: Language?) {
    val tag = when (language) { null -> null; Language.AR -> "ar"; Language.EN -> "en" }
    if (Build.VERSION.SDK_INT >= 33) {
        context.getSystemService(LocaleManager::class.java).applicationLocales =
            if (tag == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
    } else {
        (context as? Activity)?.recreate()
    }
}

/** Below Android 13, wraps the activity context in the chosen locale. */
fun localized(base: Context): Context {
    if (Build.VERSION.SDK_INT >= 33) return base
    val tag = base.getSharedPreferences("badiya", Context.MODE_PRIVATE).getString("language", null) ?: return base
    val locale = if (tag == "AR") Locale.forLanguageTag("ar") else Locale.forLanguageTag("en")
    Locale.setDefault(locale)
    val config = Configuration(base.resources.configuration).apply { setLocale(locale); setLayoutDirection(locale) }
    return base.createConfigurationContext(config)
}
