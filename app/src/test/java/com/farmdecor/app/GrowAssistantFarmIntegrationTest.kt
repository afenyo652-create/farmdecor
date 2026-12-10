package com.farmdecor.app

import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GrowAssistantFarmIntegrationTest {
    @Test
    fun confirmedPlantCreatesCropsActivityAndProductionUnitInExistingFarmModel() = runBlocking {
        val context = RuntimeEnvironment.getApplication() as Context
        val db = Room.inMemoryDatabaseBuilder(context, FarmDb::class.java).allowMainThreadQueries().build()
        try {
            FarmRepository(db).addIdentifiedPlantToFarm("Tomato", null, ActivityType.CROPS)

            val activities = db.dao().activitiesOnce()
            val units = db.dao().unitsOnce()

            assertEquals(1, activities.size)
            assertEquals(ActivityType.CROPS, activities.single().type)
            assertEquals("Tomato", units.single().name)
            assertEquals("Tomato", units.single().varietySpeciesBreed)
            assertEquals("Plant", units.single().unitType)
            assertEquals(activities.single().id, units.single().activityId)
        } finally {
            db.close()
        }
    }

    @Test
    fun confirmedPlantCanBeAddedToAnExistingGardenWithoutCreatingAnotherActivity() = runBlocking {
        val context = RuntimeEnvironment.getApplication() as Context
        val db = Room.inMemoryDatabaseBuilder(context, FarmDb::class.java).allowMainThreadQueries().build()
        try {
            val activityId = db.dao().insertActivity(FarmActivity(name = "Backyard garden", type = ActivityType.GARDEN))
            FarmRepository(db).addIdentifiedPlantToFarm("Okra", activityId, ActivityType.CROPS)

            assertEquals(1, db.dao().activitiesOnce().size)
            val unit = db.dao().unitsOnce().single()
            assertEquals(activityId, unit.activityId)
            assertEquals("Okra", unit.varietySpeciesBreed)
        } finally {
            db.close()
        }
    }

    @Test
    fun duplicatePlantInTheSameActivityIsRejected() = runBlocking {
        val context = RuntimeEnvironment.getApplication() as Context
        val db = Room.inMemoryDatabaseBuilder(context, FarmDb::class.java).allowMainThreadQueries().build()
        try {
            val repo = FarmRepository(db)
            repo.addIdentifiedPlantToFarm("Pepper", null, ActivityType.GARDEN)
            val activityId = db.dao().activitiesOnce().single().id

            var rejected = false
            try {
                repo.addIdentifiedPlantToFarm("pepper", activityId, ActivityType.GARDEN)
            } catch (_: IllegalArgumentException) {
                rejected = true
            }
            assertTrue(rejected)
            assertEquals(1, db.dao().unitsOnce().size)
        } finally {
            db.close()
        }
    }
}
