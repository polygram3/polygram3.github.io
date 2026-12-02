package com.safarsaathi.rides.m01

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.safarsaathi.rides.BuildConfig
import java.util.concurrent.atomic.AtomicBoolean

internal object DriverPushTokens {
    private const val preferencesName = "driver_push_registration"

    fun sync(context: Context) {
        FirebaseMessaging.getInstance().token.addOnSuccessListener { token -> register(context, token) }
            .addOnFailureListener { Log.w("DriverPush", "Could not obtain a push token") }
    }

    fun register(context: Context, token: String) {
        val repository = FirebaseM01Repository(context)
        val uid = repository.currentUid ?: return
        val androidEmulator = BuildConfig.USE_FIREBASE_EMULATORS &&
            (Build.FINGERPRINT.startsWith("generic") || Build.MODEL.contains("Emulator", ignoreCase = true) ||
                Build.MODEL.startsWith("sdk_gphone"))
        repository.registerDriverPushToken(token, androidEmulator) { result ->
            result.onSuccess {
                if (repository.currentUid == uid) context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
                    .edit().putString("registered_uid", uid).apply()
            }
            result.onFailure { Log.w("DriverPush", "Could not register driver push token") }
        }
    }

    /** Local invalidation prevents an old account receiving push after sign-out if the network is unavailable. */
    fun unregisterThen(context: Context, done: () -> Unit) {
        val repository = FirebaseM01Repository(context)
        val preferences = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
        if (preferences.getString("registered_uid", null) != repository.currentUid) {
            done()
            return
        }
        val completed = AtomicBoolean(false)
        val handler = Handler(Looper.getMainLooper())
        val finish = Runnable {
            if (completed.compareAndSet(false, true)) {
                preferences.edit().remove("registered_uid").apply()
                FirebaseMessaging.getInstance().deleteToken()
                done()
            }
        }
        handler.postDelayed(finish, 3_000)
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (!task.isSuccessful) finish.run()
            else repository.unregisterDriverPushToken(task.result) { finish.run() }
        }
    }
}

class DriverPushMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        DriverPushTokens.register(this, token)
        CallPushTokens.register(this, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        if (data["type"] == "ride_call") {
            val repository = FirebaseM01Repository(this)
            if (repository.currentUid == data["recipientUid"] && data["requestId"] != null &&
                data["sessionId"] != null) {
                RideCallAlerts.show(this, data.getValue("requestId"), data.getValue("sessionId"))
            }
            return
        }
        if (data["type"] != "ride_request") return
        Log.i("DriverPush", "Ride request push received")
        val repository = FirebaseM01Repository(this)
        if (repository.currentUid == null || repository.currentUid != data["driverId"]) {
            Log.w("DriverPush", "Ride request push ignored for current account")
            return
        }
        val requestId = data["requestId"] ?: run {
            Log.w("DriverPush", "Ride request push missing request ID")
            return
        }
        val acceptBy = data["acceptBy"]?.toLongOrNull() ?: run {
            Log.w("DriverPush", "Ride request push has invalid deadline")
            return
        }
        if (!RideRequestAlerts.show(this, requestId, acceptBy)) {
            Log.w("DriverPush", "Ride request push alert could not be shown")
        }
    }
}
