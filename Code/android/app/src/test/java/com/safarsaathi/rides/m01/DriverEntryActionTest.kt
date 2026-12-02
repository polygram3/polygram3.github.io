package com.safarsaathi.rides.m01

import org.junit.Assert.assertEquals
import org.junit.Test

class DriverEntryActionTest {
    @Test fun showsSwitchOnlyForApprovedAccess() {
        assertEquals(DriverEntryAction.Switch, driverEntryAction("approved"))
        assertEquals(DriverEntryAction.Status, driverEntryAction("eligibilityLost"))
    }

    @Test fun distinguishesNoProfileFromExistingApplication() {
        assertEquals(DriverEntryAction.Apply, driverEntryAction(null))
        assertEquals(DriverEntryAction.Apply, driverEntryAction("notStarted"))
        assertEquals(DriverEntryAction.Continue, driverEntryAction("draft"))
        assertEquals(DriverEntryAction.Status, driverEntryAction("pending"))
        assertEquals(DriverEntryAction.Status, driverEntryAction("restricted"))
    }
}
