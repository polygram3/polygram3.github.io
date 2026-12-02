package com.safarsaathi.rides.m01

import com.google.firebase.functions.FirebaseFunctions

/** All M05 reads and transitions go through participant-scoped callables. */
class M05Repository(private val functions: FirebaseFunctions) {
    fun shortAddress(point: RidePoint, language: String, done: (String?) -> Unit) {
        functions.getHttpsCallable("reverseGeocodeRidePoint")
            .call(mapOf("lat" to point.lat, "lng" to point.lng, "language" to language))
            .addOnSuccessListener { result ->
                done(((result.data as? Map<*, *>)?.get("shortAddress") as? String)
                    ?.trim()?.takeIf { it.isNotEmpty() })
            }.addOnFailureListener { done(null) }
    }

    private fun point(value: Any?): RidePoint? {
        val map = value as? Map<*, *> ?: return null
        val lat = (map["lat"] as? Number)?.toDouble() ?: return null
        val lng = (map["lng"] as? Number)?.toDouble() ?: return null
        return RidePoint(lat, lng)
    }

    private fun request(value: Any?): RideRequest? {
        val map = value as? Map<*, *> ?: return null
        return RideRequest(
            requestId = map["requestId"] as? String ?: return null,
            passengerId = map["passengerId"] as? String ?: return null,
            driverId = map["driverId"] as? String ?: return null,
            status = map["status"] as? String ?: return null,
            pickup = point(map["pickup"]) ?: return null,
            destination = point(map["destination"]) ?: return null,
            landmark = map["landmark"] as? String,
            acceptBy = (map["acceptBy"] as? Number)?.toLong() ?: return null,
            passengerName = map["passengerName"] as? String,
            vehicleRegistration = map["vehicleRegistration"] as? String,
            vehicleId = map["vehicleId"] as? String,
            acceptedAt = (map["acceptedAt"] as? Number)?.toLong(),
        )
    }

    fun towns(done: (Result<List<RideTown>>) -> Unit) {
        functions.getHttpsCallable("listEnabledServiceTowns").call(mapOf("service" to "eRickshaw"))
            .addOnSuccessListener { result ->
                val rows = (result.data as? Map<*, *>)?.get("towns") as? List<*>
                done(Result.success(rows.orEmpty().mapNotNull { raw ->
                    val row = raw as? Map<*, *> ?: return@mapNotNull null
                    val vertices = (row["boundary"] as? Map<*, *>)?.get("vertices") as? List<*>
                    val points = vertices.orEmpty().mapNotNull(::point)
                    if (points.size < 3) return@mapNotNull null
                    RideTown(row["townId"] as? String ?: return@mapNotNull null,
                        row["name"] as? String ?: return@mapNotNull null, points)
                }))
            }.addOnFailureListener { done(Result.failure(it)) }
    }

    fun nearby(pickup: RidePoint, radiusKm: Int, done: (Result<List<NearbyDriver>>) -> Unit) {
        functions.getHttpsCallable("listPublicDrivers")
            .call(mapOf("lat" to pickup.lat, "lng" to pickup.lng, "radiusKm" to radiusKm))
            .addOnSuccessListener { result ->
                val rows = (result.data as? Map<*, *>)?.get("markers") as? List<*>
                done(Result.success(rows.orEmpty().mapNotNull { raw ->
                    val row = raw as? Map<*, *> ?: return@mapNotNull null
                    NearbyDriver(
                        driverId = row["driverId"] as? String ?: return@mapNotNull null,
                        displayName = row["displayName"] as? String ?: "Driver",
                        registrationNumber = row["registrationNumber"] as? String ?: "",
                        point = point(row) ?: return@mapNotNull null,
                        distanceKm = (row["approximateDistanceKm"] as? Number)?.toDouble() ?: 0.0,
                        vehicleType = rideVehicleTypeFromWire(row["vehicleType"])
                            ?: return@mapNotNull null,
                        vehicleBrand = (row["vehicleBrand"] as? String)?.trim()?.takeIf { it.isNotEmpty() },
                    )
                }.sortedBy { it.distanceKm }))
            }.addOnFailureListener { done(Result.failure(it)) }
    }

    fun serviceArea(point: RidePoint, done: (Result<Boolean>) -> Unit) {
        functions.getHttpsCallable("checkPickupServiceArea")
            .call(mapOf("lat" to point.lat, "lng" to point.lng))
            .addOnSuccessListener { result ->
                val eligible = (result.data as? Map<*, *>)?.get("eligible") as? Boolean
                if (eligible == null) done(Result.failure(IllegalStateException("Invalid service area result.")))
                else done(Result.success(eligible))
            }.addOnFailureListener { done(Result.failure(it)) }
    }

    fun create(actionId: String, driverId: String, pickup: RidePoint, destination: RidePoint,
               landmark: String, radiusKm: Int, done: (Result<String>) -> Unit) {
        functions.getHttpsCallable("createRideRequest").call(mapOf(
            "actionId" to actionId, "driverId" to driverId,
            "pickup" to mapOf("lat" to pickup.lat, "lng" to pickup.lng),
            "destination" to mapOf("lat" to destination.lat, "lng" to destination.lng),
            "landmark" to landmark, "radiusKm" to radiusKm,
        )).addOnSuccessListener { result ->
            val id = (result.data as? Map<*, *>)?.get("requestId") as? String
            if (id == null) done(Result.failure(IllegalStateException("Invalid request result.")))
            else done(Result.success(id))
        }.addOnFailureListener { done(Result.failure(it)) }
    }

    fun get(requestId: String, done: (Result<RideRequest>) -> Unit) {
        functions.getHttpsCallable("getRideRequest").call(mapOf("requestId" to requestId))
            .addOnSuccessListener { result ->
                val parsed = request(result.data)
                if (parsed == null) done(Result.failure(IllegalStateException("Invalid request state.")))
                else done(Result.success(parsed))
            }.addOnFailureListener { done(Result.failure(it)) }
    }

    fun mine(done: (Result<RideRequest?>) -> Unit) {
        functions.getHttpsCallable("getMyRideRequest").call()
            .addOnSuccessListener { result ->
                val raw = (result.data as? Map<*, *>)?.get("request")
                val parsed = if (raw == null) null else request(raw)
                if (raw != null && parsed == null) done(Result.failure(IllegalStateException("Invalid request state.")))
                else done(Result.success(parsed))
            }.addOnFailureListener { done(Result.failure(it)) }
    }

    fun incoming(done: (Result<List<RideRequest>>) -> Unit) {
        functions.getHttpsCallable("listIncomingRideRequests").call()
            .addOnSuccessListener { result ->
                val rows = (result.data as? Map<*, *>)?.get("requests") as? List<*>
                done(Result.success(rows.orEmpty().mapNotNull(::request)))
            }.addOnFailureListener { done(Result.failure(it)) }
    }

    fun respond(actionId: String, requestId: String, accept: Boolean, done: (Result<String>) -> Unit) {
        functions.getHttpsCallable("respondRideRequest")
            .call(mapOf("actionId" to actionId, "requestId" to requestId, "accept" to accept))
            .addOnSuccessListener { result ->
                val status = (result.data as? Map<*, *>)?.get("status") as? String
                if (status == null) done(Result.failure(IllegalStateException("Invalid response.")))
                else done(Result.success(status))
            }.addOnFailureListener { done(Result.failure(it)) }
    }

    fun cancel(actionId: String, requestId: String, reason: String? = null,
               done: (Result<String>) -> Unit) {
        functions.getHttpsCallable("cancelRideRequest")
            .call(mapOf("actionId" to actionId, "requestId" to requestId) +
                (reason?.let { mapOf("reason" to it) } ?: emptyMap()))
            .addOnSuccessListener { result ->
                val status = (result.data as? Map<*, *>)?.get("status") as? String
                if (status == null) done(Result.failure(IllegalStateException("Invalid cancellation.")))
                else done(Result.success(status))
            }.addOnFailureListener { done(Result.failure(it)) }
    }
}
