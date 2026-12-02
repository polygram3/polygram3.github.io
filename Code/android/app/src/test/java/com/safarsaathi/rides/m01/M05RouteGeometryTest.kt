package com.safarsaathi.rides.m01

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class M05RouteGeometryTest {
    @Test fun routeCurveConnectsBothPinsAndBendsBetweenThem() {
        val pickup = RidePoint(26.1445, 91.7362)
        val destination = RidePoint(26.1510, 91.7410)

        val points = curvedRoutePoints(pickup, destination)

        assertEquals(pickup, points.first())
        assertEquals(destination, points.last())
        assertTrue(points.size > 2)
        val straightMidpoint = RidePoint(
            (pickup.lat + destination.lat) / 2,
            (pickup.lng + destination.lng) / 2
        )
        assertTrue(points[points.size / 2] != straightMidpoint)
    }

    @Test fun routeCameraPlacesDestinationToTheRight() {
        val pickup = RidePoint(26.15, 91.74)
        val destination = RidePoint(26.14, 91.74)

        assertEquals(90f, routeCameraBearing(pickup, destination), 0.001f)
    }
}
