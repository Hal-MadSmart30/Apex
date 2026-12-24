package com.example.engine

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin accumulator for trip distance, max speed, average speed, and duration.
 * Uses Haversine distance with accuracy and teleport-spike rejection so GPS drift
 * does not artificially inflate trip metrics while stopped.
 */
class TripAccumulator {
    var tripDistanceMeters: Double = 0.0
        private set
    var maxSpeedMps: Double = 0.0
        private set
    var peakGForce: Double = 0.0
        private set
    var gpsFixCount: Int = 0
        private set

    var maxPlausibleSpeedMps: Double = DEFAULT_MAX_PLAUSIBLE_SPEED_MPS

    private var accumulatedDurationMs: Long = 0L
    private var activeSegmentStartMs: Long? = null

    private var lastAcceptedLat: Double? = null
    private var lastAcceptedLon: Double? = null
    private var lastAcceptedElapsedMs: Long? = null

    private val _routePoints = mutableListOf<RoutePoint>()

    fun routePointsSnapshot(): List<RoutePoint> = _routePoints.toList()

    fun start(elapsedRealtimeMs: Long) {
        if (activeSegmentStartMs == null) {
            activeSegmentStartMs = elapsedRealtimeMs
            // Force a fresh anchor point on resume so paused gap doesn't draw a straight line
            lastAcceptedLat = null
            lastAcceptedLon = null
            lastAcceptedElapsedMs = null
        }
    }

    fun pause(elapsedRealtimeMs: Long) {
        activeSegmentStartMs?.let { start ->
            if (elapsedRealtimeMs > start) {
                accumulatedDurationMs += (elapsedRealtimeMs - start)
            }
            activeSegmentStartMs = null
        }
        lastAcceptedLat = null
        lastAcceptedLon = null
        lastAcceptedElapsedMs = null
    }

    fun reset() {
        tripDistanceMeters = 0.0
        maxSpeedMps = 0.0
        peakGForce = 0.0
        gpsFixCount = 0
        accumulatedDurationMs = 0L
        activeSegmentStartMs = null
        lastAcceptedLat = null
        lastAcceptedLon = null
        lastAcceptedElapsedMs = null
        _routePoints.clear()
    }

    fun durationMs(nowElapsedRealtimeMs: Long): Long {
        val currentSegment = activeSegmentStartMs?.let { start ->
            max(0L, nowElapsedRealtimeMs - start)
        } ?: 0L
        return accumulatedDurationMs + currentSegment
    }

    fun averageSpeedMps(nowElapsedRealtimeMs: Long): Double {
        val sec = durationMs(nowElapsedRealtimeMs) / 1000.0
        return if (sec >= 1.0 && tripDistanceMeters > 0.0) {
            tripDistanceMeters / sec
        } else {
            0.0
        }
    }

    fun onAccelerometerSample(absGForce: Double, isTracking: Boolean) {
        if (!isTracking) return
        if (absGForce in 0.0..5.0 && absGForce > peakGForce) {
            peakGForce = absGForce
        }
    }

    fun onLocationFix(
        latitude: Double,
        longitude: Double,
        accuracyMeters: Float?,
        filteredSpeedMps: Double,
        elapsedRealtimeMs: Long,
        isTracking: Boolean,
        bearingDeg: Float? = null,
    ) {
        gpsFixCount += 1
        if (!isTracking) return

        val acceptableAccuracy = accuracyMeters == null || accuracyMeters <= MAX_DISTANCE_ACCURACY_METERS

        // Update max speed with accuracy & plausibility guards
        if ((accuracyMeters == null || accuracyMeters <= MAX_SPEED_ACCURACY_METERS) &&
            filteredSpeedMps in 0.0..maxPlausibleSpeedMps &&
            filteredSpeedMps > maxSpeedMps
        ) {
            maxSpeedMps = filteredSpeedMps
        }

        if (!acceptableAccuracy) return

        val prevLat = lastAcceptedLat
        val prevLon = lastAcceptedLon
        val prevTs = lastAcceptedElapsedMs

        if (prevLat == null || prevLon == null || prevTs == null) {
            lastAcceptedLat = latitude
            lastAcceptedLon = longitude
            lastAcceptedElapsedMs = elapsedRealtimeMs
            appendRoutePoint(
                RoutePoint(
                    latitude = latitude,
                    longitude = longitude,
                    distanceMeters = tripDistanceMeters,
                    bearingDeg = bearingDeg,
                    timestampMs = elapsedRealtimeMs,
                    isSegmentStart = true,
                )
            )
            return
        }

        val dtSec = ((elapsedRealtimeMs - prevTs) / 1000.0)
        if (dtSec <= 0.05) return

        val stepMeters = haversineMeters(prevLat, prevLon, latitude, longitude)
        val impliedSpeedMps = stepMeters / dtSec

        // Reject GPS teleport jumps
        if (impliedSpeedMps > maxPlausibleSpeedMps) return

        // Reject stationary micro-drift
        val driftFloor = max(MIN_STEP_METERS, (accuracyMeters ?: 5f) * 0.45)
        val isLikelyMoving = filteredSpeedMps >= MOVING_SPEED_THRESHOLD_MPS || stepMeters >= driftFloor

        if (isLikelyMoving && stepMeters >= MIN_STEP_METERS) {
            tripDistanceMeters += stepMeters
            lastAcceptedLat = latitude
            lastAcceptedLon = longitude
            lastAcceptedElapsedMs = elapsedRealtimeMs
            appendRoutePoint(
                RoutePoint(
                    latitude = latitude,
                    longitude = longitude,
                    distanceMeters = tripDistanceMeters,
                    bearingDeg = bearingDeg,
                    timestampMs = elapsedRealtimeMs,
                    isSegmentStart = false,
                )
            )
        }
    }

    private fun appendRoutePoint(point: RoutePoint) {
        _routePoints.add(point)
        if (_routePoints.size > MAX_ROUTE_POINTS) {
            val compacted = ArrayList<RoutePoint>(_routePoints.size / 2 + 2)
            _routePoints.forEachIndexed { idx, p ->
                if (idx == 0 || idx == _routePoints.lastIndex || p.isSegmentStart || idx % 2 == 0) {
                    compacted.add(p)
                }
            }
            _routePoints.clear()
            _routePoints.addAll(compacted)
        }
    }

    companion object {
        private const val EARTH_RADIUS_METERS = 6_371_000.0
        private const val MAX_DISTANCE_ACCURACY_METERS = 35f
        private const val MAX_SPEED_ACCURACY_METERS = 25f
        private const val DEFAULT_MAX_PLAUSIBLE_SPEED_MPS = 120.0 // ~432 km/h
        private const val MIN_STEP_METERS = 1.2
        private const val MOVING_SPEED_THRESHOLD_MPS = 0.6
        private const val MAX_ROUTE_POINTS = 600

        fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val rLat1 = Math.toRadians(lat1)
            val rLat2 = Math.toRadians(lat2)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(rLat1) * cos(rLat2) * sin(dLon / 2) * sin(dLon / 2)
            val c = 2 * asin(sqrt(a.coerceIn(0.0, 1.0)))
            return EARTH_RADIUS_METERS * c
        }
    }
}
