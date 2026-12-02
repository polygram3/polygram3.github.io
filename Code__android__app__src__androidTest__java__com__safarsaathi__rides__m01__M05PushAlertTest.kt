package com.safarsaathi.rides.m01

import android.Manifest
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class M05PushAlertTest {
    @Test fun requestAlertPostsOnceAcrossPushAndPoller() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue(NotificationManagerCompat.from(context).areNotificationsEnabled())
        if (Build.VERSION.SDK_INT >= 33) assumeTrue(ContextCompat.checkSelfPermission(context,
            Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
        val manager = context.getSystemService(NotificationManager::class.java)
        val requestId = "push_test_${UUID.randomUUID().toString().replace("-", "")}"
        val notificationId = requestId.hashCode()
        try {
            assertTrue(RideRequestAlerts.show(context, requestId, System.currentTimeMillis() + 45_000))
            assertTrue(RideRequestAlerts.show(context, requestId, System.currentTimeMillis() + 45_000))
            val posted = manager.activeNotifications.filter { it.id == notificationId }
            assertEquals(1, posted.size)
            assertNotNull(posted.single().notification.contentIntent)
        } finally {
            manager.cancel(notificationId)
        }
    }
}
