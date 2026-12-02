package com.safarsaathi.rides.m01

import com.google.firebase.functions.FirebaseFunctions

data class M07Booking(
    val bookingId: String, val requestId: String, val status: String,
    val passengerId: String, val driverId: String, val passengerName: String?,
    val vehicleRegistration: String?, val pickup: RidePoint, val destination: RidePoint,
    val landmark: String?, val agreedFareMinor: Int, val receiptStatus: String,
    val arrivedAt: Long?, val startedAt: Long?, val completedAt: Long?,
    val driverLocation: RidePoint?, val driverLocationAt: Long?, val trackingFresh: Boolean,
    val serverTime: Long,
) {
    val active get() = status in setOf("assigned", "arrived", "underway")
    val cancellable get() = status in setOf("assigned", "arrived")
}

data class M07UiState(
    val booking: M07Booking? = null, val loading: Boolean = false,
    val pickupPin: String? = null, val pinInput: String = "", val actionPending: Boolean = false,
    val issueCategory: String? = null, val issueNote: String = "",
    val issueStatus: String? = null, val issueResolutionNote: String? = null,
    val issueLoading: Boolean = false,
    val syncConflict: String? = null,
)

class M07Repository(private val functions: FirebaseFunctions) {
    private fun point(value: Any?): RidePoint? {
        val map = value as? Map<*, *> ?: return null
        return RidePoint((map["lat"] as? Number)?.toDouble() ?: return null,
            (map["lng"] as? Number)?.toDouble() ?: return null)
    }
    private fun parse(value: Any?): M07Booking? {
        val map = value as? Map<*, *> ?: return null
        return M07Booking(
            bookingId = map["bookingId"] as? String ?: return null,
            requestId = map["requestId"] as? String ?: return null,
            status = map["status"] as? String ?: return null,
            passengerId = map["passengerId"] as? String ?: return null,
            driverId = map["driverId"] as? String ?: return null,
            passengerName = map["passengerName"] as? String,
            vehicleRegistration = map["vehicleRegistration"] as? String,
            pickup = point(map["pickup"]) ?: return null,
            destination = point(map["destination"]) ?: return null,
            landmark = map["landmark"] as? String,
            agreedFareMinor = (map["agreedFareMinor"] as? Number)?.toInt() ?: return null,
            receiptStatus = map["receiptStatus"] as? String ?: return null,
            arrivedAt = (map["arrivedAt"] as? Number)?.toLong(),
            startedAt = (map["startedAt"] as? Number)?.toLong(),
            completedAt = (map["completedAt"] as? Number)?.toLong(),
            driverLocation = point(map["driverLocation"]),
            driverLocationAt = (map["driverLocationAt"] as? Number)?.toLong(),
            trackingFresh = map["trackingFresh"] as? Boolean ?: false,
            serverTime = (map["serverTime"] as? Number)?.toLong() ?: return null,
        )
    }
    fun get(bookingId: String, done: (Result<M07Booking>) -> Unit) {
        functions.getHttpsCallable("getRideBooking").call(mapOf("bookingId" to bookingId))
            .addOnSuccessListener { response ->
                val booking = parse(response.data)
                done(if (booking == null) Result.failure(IllegalStateException("Invalid ride booking."))
                    else Result.success(booking))
            }.addOnFailureListener { done(Result.failure(it)) }
    }
    fun mine(driver: Boolean, done: (Result<M07Booking?>) -> Unit) {
        functions.getHttpsCallable("getMyRideBooking")
            .call(mapOf("role" to if (driver) "driver" else "passenger"))
            .addOnSuccessListener { response ->
                val raw = (response.data as? Map<*, *>)?.get("booking")
                val booking = if (raw == null) null else parse(raw)
                done(if (raw != null && booking == null) Result.failure(IllegalStateException("Invalid ride booking."))
                    else Result.success(booking))
            }.addOnFailureListener { done(Result.failure(it)) }
    }
    fun pin(bookingId: String, done: (Result<String>) -> Unit) {
        functions.getHttpsCallable("getRidePickupPin").call(mapOf("bookingId" to bookingId))
            .addOnSuccessListener { response ->
                val pin = (response.data as? Map<*, *>)?.get("pin") as? String
                done(if (pin == null) Result.failure(IllegalStateException("PIN is unavailable."))
                    else Result.success(pin))
            }.addOnFailureListener { done(Result.failure(it)) }
    }
    fun act(bookingId: String, actionId: String, operation: String, reason: String?, pin: String?,
            paymentMethod: String?, takeBreak: Boolean?, done: (Result<String>) -> Unit) {
        val data = mutableMapOf<String, Any>("bookingId" to bookingId, "actionId" to actionId,
            "operation" to operation)
        if (reason != null) data["reason"] = reason
        if (pin != null) data["pin"] = pin
        if (paymentMethod != null) data["paymentMethod"] = paymentMethod
        if (takeBreak != null) data["takeBreak"] = takeBreak
        functions.getHttpsCallable("actOnRideBooking").call(data)
            .addOnSuccessListener { response ->
                val status = (response.data as? Map<*, *>)?.get("status") as? String
                done(if (status == null) Result.failure(IllegalStateException("Invalid ride result."))
                    else Result.success(status))
            }.addOnFailureListener { done(Result.failure(it)) }
    }
    fun location(lat: Double, lng: Double) {
        functions.getHttpsCallable("updateRideLocation").call(mapOf("lat" to lat, "lng" to lng))
    }
    fun createIssue(bookingId: String, actionId: String, category: String, note: String,
                    done: (Result<String>) -> Unit) {
        functions.getHttpsCallable("createRideIssue").call(mapOf("bookingId" to bookingId,
            "actionId" to actionId, "category" to category, "note" to note))
            .addOnSuccessListener { response ->
                val issueId = (response.data as? Map<*, *>)?.get("issueId") as? String
                done(if (issueId == null) Result.failure(IllegalStateException("Invalid issue result."))
                    else Result.success(issueId))
            }.addOnFailureListener { done(Result.failure(it)) }
    }
    fun issue(bookingId: String, done: (Result<Triple<String, String, String?>?>) -> Unit) {
        functions.getHttpsCallable("getMyRideIssue").call(mapOf("bookingId" to bookingId))
            .addOnSuccessListener { response ->
                val raw = (response.data as? Map<*, *>)?.get("issue") as? Map<*, *>
                val issue = if (raw == null) null else {
                    val category = raw["category"] as? String
                    val status = raw["status"] as? String
                    if (category == null || status == null) null
                    else Triple(category, status, raw["resolutionNote"] as? String)
                }
                done(if (raw != null && issue == null) Result.failure(IllegalStateException("Invalid issue state."))
                    else Result.success(issue))
            }.addOnFailureListener { done(Result.failure(it)) }
    }
}
