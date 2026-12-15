package com.perfecta.badiya.data

import com.perfecta.badiya.domain.coordinates.CoordinateFormat
import com.perfecta.badiya.domain.navigation.Language
import com.perfecta.badiya.domain.navigation.Units
import com.perfecta.badiya.domain.settings.AppSettings
import com.perfecta.badiya.domain.settings.SettingsRepository
import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** App settings over the platform key-value store (SharedPreferences / NSUserDefaults). */
class SettingsStore(private val store: Settings) : SettingsRepository {
    private val state = MutableStateFlow(read())
    override val settings: StateFlow<AppSettings> = state.asStateFlow()

    override suspend fun current(): AppSettings = state.value

    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        state.update { old -> transform(old).also(::write) }
    }

    /** Small values that are not settings: the cached catalog, the last map camera. */
    fun getString(key: String): String? = store.getStringOrNull(key)
    fun putString(key: String, value: String) = store.putString(key, value)

    private fun read() = AppSettings(
        language = store.getStringOrNull(LANGUAGE)?.let { runCatching { Language.valueOf(it) }.getOrNull() },
        units = store.getStringOrNull(UNITS)?.let { runCatching { Units.valueOf(it) }.getOrNull() } ?: Units.METRIC,
        coordinateFormat = store.getStringOrNull(FORMAT)?.let { runCatching { CoordinateFormat.valueOf(it) }.getOrNull() } ?: CoordinateFormat.DECIMAL,
        keepScreenOn = store.getBoolean(SCREEN_ON, true),
        offTrackAlertM = store.getInt(OFF_TRACK, 100),
        onboardingDone = store.getBoolean(ONBOARDED, false),
    )

    private fun write(s: AppSettings) {
        s.language.let { if (it == null) store.remove(LANGUAGE) else store.putString(LANGUAGE, it.name) }
        store.putString(UNITS, s.units.name)
        store.putString(FORMAT, s.coordinateFormat.name)
        store.putBoolean(SCREEN_ON, s.keepScreenOn)
        store.putInt(OFF_TRACK, s.offTrackAlertM)
        store.putBoolean(ONBOARDED, s.onboardingDone)
    }

    private companion object {
        const val LANGUAGE = "language"; const val UNITS = "units"; const val FORMAT = "coordinate_format"
        const val SCREEN_ON = "keep_screen_on"; const val OFF_TRACK = "off_track_alert_m"; const val ONBOARDED = "onboarding_done"
    }
}
