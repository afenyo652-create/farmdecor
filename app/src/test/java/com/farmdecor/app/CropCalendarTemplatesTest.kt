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


    @Test fun tomatoCalendarUsesTransplantDateForSourcedTasksAndHarvestWindow() {
        val transplantDate = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.JANUARY, 5, 12, 0, 0)
        }.timeInMillis
        val cycle = CropProductionCycle(
            id = 71L,
            plotId = 10L,
            productionUnitId = 6L,
            cropKey = "tomato",
            cropName = "Tomato",
            plantedAt = transplantDate,
            cultivatedAreaSqm = 250.0
        )
        val tasks = CropCalendarTemplates.tomatoTasks(cycle, "Vegetable plot", activityId = 13L)
        val offsets = tasks.map { ((it.dueDate - transplantDate) / (24L * 60L * 60L * 1000L)).toInt() }
        assertEquals(listOf(7, 14, 21, 28, 45, 60, 70, 80, 85), offsets)
        assertTrue(tasks.all { it.cropProductionCycleId == 71L })
        assertTrue(tasks.all { it.productionUnitId == 6L && it.activityId == 13L })
        assertTrue(tasks.all { it.notes.contains(CropCalendarTemplates.TOMATO_SOURCE) })
        assertTrue(tasks.all { it.notes.contains("Ghana MoFA tomato field calendar") })
        assertTrue(tasks[5].notes.contains("60–85 days"))
        assertTrue(tasks.last().notes.contains("do not force harvest"))
    }

    @Test fun tomatoTemplateRejectsOtherCrops() {
        val cycle = CropProductionCycle(
            plotId = 1L,
            cropKey = "pepper",
            cropName = "Pepper",
            plantedAt = 1L,
            cultivatedAreaSqm = 100.0
        )
        try {
            CropCalendarTemplates.tomatoTasks(cycle, "Plot")
            fail("A tomato template must not be applied to another crop.")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("tomato only"))
        }
    }


    @Test fun pepperCalendarUsesMoFATransplantAndRepeatedHarvestWindows() {
        val transplantDate = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.JANUARY, 5, 12, 0, 0)
        }.timeInMillis
        val cycle = CropProductionCycle(
            id = 81L,
            plotId = 11L,
            productionUnitId = 7L,
            cropKey = "pepper",
            cropName = "Pepper",
            plantedAt = transplantDate,
            cultivatedAreaSqm = 180.0
        )
        val tasks = CropCalendarTemplates.pepperTasks(cycle, "Pepper plot", activityId = 14L)
        val offsets = tasks.map { ((it.dueDate - transplantDate) / (24L * 60L * 60L * 1000L)).toInt() }
        assertEquals(listOf(7, 8, 14, 21, 35, 42, 42, 54, 63), offsets)
        assertEquals(9, tasks.size)
        assertTrue(tasks.all { it.cropProductionCycleId == 81L })
        assertTrue(tasks.all { it.productionUnitId == 7L && it.activityId == 14L })
        assertTrue(tasks.all { it.notes.contains(CropCalendarTemplates.PEPPER_SOURCE) })
        assertTrue(tasks.all { it.notes.contains("Ghana MoFA pepper field calendar") })
        assertTrue(tasks[7].notes.contains("10–14 days"))
        assertTrue(tasks.last().notes.contains("weekly harvests"))
    }

    @Test fun pepperTemplateRejectsOtherCrops() {
        val cycle = CropProductionCycle(
            plotId = 1L,
            cropKey = "tomato",
            cropName = "Tomato",
            plantedAt = 1L,
            cultivatedAreaSqm = 100.0
        )
        try {
            CropCalendarTemplates.pepperTasks(cycle, "Plot")
            fail("A pepper template must not be applied to another crop.")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("pepper only"))
        }
    }


    @Test fun onionCalendarUsesMoFATransplantMaturityAndCuringGuidance() {
        val transplantDate = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.JANUARY, 5, 12, 0, 0)
        }.timeInMillis
        val cycle = CropProductionCycle(
            id = 91L,
            plotId = 12L,
            productionUnitId = 8L,
            cropKey = "onion",
            cropName = "Onion",
            plantedAt = transplantDate,
            cultivatedAreaSqm = 150.0
        )
        val tasks = CropCalendarTemplates.onionTasks(cycle, "Onion bed", activityId = 15L)
        val offsets = tasks.map { ((it.dueDate - transplantDate) / (24L * 60L * 60L * 1000L)).toInt() }
        assertEquals(listOf(7, 10, 21, 42, 63, 70, 80, 92, 105), offsets)
        assertEquals(9, tasks.size)
        assertTrue(tasks.all { it.cropProductionCycleId == 91L })
        assertTrue(tasks.all { it.productionUnitId == 8L && it.activityId == 15L })
        assertTrue(tasks.all { it.notes.contains(CropCalendarTemplates.ONION_SOURCE) })
        assertTrue(tasks.all { it.notes.contains("Ghana MoFA onion bulb production") })
        assertTrue(tasks[6].notes.contains("80–105 days"))
        assertTrue(tasks.last().notes.contains("about one week"))
    }

    @Test fun onionTemplateRejectsOtherCrops() {
        val cycle = CropProductionCycle(
            plotId = 1L,
            cropKey = "tomato",
            cropName = "Tomato",
            plantedAt = 1L,
            cultivatedAreaSqm = 100.0
        )
        try {
            CropCalendarTemplates.onionTasks(cycle, "Plot")
            fail("An onion template must not be applied to another crop.")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("onion only"))
        }
    }


    @Test fun cassavaCalendarUsesEarlyWeedWindowAndVarietySpecificMaturityReviews() {
        val planted = Calendar.getInstance().apply { clear(); set(2026, Calendar.JANUARY, 5, 12, 0, 0) }.timeInMillis
        val cycle = CropProductionCycle(id = 101L, plotId = 13L, productionUnitId = 9L, cropKey = "cassava", cropName = "Cassava", varietyName = "Afisiafi", plantedAt = planted, cultivatedAreaSqm = 600.0)
        val tasks = CropCalendarTemplates.cassavaTasks(cycle, "Root crop plot", activityId = 16L)
        val offsets = tasks.map { ((it.dueDate - planted) / (24L * 60L * 60L * 1000L)).toInt() }
        assertEquals(listOf(7, 21, 56, 90, 180, 270, 365), offsets)
        assertEquals(7, tasks.size)
        assertTrue(tasks.all { it.cropProductionCycleId == 101L })
        assertTrue(tasks.all { it.productionUnitId == 9L && it.activityId == 16L })
        assertTrue(tasks.all { it.notes.contains(CropCalendarTemplates.CASSAVA_SOURCE) })
        assertTrue(tasks.all { it.notes.contains(CropCalendarTemplates.CASSAVA_VARIETY_SOURCE) })
        assertTrue(tasks.all { it.notes.contains("Afisiafi") })
        assertTrue(tasks[2].notes.contains("2–8 weeks"))
        assertTrue(tasks.last().notes.contains("12–15 months"))
    }

    @Test fun cassavaTemplateRejectsOtherCrops() {
        val cycle = CropProductionCycle(plotId = 1L, cropKey = "maize", cropName = "Maize", plantedAt = 1L, cultivatedAreaSqm = 100.0)
        try {
            CropCalendarTemplates.cassavaTasks(cycle, "Plot")
            fail("A cassava template must not be applied to another crop.")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("cassava only"))
        }
    }


    @Test fun plantainCalendarUsesGhanaMaintenanceAndVarietyDependentHarvestChecks() {
        val planted = Calendar.getInstance().apply { clear(); set(2026, Calendar.JANUARY, 5, 12, 0, 0) }.timeInMillis
        val cycle = CropProductionCycle(id = 111L, plotId = 14L, productionUnitId = 10L, cropKey = "plantain", cropName = "Plantain", varietyName = "Apem", plantedAt = planted, cultivatedAreaSqm = 700.0)
        val tasks = CropCalendarTemplates.plantainTasks(cycle, "Plantain plot", activityId = 17L)
        val offsets = tasks.map { ((it.dueDate - planted) / (24L * 60L * 60L * 1000L)).toInt() }
        assertEquals(listOf(7, 28, 60, 84, 168, 270, 365, 450, 540), offsets)
        assertEquals(9, tasks.size)
        assertTrue(tasks.all { it.cropProductionCycleId == 111L })
        assertTrue(tasks.all { it.productionUnitId == 10L && it.activityId == 17L })
        assertTrue(tasks.all { it.notes.contains(CropCalendarTemplates.PLANTAIN_SOURCE) })
        assertTrue(tasks.all { it.notes.contains(CropCalendarTemplates.PLANTAIN_MANAGEMENT_SOURCE) })
        assertTrue(tasks.all { it.notes.contains(CropCalendarTemplates.PLANTAIN_RESEARCH_SOURCE) })
        assertTrue(tasks.all { it.notes.contains("Apem") })
        assertTrue(tasks[1].notes.contains("first four weeks"))
        assertTrue(tasks[6].notes.contains("12–18 month"))
        assertTrue(tasks.last().notes.contains("full, rounded fingers"))
    }

    @Test fun plantainTemplateRejectsOtherCrops() {
        val cycle = CropProductionCycle(plotId = 1L, cropKey = "maize", cropName = "Maize", plantedAt = 1L, cultivatedAreaSqm = 100.0)
        try {
            CropCalendarTemplates.plantainTasks(cycle, "Plot")
            fail("A plantain template must not be applied to another crop.")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("plantain only"))
        }
    }


    @Test fun bananaCalendarUsesGhanaMaturityRangeAndAfricanManagementGuidance() {
        val planted = Calendar.getInstance().apply { clear(); set(2026, Calendar.JANUARY, 5, 12, 0, 0) }.timeInMillis
        val cycle = CropProductionCycle(id = 121L, plotId = 15L, productionUnitId = 11L, cropKey = "banana", cropName = "Banana", varietyName = "Cavendish", plantedAt = planted, cultivatedAreaSqm = 800.0)
        val tasks = CropCalendarTemplates.bananaTasks(cycle, "Banana plot", activityId = 18L)
        val offsets = tasks.map { ((it.dueDate - planted) / (24L * 60L * 60L * 1000L)).toInt() }
        assertEquals(listOf(7, 30, 60, 90, 180, 270, 365, 450, 540), offsets)
        assertEquals(9, tasks.size)
        assertTrue(tasks.all { it.cropProductionCycleId == 121L })
        assertTrue(tasks.all { it.productionUnitId == 11L && it.activityId == 18L })
        assertTrue(tasks.all { it.notes.contains(CropCalendarTemplates.BANANA_GHANA_SOURCE) })
        assertTrue(tasks.all { it.notes.contains(CropCalendarTemplates.BANANA_MANAGEMENT_SOURCE) })
        assertTrue(tasks.all { it.notes.contains("Cavendish") })
        assertTrue(tasks[1].notes.contains("shallow"))
        assertTrue(tasks[2].notes.contains("mother, daughter and granddaughter"))
        assertTrue(tasks[6].notes.contains("6–18 months"))
        assertTrue(tasks.last().notes.contains("shaded with good ventilation"))
    }

    @Test fun bananaTemplateRejectsOtherCrops() {
        val cycle = CropProductionCycle(plotId = 1L, cropKey = "plantain", cropName = "Plantain", plantedAt = 1L, cultivatedAreaSqm = 100.0)
        try {
            CropCalendarTemplates.bananaTasks(cycle, "Plot")
            fail("A banana template must not be applied to another crop.")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("banana only"))
        }
    }

    @Test fun bananaCalendarCropIsSelectableInProductionCatalogue() {
        val banana = CropCatalogue.crops.firstOrNull { it.key == "banana" }
        assertTrue(banana != null)
        assertEquals("Banana", banana?.name)
    }


    @Test fun okraCalendarProvidesRepeatedHarvestChecksAndKeepsCycleLinks() {
        val planted = Calendar.getInstance().apply { clear(); set(2026, Calendar.JANUARY, 5, 12, 0, 0) }.timeInMillis
        val cycle = CropProductionCycle(id = 101L, plotId = 1L, productionUnitId = 2L, cropKey = "okra", cropName = "Okra", plantedAt = planted, cultivatedAreaSqm = 50.0)
        val tasks = CropCalendarTemplates.okraTasks(cycle, "Garden", 3L)
        assertEquals(listOf(7, 21, 42, 56, 63, 70, 77, 84, 91, 98), tasks.map { ((it.dueDate - planted) / 86400000L).toInt() })
        assertTrue(tasks.all { it.cropProductionCycleId == 101L && it.productionUnitId == 2L && it.activityId == 3L })
        assertTrue(tasks.all { it.notes.contains(CropCalendarTemplates.OKRA_GHANA_SOURCE) })
    }

    @Test fun gardenEggCalendarUsesFieldTransplantDateAndGhanaHarvestWindow() {
        val planted = Calendar.getInstance().apply { clear(); set(2026, Calendar.JANUARY, 5, 12, 0, 0) }.timeInMillis
        val cycle = CropProductionCycle(id = 102L, plotId = 1L, cropKey = "garden_egg", cropName = "Garden egg", plantedAt = planted, cultivatedAreaSqm = 50.0)
        val tasks = CropCalendarTemplates.gardenEggTasks(cycle, "Garden")
        assertEquals(listOf(7, 14, 28, 42, 60, 74, 88), tasks.map { ((it.dueDate - planted) / 86400000L).toInt() })
        assertTrue(tasks.all { it.cropProductionCycleId == 102L })
        assertTrue(tasks.all { it.notes.contains(CropCalendarTemplates.GARDEN_EGG_GHANA_SOURCE) && it.notes.contains(CropCalendarTemplates.GARDEN_EGG_EDUCATION_SOURCE) })
    }

    @Test fun cowpeaCalendarUsesGhanaVarietySensitiveMaturityChecksAndKeepsLinks() {
        val planted = Calendar.getInstance().apply { clear(); set(2026, Calendar.JANUARY, 5, 12, 0, 0) }.timeInMillis
        val cycle = CropProductionCycle(id = 106L, plotId = 1L, productionUnitId = 2L, cropKey = "beans", cropName = "Beans", varietyName = "Apaagbala", plantedAt = planted, cultivatedAreaSqm = 50.0)
        val tasks = CropCalendarTemplates.cowpeaTasks(cycle, "Plot", 3L)
        assertEquals(listOf(7, 14, 21, 35, 45, 60, 67, 75), tasks.map { ((it.dueDate - planted) / 86400000L).toInt() })
        assertTrue(tasks.all { it.cropProductionCycleId == 106L && it.productionUnitId == 2L && it.activityId == 3L })
        assertTrue(tasks.all { it.notes.contains(CropCalendarTemplates.COWPEA_GHANA_SOURCE) && it.notes.contains(CropCalendarTemplates.COWPEA_SARI_SOURCE) })
        assertTrue(tasks.all { it.notes.contains("black-eyed peas") })
        assertTrue(tasks[6].notes.contains("64–67 days"))
    }

    @Test fun cowpeaTemplateRejectsOtherCrops() {
        val cycle = CropProductionCycle(plotId = 1L, cropKey = "rice", cropName = "Rice", plantedAt = 1L, cultivatedAreaSqm = 100.0)
        try {
            CropCalendarTemplates.cowpeaTasks(cycle, "Plot")
            fail("The cowpea calendar must not be applied to another crop.")
        } catch (expected: IllegalArgumentException) { assertTrue(expected.message.orEmpty().contains("beans (cowpea) only")) }
    }

    @Test fun beansCatalogueEntryRepresentsBlackEyedPeasCowpea() {
        val beans = CropCatalogue.crops.firstOrNull { it.key == "beans" }
        assertNotNull(beans)
        assertEquals("Beans", beans?.name)
    }

    @Test fun groundnutCalendarUsesVarietySensitiveMaturityInspections() {
        val planted = Calendar.getInstance().apply { clear(); set(2026, Calendar.JANUARY, 5, 12, 0, 0) }.timeInMillis
        val cycle = CropProductionCycle(id = 103L, plotId = 1L, cropKey = "groundnut", cropName = "Groundnut", varietyName = "SARINUT 2", plantedAt = planted, cultivatedAreaSqm = 50.0)
        val tasks = CropCalendarTemplates.groundnutTasks(cycle, "Plot")
        assertEquals(listOf(7, 21, 42, 49, 60, 90, 110, 120), tasks.map { ((it.dueDate - planted) / 86400000L).toInt() })
        assertTrue(tasks.all { it.cropProductionCycleId == 103L })
        assertTrue(tasks.all { it.notes.contains(CropCalendarTemplates.GROUNDNUT_4R_SOURCE) })
        assertTrue(tasks.last().notes.contains("sample pod"))
    }

    @Test fun yamCalendarUsesBroadMaturityInspectionWindow() {
        val planted = Calendar.getInstance().apply { clear(); set(2026, Calendar.JANUARY, 5, 12, 0, 0) }.timeInMillis
        val cycle = CropProductionCycle(id = 104L, plotId = 1L, cropKey = "yam", cropName = "Yam", plantedAt = planted, cultivatedAreaSqm = 50.0)
        val tasks = CropCalendarTemplates.yamTasks(cycle, "Plot")
        assertEquals(listOf(7, 30, 60, 90, 150, 210, 270, 300), tasks.map { ((it.dueDate - planted) / 86400000L).toInt() })
        assertTrue(tasks.all { it.cropProductionCycleId == 104L })
        assertTrue(tasks.all { it.notes.contains(CropCalendarTemplates.YAM_GHANA_SOURCE) && it.notes.contains(CropCalendarTemplates.YAM_STMA_SOURCE) })
        assertTrue(tasks.last().notes.contains("local extension guidance"))
    }

    @Test fun cocoyamCalendarUsesNineToTwelveMonthInspectionWindow() {
        val planted = Calendar.getInstance().apply { clear(); set(2026, Calendar.JANUARY, 5, 12, 0, 0) }.timeInMillis
        val cycle = CropProductionCycle(id = 105L, plotId = 1L, cropKey = "cocoyam", cropName = "Cocoyam", plantedAt = planted, cultivatedAreaSqm = 50.0)
        val tasks = CropCalendarTemplates.cocoyamTasks(cycle, "Plot")
        assertEquals(listOf(7, 30, 60, 90, 180, 270, 300, 365, 450), tasks.map { ((it.dueDate - planted) / 86400000L).toInt() })
        assertTrue(tasks.all { it.cropProductionCycleId == 105L })
        assertTrue(tasks.all { it.notes.contains(CropCalendarTemplates.COCOYAM_GHANA_SOURCE) && it.notes.contains(CropCalendarTemplates.COCOYAM_CSIR_SOURCE) })
        assertTrue(tasks.last().notes.contains("12–15 months"))
    }

}