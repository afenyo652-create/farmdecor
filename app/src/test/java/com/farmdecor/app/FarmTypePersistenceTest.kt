package com.farmdecor.app

import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class FarmTypePersistenceTest {
    @Test
    fun changingFarmTypePreservesTheRestOfTheFarmProfile() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val db = Room.inMemoryDatabaseBuilder(context, FarmDb::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val existing = FarmProfile(
                farmName = "Family garden",
                ownerName = "Farm owner",
                location = "Eastern Region",
                description = "Vegetables and fruit",
                currencyCode = "GHS",
                farmType = FarmType.HOME_BASED.name
            )
            db.dao().saveFarmProfile(existing)

            FarmRepository(db).saveFarmType(FarmType.MIXED)

            val saved = db.dao().farmProfileOnce()
            assertEquals("Family garden", saved?.farmName)
            assertEquals("Farm owner", saved?.ownerName)
            assertEquals("Eastern Region", saved?.location)
            assertEquals("Vegetables and fruit", saved?.description)
            assertEquals("GHS", saved?.currencyCode)
            assertEquals(FarmType.MIXED.name, saved?.farmType)
        } finally {
            db.close()
        }
    }
    @Test
    fun onboardingSavesFarmTypeWithTheInitialActivityAndBatch() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val db = Room.inMemoryDatabaseBuilder(context, FarmDb::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val existing = FarmProfile(
                farmName = "Family garden",
                ownerName = "Farm owner",
                location = "Eastern Region",
                currencyCode = "GHS"
            )
            db.dao().saveFarmProfile(existing)

            FarmRepository(db).completeOnboarding(
                name = "Home vegetables",
                type = ActivityType.CROPS,
                count = 0.0,
                farmType = FarmType.HOME_BASED
            )

            assertEquals(FarmType.HOME_BASED.name, db.dao().farmProfileOnce()?.farmType)
            val activity = db.dao().activitiesOnce().single()
            assertEquals("Home vegetables", activity.name)
            assertEquals(ActivityType.CROPS, activity.type)
            assertEquals(1, db.dao().batchesOnce().size)
            assertEquals("Family garden", db.dao().farmProfileOnce()?.farmName)
        } finally {
            db.close()
        }
    }

}
