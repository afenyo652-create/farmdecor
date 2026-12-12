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
}
