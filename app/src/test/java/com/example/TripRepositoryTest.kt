package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ApexDatabase
import com.example.data.TripEntity
import com.example.data.TripRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TripRepositoryTest {

    private lateinit var database: ApexDatabase
    private lateinit var repository: TripRepository

    @Before
    fun setup() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            ApexDatabase::class.java,
        ).allowMainThreadQueries().build()
        repository = TripRepository(database.tripDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun saveObserveAndDeleteTripsWithUnitSystem() = runTest {
        val trip1 = TripEntity(
            endedAtEpochMs = 1_000L,
            durationMs = 600_000L,
            distanceMeters = 12_400.0,
            maxSpeedMps = 31.0,
            avgSpeedMps = 20.6,
            unitSystem = "km/h",
        )
        val trip2 = TripEntity(
            endedAtEpochMs = 2_000L,
            durationMs = 900_000L,
            distanceMeters = 16_093.44,
            maxSpeedMps = 29.0,
            avgSpeedMps = 17.8,
            unitSystem = "mph",
        )

        val id1 = repository.saveTrip(trip1)
        val id2 = repository.saveTrip(trip2)

        val saved = repository.allTrips.first()
        assertEquals(2, saved.size)
        // Ordered newest first
        assertEquals(id2, saved[0].id)
        assertEquals("mph", saved[0].unitSystem)
        assertEquals(id1, saved[1].id)
        assertEquals("km/h", saved[1].unitSystem)

        // Delete individual record by ID
        repository.deleteTripById(id2)
        val afterDelete = repository.allTrips.first()
        assertEquals(1, afterDelete.size)
        assertEquals(id1, afterDelete[0].id)

        // Clear all
        repository.clearAllTrips()
        assertTrue(repository.allTrips.first().isEmpty())
    }
}
