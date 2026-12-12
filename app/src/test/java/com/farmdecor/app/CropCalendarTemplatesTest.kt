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
}
