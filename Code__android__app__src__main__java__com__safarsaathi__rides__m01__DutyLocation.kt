package com.safarsaathi.rides.m01

import android.app.Activity
import android.app.Service
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.firebase.functions.FirebaseFunctionsException
import com.safarsaathi.rides.MainActivity
import com.safarsaathi.rides.R

internal object DutyLocation {
    fun current(activity: Activity, done: (Result<Location>) -> Unit) {
        if (PermissionGate.readiness(activity, PermissionPurpose.DriverGps) != PermissionReadiness.Ready) {
            done(Result.failure(IllegalStateException("GPS permission and service are required.")))
            return
        }
        val manager = activity.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (manager == null) {
            done(Result.failure(IllegalStateException("GPS service is unavailable.")))
            return
        }
        val handler = Handler(Looper.getMainLooper())
        var finished = false
        lateinit var timeout: Runnable
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                if (finished) return
                finished = true
                handler.removeCallbacks(timeout)
                manager.removeUpdates(this)
                done(Result.success(location))
            }
        }
        timeout = Runnable {
            if (!finished) {
                finished = true
                manager.removeUpdates(listener)
                done(Result.failure(IllegalStateException("Could not get a current GPS position.")))
            }
        }
        try {
            @Suppress("DEPRECATION")
            manager.requestSingleUpdate(LocationManager.GPS_PROVIDER, listener, Looper.getMainLooper())
            handler.postDelayed(timeout, 20_000)
        } catch (error: SecurityException) {
            done(Result.failure(error))
        } catch (error: IllegalArgumentException) {
            done(Result.failure(error))
        }
    }

    fun start(context: Context) {
        ContextCompat.startForegroundService(context, Intent(context, DutyPresenceService::class.java))
    }

    fun stop(context: Context) {
        context.stopService(Intent(context, DutyPresenceService::class.java))
        RideRequestAlerts.clearVisible(context)
    }
}

class DutyPresenceService : Service(), LocationListener {
    private var manager: LocationManager? = null
    private var sending = false
    private var busyShift = false
    private var lastBusyCheckAt = 0L
    private var checkingRequests = false
    private val requestHandler = Handler(Looper.getMainLooper())
    private val activeAlertIds = mutableSetOf<String>()
    private lateinit var repository: FirebaseM01Repository
    private val requestPoll = object : Runnable {
        override fun run() {
            checkIncomingRequests()
            requestHandler.postDelayed(this, 5_000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        repository = FirebaseM01Repository(this)
        val channelId = "driver_duty_location"
        val notifications = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) notifications.createNotificationChannel(NotificationChannel(channelId,
            getString(R.string.duty_notification_channel), NotificationManager.IMPORTANCE_LOW))
        val intent = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.duty_notification_title))
            .setContentText(getString(R.string.duty_notification_detail))
            .setContentIntent(intent).setOngoing(true).build()
        try {
            ServiceCompat.startForeground(this, 41, notification,
                if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0)
        } catch (_: RuntimeException) { stopSelf() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED) {
            stopSelf()
            return START_NOT_STICKY
        }
        val locationManager = getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (locationManager == null || !locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            stopSelf()
            return START_NOT_STICKY
        }
        manager = locationManager
        try {
            locationManager.removeUpdates(this)
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 20_000L, 0f, this, Looper.getMainLooper())
        } catch (_: SecurityException) { stopSelf() }
        requestHandler.removeCallbacks(requestPoll)
        requestHandler.post(requestPoll)
        return START_STICKY
    }

    private fun checkIncomingRequests() {
        if (busyShift) {
            val now = System.currentTimeMillis()
            if (now - lastBusyCheckAt >= 15_000L) {
                lastBusyCheckAt = now
                repository.getDriverWorkState { result ->
                    result.onSuccess { work ->
                        when (work.shift?.status) {
                            "busy" -> Unit
                            "onDuty" -> busyShift = false
                            else -> stopSelf()
                        }
                    }
                }
            }
            return
        }
        if (checkingRequests) return
        checkingRequests = true
        repository.rides.incoming { result ->
            checkingRequests = false
            result.onSuccess { requests ->
                val current = requests.map { it.requestId }.toSet()
                val notifications = getSystemService(NotificationManager::class.java)
                (activeAlertIds - current).forEach { notifications.cancel(it.hashCode()) }
                activeAlertIds.retainAll(current)
                requests.forEach { request -> showRequestAlert(request) }
            }.onFailure { error ->
                if (error is FirebaseFunctionsException && error.code in setOf(
                        FirebaseFunctionsException.Code.PERMISSION_DENIED,
                        FirebaseFunctionsException.Code.UNAUTHENTICATED)) stopSelf()
            }
        }
    }

    private fun showRequestAlert(request: RideRequest) {
        if (request.requestId in activeAlertIds) return
        if (RideRequestAlerts.show(this, request.requestId, request.acceptBy)) activeAlertIds.add(request.requestId)
    }

    override fun onLocationChanged(location: Location) {
        if (sending || !location.latitude.isFinite() || !location.longitude.isFinite()) return
        sending = true
        repository.heartbeatDuty(location.latitude, location.longitude) { result ->
            sending = false
            result.onSuccess { busyShift = false }
            result.onFailure { error ->
                if (error is FirebaseFunctionsException) when (error.code) {
                    FirebaseFunctionsException.Code.FAILED_PRECONDITION ->
                        repository.getDriverWorkState { current ->
                            current.onSuccess { work ->
                                when (work.shift?.status) {
                                    "busy" -> {
                                        busyShift = true
                                        if (work.shift.activeBookingId != null)
                                            repository.bookings.location(location.latitude, location.longitude)
                                    }
                                    "onDuty" -> Unit // GPS or eligibility may recover on a later update.
                                    else -> stopSelf()
                                }
                            }
                        }
                    FirebaseFunctionsException.Code.PERMISSION_DENIED,
                    FirebaseFunctionsException.Code.UNAUTHENTICATED -> stopSelf()
                    else -> Unit
                }
            }
        }
    }

    override fun onDestroy() {
        requestHandler.removeCallbacks(requestPoll)
        manager?.removeUpdates(this)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
