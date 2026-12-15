package com.perfecta.badiya.android.platform

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import android.view.WindowManager
import com.perfecta.badiya.domain.geo.Geo
import com.perfecta.badiya.domain.ports.Heading
import com.perfecta.badiya.domain.ports.HeadingAccuracy
import com.perfecta.badiya.domain.ports.HeadingSource
import com.perfecta.badiya.domain.ports.LocationSource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.abs

/**
 * True heading from the rotation-vector sensor, corrected by the magnetic
 * declination at the last known position (CMP-01). Smoothed with a low-pass filter.
 */
class SensorHeadingSource(private val context: Context, private val location: LocationSource) : HeadingSource {
    override val headings: Flow<Heading> = callbackFlow {
        val sm = context.getSystemService(SensorManager::class.java)
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) ?: sm.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)
        if (sensor == null) { close(); return@callbackFlow }
        val declination = location.lastKnown()?.let {
            GeomagneticField(it.point.lat.toFloat(), it.point.lon.toFloat(), (it.altitudeM ?: 0.0).toFloat(), System.currentTimeMillis()).declination.toDouble()
        } ?: 2.5 // Central Arabia, close enough until the first fix
        val rot = FloatArray(9); val remapped = FloatArray(9); val orient = FloatArray(3)
        var smoothed = Double.NaN
        var accuracy = HeadingAccuracy.MEDIUM
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rot, e.values)
                val (ax, ay) = when (displayRotation()) {
                    Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                    Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                    Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                    else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                }
                SensorManager.remapCoordinateSystem(rot, ax, ay, remapped)
                SensorManager.getOrientation(remapped, orient)
                val raw = Geo.normalize(Math.toDegrees(orient[0].toDouble()) + declination)
                smoothed = if (smoothed.isNaN()) raw else {
                    val delta = Geo.signed(raw - smoothed)
                    Geo.normalize(smoothed + delta * (if (abs(delta) > 30) 0.5 else 0.15))
                }
                trySend(Heading(smoothed, accuracy))
            }

            override fun onAccuracyChanged(s: Sensor, a: Int) {
                accuracy = when (a) {
                    SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> HeadingAccuracy.HIGH
                    SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> HeadingAccuracy.MEDIUM
                    SensorManager.SENSOR_STATUS_ACCURACY_LOW -> HeadingAccuracy.LOW
                    else -> HeadingAccuracy.UNRELIABLE
                }
            }
        }
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        awaitClose { sm.unregisterListener(listener) }
    }

    @Suppress("DEPRECATION")
    private fun displayRotation(): Int = context.getSystemService(WindowManager::class.java).defaultDisplay.rotation
}
