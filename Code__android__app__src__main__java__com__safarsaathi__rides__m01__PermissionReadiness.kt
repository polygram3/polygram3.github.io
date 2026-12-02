package com.safarsaathi.rides.m01

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

enum class PermissionPurpose { PassengerLocation, DriverGps, Notifications }
enum class PermissionReadiness { NotAsked, Denied, Blocked, GpsOff, ServiceUnavailable, Ready }

internal object PermissionGate {
    fun requiredPermissions(purpose: PermissionPurpose): Array<String> = when (purpose) {
        PermissionPurpose.PassengerLocation -> arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
        )
        PermissionPurpose.DriverGps -> arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
        )
        PermissionPurpose.Notifications -> if (Build.VERSION.SDK_INT >= 33)
            arrayOf(Manifest.permission.POST_NOTIFICATIONS) else emptyArray()
    }

    fun readiness(activity: Activity, purpose: PermissionPurpose): PermissionReadiness {
        val required = requiredPermissions(purpose)
        val granted = when (purpose) {
            PermissionPurpose.PassengerLocation ->
                listOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
                    .any { ContextCompat.checkSelfPermission(activity, it) == PackageManager.PERMISSION_GRANTED }
            PermissionPurpose.DriverGps ->
                ContextCompat.checkSelfPermission(activity, Manifest.permission.ACCESS_FINE_LOCATION) ==
                    PackageManager.PERMISSION_GRANTED
            PermissionPurpose.Notifications -> required.isEmpty() ||
                ContextCompat.checkSelfPermission(activity, required[0]) == PackageManager.PERMISSION_GRANTED
        }
        if (!granted) {
            if (!RecoveryStore.permissionAsked(activity, purpose)) return PermissionReadiness.NotAsked
            return if (required.any { ActivityCompat.shouldShowRequestPermissionRationale(activity, it) })
                PermissionReadiness.Denied else PermissionReadiness.Blocked
        }
        if (purpose != PermissionPurpose.Notifications) {
            val manager = activity.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                ?: return PermissionReadiness.ServiceUnavailable
            val enabled = try {
                val precise = ContextCompat.checkSelfPermission(activity,
                    Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                (precise && manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) ||
                    (purpose == PermissionPurpose.PassengerLocation &&
                        manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER))
            } catch (_: RuntimeException) {
                return PermissionReadiness.ServiceUnavailable
            }
            if (!enabled) return PermissionReadiness.GpsOff
        }
        return PermissionReadiness.Ready
    }

    fun settingsIntent(activity: Activity, readiness: PermissionReadiness): Intent =
        if (readiness == PermissionReadiness.GpsOff ||
            readiness == PermissionReadiness.ServiceUnavailable) Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", activity.packageName, null))
}
