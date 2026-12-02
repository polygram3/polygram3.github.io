package com.safarsaathi.rides.m01

import android.location.LocationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class M05LocationTest {
    @Test fun preciseLocationUsesGpsEvenWhenNetworkIsAvailable() {
        assertEquals(LocationManager.GPS_PROVIDER, passengerLocationProvider(true, true, true))
    }

    @Test fun approximateLocationUsesNetworkWithoutGpsPermission() {
        assertEquals(LocationManager.NETWORK_PROVIDER, passengerLocationProvider(false, true, true))
        assertNull(passengerLocationProvider(false, true, false))
    }

    @Test fun preciseLocationUsesNetworkWhenGpsIsUnavailable() {
        assertEquals(LocationManager.NETWORK_PROVIDER, passengerLocationProvider(true, false, true))
    }
}
