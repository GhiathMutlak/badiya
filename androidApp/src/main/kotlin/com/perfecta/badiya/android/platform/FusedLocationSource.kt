package com.perfecta.badiya.android.platform

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.ports.Fix
import com.perfecta.badiya.domain.ports.LocationSource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlin.time.Instant
import android.location.LocationListener
import android.location.LocationManager

/**
 * GNSS fixes from the Fused Location Provider, or straight from the GPS
 * provider on devices without Google Play services. Works with no network.
 */
class FusedLocationSource(private val context: Context) : LocationSource {
    private val hasPlay = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS

    fun hasPermission() = ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    override val fixes: Flow<Fix> = callbackFlow {
        if (!hasPermission()) { close(); return@callbackFlow }
        if (hasPlay) {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1_000)
                .setMinUpdateIntervalMillis(500)
                .setWaitForAccurateLocation(false)
                .build()
            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) { result.locations.forEach { trySend(it.toFix()) } }
            }
            client.requestLocationUpdates(request, callback, Looper.getMainLooper())
            awaitClose { client.removeLocationUpdates(callback) }
        } else {
            val lm = context.getSystemService(LocationManager::class.java)
            val listener = LocationListener { trySend(it.toFix()) }
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1_000L, 0f, listener, Looper.getMainLooper())
            awaitClose { lm.removeUpdates(listener) }
        }
    }

    @SuppressLint("MissingPermission")
    override suspend fun lastKnown(): Fix? {
        if (!hasPermission()) return null
        return runCatching {
            if (hasPlay) LocationServices.getFusedLocationProviderClient(context).lastLocation.await()?.toFix()
            else context.getSystemService(LocationManager::class.java).getLastKnownLocation(LocationManager.GPS_PROVIDER)?.toFix()
        }.getOrNull()
    }
}

fun Location.toFix() = Fix(
    point = GeoPoint(latitude, longitude),
    time = Instant.fromEpochMilliseconds(time),
    accuracyM = if (hasAccuracy()) accuracy.toDouble() else 999.0,
    altitudeM = if (hasAltitude()) altitude else null,
    speedMps = if (hasSpeed()) speed.toDouble() else null,
    bearingDeg = if (hasBearing()) bearing.toDouble() else null,
)
