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
            // This general task has the same title/date as the imported crop task.
            // The restore must retain both because only one is linked to a crop cycle.
            dao.insertTask(
                FarmTask(
                    title = "Inspect restored rice",
                    category = "General",
                    dueDate = 7000L,
                    notes = "Existing unlinked task"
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
                        soilTexture = "LOAMY",
                        drainage = "WELL_DRAINED",
                        waterAvailability = "SEASONAL",
                        sunlight = "FULL",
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
                        standCountPlants = 24,
                        standCountSampleAreaSqm = 10.0,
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
            assertEquals("LOAMY", restoredPlot.soilTexture)
            assertEquals("WELL_DRAINED", restoredPlot.drainage)
            assertEquals("SEASONAL", restoredPlot.waterAvailability)
            assertEquals("FULL", restoredPlot.sunlight)
            assertEquals(CropProductionPurpose.BOTH.name, restoredCycle.productionPurpose)
            assertEquals(24, restoredCycle.standCountPlants)
            assertEquals(10.0, restoredCycle.standCountSampleAreaSqm!!, 0.001)

            val restoredLink = dao.cropHealthAssessmentLinksOnce().single()
            assertEquals("restored-health-check", restoredLink.assessmentId)
            assertEquals(restoredCycle.id, restoredLink.cropProductionCycleId)

            val sameTitleTasks = dao.tasksOnce().filter { it.title == "Inspect restored rice" }
            assertEquals(2, sameTitleTasks.size)
            val restoredTask = sameTitleTasks.single { it.cropProductionCycleId != null }
            assertEquals(restoredCycle.id, restoredTask.cropProductionCycleId)
            assertEquals("Offline calendar task", restoredTask.notes)
            assertTrue(sameTitleTasks.any { it.cropProductionCycleId == null && it.notes == "Existing unlinked task" })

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
            assertEquals(2, dao.tasksOnce().count { it.title == "Inspect restored rice" })
        } finally {
            db.close()
        }
    }
}
