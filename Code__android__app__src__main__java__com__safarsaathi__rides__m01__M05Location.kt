package com.safarsaathi.rides.m01

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat

internal fun passengerLocationProvider(precise: Boolean, gpsEnabled: Boolean,
                                       networkEnabled: Boolean): String? = when {
    precise && gpsEnabled -> LocationManager.GPS_PROVIDER
    networkEnabled -> LocationManager.NETWORK_PROVIDER
    else -> null
}

internal object M05Location {
    fun current(activity: Activity, done: (Result<RidePoint>) -> Unit) {
        if (PermissionGate.readiness(activity, PermissionPurpose.PassengerLocation) != PermissionReadiness.Ready) {
            done(Result.failure(IllegalStateException("Location access is unavailable.")))
            return
        }
        val manager = activity.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return done(Result.failure(IllegalStateException("Location service is unavailable.")))
        val precise = ContextCompat.checkSelfPermission(activity,
            Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val networkEnabled = manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        val provider = passengerLocationProvider(precise,
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER), networkEnabled)
            ?: return done(Result.failure(IllegalStateException("Turn on location or choose a manual pickup.")))
        val handler = Handler(Looper.getMainLooper())
        var finished = false
        lateinit var timeout: Runnable
        var fallback: Runnable? = null
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                if (finished) return
                finished = true
                handler.removeCallbacks(timeout)
                fallback?.let(handler::removeCallbacks)
                manager.removeUpdates(this)
                done(Result.success(RidePoint(location.latitude, location.longitude)))
            }
        }
        timeout = Runnable {
            if (!finished) {
                finished = true
                fallback?.let(handler::removeCallbacks)
                manager.removeUpdates(listener)
                done(Result.failure(IllegalStateException("Could not get a current location. Choose a manual pickup.")))
            }
        }
        try {
            @Suppress("DEPRECATION")
            manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
            if (provider == LocationManager.GPS_PROVIDER && networkEnabled) {
                fallback = Runnable {
                    if (!finished) {
                        manager.removeUpdates(listener)
                        try {
                            @Suppress("DEPRECATION")
                            manager.requestSingleUpdate(LocationManager.NETWORK_PROVIDER, listener,
                                Looper.getMainLooper())
                        } catch (error: SecurityException) {
                            timeout.run()
                        } catch (error: IllegalArgumentException) {
                            timeout.run()
                        }
                    }
                }.also { handler.postDelayed(it, 10_000) }
            }
            handler.postDelayed(timeout, 20_000)
        } catch (error: SecurityException) {
            done(Result.failure(error))
        } catch (error: IllegalArgumentException) {
            done(Result.failure(error))
        }
    }
}
