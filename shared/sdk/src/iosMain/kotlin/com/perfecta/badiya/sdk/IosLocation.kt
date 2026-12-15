package com.perfecta.badiya.sdk

import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.ports.Fix
import com.perfecta.badiya.domain.ports.Heading
import com.perfecta.badiya.domain.ports.HeadingAccuracy
import com.perfecta.badiya.domain.ports.HeadingSource
import com.perfecta.badiya.domain.ports.LocationSource
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import platform.CoreLocation.CLHeading
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLLocationAccuracyBest
import platform.Foundation.NSError
import platform.Foundation.timeIntervalSince1970
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import kotlin.time.Instant

/**
 * Core Location behind the shared ports (CMP-01, TRK-03). Updates run only while
 * something collects; recording also turns on background updates.
 * All CLLocationManager calls happen on the main queue.
 */
@OptIn(ExperimentalForeignApi::class)
class IosLocation : LocationSource, HeadingSource {
    private val manager = CLLocationManager()
    private val fixListeners = mutableSetOf<(Fix) -> Unit>()
    private val headingListeners = mutableSetOf<(Heading) -> Unit>()
    private var last: Fix? = null
    private val _authorized = MutableStateFlow(false)
    val authorized: StateFlow<Boolean> = _authorized

    private val delegate = object : NSObject(), CLLocationManagerDelegateProtocol {
        override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
            didUpdateLocations.filterIsInstance<CLLocation>().forEach { l ->
                val f = l.toFix()
                last = f
                fixListeners.toList().forEach { it(f) }
            }
        }

        override fun locationManager(manager: CLLocationManager, didUpdateHeading: CLHeading) {
            val deg = if (didUpdateHeading.trueHeading >= 0) didUpdateHeading.trueHeading else didUpdateHeading.magneticHeading
            val acc = didUpdateHeading.headingAccuracy
            val h = Heading(deg, when {
                acc < 0 -> HeadingAccuracy.UNRELIABLE
                acc <= 10 -> HeadingAccuracy.HIGH
                acc <= 25 -> HeadingAccuracy.MEDIUM
                else -> HeadingAccuracy.LOW
            })
            headingListeners.toList().forEach { it(h) }
        }

        override fun locationManager(manager: CLLocationManager, didFailWithError: NSError) {}

        override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
            val s = manager.authorizationStatus
            _authorized.value = s == kCLAuthorizationStatusAuthorizedWhenInUse || s == kCLAuthorizationStatusAuthorizedAlways
            refresh()
        }
    }

    init {
        manager.delegate = delegate
        manager.desiredAccuracy = kCLLocationAccuracyBest
        manager.distanceFilter = 0.0
        manager.headingFilter = 1.0
        manager.pausesLocationUpdatesAutomatically = false
    }

    fun requestPermission() = main { manager.requestWhenInUseAuthorization() }

    /** Keeps updates alive in the background while a track is recorded. */
    fun setBackground(on: Boolean) = main {
        manager.allowsBackgroundLocationUpdates = on
        manager.showsBackgroundLocationIndicator = on
        if (on) recordingHold = true else recordingHold = false
        refresh()
    }

    private var recordingHold = false

    override val fixes: Flow<Fix> = callbackFlow {
        val l: (Fix) -> Unit = { trySend(it) }
        main { fixListeners += l; refresh() }
        awaitClose { main { fixListeners -= l; refresh() } }
    }

    override val headings: Flow<Heading> = callbackFlow {
        val l: (Heading) -> Unit = { trySend(it) }
        main { headingListeners += l; refresh() }
        awaitClose { main { headingListeners -= l; refresh() } }
    }

    override suspend fun lastKnown(): Fix? = last ?: manager.location?.toFix()

    private fun refresh() {
        if (fixListeners.isNotEmpty() || recordingHold) manager.startUpdatingLocation() else manager.stopUpdatingLocation()
        if (headingListeners.isNotEmpty() && CLLocationManager.headingAvailable()) manager.startUpdatingHeading() else manager.stopUpdatingHeading()
    }

    private fun main(block: () -> Unit) = dispatch_async(dispatch_get_main_queue(), block)
}

@OptIn(ExperimentalForeignApi::class)
private fun CLLocation.toFix(): Fix {
    val (lat, lon) = coordinate.useContents { latitude to longitude }
    return Fix(
        point = GeoPoint(lat, lon),
        time = Instant.fromEpochMilliseconds((timestamp.timeIntervalSince1970 * 1000).toLong()),
        accuracyM = if (horizontalAccuracy >= 0) horizontalAccuracy else 999.0,
        altitudeM = if (verticalAccuracy >= 0) altitude else null,
        speedMps = if (speed >= 0) speed else null,
        bearingDeg = if (course >= 0) course else null,
    )
}
