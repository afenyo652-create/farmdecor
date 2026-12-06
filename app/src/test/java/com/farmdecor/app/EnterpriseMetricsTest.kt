package com.farmdecor.app

import org.junit.Assert.*
import org.junit.Test

class EnterpriseMetricsTest {
    private fun log(activity: Long = 1, batch: Long = 1, productionUnit: Long? = null, metric: String, quantity: Double, unit: String, at: Long = 1_000L) =
        ProductionLog(activityId = activity, batchId = batch, productionUnitId = productionUnit, metric = metric, quantity = quantity, unit = unit, recordedAt = at)
    private fun record(template: String, quantity: Double) = FarmRecord(
        batchId = 1, kind = RecordKind.STOCK, templateId = template, label = template,
        amountPesewas = 0, quantity = quantity, unit = "", note = "", date = 1_000L
    )

    @Test fun poultryMortalityRateUsesRecordedOpeningStock() {
        val indicators = calculateEnterpriseIndicators(ActivityType.POULTRY,
            listOf(log(metric = "Bird mortality", quantity = 5.0, unit = "birds")),
            listOf(record("poultry_bought", 100.0)), emptyList())
        assertTrue(indicators.any { it.title == "Recorded mortality rate" && it.value == "5%" })
    }

    @Test fun fishSurvivalRateIsNotShownWithoutStockDenominator() {
        val indicators = calculateEnterpriseIndicators(ActivityType.FISH,
            listOf(log(metric = "Fish mortality", quantity = 10.0, unit = "fish")), emptyList(), emptyList())
        assertFalse(indicators.any { it.title == "Estimated survival rate" })
    }

    @Test fun cropYieldPerAcreUsesRecordedArea() {
        val indicators = calculateEnterpriseIndicators(ActivityType.CROPS,
            listOf(log(metric = "Harvest collected", quantity = 600.0, unit = "kg")), emptyList(),
            listOf(ProductionUnit(activityId = 1, name = "North field", unitType = "Field", size = 2.0, sizeUnit = "acres")))
        assertTrue(indicators.any { it.title == "Yield per area" && it.value == "300 kg/acre" })
    }

    @Test fun livestockBreedingIndicatorsRequireRecordedInputs() {
        val logs = listOf(
            log(metric = "Animals bred", quantity = 20.0, unit = "animals"),
            log(metric = "Confirmed pregnancies", quantity = 15.0, unit = "animals"),
            log(metric = "Births", quantity = 12.0, unit = "animals")
        )
        val indicators = calculateEnterpriseIndicators(ActivityType.LIVESTOCK, logs, emptyList(), emptyList())
        assertTrue(indicators.any { it.title == "Pregnancy confirmation ratio" && it.value == "75%" })
        assertTrue(indicators.any { it.title == "Births recorded" && it.value == "12" })
    }

    @Test fun feedConversionRequiresPositiveBiomassGainAndFeed() {
        val logs = listOf(
            log(productionUnit = 10, metric = "Total flock liveweight", quantity = 20.0, unit = "kg", at = 1_000L),
            log(productionUnit = 10, metric = "Feed consumed", quantity = 30.0, unit = "kg", at = 2_000L),
            log(productionUnit = 10, metric = "Total flock liveweight", quantity = 30.0, unit = "kg", at = 3_000L)
        )
        val indicators = calculateEnterpriseIndicators(ActivityType.POULTRY, logs, emptyList(), emptyList())
        assertTrue(indicators.any { it.title == "Feed conversion ratio (FCR)" && it.value == "3.00" })
    }

    @Test fun feedConversionDoesNotCombineDifferentProductionUnits() {
        val logs = listOf(
            log(productionUnit = 10, metric = "Total fish biomass", quantity = 20.0, unit = "kg", at = 1_000L),
            log(productionUnit = 20, metric = "Feed consumed", quantity = 30.0, unit = "kg", at = 2_000L),
            log(productionUnit = 10, metric = "Total fish biomass", quantity = 30.0, unit = "kg", at = 3_000L)
        )
        val indicators = calculateEnterpriseIndicators(ActivityType.FISH, logs, emptyList(), emptyList())
        assertFalse(indicators.any { it.title == "Feed conversion ratio (FCR)" })
    }

    @Test fun cropYieldIsNotEstimatedAcrossUnlinkedMultiplePlots() {
        val logs = listOf(log(metric = "Harvest collected", quantity = 600.0, unit = "kg"))
        val units = listOf(
            ProductionUnit(id = 10, activityId = 1, name = "North", unitType = "Field", size = 2.0, sizeUnit = "acres"),
            ProductionUnit(id = 11, activityId = 1, name = "South", unitType = "Field", size = 3.0, sizeUnit = "acres")
        )
        val indicators = calculateEnterpriseIndicators(ActivityType.CROPS, logs, emptyList(), units)
        assertFalse(indicators.any { it.title == "Yield per area" })
    }

    @Test fun mortalityAboveRecordedStockProducesReviewPromptNotMisleadingRate() {
        val indicators = calculateEnterpriseIndicators(ActivityType.POULTRY, emptyList(),
            listOf(record("poultry_bought", 10.0), record("poultry_died", 12.0)), emptyList())
        assertFalse(indicators.any { it.title == "Recorded mortality rate" })
        assertTrue(indicators.any { it.title == "Mortality records need review" })
    }

    @Test fun fishDeathsAboveStockProducesReviewPromptNotNegativeSurvival() {
        val indicators = calculateEnterpriseIndicators(ActivityType.FISH, emptyList(),
            listOf(record("fish_stocked", 10.0), record("fish_died", 12.0)), emptyList())
        assertFalse(indicators.any { it.title == "Estimated survival rate" })
        assertTrue(indicators.any { it.title == "Stock and mortality records need review" })
    }
}
