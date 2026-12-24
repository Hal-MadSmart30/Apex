package com.example.engine

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Pure-Kotlin sensor-fusion speed filter combining:
 * 1. A 1D Kalman filter (constant-velocity model with adaptive process noise Q and
 *    accuracy-weighted measurement noise R).
 * 2. Online mount-axis alignment for device linear acceleration (works at any phone
 *    mounting angle inside a vehicle without requiring manual calibration).
 * 3. Zero-Velocity Update (ZUPT) standstill locking to eliminate stoplight GPS jitter.
 * 4. Optional Adaptive Exponential Moving Average (EMA) and Raw GPS modes.
 */
class SpeedFilter(
    private var config: FilterConfig = FilterConfig(),
) {
    // Kalman state: estimated speed (m/s) and estimation error variance P
    private var kalmanVelocityMps: Double = 0.0
    private var kalmanVarianceP: Double = 2.0

    // EMA state
    private var emaVelocityMps: Double = 0.0
    private var emaInitialized: Boolean = false

    // Raw GPS tracking
    private var lastRawSpeedMps: Double = 0.0
    private var lastGpsTimestampMs: Long? = null
    private var lastGpsSpeedForAxisMps: Double = 0.0

    // IMU tracking & dynamic longitudinal axis estimate
    private var lastImuTimestampMs: Long? = null
    private var smoothedAccelMag: Double = 0.0
    private var lastLongitudinalAccelMps2: Double = 0.0
    private var quietDurationMs: Long = 0L
    private var standstillLocked: Boolean = true
    private var outlierStreak: Int = 0

    // Learned device-frame forward axis (adapted online from GPS dv/dt vs linear accel vector)
    private var axisX: Double = 0.0
    private var axisY: Double = 0.0
    private var axisZ: Double = 0.0
    private var axisConfidence: Double = 0.0

    // Smoothed linear acceleration vector for axis correlation
    private var filtAx: Double = 0.0
    private var filtAy: Double = 0.0
    private var filtAz: Double = 0.0

    data class FilterOutput(
        val filteredSpeedMps: Double,
        val rawSpeedMps: Double,
        val kalmanVarianceP: Double,
        val accelMagnitudeMps2: Double,
        val longitudinalAccelMps2: Double,
        val isStandstillLocked: Boolean,
    )

    fun updateConfig(newConfig: FilterConfig) {
        config = newConfig
    }

    fun getConfig(): FilterConfig = config

    fun reset() {
        kalmanVelocityMps = 0.0
        kalmanVarianceP = 2.0
        emaVelocityMps = 0.0
        emaInitialized = false
        lastRawSpeedMps = 0.0
        lastGpsTimestampMs = null
        lastGpsSpeedForAxisMps = 0.0
        lastImuTimestampMs = null
        smoothedAccelMag = 0.0
        lastLongitudinalAccelMps2 = 0.0
        quietDurationMs = 0L
        standstillLocked = true
        outlierStreak = 0
        axisX = 0.0
        axisY = 0.0
        axisZ = 0.0
        axisConfidence = 0.0
        filtAx = 0.0
        filtAy = 0.0
        filtAz = 0.0
    }

    /**
     * High-frequency prediction step driven by SensorManager linear acceleration (m/s^2).
     * Works safely at arbitrary mounting orientations using an online-learned forward axis
     * plus magnitude-based adaptive process noise and ZUPT standstill detection.
     */
    fun onLinearAcceleration(
        ax: Float,
        ay: Float,
        az: Float,
        timestampMs: Long,
    ): FilterOutput {
        val prevTs = lastImuTimestampMs
        lastImuTimestampMs = timestampMs
        val dtSec = if (prevTs != null) {
            ((timestampMs - prevTs) / 1000.0).coerceIn(0.0, 0.25)
        } else {
            0.0
        }

        // Light low-pass on raw linear accel vector to reject high-frequency engine/road buzz
        val vecAlpha = if (dtSec > 0.0) (dtSec / (dtSec + 0.14)).coerceIn(0.05, 0.5) else 0.2
        filtAx += vecAlpha * (ax - filtAx)
        filtAy += vecAlpha * (ay - filtAy)
        filtAz += vecAlpha * (az - filtAz)

        val mag = sqrt(filtAx * filtAx + filtAy * filtAy + filtAz * filtAz)
        // Remove tiny MEMS bias noise floor
        val cleanMag = if (mag < 0.12) 0.0 else mag
        smoothedAccelMag = 0.85 * smoothedAccelMag + 0.15 * cleanMag

        // Track quiet window for Zero-Velocity Update (ZUPT)
        if (smoothedAccelMag < QUIET_ACCEL_THRESHOLD_MPS2) {
            quietDurationMs = (quietDurationMs + (dtSec * 1000.0).toLong()).coerceAtMost(10_000L)
        } else {
            quietDurationMs = 0L
        }

        // Project onto learned vehicle forward axis when confidence is sufficient
        val projectedAccel = if (axisConfidence > 0.18) {
            val rawProj = filtAx * axisX + filtAy * axisY + filtAz * axisZ
            // Clamp extreme pothole/handling spikes
            (rawProj * axisConfidence).coerceIn(-MAX_LONGITUDINAL_ACCEL_MPS2, MAX_LONGITUDINAL_ACCEL_MPS2)
        } else {
            0.0
        }
        lastLongitudinalAccelMps2 = projectedAccel

        if (config.mode == FilterMode.KALMAN && dtSec > 0.0) {
            // Adaptive process noise: respond sharply when vehicle accelerates/brakes,
            // damp tightly when cruising smoothly or stopped.
            val motionBoost = 1.0 + (smoothedAccelMag * 1.4).coerceAtMost(6.0)
            val effectiveQ = if (standstillLocked && smoothedAccelMag < WAKE_ACCEL_THRESHOLD_MPS2) {
                config.processNoiseQ * 0.15
            } else {
                config.processNoiseQ * motionBoost
            }

            // Predict velocity state from IMU longitudinal acceleration when confident
            val velocityDelta = if (axisConfidence > 0.25 && !standstillLocked) {
                projectedAccel * dtSec
            } else {
                0.0
            }

            kalmanVelocityMps = (kalmanVelocityMps + velocityDelta).coerceAtLeast(0.0)
            kalmanVarianceP = (kalmanVarianceP + effectiveQ * dtSec).coerceIn(0.02, 25.0)

            // Apply ZUPT standstill lock when IMU is calm and speed is near zero
            if (quietDurationMs >= ZUPT_HOLD_MS && kalmanVelocityMps < config.deadbandMps * 1.6) {
                kalmanVelocityMps *= 0.72
                if (kalmanVelocityMps < config.deadbandMps * 0.5) {
                    kalmanVelocityMps = 0.0
                    standstillLocked = true
                    kalmanVarianceP = min(kalmanVarianceP, 0.25)
                }
            }
        }

        return currentOutput()
    }

    /**
     * Measurement update step driven by LocationManager GPS_PROVIDER fixes.
     */
    fun onGpsSpeed(
        rawSpeedMps: Double,
        accuracyMeters: Float?,
        timestampMs: Long,
    ): FilterOutput {
        val sanitizedRaw = rawSpeedMps.coerceAtLeast(0.0)
        val prevGpsTs = lastGpsTimestampMs
        val dtSec = if (prevGpsTs != null) {
            ((timestampMs - prevGpsTs) / 1000.0).coerceIn(0.1, 10.0)
        } else {
            1.0
        }

        // Update online forward-axis estimate when GPS reports genuine acceleration/braking
        if (prevGpsTs != null && smoothedAccelMag > 0.35 && sanitizedRaw > 2.0) {
            val gpsAccel = (sanitizedRaw - lastGpsSpeedForAxisMps) / dtSec
            if (abs(gpsAccel) in 0.45..8.5) {
                val vecNorm = sqrt(filtAx * filtAx + filtAy * filtAy + filtAz * filtAz)
                if (vecNorm > 0.35) {
                    // Align learned axis sign with GPS acceleration direction
                    val sign = if (gpsAccel >= 0.0) 1.0 else -1.0
                    val nx = (filtAx / vecNorm) * sign
                    val ny = (filtAy / vecNorm) * sign
                    val nz = (filtAz / vecNorm) * sign
                    val learnRate = 0.14
                    val bx = axisX * (1.0 - learnRate) + nx * learnRate
                    val by = axisY * (1.0 - learnRate) + ny * learnRate
                    val bz = axisZ * (1.0 - learnRate) + nz * learnRate
                    val bNorm = sqrt(bx * bx + by * by + bz * bz)
                    if (bNorm > 0.001) {
                        axisX = bx / bNorm
                        axisY = by / bNorm
                        axisZ = bz / bNorm
                        axisConfidence = (axisConfidence + 0.08).coerceAtMost(1.0)
                    }
                }
            }
        } else if (axisConfidence > 0.0) {
            // Very slow confidence decay in case phone is re-mounted
            axisConfidence = (axisConfidence - 0.002).coerceAtLeast(0.0)
        }

        // Check for physically impossible single-fix GPS teleport spike
        val impliedAccel = if (prevGpsTs != null) abs(sanitizedRaw - lastRawSpeedMps) / dtSec else 0.0
        val isLikelySpike = prevGpsTs != null &&
            impliedAccel > MAX_PLAUSIBLE_GPS_ACCEL_MPS2 &&
            outlierStreak < 2

        val measurementMps = if (isLikelySpike) {
            outlierStreak += 1
            // Inflate R heavily rather than hard-dropping if GPS recovers
            lastRawSpeedMps
        } else {
            outlierStreak = 0
            lastRawSpeedMps = sanitizedRaw
            lastGpsSpeedForAxisMps = sanitizedRaw
            lastGpsTimestampMs = timestampMs
            sanitizedRaw
        }

        // Determine accuracy-weighted measurement noise R
        val accuracyFactor = when {
            accuracyMeters == null -> 1.3
            accuracyMeters <= 5f -> 0.75
            accuracyMeters <= 12f -> 1.0
            accuracyMeters <= 25f -> 1.8
            else -> 3.4
        }
        val spikeInflation = if (isLikelySpike) 6.0 else 1.0
        val effectiveR = (config.measurementNoiseR * accuracyFactor * spikeInflation).coerceAtLeast(0.15)

        // 1. Update Kalman Filter
        val kGain = kalmanVarianceP / (kalmanVarianceP + effectiveR)
        kalmanVelocityMps = (kalmanVelocityMps + kGain * (measurementMps - kalmanVelocityMps))
            .coerceAtLeast(0.0)
        kalmanVarianceP = ((1.0 - kGain) * kalmanVarianceP).coerceAtLeast(0.02)

        // Standstill zero-snap for Kalman
        if (measurementMps < config.deadbandMps && smoothedAccelMag < WAKE_ACCEL_THRESHOLD_MPS2) {
            standstillLocked = true
            kalmanVelocityMps = 0.0
            kalmanVarianceP = min(kalmanVarianceP, 0.4)
        } else if (measurementMps >= config.deadbandMps * 1.4 || kalmanVelocityMps >= config.deadbandMps * 1.4) {
            standstillLocked = false
        }

        // 2. Update Adaptive EMA (kept hot so switching modes feels instantaneous)
        if (!emaInitialized) {
            emaVelocityMps = measurementMps
            emaInitialized = true
        } else {
            val motionBoost = if (smoothedAccelMag > 0.6) 0.14 else 0.0
            val adaptiveAlpha = (config.emaAlpha + motionBoost).coerceIn(0.05, 0.95)
            emaVelocityMps = adaptiveAlpha * measurementMps + (1.0 - adaptiveAlpha) * emaVelocityMps
            if (emaVelocityMps < config.deadbandMps && measurementMps < config.deadbandMps) {
                emaVelocityMps = 0.0
            }
        }

        return currentOutput()
    }

    fun currentOutput(): FilterOutput {
        val outputSpeed = when (config.mode) {
            FilterMode.KALMAN -> if (kalmanVelocityMps < config.deadbandMps && standstillLocked) 0.0 else kalmanVelocityMps
            FilterMode.EMA -> if (emaVelocityMps < config.deadbandMps) 0.0 else emaVelocityMps
            FilterMode.RAW -> if (lastRawSpeedMps < config.deadbandMps) 0.0 else lastRawSpeedMps
        }
        return FilterOutput(
            filteredSpeedMps = max(0.0, outputSpeed),
            rawSpeedMps = max(0.0, lastRawSpeedMps),
            kalmanVarianceP = kalmanVarianceP,
            accelMagnitudeMps2 = smoothedAccelMag,
            longitudinalAccelMps2 = lastLongitudinalAccelMps2,
            isStandstillLocked = standstillLocked,
        )
    }

    companion object {
        private const val QUIET_ACCEL_THRESHOLD_MPS2 = 0.25
        private const val WAKE_ACCEL_THRESHOLD_MPS2 = 0.48
        private const val ZUPT_HOLD_MS = 650L
        private const val MAX_LONGITUDINAL_ACCEL_MPS2 = 12.0
        private const val MAX_PLAUSIBLE_GPS_ACCEL_MPS2 = 22.0
    }
}
