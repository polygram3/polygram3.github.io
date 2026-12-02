package com.safarsaathi.rides.m01

data class WorkPass(val passId: String, val issueMode: String, val issuedAt: Long,
    val expiresAt: Long, val active: Boolean)
data class WorkShift(val shiftId: String, val vehicleId: String, val status: String,
    val startedAt: Long, val endsAt: Long, val activeRequestId: String? = null,
    val activeBookingId: String? = null)
data class WorkVehicle(val vehicleId: String, val registrationNumber: String, val type: String)
data class DriverWorkState(val policyMode: String, val personReady: Boolean,
    val eligibleVehicles: List<WorkVehicle>, val pass: WorkPass?, val shift: WorkShift?,
    val canStartDuty: Boolean, val newWorkAvailable: Boolean)
