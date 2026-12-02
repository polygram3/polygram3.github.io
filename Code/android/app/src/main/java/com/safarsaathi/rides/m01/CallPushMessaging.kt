package com.safarsaathi.rides.m01

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessaging
import com.safarsaathi.rides.BuildConfig
import com.safarsaathi.rides.MainActivity
import com.safarsaathi.rides.R
import java.util.concurrent.atomic.AtomicBoolean

internal object CallPushTokens {
    private const val preferencesName = "m06_call_push_registration"

    fun sync(context: Context) {
        FirebaseMessaging.getInstance().token.addOnSuccessListener { register(context, it) }
            .addOnFailureListener { Log.w("CallPush", "Could not obtain call push token") }
    }

    fun register(context: Context, token: String) {
        val repository = FirebaseM01Repository(context)
        val uid = repository.currentUid ?: return
        val androidEmulator = BuildConfig.USE_FIREBASE_EMULATORS &&
            (Build.FINGERPRINT.startsWith("generic") || Build.MODEL.contains("Emulator", true) ||
                Build.MODEL.startsWith("sdk_gphone"))
        repository.registerCallPushToken(token, androidEmulator) { result ->
            result.onSuccess {
                if (repository.currentUid == uid) context.getSharedPreferences(preferencesName,
                    Context.MODE_PRIVATE).edit().putString("registered_uid", uid).apply()
            }.onFailure { Log.w("CallPush", "Could not register call push token") }
        }
    }

    fun unregisterThen(context: Context, done: () -> Unit) {
        val repository = FirebaseM01Repository(context)
        val prefs = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
        if (prefs.getString("registered_uid", null) != repository.currentUid) {
            done(); return
        }
        val completed = AtomicBoolean(false)
        val handler = Handler(Looper.getMainLooper())
        val finish = Runnable {
            if (completed.compareAndSet(false, true)) {
                prefs.edit().remove("registered_uid").apply()
                done()
            }
        }
        handler.postDelayed(finish, 3_000)
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (!task.isSuccessful) finish.run()
            else repository.unregisterCallPushToken(task.result) { finish.run() }
        }
    }
}

/** The notification carries no fare or identity. Opening it re-fetches the owned request. */
internal object RideCallAlerts {
    private const val channelId = "private_ride_calls"

    fun show(context: Context, requestId: String, sessionId: String): Boolean {
        if (!requestId.matches(Regex("[A-Za-z0-9_-]{1,128}")) ||
            !sessionId.matches(Regex("[A-Za-z0-9_-]{1,128}"))) return false
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(channelId,
                context.getString(R.string.m06_alert_channel), NotificationManager.IMPORTANCE_HIGH))
            if (manager.getNotificationChannel(channelId)?.importance == NotificationManager.IMPORTANCE_NONE) return false
        }
        val link = Uri.parse("safarsaathi://app/ride-request/$requestId")
        val open = Intent(Intent.ACTION_VIEW, link, context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending = PendingIntent.getActivity(context, sessionId.hashCode(), open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.m06_alert_title))
            .setContentText(context.getString(R.string.m06_alert_detail))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(pending).setAutoCancel(true).setTimeoutAfter(45_000)
            .build()
        return try {
            manager.notify(sessionId.hashCode(), notification)
            true
        } catch (_: SecurityException) { false }
    }
}
