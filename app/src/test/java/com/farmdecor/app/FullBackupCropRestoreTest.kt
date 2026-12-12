package com.farmdecor.app

import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class FullBackupCropRestoreTest {
    @Test
    fun restoresCropHistoryUsingRemappedPlotAndCycleIdsAndIsIdempotent() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val db = Room.inMemoryDatabaseBuilder(context, FarmDb::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.dao()
            val localPlotId = dao.insertLandPlot(
                LandPlot(
                    name = "Existing local plot",
                    shapeType = "RECTANGLE",
                    areaSquareMetres = 1000.0,
                    perimeterMetres = 140.0
                )
            )
            val localCycleId = dao.insertCropProductionCycle(
                CropProductionCycle(
                    plotId = localPlotId,
                    cropKey = "maize",
                    cropName = "Maize",
                    plantedAt = 1000L,
                    cultivatedAreaSqm = 100.0
                )
            )
            dao.insertCropHarvestRecord(
                CropHarvestRecord(
                    cropProductionCycleId = localCycleId,
                    harvestedAt = 2000L,
                    quantity = 5.0
                )
            )

            val backup = createFullBackup(
                profile = FarmProfile(farmName = "Restored farm", farmType = FarmType.HOME_BASED.name),
                activities = emptyList(),
                batches = emptyList(),
                records = emptyList(),
                units = emptyList(),
                tasks = listOf(
                    FarmTask(
                        id = 1L,
                        title = "Inspect restored rice",
                        category = "Crop care",
                        dueDate = 7000L,
                        cropProductionCycleId = 1L,
                        notes = "Offline calendar task"
                    )
                ),
                inventory = emptyList(),
                movements = emptyList(),
                landPlots = listOf(
                    LandPlot(
                        id = 1L,
                        name = "Restored plot",
                        shapeType = "RECTANGLE",
                        areaSquareMetres = 500.0,
                        perimeterMetres = 90.0
                    )
                ),
                cropProductionCycles = listOf(
                    CropProductionCycle(
                        id = 1L,
                        plotId = 1L,
                        cropKey = "rice",
                        cropName = "Rice",
                        productionPurpose = CropProductionPurpose.BOTH.name,
                        plantedAt = 3000L,
                        cultivatedAreaSqm = 200.0
                    )
                ),
                cropHealthAssessmentLinks = listOf(
                    CropHealthAssessmentLink("restored-health-check", 1L, 4000L)
                ),
                cropHarvestRecords = listOf(
                    CropHarvestRecord(
                        id = 1L,
                        cropProductionCycleId = 1L,
                        harvestedAt = 5000L,
                        quantity = 25.5,
                        unit = "kg",
                        lossQuantity = 1.5,
                        qualityGrade = "Grade A",
                        storageNotes = "Cool dry store",
                        notes = "First picking",
                        createdAt = 6000L
                    )
                )
            )

            val repository = FarmRepository(db)
            val firstImport = repository.importFullBackup(backup)
            assertEquals(5, firstImport.first)
            assertEquals(0, firstImport.second)

            val restoredProfile = dao.farmProfileOnce()
            assertEquals("Restored farm", restoredProfile?.farmName)
            assertEquals(FarmType.HOME_BASED.name, restoredProfile?.farmType)

            val restoredPlot = dao.landPlotsOnce().single { it.name == "Restored plot" }
            val restoredCycle = dao.cropProductionCyclesOnce().single { it.cropKey == "rice" }
            assertNotEquals(1L, restoredPlot.id)
            assertNotEquals(1L, restoredCycle.id)
            assertEquals(restoredPlot.id, restoredCycle.plotId)
            assertEquals(CropProductionPurpose.BOTH.name, restoredCycle.productionPurpose)

            val restoredLink = dao.cropHealthAssessmentLinksOnce().single()
            assertEquals("restored-health-check", restoredLink.assessmentId)
            assertEquals(restoredCycle.id, restoredLink.cropProductionCycleId)

            val restoredTask = dao.tasksOnce().single { it.title == "Inspect restored rice" }
            assertEquals(restoredCycle.id, restoredTask.cropProductionCycleId)
            assertEquals("Offline calendar task", restoredTask.notes)

            val restoredHarvest = dao.cropHarvestRecordsAllOnce().single { it.cropProductionCycleId == restoredCycle.id }
            assertEquals(25.5, restoredHarvest.quantity, 0.001)
            assertEquals(1.5, restoredHarvest.lossQuantity, 0.001)
            assertEquals("Grade A", restoredHarvest.qualityGrade)
            assertEquals(5000L, dao.cropProductionCycleOnce(restoredCycle.id)?.actualHarvestAt)

            val secondImport = repository.importFullBackup(backup)
            assertEquals(0, secondImport.first)
            assertTrue(secondImport.second >= 5)
            assertEquals(2, dao.landPlotsOnce().size)
            assertEquals(2, dao.cropProductionCyclesOnce().size)
            assertEquals(2, dao.cropHarvestRecordsAllOnce().size)
            assertEquals(1, dao.cropHealthAssessmentLinksOnce().size)
            assertEquals(1, dao.tasksOnce().count { it.title == "Inspect restored rice" })
        } finally {
            db.close()
        }
    }
}
