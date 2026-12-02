package com.safarsaathi.rides.m01

import java.net.URI

/** Link payloads identify a record; they never grant access to it. */
internal sealed interface ProtectedTarget {
    data class DriverApplication(val ownerUid: String) : ProtectedTarget
    data class RideRequest(val requestId: String) : ProtectedTarget
    data object Unsupported : ProtectedTarget
}

internal fun parseProtectedTarget(raw: String): ProtectedTarget {
    val uri = try { URI(raw) } catch (_: Exception) { return ProtectedTarget.Unsupported }
    if (uri.scheme != "safarsaathi" || uri.host != "app" || uri.rawQuery != null ||
        uri.rawFragment != null || uri.port != -1 || uri.userInfo != null) {
        return ProtectedTarget.Unsupported
    }
    val parts = uri.rawPath?.split('/')?.filter { it.isNotEmpty() } ?: return ProtectedTarget.Unsupported
    if (parts.size != 2 || !parts[1].matches(Regex("[A-Za-z0-9_-]{1,128}"))) {
        return ProtectedTarget.Unsupported
    }
    return when (parts[0]) {
        "driver-application" -> ProtectedTarget.DriverApplication(parts[1])
        "ride-request" -> ProtectedTarget.RideRequest(parts[1])
        else -> ProtectedTarget.Unsupported
    }
}

internal enum class ApplicationLinkResult { Apply, Status, Missing, WrongAccount }

internal fun applicationLinkResult(
    targetUid: String,
    signedInUid: String?,
    applicationStatus: String?,
): ApplicationLinkResult = when {
    signedInUid != targetUid -> ApplicationLinkResult.WrongAccount
    applicationStatus == null -> ApplicationLinkResult.Missing
    applicationStatus == "draft" -> ApplicationLinkResult.Apply
    else -> ApplicationLinkResult.Status
}

internal fun driverScreenForCurrentAccess(
    destination: String,
    applicationStatus: String?,
    preferred: M01Screen?,
): M01Screen =
    when (destination) {
        "dashboard" -> M01Screen.DriverHome
        "apply" -> if (applicationStatus == "draft" &&
            preferred in setOf(M01Screen.DriverIdentity, M01Screen.VehicleDraft)) preferred!!
            else M01Screen.DriverApply
        else -> M01Screen.DriverStatus
    }
