@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.perfecta.badiya.android.platform

import com.perfecta.badiya.domain.ports.Fix
import com.perfecta.badiya.domain.ports.Heading
import com.perfecta.badiya.domain.ports.HeadingSource
import com.perfecta.badiya.domain.ports.LocationSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

enum class GpsQuality { STRONG, WEAK, LOST, OFF }

/**
 * One shared subscription to GNSS and the compass for all screens. Sensors run
 * only while a screen collects (and stop 5 s after the last one leaves).
 */
class LocationHub(private val location: LocationSource, heading: HeadingSource, scope: CoroutineScope) {
    private val permission = MutableStateFlow(0)
    private val last = MutableStateFlow<Fix?>(null)

    init { scope.launch { location.lastKnown()?.let { if (last.value == null) last.value = it } } }

    /** Call after the user grants location permission, to restart the subscription. */
    fun onPermissionChanged() { permission.value++ }

    val fix: StateFlow<Fix?> = permission.flatMapLatest { location.fixes.catch { } }
        .onEach { last.value = it }
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), null)

    /** The latest fix, even an old one, for screens that only need a position. */
    val lastFix: StateFlow<Fix?> = last.asStateFlow()

    val heading: StateFlow<Heading?> = heading.headings.catch { }
        .stateIn(scope, SharingStarted.WhileSubscribed(2_000), null)

    val quality: StateFlow<GpsQuality> = combine(fix, permission) { f, _ -> qualityOf(f) }
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), GpsQuality.LOST)

    private fun qualityOf(f: Fix?): GpsQuality = when {
        f == null -> GpsQuality.LOST
        Clock.System.now() - f.time > 30.seconds -> GpsQuality.LOST
        f.accuracyM <= 15 -> GpsQuality.STRONG
        else -> GpsQuality.WEAK
    }

    @Suppress("unused") private val keep = flowOf(Unit)
}
