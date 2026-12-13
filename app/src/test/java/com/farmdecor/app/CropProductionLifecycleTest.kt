package com.farmdecor.app

import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class CropProductionLifecycleTest {
    @Test
    fun deletingCycleRemovesHarvestsButPreservesTasksAndHealthHistory() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val db = Room.inMemoryDatabaseBuilder(context, FarmDb::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.dao()
            val plotId = dao.insertLandPlot(
                LandPlot(
                    name = "Kitchen garden",
                    shapeType = "RECTANGLE",
                    areaSquareMetres = 120.0,
                    perimeterMetres = 44.0
                )
            )
            val cycleId = dao.insertCropProductionCycle(
                CropProductionCycle(
                    plotId = plotId,
                    cropKey = "tomato",
                    cropName = "Tomato",
                    plantedAt = 1_000L,
                    cultivatedAreaSqm = 40.0
                )
            )
            dao.insertCropHarvestRecord(
                CropHarvestRecord(
                    cropProductionCycleId = cycleId,
                    harvestedAt = 2_000L,
                    quantity = 8.0
                )
            )
            dao.insertCropGrowthObservation(CropGrowthObservation(cropProductionCycleId = cycleId, observedAt = 1_500L, observation = "New leaves visible", notes = "Plants look healthy."))
            val taskId = dao.insertTask(
                FarmTask(
                    title = "Inspect tomato plants",
                    category = "Crop care",
                    dueDate = 3_000L,
                    cropProductionCycleId = cycleId
                )
            )
            dao.saveCropHealthAssessmentLink(
                CropHealthAssessmentLink(
                    assessmentId = "tomato-health-history",
                    cropProductionCycleId = cycleId,
                    linkedAt = 4_000L
                )
            )

            val repository = FarmRepository(db)
            repository.deleteCropProductionCycle(dao.cropProductionCycleOnce(cycleId)!!)

            assertNull(dao.cropProductionCycleOnce(cycleId))
            assertTrue(dao.cropHarvestRecordsAllOnce().isEmpty())
            assertTrue(dao.cropGrowthObservationsOnce().isEmpty())

            val retainedTask = dao.taskOnce(taskId)
            assertNotNull(retainedTask)
            assertNull(retainedTask?.cropProductionCycleId)

            val retainedHealthLink = dao.cropHealthAssessmentLinkOnce("tomato-health-history")
            assertNotNull(retainedHealthLink)
            assertNull(retainedHealthLink?.cropProductionCycleId)
        } finally {
            db.close()
        }
    }

    @Test
    fun updatingHarvestCannotMoveItToAnotherCycleOrLeaveFirstHarvestStale() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val db = Room.inMemoryDatabaseBuilder(context, FarmDb::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.dao()
            val plotId = dao.insertLandPlot(
                LandPlot(name = "Two-crop garden", shapeType = "RECTANGLE", areaSquareMetres = 200.0, perimeterMetres = 60.0)
            )
            val firstCycleId = dao.insertCropProductionCycle(
                CropProductionCycle(plotId = plotId, cropKey = "tomato", cropName = "Tomato", plantedAt = 1_000L, cultivatedAreaSqm = 50.0, actualHarvestAt = 5_000L)
            )
            val secondCycleId = dao.insertCropProductionCycle(
                CropProductionCycle(plotId = plotId, cropKey = "pepper", cropName = "Pepper", plantedAt = 1_000L, cultivatedAreaSqm = 50.0)
            )
            val harvestId = dao.insertCropHarvestRecord(
                CropHarvestRecord(cropProductionCycleId = firstCycleId, harvestedAt = 5_000L, quantity = 4.0)
            )
            val repository = FarmRepository(db)

            val failure = runCatching {
                repository.updateCropHarvestRecord(
                    dao.cropHarvestRecordsAllOnce().single().copy(cropProductionCycleId = secondCycleId, harvestedAt = 6_000L)
                )
            }.exceptionOrNull()

            assertTrue(failure is IllegalArgumentException)
            assertTrue(failure?.message?.contains("cannot be moved") == true)
            val retainedHarvest = dao.cropHarvestRecordsAllOnce().single()
            assertEquals(harvestId, retainedHarvest.id)
            assertEquals(firstCycleId, retainedHarvest.cropProductionCycleId)
            assertEquals(5_000L, retainedHarvest.harvestedAt)
            assertEquals(5_000L, dao.cropProductionCycleOnce(firstCycleId)?.actualHarvestAt)
            assertNull(dao.cropProductionCycleOnce(secondCycleId)?.actualHarvestAt)
        } finally {
            db.close()
        }
    }

    @Test
    fun plotWithCropHistoryCannotBeDeletedAndKeepsItsBoundaryPoints() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val db = Room.inMemoryDatabaseBuilder(context, FarmDb::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.dao()
            val plotId = dao.insertLandPlot(
                LandPlot(
                    name = "Measured garden",
                    shapeType = "POLYGON",
                    measurementMethod = "GPS",
                    areaSquareMetres = 250.0,
                    perimeterMetres = 65.0
                )
            )
            dao.insertLandBoundaryPoints(
                listOf(
                    LandBoundaryPoint(plotId = plotId, sequenceNumber = 0, latitude = 5.60, longitude = -0.20),
                    LandBoundaryPoint(plotId = plotId, sequenceNumber = 1, latitude = 5.61, longitude = -0.20),
                    LandBoundaryPoint(plotId = plotId, sequenceNumber = 2, latitude = 5.61, longitude = -0.19)
                )
            )
            dao.insertCropProductionCycle(
                CropProductionCycle(
                    plotId = plotId,
                    cropKey = "maize",
                    cropName = "Maize",
                    plantedAt = 1_000L,
                    cultivatedAreaSqm = 100.0
                )
            )

            val repository = FarmRepository(db)
            val failure = runCatching {
                repository.deleteLandPlot(dao.landPlotOnce(plotId)!!)
            }.exceptionOrNull()

            assertTrue(failure is IllegalArgumentException)
            assertTrue(failure?.message?.contains("crop-production history") == true)
            assertNotNull(dao.landPlotOnce(plotId))
            assertEquals(3, dao.landBoundaryPoints(plotId).size)
            assertFalse(dao.cropProductionCyclesOnce().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun cropRecordsAndTheirLinksSurviveDatabaseCloseAndReopen() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val databaseName = "crop-production-offline-persistence-test.db"
        context.deleteDatabase(databaseName)
        try {
            val firstDb = Room.databaseBuilder(context, FarmDb::class.java, databaseName)
                .allowMainThreadQueries()
                .build()
            val plotId: Long
            val cycleId: Long
            try {
                val dao = firstDb.dao()
                plotId = dao.insertLandPlot(
                    LandPlot(
                        name = "Home garden",
                        shapeType = "RECTANGLE",
                        areaSquareMetres = 80.0,
                        perimeterMetres = 36.0
                    )
                )
                cycleId = dao.insertCropProductionCycle(
                    CropProductionCycle(
                        plotId = plotId,
                        cropKey = "beans",
                        cropName = "Beans",
                        plantedAt = 10_000L,
                        cultivatedAreaSqm = 24.0,
                        productionPurpose = CropProductionPurpose.HOUSEHOLD.name
                    )
                )
                dao.insertCropHarvestRecord(
                    CropHarvestRecord(
                        cropProductionCycleId = cycleId,
                        harvestedAt = 20_000L,
                        quantity = 3.5,
                        unit = "kg"
                    )
                )
                dao.insertCropGrowthObservation(CropGrowthObservation(cropProductionCycleId = cycleId, observedAt = 15_000L, observation = "First leaves observed", notes = "Offline journal entry"))
                dao.insertTask(
                    FarmTask(
                        title = "Check bean plants",
                        category = "Crop production",
                        dueDate = 15_000L,
                        cropProductionCycleId = cycleId,
                        notes = "Saved for offline use"
                    )
                )
                dao.saveCropHealthAssessmentLink(
                    CropHealthAssessmentLink(
                        assessmentId = "offline-beans-check",
                        cropProductionCycleId = cycleId,
                        linkedAt = 12_000L
                    )
                )
            } finally {
                firstDb.close()
            }

            val reopenedDb = Room.databaseBuilder(context, FarmDb::class.java, databaseName)
                .allowMainThreadQueries()
                .build()
            try {
                val dao = reopenedDb.dao()
                val restoredCycle = dao.cropProductionCycleOnce(cycleId)
                assertNotNull(restoredCycle)
                assertEquals(plotId, restoredCycle?.plotId)
                assertEquals(CropProductionPurpose.HOUSEHOLD.name, restoredCycle?.productionPurpose)
                assertEquals(1, dao.cropHarvestRecordsOnce(cycleId).size)
                assertEquals(3.5, dao.cropHarvestRecordsOnce(cycleId).single().quantity, 0.001)
                assertEquals("First leaves observed", dao.cropGrowthObservationsOnce().single().observation)
                assertEquals("Offline journal entry", dao.cropGrowthObservationsOnce().single().notes)
                val task = dao.tasksOnce().single { it.title == "Check bean plants" }
                assertEquals(cycleId, task.cropProductionCycleId)
                assertEquals("Saved for offline use", task.notes)
                val healthLink = dao.cropHealthAssessmentLinkOnce("offline-beans-check")
                assertNotNull(healthLink)
                assertEquals(cycleId, healthLink?.cropProductionCycleId)
            } finally {
                reopenedDb.close()
            }
        } finally {
            context.deleteDatabase(databaseName)
        }
    }

}
