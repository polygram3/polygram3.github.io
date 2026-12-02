package com.safarsaathi.rides.m01

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class M05ModelsTest {
    @Test fun currentLocationIsDefaultPickupAndRefreshesUntilRiderChoosesAnotherPoint() {
        val first = RidePoint(21.212, 79.190)
        val updated = RidePoint(21.213, 79.191)
        val chosen = RidePoint(21.220, 79.200)
        val current = M05UiState().withCurrentLocation(first, "Your current location")
        assertEquals(first, current.pickup)
        assertEquals("Your current location", current.pickupLabel)

        val refreshed = current.withCurrentLocation(updated, "Your current location")
        assertEquals(updated, refreshed.pickup)

        val manual = refreshed.copy(pickup = chosen, pickupLabel = "Chosen place",
            pickupUsesCurrentLocation = false)
        val afterRefresh = manual.withCurrentLocation(first, "Your current location")
        assertEquals(chosen, afterRefresh.pickup)
        assertEquals("Chosen place", afterRefresh.pickupLabel)
        assertEquals(first, afterRefresh.currentLocation)
    }

    @Test fun citySelectionUsesEnabledTownBoundary() {
        val town = RideTown("town-1", "Pilot town", listOf(
            RidePoint(26.0, 91.0), RidePoint(26.0, 92.0),
            RidePoint(27.0, 92.0), RidePoint(27.0, 91.0),
        ))
        assertEquals(town, serviceTownForCity(listOf(town), RidePoint(26.5, 91.5)))
        assertNull(serviceTownForCity(listOf(town), RidePoint(28.0, 91.5)))
        assertNull(serviceTownForCity(emptyList(), RidePoint(26.5, 91.5)))
    }

    @Test fun concaveTownDoesNotDefaultPickupIntoItsExcludedNotch() {
        val vertices = listOf(
            RidePoint(0.0, 0.0), RidePoint(0.0, 4.0), RidePoint(4.0, 4.0),
            RidePoint(4.0, 3.0), RidePoint(1.0, 3.0), RidePoint(1.0, 1.0),
            RidePoint(4.0, 1.0), RidePoint(4.0, 0.0),
        )
        val town = RideTown("u-shaped", "Concave town", vertices)

        assertEquals(vertices.first(), town.center)
    }

    @Test fun nearbyPublicMarkersGroupWithoutLosingDriverChoice() {
        fun driver(id: String, lat: Double) = NearbyDriver(id, id, "AS01ER1234",
            RidePoint(lat, 91.75), 0.8)
        val a = driver("a", 26.1400)
        val b = driver("b", 26.1405)
        val c = driver("c", 26.1450)

        assertEquals(listOf(listOf(a, b), listOf(c)), groupNearbyDrivers(listOf(a, b, c)))
    }

    @Test fun nearbyMarkersKeepVehicleTypesSeparate() {
        val point = RidePoint(26.14, 91.75)
        val auto = NearbyDriver("auto", "Auto", "AS01ER1234", point, 0.2)
        val bike = NearbyDriver("bike", "Bike", "AS01BI1234", point, 0.2,
            RideVehicleType.TWO_WHEELER)
        val car = NearbyDriver("car", "Car", "AS01CA1234", point, 0.2,
            RideVehicleType.CAR)

        assertEquals(listOf(listOf(auto), listOf(bike), listOf(car)),
            groupNearbyDrivers(listOf(auto, bike, car)))
    }

    @Test fun publicVehicleTypesMapToIconsWithoutGuessingUnknownValues() {
        assertEquals(RideVehicleType.AUTO_RICKSHAW, rideVehicleTypeFromWire("eRickshaw"))
        assertEquals(RideVehicleType.TWO_WHEELER, rideVehicleTypeFromWire("bike"))
        assertEquals(RideVehicleType.CAR, rideVehicleTypeFromWire("car"))
        assertEquals(RideVehicleType.AUTO_RICKSHAW, rideVehicleTypeFromWire(null))
        assertNull(rideVehicleTypeFromWire("unknown"))
    }

    @Test fun acceptedHandoffRequiresParticipantAndServerAcceptanceMetadata() {
        val request = RideRequest("ride-1", "passenger", "driver", "accepted",
            RidePoint(26.1, 91.7), RidePoint(26.2, 91.8), null, 45_000,
            vehicleId = "vehicle-1", acceptedAt = 123_456)
        val expected = AcceptedRideHandoff("ride-1", "passenger", "driver", "vehicle-1", 123_456)
        assertEquals(expected, request.acceptedHandoffFor("passenger"))
        assertEquals(expected, request.acceptedHandoffFor("driver"))
        assertNull(request.acceptedHandoffFor("outsider"))
        assertNull(request.copy(status = "pending").acceptedHandoffFor("passenger"))
        assertNull(request.copy(acceptedAt = null).acceptedHandoffFor("passenger"))
        assertNull(request.copy(vehicleId = null).acceptedHandoffFor("passenger"))
    }
}
