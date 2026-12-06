package com.farmdecor.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfitabilityMetricsTest {
    @Test fun reportsOnlySalesAndExplicitlyRecognisedBatchCostsPerSelectedOutput() {
        val entries = listOf(
            FinanceEntry(entryType = "SALE", category = "Produce", description = "Egg sales", amountPesewas = 120000, paidPesewas = 80000, batchId = 7),
            FinanceEntry(entryType = "PURCHASE", category = "Feed", description = "Feed used", amountPesewas = 30000, paidPesewas = 30000, batchId = 7, includeInProfitability = true),
            FinanceEntry(entryType = "PURCHASE", category = "Feed stock", description = "Unused feed stock", amountPesewas = 10000, paidPesewas = 10000, batchId = 7),
            FinanceEntry(entryType = "EXPENSE", category = "Other", description = "Another batch", amountPesewas = 90000, paidPesewas = 90000, batchId = 8, includeInProfitability = true),
            FinanceEntry(entryType = "INCOME", category = "Grant", description = "Grant", amountPesewas = 50000, paidPesewas = 50000, batchId = 7)
        )
        val logs = listOf(
            ProductionLog(activityId = 1, batchId = 7, metric = "Eggs collected", quantity = 100.0, unit = "eggs"),
            ProductionLog(activityId = 1, batchId = 7, metric = "Eggs collected", quantity = 50.0, unit = "eggs"),
            ProductionLog(activityId = 1, batchId = 7, metric = "Feed used", quantity = 20.0, unit = "kg"),
            ProductionLog(activityId = 1, batchId = 8, metric = "Eggs collected", quantity = 500.0, unit = "eggs")
        )
        val report = batchProfitabilityReports(7, entries, logs, "Eggs collected", "eggs").single()
        assertEquals(150.0, report.outputQuantity, 0.0001)
        assertEquals(120000L, report.salesPesewas)
        assertEquals(30000L, report.recognisedCostsPesewas)
        assertEquals(90000L, report.recordedMarginPesewas)
        assertEquals(200.0, report.costPerOutputUnitPesewas!!, 0.0001)
    }

    @Test fun returnsNoUnitCostWhenThereIsNoValidOutputObservation() {
        val reports = batchProfitabilityReports(
            1,
            listOf(FinanceEntry(entryType = "SALE", category = "Produce", description = "Sale", amountPesewas = 100, paidPesewas = 100, batchId = 1)),
            listOf(ProductionLog(activityId = 1, batchId = 1, metric = "Eggs", quantity = 0.0, unit = "eggs")),
            "Eggs", "eggs"
        )
        assertTrue(reports.isEmpty())
    }

    @Test fun expensesAreNotRecognisedUnlessFarmerMarksThemAsProductionCosts() {
        val report = batchProfitabilityReports(
            2,
            listOf(FinanceEntry(entryType = "EXPENSE", category = "Fuel", description = "Delivery", amountPesewas = 5000, paidPesewas = 5000, batchId = 2)),
            listOf(ProductionLog(activityId = 1, batchId = 2, metric = "kg harvested", quantity = 10.0, unit = "kg")),
            "kg harvested", "kg"
        ).single()
        assertEquals(0L, report.recognisedCostsPesewas)
        assertEquals(null, report.recordedMarginPesewas)
        assertEquals(null, report.costPerOutputUnitPesewas)
    }
}
