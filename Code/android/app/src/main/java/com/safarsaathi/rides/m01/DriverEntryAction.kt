package com.safarsaathi.rides.m01

internal enum class DriverEntryAction { Switch, Apply, Continue, Status }

internal fun driverEntryAction(status: String?): DriverEntryAction = when (status) {
    "approved" -> DriverEntryAction.Switch
    null, "notStarted" -> DriverEntryAction.Apply
    "draft", "applicant" -> DriverEntryAction.Continue
    else -> DriverEntryAction.Status
}
