package com.farmdecor.app

import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class CropCalendarTemplatesTest {
    @Test fun maizeCalendarUsesDocumentedPlantingOffsetsAndKeepsCycleLinks() {
        val planted = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.JANUARY, 5, 12, 0, 0)
        }.timeInMillis
        val cycle = CropProductionCycle(
            id = 42L,
            plotId = 7L,
            productionUnitId = 3L,
            cropKey = "maize",
            cropName = "Maize",
            plantedAt = planted,
            cultivatedAreaSqm = 500.0
        )

        val tasks = CropCalendarTemplates.maizeTasks(cycle, "North field", activityId = 9L)

        assertEquals(5, tasks.size)
        val offsets = tasks.map { task ->
            val due = Calendar.getInstance().apply { timeInMillis = task.dueDate }
            val start = Calendar.getInstance().apply { timeInMillis = planted }
            ((due.timeInMillis - start.timeInMillis) / (24L * 60L * 60L * 1000L)).toInt()
        }
        assertEquals(listOf(8, 14, 15, 30, 90), offsets)
        assertTrue(tasks.all { it.cropProductionCycleId == 42L })
        assertTrue(tasks.all { it.productionUnitId == 3L && it.activityId == 9L })
        assertTrue(tasks.all { it.notes.contains(CropCalendarTemplates.MAIZE_SOURCE) })
        assertTrue(tasks.all { it.notes.contains("Ghana MoFA maize calendar") })
    }

    @Test fun maizeTemplateRejectsOtherCropsRatherThanInventingTheirSchedules() {
        val cycle = CropProductionCycle(
            plotId = 1L,
            cropKey = "cassava",
            cropName = "Cassava",
            plantedAt = 1L,
            cultivatedAreaSqm = 100.0
        )
        try {
            CropCalendarTemplates.maizeTasks(cycle, "Plot")
            fail("A maize template must not be applied to another crop.")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("maize only"))
        }
    }

    @Test fun juteCalendarSchedulesRepeatedLeafHarvestsFromFieldTransplantingDate() {
        val planted = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.JANUARY, 5, 12, 0, 0)
        }.timeInMillis
        val cycle = CropProductionCycle(
            id = 51L,
            plotId = 8L,
            productionUnitId = 4L,
            cropKey = "jute",
            cropName = "Jute",
            plantedAt = planted,
            cultivatedAreaSqm = 200.0
        )

        val tasks = CropCalendarTemplates.juteTasks(cycle, "Leafy plot", activityId = 11L)
        val offsets = tasks.map { task ->
            val due = Calendar.getInstance().apply { timeInMillis = task.dueDate }
            val start = Calendar.getInstance().apply { timeInMillis = planted }
            ((due.timeInMillis - start.timeInMillis) / (24L * 60L * 60L * 1000L)).toInt()
        }

        assertEquals(9, tasks.size)
        assertEquals(listOf(7, 42, 56, 70, 84, 98, 112, 126, 140), offsets)
        assertTrue(tasks.all { it.cropProductionCycleId == 51L })
        assertTrue(tasks.all { it.productionUnitId == 4L && it.activityId == 11L })
        assertTrue(tasks.all { it.notes.contains(CropCalendarTemplates.JUTE_SOURCE) })
        assertTrue(tasks.all { it.notes.contains("Jute") })
        assertTrue(tasks.last().notes.contains("depends on crop vigour"))
    }

    @Test fun juteTemplateRejectsOtherCrops() {
        val cycle = CropProductionCycle(
            plotId = 1L,
            cropKey = "rice",
            cropName = "Rice",
            plantedAt = 1L,
            cultivatedAreaSqm = 100.0
        )
        try {
            CropCalendarTemplates.juteTasks(cycle, "Plot")
            fail("A jute template must not be applied to another crop.")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("jute only"))
        }
    }


    @Test fun riceDirectSeedingCalendarUsesItsOwnSourcedTimingAndLinks() {
        val planted = Calendar.getInstance().apply { clear(); set(2026, Calendar.JANUARY, 5, 12, 0, 0) }.timeInMillis
        val cycle = CropProductionCycle(id = 61L, plotId = 9L, productionUnitId = 5L, cropKey = "rice", cropName = "Rice", plantedAt = planted, cultivatedAreaSqm = 300.0)
        val tasks = CropCalendarTemplates.riceTasks(cycle, "Lowland", 12L, CropCalendarTemplates.RiceEstablishment.DIRECT_SEEDING)
        val offsets = tasks.map { ((it.dueDate - planted) / (24L * 60L * 60L * 1000L)).toInt() }
        assertEquals(listOf(7, 14, 18, 45), offsets)
        assertTrue(tasks.all { it.cropProductionCycleId == 61L && it.productionUnitId == 5L && it.activityId == 12L })
        assertTrue(tasks.all { it.notes.contains(CropCalendarTemplates.RICE_SOURCE) && it.notes.contains(CropCalendarTemplates.RICE_4R_SOURCE) })
        assertTrue(tasks.all { it.notes.contains("Direct seeding") })
    }

    @Test fun riceTransplantingCalendarUsesTransplantDateAndDifferentTimings() {
        val transplantDate = Calendar.getInstance().apply { clear(); set(2026, Calendar.JANUARY, 5, 12, 0, 0) }.timeInMillis
        val cycle = CropProductionCycle(id = 62L, plotId = 9L, cropKey = "rice", cropName = "Rice", plantedAt = transplantDate, cultivatedAreaSqm = 300.0)
        val tasks = CropCalendarTemplates.riceTasks(cycle, "Irrigated plot", method = CropCalendarTemplates.RiceEstablishment.TRANSPLANTING)
        val offsets = tasks.map { ((it.dueDate - transplantDate) / (24L * 60L * 60L * 1000L)).toInt() }
        assertEquals(listOf(7, 5, 18, 28), offsets)
        assertTrue(tasks.all { it.notes.contains("Transplanting") })
        assertTrue(tasks.all { it.cropProductionCycleId == 62L })
    }

    @Test fun riceTemplateRejectsOtherCrops() {
        val cycle = CropProductionCycle(plotId = 1L, cropKey = "maize", cropName = "Maize", plantedAt = 1L, cultivatedAreaSqm = 100.0)
        try {
            CropCalendarTemplates.riceTasks(cycle, "Plot", method = CropCalendarTemplates.RiceEstablishment.DIRECT_SEEDING)
            fail("A rice template must not be applied to another crop.")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("rice only"))
        }
    }

}
