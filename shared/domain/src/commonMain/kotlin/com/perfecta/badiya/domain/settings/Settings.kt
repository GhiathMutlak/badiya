package com.perfecta.badiya.domain.settings

import com.perfecta.badiya.domain.coordinates.CoordinateFormat
import com.perfecta.badiya.domain.navigation.Language
import com.perfecta.badiya.domain.navigation.Units
import kotlinx.coroutines.flow.Flow

data class AppSettings(
    /** null follows the device language. */
    val language: Language? = null,
    val units: Units = Units.METRIC,
    val coordinateFormat: CoordinateFormat = CoordinateFormat.DECIMAL,
    val keepScreenOn: Boolean = true,
    val offTrackAlertM: Int = 100,
    val onboardingDone: Boolean = false,
)

/** Pro is off until a legal payment route exists (APP-05). */
data class FeatureFlags(val proEnabled: Boolean = false)

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun current(): AppSettings
    suspend fun update(transform: (AppSettings) -> AppSettings)
}
