package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.example.engine.SpeedUnit
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "trips")
data class TripEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val endedAtEpochMs: Long,
    val durationMs: Long,
    val distanceMeters: Double,
    val maxSpeedMps: Double,
    val avgSpeedMps: Double,
    val unitSystem: String = SpeedUnit.KMH.shortLabel, // "km/h" or "mph"
    val peakGForce: Double = 0.0,
    val filterMode: String = "KALMAN",
    val gpsFixCount: Int = 0,
) {
    fun recordedUnit(): SpeedUnit = when (unitSystem.lowercase()) {
        SpeedUnit.MPH.shortLabel -> SpeedUnit.MPH
        else -> SpeedUnit.KMH
    }
}

@Dao
interface TripDao {
    @Query("SELECT * FROM trips ORDER BY endedAtEpochMs DESC")
    fun observeAllTrips(): Flow<List<TripEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrip(trip: TripEntity): Long

    @Delete
    suspend fun deleteTrip(trip: TripEntity)

    @Query("DELETE FROM trips WHERE id = :tripId")
    suspend fun deleteTripById(tripId: Long)

    @Query("DELETE FROM trips")
    suspend fun clearAllTrips()
}
