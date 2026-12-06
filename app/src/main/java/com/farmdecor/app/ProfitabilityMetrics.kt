package com.farmdecor.app

/**
 * A batch report is only a recorded margin, not audited net profit.
 * It recognises sale transaction values and only purchase/expense rows explicitly
 * marked as production costs. Output must be an explicitly selected production log metric.
 */
data class BatchProfitability(
    val batchId: Long,
    val outputMetric: String,
    val outputUnit: String,
    val outputQuantity: Double,
    val salesPesewas: Long,
    val recognisedCostsPesewas: Long
) {
    /** Null until both sale value and at least one recognised cost are present. */
    val recordedMarginPesewas: Long? get() = if (salesPesewas > 0 && recognisedCostsPesewas > 0) salesPesewas - recognisedCostsPesewas else null
    val costPerOutputUnitPesewas: Double? get() = if (recognisedCostsPesewas > 0) recognisedCostsPesewas.toDouble() / outputQuantity else null
    val salesPerOutputUnitPesewas: Double get() = salesPesewas.toDouble() / outputQuantity
    val marginPerOutputUnitPesewas: Double? get() = recordedMarginPesewas?.toDouble()?.div(outputQuantity)
}

fun batchProfitabilityReports(
    batchId: Long,
    entries: List<FinanceEntry>,
    productionLogs: List<ProductionLog>,
    selectedMetric: String,
    selectedUnit: String
): List<BatchProfitability> {
    val batchEntries = entries.filter { it.batchId == batchId }
    val sales = batchEntries.filter { it.entryType == "SALE" }.sumOf { it.amountPesewas }
    val costs = batchEntries.filter {
        it.entryType in listOf("PURCHASE", "EXPENSE") && it.includeInProfitability
    }.sumOf { it.amountPesewas }
    return productionLogs.asSequence()
        .filter { it.batchId == batchId && it.metric.trim() == selectedMetric && it.unit.trim() == selectedUnit && it.metric.isNotBlank() && it.unit.isNotBlank() && it.quantity.isFinite() && it.quantity > 0.0 }
        .groupBy { it.metric.trim() to it.unit.trim() }
        .map { (key, logs) ->
            val output = logs.sumOf { it.quantity }
            BatchProfitability(batchId, key.first, key.second, output, sales, costs)
        }
        .filter { it.outputQuantity.isFinite() && it.outputQuantity > 0.0 }
        .sortedBy { it.outputMetric.lowercase() }
}
