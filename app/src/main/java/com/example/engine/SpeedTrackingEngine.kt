package com.example.engine

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Offline-first speed tracking engine built strictly on Android's native:
 * - LocationManager.GPS_PROVIDER (zero Google Play Services dependency)
 * - GnssStatus.Callback (live hardware satellite count)
 * - SensorManager (TYPE_LINEAR_ACCELERATION with TYPE_ACCELEROMETER HPF fallback)
 */
class SpeedTrackingEngine(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val locationManager =
        appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val sensorManager =
        appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val speedFilter = SpeedFilter()
    private val tripAccumulator = TripAccumulator()
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _telemetry = MutableStateFlow(TelemetrySnapshot())
    val telemetry: StateFlow<TelemetrySnapshot> = _telemetry.asStateFlow()

    private val _tripState = MutableStateFlow(TripState.IDLE)
    val tripState: StateFlow<TripState> = _tripState.asStateFlow()

    private var isListeningGps = false
    private var isListeningSensors = false
    private var tickJob: Job? = null
    private var lastLocation: Location? = null
    private var lastFixElapsedMs: Long = 0L
    private var maxPlausibleSpeedMps: Double = TransportMode.CAR.maxPlausibleSpeedMps

    // Fallback high-pass gravity estimate (used only if TYPE_LINEAR_ACCELERATION is absent)
    private var activeImuSource = ImuSource.UNAVAILABLE
    private val gravity = FloatArray(3)
    private var gravityInitialized = false

    // Ring buffer for live Raw vs Filtered speed comparison sparkline
    private val sampleHistory = ArrayDeque<SpeedSamplePoint>(MAX_HISTORY_POINTS)

    // Throttling UI updates from high-frequency 50Hz IMU callbacks
    private var lastImuUiEmitMs = 0L

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            handleLocationUpdate(location)
        }

        override fun onProviderEnabled(provider: String) {
            if (provider == LocationManager.GPS_PROVIDER) {
                _telemetry.update {
                    if (it.gpsStatus == GpsStatus.GPS_DISABLED) {
                        it.copy(gpsStatus = GpsStatus.SEARCHING)
                    } else {
                        it
                    }
                }
            }
        }

        override fun onProviderDisabled(provider: String) {
            if (provider == LocationManager.GPS_PROVIDER) {
                _telemetry.update {
                    it.copy(
                        gpsStatus = GpsStatus.GPS_DISABLED,
                        satellitesUsed = 0,
                        satellitesInView = 0,
                    )
                }
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
    }

    private val gnssStatusCallback = object : GnssStatus.Callback() {
        override fun onSatelliteStatusChanged(status: GnssStatus) {
            val total = status.satelliteCount
            var used = 0
            for (i in 0 until total) {
                if (status.usedInFix(i)) used++
            }
            _telemetry.update {
                it.copy(satellitesInView = total, satellitesUsed = used)
            }
        }
    }

    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val nowMs = SystemClock.elapsedRealtime()
            val linX: Float
            val linY: Float
            val linZ: Float

            when (activeImuSource) {
                ImuSource.LINEAR_ACCELERATION -> {
                    linX = event.values[0]
                    linY = event.values[1]
                    linZ = event.values[2]
                }

                ImuSource.ACCELEROMETER_HPF -> {
                    if (!gravityInitialized) {
                        gravity[0] = event.values[0]
                        gravity[1] = event.values[1]
                        gravity[2] = event.values[2]
                        gravityInitialized = true
                    } else {
                        val alpha = 0.8f
                        gravity[0] = alpha * gravity[0] + (1f - alpha) * event.values[0]
                        gravity[1] = alpha * gravity[1] + (1f - alpha) * event.values[1]
                        gravity[2] = alpha * gravity[2] + (1f - alpha) * event.values[2]
                    }
                    linX = event.values[0] - gravity[0]
                    linY = event.values[1] - gravity[1]
                    linZ = event.values[2] - gravity[2]
                }

                ImuSource.UNAVAILABLE -> return
            }

            val output = speedFilter.onLinearAcceleration(linX, linY, linZ, nowMs)
            val absG = abs(output.longitudinalAccelMps2) / SpeedUnit.GRAVITY_MPS2
            tripAccumulator.onAccelerometerSample(absG, _tripState.value == TripState.TRACKING)

            // Emit to UI at ~15Hz max to keep Compose silky smooth and battery-friendly
            if (nowMs - lastImuUiEmitMs >= IMU_UI_EMIT_INTERVAL_MS) {
                lastImuUiEmitMs = nowMs
                _telemetry.update {
                    it.copy(
                        filteredSpeedMps = output.filteredSpeedMps,
                        linearAccelMps2 = output.accelMagnitudeMps2,
                        longitudinalAccelMps2 = output.longitudinalAccelMps2,
                        accelX = linX,
                        accelY = linY,
                        accelZ = linZ,
                        peakGForce = tripAccumulator.peakGForce,
                        kalmanVarianceP = output.kalmanVarianceP,
                        isStandstillLocked = output.isStandstillLocked,
                        imuSource = activeImuSource,
                    )
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun updateFilterConfig(config: FilterConfig) {
        speedFilter.updateConfig(config)
        val out = speedFilter.currentOutput()
        _telemetry.update {
            it.copy(
                filteredSpeedMps = out.filteredSpeedMps,
                kalmanVarianceP = out.kalmanVarianceP,
                isStandstillLocked = out.isStandstillLocked,
            )
        }
    }

    fun updateMaxPlausibleSpeed(maxMps: Double) {
        maxPlausibleSpeedMps = maxMps
        tripAccumulator.maxPlausibleSpeedMps = maxMps
    }

    fun isGpsProviderEnabled(): Boolean {
        return try {
            locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun startSensorsAndGps(hasLocationPermission: Boolean) {
        startImuSensors()
        startTicker()

        if (!hasLocationPermission) {
            stopGpsUpdates()
            _telemetry.update { it.copy(gpsStatus = GpsStatus.NO_PERMISSION) }
            return
        }

        if (!isGpsProviderEnabled()) {
            stopGpsUpdates()
            _telemetry.update { it.copy(gpsStatus = GpsStatus.GPS_DISABLED) }
            return
        }

        if (isListeningGps) return

        try {
            val hasGpsHardware = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                locationManager.hasProvider(LocationManager.GPS_PROVIDER)
            } else {
                locationManager.allProviders.contains(LocationManager.GPS_PROVIDER)
            }

            if (!hasGpsHardware) {
                _telemetry.update { it.copy(gpsStatus = GpsStatus.GPS_DISABLED) }
                return
            }

            _telemetry.update { it.copy(gpsStatus = GpsStatus.SEARCHING) }

            locationManager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                GPS_MIN_TIME_MS,
                GPS_MIN_DISTANCE_M,
                locationListener,
                Looper.getMainLooper(),
            )
            locationManager.registerGnssStatusCallback(gnssStatusCallback, mainHandler)
            isListeningGps = true
        } catch (_: SecurityException) {
            _telemetry.update { it.copy(gpsStatus = GpsStatus.NO_PERMISSION) }
        } catch (_: IllegalArgumentException) {
            _telemetry.update { it.copy(gpsStatus = GpsStatus.GPS_DISABLED) }
        }
    }

    fun stopAll() {
        stopGpsUpdates()
        stopImuSensors()
        tickJob?.cancel()
        tickJob = null
    }

    fun startTrip() {
        val now = SystemClock.elapsedRealtime()
        tripAccumulator.start(now)
        _tripState.value = TripState.TRACKING
        refreshTripTelemetry(now)
    }

    fun pauseTrip() {
        val now = SystemClock.elapsedRealtime()
        tripAccumulator.pause(now)
        _tripState.value = TripState.PAUSED
        refreshTripTelemetry(now)
    }

    fun resumeTrip() {
        val now = SystemClock.elapsedRealtime()
        tripAccumulator.start(now)
        _tripState.value = TripState.TRACKING
        refreshTripTelemetry(now)
    }

    fun resetTrip() {
        tripAccumulator.reset()
        speedFilter.reset()
        sampleHistory.clear()
        lastLocation = null
        _tripState.value = TripState.IDLE
        _telemetry.update {
            it.copy(
                filteredSpeedMps = 0.0,
                rawSpeedMps = 0.0,
                maxSpeedMps = 0.0,
                averageSpeedMps = 0.0,
                tripDistanceMeters = 0.0,
                tripDurationMs = 0L,
                peakGForce = 0.0,
                kalmanVarianceP = 2.0,
                isStandstillLocked = true,
                gpsFixCount = 0,
                speedHistory = emptyList(),
                routePoints = emptyList(),
            )
        }
    }

    fun release() {
        stopAll()
        engineScope.cancel()
    }

    private fun startImuSensors() {
        if (isListeningSensors) return

        val linearSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
        val fallbackAccel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        val chosen = when {
            linearSensor != null -> {
                activeImuSource = ImuSource.LINEAR_ACCELERATION
                linearSensor
            }
            fallbackAccel != null -> {
                activeImuSource = ImuSource.ACCELEROMETER_HPF
                gravityInitialized = false
                fallbackAccel
            }
            else -> {
                activeImuSource = ImuSource.UNAVAILABLE
                null
            }
        }

        if (chosen != null) {
            isListeningSensors = sensorManager.registerListener(
                sensorListener,
                chosen,
                SensorManager.SENSOR_DELAY_GAME,
            )
        }

        _telemetry.update { it.copy(imuSource = activeImuSource) }
    }

    private fun stopImuSensors() {
        if (!isListeningSensors) return
        sensorManager.unregisterListener(sensorListener)
        isListeningSensors = false
    }

    private fun stopGpsUpdates() {
        if (!isListeningGps) return
        try {
            locationManager.removeUpdates(locationListener)
            locationManager.unregisterGnssStatusCallback(gnssStatusCallback)
        } catch (_: SecurityException) {
            // Permission may have been revoked externally
        }
        isListeningGps = false
    }

    private fun handleLocationUpdate(location: Location) {
        val nowMs = SystemClock.elapsedRealtime()
        lastFixElapsedMs = nowMs

        // Derive raw speed: prefer GPS Doppler speed when available, else fallback to delta distance/time
        val rawSpeedMps = if (location.hasSpeed() && location.speed >= 0f) {
            location.speed.toDouble()
        } else {
            val prev = lastLocation
            if (prev != null) {
                val dtSec = ((location.elapsedRealtimeNanos - prev.elapsedRealtimeNanos) / 1_000_000_000.0)
                if (dtSec > 0.2) {
                    (prev.distanceTo(location) / dtSec).coerceIn(0.0, maxPlausibleSpeedMps)
                } else {
                    0.0
                }
            } else {
                0.0
            }
        }
        lastLocation = location

        val accuracy = if (location.hasAccuracy()) location.accuracy else null
        val output = speedFilter.onGpsSpeed(rawSpeedMps, accuracy, nowMs)

        val bearing = if (location.hasBearing()) location.bearing else null
        tripAccumulator.onLocationFix(
            latitude = location.latitude,
            longitude = location.longitude,
            accuracyMeters = accuracy,
            filteredSpeedMps = output.filteredSpeedMps,
            elapsedRealtimeMs = nowMs,
            isTracking = _tripState.value == TripState.TRACKING,
            bearingDeg = bearing,
        )

        recordSample(nowMs, output.rawSpeedMps, output.filteredSpeedMps)

        _telemetry.update {
            it.copy(
                gpsStatus = GpsStatus.LOCKED,
                filteredSpeedMps = output.filteredSpeedMps,
                rawSpeedMps = output.rawSpeedMps,
                maxSpeedMps = tripAccumulator.maxSpeedMps,
                averageSpeedMps = tripAccumulator.averageSpeedMps(nowMs),
                tripDistanceMeters = tripAccumulator.tripDistanceMeters,
                tripDurationMs = tripAccumulator.durationMs(nowMs),
                gpsAccuracyMeters = accuracy,
                altitudeMeters = if (location.hasAltitude()) location.altitude else null,
                bearingDeg = if (location.hasBearing()) location.bearing else null,
                latitude = location.latitude,
                longitude = location.longitude,
                linearAccelMps2 = output.accelMagnitudeMps2,
                longitudinalAccelMps2 = output.longitudinalAccelMps2,
                peakGForce = tripAccumulator.peakGForce,
                kalmanVarianceP = output.kalmanVarianceP,
                isStandstillLocked = output.isStandstillLocked,
                gpsFixCount = tripAccumulator.gpsFixCount,
                lastFixElapsedMs = nowMs,
                speedHistory = sampleHistory.toList(),
                routePoints = tripAccumulator.routePointsSnapshot(),
            )
        }
    }

    private fun startTicker() {
        if (tickJob?.isActive == true) return
        tickJob = engineScope.launch {
            while (isActive) {
                delay(TICK_INTERVAL_MS)
                val nowMs = SystemClock.elapsedRealtime()
                val current = _telemetry.value

                // Check for signal timeout when previously locked
                val updatedStatus = when {
                    current.gpsStatus == GpsStatus.LOCKED &&
                        lastFixElapsedMs > 0L &&
                        nowMs - lastFixElapsedMs > SIGNAL_LOST_TIMEOUT_MS -> GpsStatus.SIGNAL_LOST
                    current.gpsStatus == GpsStatus.GPS_DISABLED && isGpsProviderEnabled() -> GpsStatus.SEARCHING
                    else -> current.gpsStatus
                }

                // Append gentle sparkline sample when actively receiving fixes
                if (updatedStatus == GpsStatus.LOCKED &&
                    (sampleHistory.isEmpty() || nowMs - sampleHistory.last().timestampMs >= 500L)
                ) {
                    val out = speedFilter.currentOutput()
                    recordSample(nowMs, out.rawSpeedMps, out.filteredSpeedMps)
                }

                _telemetry.update {
                    it.copy(
                        gpsStatus = updatedStatus,
                        tripDurationMs = tripAccumulator.durationMs(nowMs),
                        averageSpeedMps = tripAccumulator.averageSpeedMps(nowMs),
                        speedHistory = if (updatedStatus == GpsStatus.LOCKED) sampleHistory.toList() else it.speedHistory,
                    )
                }
            }
        }
    }

    private fun refreshTripTelemetry(nowMs: Long) {
        _telemetry.update {
            it.copy(
                maxSpeedMps = tripAccumulator.maxSpeedMps,
                averageSpeedMps = tripAccumulator.averageSpeedMps(nowMs),
                tripDistanceMeters = tripAccumulator.tripDistanceMeters,
                tripDurationMs = tripAccumulator.durationMs(nowMs),
                peakGForce = tripAccumulator.peakGForce,
                gpsFixCount = tripAccumulator.gpsFixCount,
                routePoints = tripAccumulator.routePointsSnapshot(),
            )
        }
    }

    private fun recordSample(timestampMs: Long, rawMps: Double, filteredMps: Double) {
        if (sampleHistory.size >= MAX_HISTORY_POINTS) {
            sampleHistory.removeFirst()
        }
        sampleHistory.addLast(
            SpeedSamplePoint(
                timestampMs = timestampMs,
                rawSpeedMps = rawMps,
                filteredSpeedMps = filteredMps,
            )
        )
    }

    companion object {
        private const val GPS_MIN_TIME_MS = 500L
        private const val GPS_MIN_DISTANCE_M = 0f
        private const val IMU_UI_EMIT_INTERVAL_MS = 65L // ~15 Hz UI emit
        private const val TICK_INTERVAL_MS = 250L
        private const val SIGNAL_LOST_TIMEOUT_MS = 5_500L
        private const val MAX_HISTORY_POINTS = 60
    }
}
