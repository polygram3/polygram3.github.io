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
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.safarsaathi.rides.MainActivity
import com.safarsaathi.rides.R

/** Both the duty poller and FCM use one channel and one request-ID deduplication record. */
internal object RideRequestAlerts {
    private const val channelId = "incoming_ride_requests"
    private const val preferencesName = "m05_request_alerts"

    fun clearVisible(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
            .getStringSet("ids", emptySet()).orEmpty().forEach { manager.cancel(it.hashCode()) }
    }

    @Synchronized
    fun show(context: Context, requestId: String, acceptBy: Long): Boolean {
        if (!requestId.matches(Regex("[A-Za-z0-9_-]{1,128}")) || acceptBy <= System.currentTimeMillis()) return false
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(channelId,
                context.getString(R.string.m05_alert_channel), NotificationManager.IMPORTANCE_HIGH))
            if (manager.getNotificationChannel(channelId)?.importance == NotificationManager.IMPORTANCE_NONE) return false
        }
        val preferences = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
        val notified = preferences.getStringSet("ids", emptySet()).orEmpty()
        if (requestId in notified) return true
        val link = Uri.parse("safarsaathi://app/ride-request/$requestId")
        val open = Intent(Intent.ACTION_VIEW, link, context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val intent = PendingIntent.getActivity(context, requestId.hashCode(), open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.m05_alert_title))
            .setContentText(context.getString(R.string.m05_alert_detail))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(intent).setAutoCancel(true)
            .setTimeoutAfter(maxOf(1L, acceptBy - System.currentTimeMillis()))
            .build()
        try {
            manager.notify(requestId.hashCode(), notification)
        } catch (_: SecurityException) {
            return false
        }
        preferences.edit().putStringSet("ids", (notified.toList().takeLast(99) + requestId).toSet()).apply()
        return true
    }
}
