package com.farmdecor.app

import org.junit.Assert.assertEquals
import org.junit.Test

class FinanceMetricsTest {
    @Test fun separatesTransactionValueFromCashCollectedAndPaid() {
        val rows = listOf(
            FinanceEntry(entryType = "SALE", category = "Produce", description = "Maize", amountPesewas = 10000, paidPesewas = 6000, date = 100),
            FinanceEntry(entryType = "PURCHASE", category = "Feed", description = "Feed", amountPesewas = 5000, paidPesewas = 2000, date = 100),
            FinanceEntry(entryType = "EXPENSE", category = "Transport", description = "Haulage", amountPesewas = 1000, paidPesewas = 1000, date = 100)
        )
        val result = summarizeFinance(rows, 0, 200)
        assertEquals(10000L, result.salesValuePesewas)
        assertEquals(6000L, result.moneyReceivedPesewas)
        assertEquals(3000L, result.moneyPaidPesewas)
        assertEquals(4000L, result.receivablePesewas)
        assertEquals(3000L, result.payablePesewas)
        assertEquals(3000L, result.netCashMovementPesewas)
    }

    @Test fun excludesEntriesOutsideReportingPeriod() {
        val rows = listOf(
            FinanceEntry(entryType = "INCOME", category = "Other", description = "Old", amountPesewas = 1000, paidPesewas = 1000, date = 99),
            FinanceEntry(entryType = "INCOME", category = "Other", description = "Current", amountPesewas = 2000, paidPesewas = 1500, date = 100)
        )
        val result = summarizeFinance(rows, 100, 200)
        assertEquals(2000L, result.incomeValuePesewas)
        assertEquals(1500L, result.moneyReceivedPesewas)
    }

    @Test fun noProfitMetricIsExposedByCashSummary() {
        val result = summarizeFinance(emptyList(), 0, 10)
        assertEquals(0L, result.netCashMovementPesewas)
    }
}
