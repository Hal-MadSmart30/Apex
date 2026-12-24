package com.example.engine

import kotlin.math.abs

enum class SpeedUnit(val shortLabel: String) {
    KMH("km/h"),
    MPH("mph");

    fun convertSpeed(mps: Double): Double = when (this) {
        KMH -> mps * MPS_TO_KMH
        MPH -> mps * MPS_TO_MPH
    }

    fun convertDistance(meters: Double): Double = when (this) {
        KMH -> meters / METERS_PER_KM
        MPH -> meters / METERS_PER_MILE
    }

    fun distanceUnitLabel(): String = when (this) {
        KMH -> "km"
        MPH -> "mi"
    }

    fun convertAltitude(meters: Double): Double = when (this) {
        KMH -> meters
        MPH -> meters * METERS_TO_FEET
    }

    fun altitudeUnitLabel(): String = when (this) {
        KMH -> "m"
        MPH -> "ft"
    }

    fun maxGaugeValue(): Float = when (this) {
        KMH -> 220f
        MPH -> 140f
    }

    fun majorTickStep(): Float = when (this) {
        KMH -> 20f
        MPH -> 20f
    }

    companion object {
        const val MPS_TO_KMH = 3.6
        const val MPS_TO_MPH = 2.23693629
        const val METERS_PER_KM = 1000.0
        const val METERS_PER_MILE = 1609.344
        const val METERS_TO_FEET = 3.28084
        const val GRAVITY_MPS2 = 9.80665
    }
}

enum class FilterMode {
    KALMAN,
    EMA,
    RAW
}

enum class GaugeMode {
    ANALOGUE,
    HYBRID,
    DIGITAL
}

enum class TransportMode(
    val maxSpeedKmh: Float,
    val majorStepKmh: Float,
    val minorStepKmh: Float,
    val maxSpeedMph: Float,
    val majorStepMph: Float,
    val minorStepMph: Float,
    val maxPlausibleSpeedMps: Double,
) {
    WALK(
        maxSpeedKmh = 20f,
        majorStepKmh = 5f,
        minorStepKmh = 1f,
        maxSpeedMph = 12f,
        majorStepMph = 3f,
        minorStepMph = 1f,
        maxPlausibleSpeedMps = 12.0,
    ),
    BICYCLE(
        maxSpeedKmh = 60f,
        majorStepKmh = 10f,
        minorStepKmh = 2f,
        maxSpeedMph = 40f,
        majorStepMph = 10f,
        minorStepMph = 2f,
        maxPlausibleSpeedMps = 35.0,
    ),
    MOTORBIKE(
        maxSpeedKmh = 200f,
        majorStepKmh = 20f,
        minorStepKmh = 5f,
        maxSpeedMph = 120f,
        majorStepMph = 20f,
        minorStepMph = 5f,
        maxPlausibleSpeedMps = 105.0,
    ),
    CAR(
        maxSpeedKmh = 240f,
        majorStepKmh = 20f,
        minorStepKmh = 5f,
        maxSpeedMph = 150f,
        majorStepMph = 20f,
        minorStepMph = 5f,
        maxPlausibleSpeedMps = 120.0,
    ),
    TRAIN(
        maxSpeedKmh = 360f,
        majorStepKmh = 40f,
        minorStepKmh = 10f,
        maxSpeedMph = 220f,
        majorStepMph = 40f,
        minorStepMph = 10f,
        maxPlausibleSpeedMps = 175.0,
    ),
    FLIGHT(
        maxSpeedKmh = 1000f,
        majorStepKmh = 200f,
        minorStepKmh = 50f,
        maxSpeedMph = 600f,
        majorStepMph = 100f,
        minorStepMph = 25f,
        maxPlausibleSpeedMps = 360.0, // ~1,296 km/h subsonic cruise safety ceiling
    );

    fun maxDial(unit: SpeedUnit): Float = when (unit) {
        SpeedUnit.KMH -> maxSpeedKmh
        SpeedUnit.MPH -> maxSpeedMph
    }

    fun majorStep(unit: SpeedUnit): Float = when (unit) {
        SpeedUnit.KMH -> majorStepKmh
        SpeedUnit.MPH -> majorStepMph
    }

    fun minorStep(unit: SpeedUnit): Float = when (unit) {
        SpeedUnit.KMH -> minorStepKmh
        SpeedUnit.MPH -> minorStepMph
    }

    fun digitalLabels(unit: SpeedUnit): List<Int> = when (this) {
        WALK -> if (unit == SpeedUnit.KMH) listOf(0, 5, 10, 15, 20) else listOf(0, 3, 6, 9, 12)
        BICYCLE -> if (unit == SpeedUnit.KMH) listOf(0, 15, 30, 45, 60) else listOf(0, 10, 20, 30, 40)
        MOTORBIKE -> if (unit == SpeedUnit.KMH) listOf(0, 50, 100, 150, 200) else listOf(0, 30, 60, 90, 120)
        CAR -> if (unit == SpeedUnit.KMH) listOf(0, 60, 120, 180, 240) else listOf(0, 40, 75, 110, 150)
        TRAIN -> if (unit == SpeedUnit.KMH) listOf(0, 90, 180, 270, 360) else listOf(0, 55, 110, 165, 220)
        FLIGHT -> if (unit == SpeedUnit.KMH) listOf(0, 250, 500, 750, 1000) else listOf(0, 150, 300, 450, 600)
    }
}

enum class GpsStatus {
    NO_PERMISSION,
    GPS_DISABLED,
    SEARCHING,
    LOCKED,
    SIGNAL_LOST
}

enum class TripState {
    IDLE,
    TRACKING,
    PAUSED
}

enum class ImuSource {
    LINEAR_ACCELERATION,
    ACCELEROMETER_HPF,
    UNAVAILABLE
}

data class FilterConfig(
    val mode: FilterMode = FilterMode.KALMAN,
    val processNoiseQ: Double = 0.65,
    val measurementNoiseR: Double = 1.6,
    val emaAlpha: Double = 0.35,
    val deadbandMps: Double = 0.35, // ~1.26 km/h zero-jitter snap threshold
)

data class SpeedSamplePoint(
    val timestampMs: Long,
    val rawSpeedMps: Double,
    val filteredSpeedMps: Double,
)

data class RoutePoint(
    val latitude: Double,
    val longitude: Double,
    val distanceMeters: Double,
    val bearingDeg: Float? = null,
    val timestampMs: Long = 0L,
    val isSegmentStart: Boolean = false,
)

data class TelemetrySnapshot(
    val gpsStatus: GpsStatus = GpsStatus.NO_PERMISSION,
    val filteredSpeedMps: Double = 0.0,
    val rawSpeedMps: Double = 0.0,
    val maxSpeedMps: Double = 0.0,
    val averageSpeedMps: Double = 0.0,
    val tripDistanceMeters: Double = 0.0,
    val tripDurationMs: Long = 0L,
    val gpsAccuracyMeters: Float? = null,
    val altitudeMeters: Double? = null,
    val bearingDeg: Float? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val satellitesUsed: Int = 0,
    val satellitesInView: Int = 0,
    val linearAccelMps2: Double = 0.0,
    val longitudinalAccelMps2: Double = 0.0,
    val accelX: Float = 0f,
    val accelY: Float = 0f,
    val accelZ: Float = 0f,
    val peakGForce: Double = 0.0,
    val kalmanVarianceP: Double = 1.0,
    val isStandstillLocked: Boolean = true,
    val gpsFixCount: Int = 0,
    val lastFixElapsedMs: Long = 0L,
    val imuSource: ImuSource = ImuSource.UNAVAILABLE,
    val speedHistory: List<SpeedSamplePoint> = emptyList(),
    val routePoints: List<RoutePoint> = emptyList(),
) {
    val speedKmh: Double get() = filteredSpeedMps * SpeedUnit.MPS_TO_KMH
    val speedMph: Double get() = filteredSpeedMps * SpeedUnit.MPS_TO_MPH
    val rawSpeedKmh: Double get() = rawSpeedMps * SpeedUnit.MPS_TO_KMH
    val rawSpeedMph: Double get() = rawSpeedMps * SpeedUnit.MPS_TO_MPH
    val filterDeltaMps: Double get() = abs(rawSpeedMps - filteredSpeedMps)
    val currentGForce: Double get() = longitudinalAccelMps2 / SpeedUnit.GRAVITY_MPS2
}
