package com.safarsaathi.rides.m01

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.view.animation.LinearInterpolator
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Reuse for any vehicle marker whose fresh backend position changes. Call on the main thread. */
internal class M05VehicleMarkerMotion {
    private val animations = mutableMapOf<String, ValueAnimator>()

    fun glide(key: String, marker: Marker, destination: RidePoint, durationMs: Long = 2_400L) {
        animations.remove(key)?.cancel()
        val start = RidePoint(marker.position.latitude, marker.position.longitude)
        val meters = distanceMeters(start, destination)
        if (meters < 1.0) return
        val heading = bearingDegrees(start, destination)
        val startRotation = marker.rotation
        val rotation = shortestRotationDelta(startRotation, heading)
        val animation = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = durationMs
            interpolator = LinearInterpolator()
            addUpdateListener { frame ->
                val progress = frame.animatedValue as Float
                val point = interpolateRidePoint(start, destination, progress)
                marker.position = LatLng(point.lat, point.lng)
                marker.rotation = normalizeBearing(startRotation + rotation * progress)
            }
        }
        animation.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(ended: Animator) {
                if (animations[key] === animation) animations.remove(key)
            }
        })
        animations[key] = animation
        animation.start()
    }

    fun cancel(key: String) { animations.remove(key)?.cancel() }

    fun cancelAll() {
        animations.values.toList().forEach { it.cancel() }
        animations.clear()
    }
}

internal fun interpolateRidePoint(start: RidePoint, end: RidePoint, progress: Float): RidePoint {
    val fraction = progress.coerceIn(0f, 1f).toDouble()
    return RidePoint(start.lat + (end.lat - start.lat) * fraction,
        start.lng + (end.lng - start.lng) * fraction)
}

internal fun bearingDegrees(start: RidePoint, end: RidePoint): Float {
    val lat1 = Math.toRadians(start.lat)
    val lat2 = Math.toRadians(end.lat)
    val deltaLng = Math.toRadians(end.lng - start.lng)
    val y = sin(deltaLng) * cos(lat2)
    val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(deltaLng)
    return normalizeBearing(Math.toDegrees(atan2(y, x)).toFloat())
}

internal fun shortestRotationDelta(start: Float, end: Float): Float =
    (normalizeBearing(end) - normalizeBearing(start) + 540f) % 360f - 180f

private fun normalizeBearing(angle: Float): Float = (angle % 360f + 360f) % 360f

private fun distanceMeters(start: RidePoint, end: RidePoint): Double {
    val lat = Math.toRadians(end.lat - start.lat)
    val lng = Math.toRadians(end.lng - start.lng)
    val arc = sin(lat / 2).let { it * it } + cos(Math.toRadians(start.lat)) *
        cos(Math.toRadians(end.lat)) * sin(lng / 2).let { it * it }
    return 6_371_000.0 * 2.0 * atan2(sqrt(arc), sqrt(1.0 - arc))
}
