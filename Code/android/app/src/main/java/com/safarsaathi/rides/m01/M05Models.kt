package com.safarsaathi.rides.m01

data class RidePoint(val lat: Double, val lng: Double) {
    fun label(): String = "%.5f, %.5f".format(java.util.Locale.US, lat, lng)
}

data class RideTown(val townId: String, val name: String, val vertices: List<RidePoint>) {
    val center: RidePoint get() {
        val average = RidePoint(vertices.map { it.lat }.average(), vertices.map { it.lng }.average())
        return if (contains(average)) average else vertices.first()
    }

    fun contains(point: RidePoint): Boolean {
        var inside = false
        for (index in vertices.indices) {
            val a = vertices[index]
            val b = vertices[(index + 1) % vertices.size]
            if ((a.lat > point.lat) != (b.lat > point.lat) &&
                point.lng < (b.lng - a.lng) * (point.lat - a.lat) / (b.lat - a.lat) + a.lng) inside = !inside
        }
        return inside
    }
}

fun serviceTownForCity(towns: List<RideTown>, city: RidePoint): RideTown? =
    towns.firstOrNull { it.contains(city) }

enum class RideVehicleType { TWO_WHEELER, AUTO_RICKSHAW, CAR }

/** Older M05 responses omit type because pilot discovery currently serves only e-rickshaws. */
fun rideVehicleTypeFromWire(value: Any?): RideVehicleType? = when (value) {
    null, "eRickshaw" -> RideVehicleType.AUTO_RICKSHAW
    "bike" -> RideVehicleType.TWO_WHEELER
    "car" -> RideVehicleType.CAR
    else -> null
}

data class NearbyDriver(val driverId: String, val displayName: String, val registrationNumber: String,
    val point: RidePoint, val distanceKm: Double,
    val vehicleType: RideVehicleType = RideVehicleType.AUTO_RICKSHAW,
    val vehicleBrand: String? = null)

/** Group approximate public markers that would overlap at the discovery zoom level. */
fun groupNearbyDrivers(drivers: List<NearbyDriver>, thresholdKm: Double = 0.12): List<List<NearbyDriver>> {
    val remaining = drivers.toMutableList()
    val groups = mutableListOf<List<NearbyDriver>>()
    while (remaining.isNotEmpty()) {
        val group = mutableListOf(remaining.removeAt(0))
        var index = 0
        while (index < group.size) {
            val anchor = group[index++]
            val near = remaining.filter {
                it.vehicleType == anchor.vehicleType && distanceKm(anchor.point, it.point) <= thresholdKm
            }
            group.addAll(near)
            remaining.removeAll(near.toSet())
        }
        groups.add(group)
    }
    return groups
}

private fun distanceKm(a: RidePoint, b: RidePoint): Double {
    val lat = Math.toRadians(b.lat - a.lat)
    val lng = Math.toRadians(b.lng - a.lng)
    val arc = kotlin.math.sin(lat / 2).let { it * it } +
        kotlin.math.cos(Math.toRadians(a.lat)) * kotlin.math.cos(Math.toRadians(b.lat)) *
        kotlin.math.sin(lng / 2).let { it * it }
    return 6371.0 * 2.0 * kotlin.math.asin(kotlin.math.sqrt(arc))
}

data class RideRequest(val requestId: String, val passengerId: String, val driverId: String,
    val status: String, val pickup: RidePoint, val destination: RidePoint,
    val landmark: String?, val acceptBy: Long,
    val passengerName: String? = null, val vehicleRegistration: String? = null,
    val vehicleId: String? = null, val acceptedAt: Long? = null)

/** M06 enters with this server-owned request identity and re-fetches it before any action. */
data class AcceptedRideHandoff(val requestId: String, val passengerId: String,
    val driverId: String, val vehicleId: String, val acceptedAt: Long)

fun RideRequest.acceptedHandoffFor(uid: String): AcceptedRideHandoff? {
    if (status != "accepted" || uid != passengerId && uid != driverId) return null
    val acceptedVehicleId = vehicleId?.takeIf { it.isNotBlank() } ?: return null
    val acceptedTime = acceptedAt?.takeIf { it > 0 } ?: return null
    return AcceptedRideHandoff(requestId, passengerId, driverId, acceptedVehicleId, acceptedTime)
}

data class M05UiState(
    val towns: List<RideTown> = emptyList(),
    val selectedTownId: String? = null,
    val unavailableCity: String? = null,
    val currentLocation: RidePoint? = null,
    val pickup: RidePoint? = null,
    val pickupLabel: String? = null,
    val pickupUsesCurrentLocation: Boolean = true,
    val destination: RidePoint? = null,
    val destinationLabel: String? = null,
    val radiusKm: Int = 3,
    val drivers: List<NearbyDriver> = emptyList(),
    val selectedDriver: NearbyDriver? = null,
    val homeSearched: Boolean = false,
    val landmark: String = "",
    val request: RideRequest? = null,
    val incoming: List<RideRequest> = emptyList(),
    val incomingSelected: RideRequest? = null,
)

internal fun M05UiState.withCurrentLocation(point: RidePoint, label: String): M05UiState {
    val pickupChanged = pickupUsesCurrentLocation && pickup != point
    return copy(currentLocation = point,
        pickup = if (pickupUsesCurrentLocation) point else pickup,
        pickupLabel = if (pickupUsesCurrentLocation) label else pickupLabel,
        drivers = if (pickupChanged) emptyList() else drivers,
        selectedDriver = if (pickupChanged) null else selectedDriver,
        homeSearched = if (pickupChanged) false else homeSearched)
}
