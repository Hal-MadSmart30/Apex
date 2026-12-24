package com.example.ui

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object SpeedFormatters {
    fun formatDuration(durationMs: Long): String {
        val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val minutes = (totalSec % 3600L) / 60L
        val seconds = totalSec % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatDistance(value: Double): String {
        return when {
            value < 10.0 -> String.format(Locale.US, "%.2f", value)
            value < 100.0 -> String.format(Locale.US, "%.1f", value)
            else -> String.format(Locale.US, "%.0f", value)
        }
    }

    fun formatSpeedOneDecimal(value: Double): String {
        return if (value < 0.05) "0.0" else String.format(Locale.US, "%.1f", value)
    }

    fun formatSpeedInteger(value: Double): String {
        val rounded = kotlin.math.round(value).toInt().coerceAtLeast(0)
        return rounded.toString()
    }

    fun formatCoordinate(lat: Double?, lon: Double?): String {
        if (lat == null || lon == null) return "--"
        val latDir = if (lat >= 0) "N" else "S"
        val lonDir = if (lon >= 0) "E" else "W"
        return String.format(
            Locale.US,
            "%.4f°%s, %.4f°%s",
            abs(lat),
            latDir,
            abs(lon),
            lonDir,
        )
    }

    fun formatHeading(bearingDeg: Float?): String {
        if (bearingDeg == null) return "--"
        val normalized = ((bearingDeg % 360f) + 360f) % 360f
        val cardinal = when {
            normalized >= 337.5f || normalized < 22.5f -> "N"
            normalized < 67.5f -> "NE"
            normalized < 112.5f -> "E"
            normalized < 157.5f -> "SE"
            normalized < 202.5f -> "S"
            normalized < 247.5f -> "SW"
            normalized < 292.5f -> "W"
            else -> "NW"
        }
        return String.format(Locale.US, "%03.0f° %s", normalized, cardinal)
    }

    fun formatTripDate(epochMs: Long): String {
        val formatter = SimpleDateFormat("MMM d · HH:mm", Locale.getDefault())
        return formatter.format(Date(epochMs))
    }
}
