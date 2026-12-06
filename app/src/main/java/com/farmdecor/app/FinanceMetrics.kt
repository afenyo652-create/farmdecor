package com.farmdecor.app

data class FinanceSummary(
    val salesValuePesewas: Long,
    val purchasesValuePesewas: Long,
    val incomeValuePesewas: Long,
    val expenseValuePesewas: Long,
    val moneyReceivedPesewas: Long,
    val moneyPaidPesewas: Long,
    val receivablePesewas: Long,
    val payablePesewas: Long
) {
    /** Cash movement only; it is not an accounting profit calculation. */
    val netCashMovementPesewas: Long get() = moneyReceivedPesewas - moneyPaidPesewas
}

fun summarizeFinance(entries: List<FinanceEntry>, fromInclusive: Long, toExclusive: Long): FinanceSummary {
    val rows = entries.filter { it.date >= fromInclusive && it.date < toExclusive }
    fun total(type: String, value: (FinanceEntry) -> Long) =
        rows.asSequence().filter { it.entryType == type }.sumOf(value)
    return FinanceSummary(
        salesValuePesewas = total("SALE") { it.amountPesewas },
        purchasesValuePesewas = total("PURCHASE") { it.amountPesewas },
        incomeValuePesewas = total("INCOME") { it.amountPesewas },
        expenseValuePesewas = total("EXPENSE") { it.amountPesewas },
        moneyReceivedPesewas = rows.filter { it.entryType in listOf("SALE", "INCOME") }.sumOf { it.paidPesewas },
        moneyPaidPesewas = rows.filter { it.entryType in listOf("PURCHASE", "EXPENSE") }.sumOf { it.paidPesewas },
        receivablePesewas = rows.filter { it.entryType in listOf("SALE", "INCOME") }.sumOf { (it.amountPesewas - it.paidPesewas).coerceAtLeast(0) },
        payablePesewas = rows.filter { it.entryType in listOf("PURCHASE", "EXPENSE") }.sumOf { (it.amountPesewas - it.paidPesewas).coerceAtLeast(0) }
    )
}
