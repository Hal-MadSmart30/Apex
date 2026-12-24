package com.example.data

import kotlinx.coroutines.flow.Flow

/**
 * Offline repository abstracting local Room persistence for completed drives.
 */
class TripRepository(private val tripDao: TripDao) {
    val allTrips: Flow<List<TripEntity>> = tripDao.observeAllTrips()

    suspend fun saveTrip(trip: TripEntity): Long = tripDao.insertTrip(trip)

    suspend fun deleteTrip(trip: TripEntity) = tripDao.deleteTrip(trip)

    suspend fun deleteTripById(tripId: Long) = tripDao.deleteTripById(tripId)

    suspend fun clearAllTrips() = tripDao.clearAllTrips()
}
