package com.safarsaathi.rides.m01

import org.junit.Assert.assertEquals
import org.junit.Test

class RecoveryRoutingTest {
    @Test fun acceptsOnlyKnownOpaqueApplicationLinks() {
        assertEquals(ProtectedTarget.DriverApplication("owner_123"),
            parseProtectedTarget("safarsaathi://app/driver-application/owner_123"))
        assertEquals(ProtectedTarget.RideRequest("request_123"),
            parseProtectedTarget("safarsaathi://app/ride-request/request_123"))
        listOf(
            "https://example.com/driver-application/owner_123",
            "safarsaathi://other/driver-application/owner_123",
            "safarsaathi://app/driver-application/owner_123?approved=true",
            "safarsaathi://app/driver-application/%2e%2e",
            "safarsaathi://app/ride-request/request_123?accept=true",
            "safarsaathi://app/ride/booking-1",
        ).forEach { assertEquals(ProtectedTarget.Unsupported, parseProtectedTarget(it)) }
    }

    @Test fun neverRoutesAnotherAccountOrMissingApplication() {
        assertEquals(ApplicationLinkResult.WrongAccount,
            applicationLinkResult("owner", "someone-else", "approved"))
        assertEquals(ApplicationLinkResult.Missing,
            applicationLinkResult("owner", "owner", null))
        assertEquals(ApplicationLinkResult.Apply,
            applicationLinkResult("owner", "owner", "draft"))
        assertEquals(ApplicationLinkResult.Status,
            applicationLinkResult("owner", "owner", "pending"))
    }

    @Test fun restoresOnlyScreensAllowedByCurrentDriverAccess() {
        assertEquals(M01Screen.DriverHome,
            driverScreenForCurrentAccess("dashboard", "approved", M01Screen.DriverIdentity))
        assertEquals(M01Screen.DriverStatus,
            driverScreenForCurrentAccess("status", "pending", M01Screen.VehicleDraft))
        assertEquals(M01Screen.VehicleDraft,
            driverScreenForCurrentAccess("apply", "draft", M01Screen.VehicleDraft))
        assertEquals(M01Screen.DriverApply,
            driverScreenForCurrentAccess("apply", null, M01Screen.VehicleDraft))
    }
}
