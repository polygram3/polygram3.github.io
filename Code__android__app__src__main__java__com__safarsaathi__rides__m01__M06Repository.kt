package com.safarsaathi.rides.m01

import com.google.firebase.functions.FirebaseFunctions

data class FareAgreement(
    val requestId: String,
    val status: String,
    val passengerId: String,
    val driverId: String,
    val passengerName: String?,
    val vehicleRegistration: String?,
    val acceptedAt: Long,
    val deadline: Long?,
    val serverTime: Long,
    val offerVersion: Int,
    val offerAmountMinor: Int?,
    val offerProposerId: String,
    val bookingId: String?,
    val callStatus: String,
    val initiatedBy: String?,
    val callSessionId: String?,
)

data class CallCredentials(val appId: String, val channel: String, val rtcUid: Int,
    val token: String, val expiresAt: Long, val sessionId: String)

data class M06UiState(
    val agreement: FareAgreement? = null,
    val isDriver: Boolean = false,
    val loading: Boolean = false,
    val fareInput: String = "",
    val fareActionPending: Boolean = false,
    val acceptancePending: Boolean = false,
    val callPhase: String = "idle",
    val muted: Boolean = false,
)

class M06Repository(private val functions: FirebaseFunctions) {
    private fun parse(value: Any?): FareAgreement? {
        val map = value as? Map<*, *> ?: return null
        return FareAgreement(
            requestId = map["requestId"] as? String ?: return null,
            status = map["status"] as? String ?: return null,
            passengerId = map["passengerId"] as? String ?: return null,
            driverId = map["driverId"] as? String ?: return null,
            passengerName = map["passengerName"] as? String,
            vehicleRegistration = map["vehicleRegistration"] as? String,
            acceptedAt = (map["acceptedAt"] as? Number)?.toLong() ?: return null,
            deadline = (map["fareDeadline"] as? Number)?.toLong(),
            serverTime = (map["serverTime"] as? Number)?.toLong() ?: return null,
            offerVersion = (map["offerVersion"] as? Number)?.toInt() ?: return null,
            offerAmountMinor = (map["offerAmountMinor"] as? Number)?.toInt(),
            offerProposerId = map["offerProposerId"] as? String ?: map["driverId"] as? String
                ?: return null,
            bookingId = map["bookingId"] as? String,
            callStatus = map["callStatus"] as? String ?: "idle",
            initiatedBy = map["initiatedBy"] as? String,
            callSessionId = map["callSessionId"] as? String,
        )
    }

    fun get(requestId: String, done: (Result<FareAgreement>) -> Unit) {
        functions.getHttpsCallable("getFareAgreement").call(mapOf("requestId" to requestId))
            .addOnSuccessListener { response ->
                val fare = parse(response.data)
                if (fare == null) done(Result.failure(IllegalStateException("Invalid fare agreement.")))
                else done(Result.success(fare))
            }.addOnFailureListener { done(Result.failure(it)) }
    }

    fun mineBooking(driver: Boolean, done: (Result<FareAgreement?>) -> Unit) {
        functions.getHttpsCallable("getMyM06Booking")
            .call(mapOf("role" to if (driver) "driver" else "passenger"))
            .addOnSuccessListener { response ->
                val raw = (response.data as? Map<*, *>)?.get("agreement")
                val agreement = if (raw == null) null else parse(raw)
                if (raw != null && agreement == null) {
                    done(Result.failure(IllegalStateException("Invalid booking state.")))
                } else done(Result.success(agreement))
            }.addOnFailureListener { done(Result.failure(it)) }
    }

    fun submit(actionId: String, requestId: String, amountMinor: Int, expectedVersion: Int,
               done: (Result<Int>) -> Unit) {
        functions.getHttpsCallable("submitFareOffer").call(mapOf("actionId" to actionId,
            "requestId" to requestId, "amountMinor" to amountMinor, "expectedVersion" to expectedVersion))
            .addOnSuccessListener { response ->
                val version = ((response.data as? Map<*, *>)?.get("version") as? Number)?.toInt()
                if (version == null) done(Result.failure(IllegalStateException("Invalid fare response.")))
                else done(Result.success(version))
            }.addOnFailureListener { done(Result.failure(it)) }
    }

    fun accept(actionId: String, requestId: String, visibleVersion: Int,
               done: (Result<String>) -> Unit) {
        functions.getHttpsCallable("acceptFareOffer").call(mapOf("actionId" to actionId,
            "requestId" to requestId, "visibleVersion" to visibleVersion))
            .addOnSuccessListener { response ->
                val bookingId = (response.data as? Map<*, *>)?.get("bookingId") as? String
                if (bookingId == null) done(Result.failure(IllegalStateException("Invalid booking response.")))
                else done(Result.success(bookingId))
            }.addOnFailureListener { done(Result.failure(it)) }
    }

    fun token(requestId: String, done: (Result<CallCredentials>) -> Unit) {
        functions.getHttpsCallable("issueCallToken").call(mapOf("requestId" to requestId))
            .addOnSuccessListener { response ->
                val map = response.data as? Map<*, *>
                val credentials = if (map == null) null else {
                    val appId = map["appId"] as? String
                    val channel = map["channel"] as? String
                    val uid = (map["rtcUid"] as? Number)?.toInt()
                    val token = map["token"] as? String
                    val expiry = (map["expiresAt"] as? Number)?.toLong()
                    val sessionId = map["sessionId"] as? String
                    if (appId == null || channel == null || uid == null || token == null ||
                        expiry == null || sessionId == null) null
                    else CallCredentials(appId, channel, uid, token, expiry, sessionId)
                }
                if (credentials == null) done(Result.failure(IllegalStateException("Invalid call token.")))
                else done(Result.success(credentials))
            }.addOnFailureListener { done(Result.failure(it)) }
    }

    fun heartbeat(requestId: String, sessionId: String, done: (Result<String>) -> Unit) {
        functions.getHttpsCallable("heartbeatCallSession")
            .call(mapOf("requestId" to requestId, "sessionId" to sessionId))
            .addOnSuccessListener { response ->
                val status = (response.data as? Map<*, *>)?.get("status") as? String
                if (status == null) done(Result.failure(IllegalStateException("Invalid call state.")))
                else done(Result.success(status))
            }.addOnFailureListener { done(Result.failure(it)) }
    }

    fun close(requestId: String, sessionId: String, disposition: String = "ended",
              done: ((Result<String>) -> Unit)? = null) {
        functions.getHttpsCallable("closeCallSession")
            .call(mapOf("requestId" to requestId, "sessionId" to sessionId,
                "disposition" to disposition))
            .addOnSuccessListener { response ->
                done?.invoke(Result.success((response.data as? Map<*, *>)?.get("status") as? String
                    ?: disposition))
            }.addOnFailureListener { done?.invoke(Result.failure(it)) }
    }
}
