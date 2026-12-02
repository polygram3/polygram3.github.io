package com.safarsaathi.rides.m01

import org.junit.Assert.assertEquals
import org.junit.Test

class M05VehicleMarkerMotionTest {
    @Test fun cardinalTravelHeadingsMatchTopDownArtwork() {
        val origin = RidePoint(0.0, 0.0)
        assertEquals(0f, bearingDegrees(origin, RidePoint(0.01, 0.0)), 0.01f)
        assertEquals(90f, bearingDegrees(origin, RidePoint(0.0, 0.01)), 0.01f)
        assertEquals(180f, bearingDegrees(origin, RidePoint(-0.01, 0.0)), 0.01f)
        assertEquals(270f, bearingDegrees(origin, RidePoint(0.0, -0.01)), 0.01f)
    }

    @Test fun turnsUseTheShortPathAcrossNorth() {
        assertEquals(20f, shortestRotationDelta(350f, 10f), 0.01f)
        assertEquals(-20f, shortestRotationDelta(10f, 350f), 0.01f)
    }

    @Test fun glidePositionInterpolatesAndClampsToEndpoints() {
        val start = RidePoint(21.0, 79.0)
        val end = RidePoint(21.01, 79.02)
        assertEquals(start, interpolateRidePoint(start, end, -1f))
        val middle = interpolateRidePoint(start, end, 0.5f)
        assertEquals(21.005, middle.lat, 0.000001)
        assertEquals(79.01, middle.lng, 0.000001)
        assertEquals(end, interpolateRidePoint(start, end, 2f))
    }
}
