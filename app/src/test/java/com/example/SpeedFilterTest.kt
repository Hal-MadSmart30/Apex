package com.example

import com.example.engine.FilterConfig
import com.example.engine.FilterMode
import com.example.engine.RoutePoint
import com.example.engine.SpeedFilter
import com.example.engine.SpeedUnit
import com.example.engine.TransportMode
import com.example.engine.TripAccumulator
import com.example.ui.components.computeRouteMilestones
import com.example.ui.components.projectRoutePoints
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedFilterTest {

    @Test
    fun standstillDeadbandLocksToZero() {
        val filter = SpeedFilter(FilterConfig(mode = FilterMode.KALMAN))
        // Simulate noisy low-speed GPS jitter while parked
        repeat(5) { i ->
            filter.onLinearAcceleration(0.02f, -0.01f, 0.01f, i * 200L)
            filter.onGpsSpeed(0.25, 6f, i * 200L + 100L)
        }
        val out = filter.currentOutput()
        assertEquals(0.0, out.filteredSpeedMps, 0.001)
        assertTrue(out.isStandstillLocked)
    }

    @Test
    fun kalmanSmoothsSuddenSingleFixSpike() {
        val filter = SpeedFilter(FilterConfig(mode = FilterMode.KALMAN, measurementNoiseR = 2.0))
        // Establish steady 20 m/s (~72 km/h)
        var t = 0L
        repeat(10) {
            t += 1000L
            filter.onGpsSpeed(20.0, 4f, t)
        }
        val beforeSpike = filter.currentOutput().filteredSpeedMps

        // Inject single impossible spike (e.g., tunnel bounce to 85 m/s)
        t += 1000L
        val afterSpike = filter.onGpsSpeed(85.0, 10f, t).filteredSpeedMps
        assertTrue("Spike should be heavily damped", afterSpike < beforeSpike + 2.0)
    }

    @Test
    fun emaTracksSpeedChangesSmoothly() {
        val filter = SpeedFilter(FilterConfig(mode = FilterMode.EMA, emaAlpha = 0.4))
        filter.onGpsSpeed(10.0, 5f, 1000L)
        val next = filter.onGpsSpeed(20.0, 5f, 2000L).filteredSpeedMps
        assertEquals(14.0, next, 0.5)
    }

    @Test
    fun unitConversionsAreAccurate() {
        assertEquals(36.0, SpeedUnit.KMH.convertSpeed(10.0), 0.01)
        assertEquals(22.37, SpeedUnit.MPH.convertSpeed(10.0), 0.05)
        assertEquals(1.0, SpeedUnit.KMH.convertDistance(1000.0), 0.001)
        assertEquals(1.0, SpeedUnit.MPH.convertDistance(1609.344), 0.001)
    }

    @Test
    fun tripAccumulatorComputesDistanceAvgAndMax() {
        val acc = TripAccumulator()
        acc.start(0L)
        // Two fixes ~111m apart in 10 seconds (~11.1 m/s ≈ 40 km/h)
        acc.onLocationFix(37.7749, -122.4194, 5f, 11.1, 1000L, isTracking = true)
        acc.onLocationFix(37.7759, -122.4194, 5f, 15.0, 11_000L, isTracking = true)

        assertTrue("Distance should be ~111m", acc.tripDistanceMeters in 105.0..118.0)
        assertEquals(15.0, acc.maxSpeedMps, 0.001)
        assertEquals(11_000L, acc.durationMs(11_000L))
        assertTrue("Average speed should be ~10.1 m/s", acc.averageSpeedMps(11_000L) in 9.5..10.8)

        acc.pause(11_000L)
        assertEquals(11_000L, acc.durationMs(20_000L))
    }

    @Test
    fun tripAccumulatorRejectsLowAccuracyDrift() {
        val acc = TripAccumulator()
        acc.start(0L)
        acc.onLocationFix(37.7749, -122.4194, 5f, 0.0, 1000L, isTracking = true)
        // Poor accuracy fix jumping 50 meters while stopped
        acc.onLocationFix(37.7754, -122.4194, 60f, 12.0, 2000L, isTracking = true)

        assertEquals(0.0, acc.tripDistanceMeters, 0.001)
        assertEquals(0.0, acc.maxSpeedMps, 0.001)
    }

    @Test
    fun transportModeAdjustsPlausibleMaxSpeedForFlight() {
        val acc = TripAccumulator()
        acc.start(0L)

        acc.maxPlausibleSpeedMps = TransportMode.CAR.maxPlausibleSpeedMps
        acc.onLocationFix(37.7749, -122.4194, 5f, 250.0, 1000L, isTracking = true)
        assertEquals(0.0, acc.maxSpeedMps, 0.001)

        acc.maxPlausibleSpeedMps = TransportMode.FLIGHT.maxPlausibleSpeedMps
        acc.onLocationFix(37.7749, -122.4194, 5f, 250.0, 2000L, isTracking = true)
        assertEquals(250.0, acc.maxSpeedMps, 0.001)
    }

    @Test
    fun tripAccumulatorRecordsRoutePointsWithPauseBreakAndReset() {
        val acc = TripAccumulator()
        acc.start(0L)
        acc.onLocationFix(37.7749, -122.4194, 5f, 5.0, 1000L, isTracking = true)
        acc.onLocationFix(37.7759, -122.4194, 5f, 11.1, 11_000L, isTracking = true)
        acc.pause(11_000L)
        acc.start(20_000L)
        acc.onLocationFix(37.7780, -122.4194, 5f, 10.0, 21_000L, isTracking = true)

        val pts = acc.routePointsSnapshot()
        assertEquals(3, pts.size)
        assertTrue(pts[0].isSegmentStart)
        assertTrue(!pts[1].isSegmentStart)
        assertTrue(pts[2].isSegmentStart)

        acc.reset()
        assertTrue(acc.routePointsSnapshot().isEmpty())
    }

    @Test
    fun projectRoutePointsAndMilestonesStayWithinBounds() {
        val points = listOf(
            RoutePoint(37.7749, -122.4194, distanceMeters = 0.0, isSegmentStart = true),
            RoutePoint(37.7760, -122.4194, distanceMeters = 122.0),
            RoutePoint(37.7775, -122.4180, distanceMeters = 330.0),
            RoutePoint(37.7795, -122.4165, distanceMeters = 600.0),
        )
        val projected = projectRoutePoints(
            points = points,
            widthPx = 300f,
            heightPx = 200f,
            paddingHorizontalPx = 20f,
            paddingTopPx = 20f,
            paddingBottomPx = 20f,
        )
        assertEquals(4, projected.size)
        assertTrue(projected.all { it.x in 19.9f..280.1f && it.y in 19.9f..180.1f })

        val milestones = computeRouteMilestones(projected, SpeedUnit.KMH, maxMarkers = 5)
        assertTrue("Expected at least one milestone pin", milestones.isNotEmpty())
    }
}
