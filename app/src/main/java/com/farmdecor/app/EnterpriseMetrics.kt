package com.farmdecor.app

import java.util.concurrent.TimeUnit

/** A calculated indicator is emitted only when its denominator and required observations exist. */
data class EnterpriseIndicator(val title: String, val value: String, val explanation: String)

fun calculateEnterpriseIndicators(
    type: ActivityType,
    logs: List<ProductionLog>,
    records: List<FarmRecord>,
    units: List<ProductionUnit>
): List<EnterpriseIndicator> {
    val result = mutableListOf<EnterpriseIndicator>()
    fun logTotal(metric: String, unit: String? = null): Double = logs.filter { it.metric == metric && (unit == null || it.unit.equals(unit, true)) }.sumOf { it.quantity }
    fun latestAndEarliest(metric: String): Pair<ProductionLog, ProductionLog>? {
        val rows = logs.filter { it.metric == metric && it.unit.equals("kg", true) }.sortedBy { it.recordedAt }
        if (rows.size < 2 || rows.last().recordedAt <= rows.first().recordedAt) return null
        // A biomass/weight trend is only comparable when both observations refer to the same production unit.
        if (rows.first().productionUnitId != rows.last().productionUnitId) return null
        return rows.first() to rows.last()
    }
    fun initialStock(templateIds: Set<String>): Double = records.filter { it.templateId in templateIds && templateById(it.templateId)?.effect == StockEffect.ADD }.sumOf { it.quantity }
    fun recordedLoss(templateIds: Set<String>, metric: String): Double {
        val ledgerLoss = records.filter { it.templateId in templateIds && templateById(it.templateId)?.isLoss == true }.sumOf { it.quantity }
        return if (ledgerLoss > 0.0) ledgerLoss else logTotal(metric)
    }
    fun add(title: String, value: String, explanation: String) { result += EnterpriseIndicator(title, value, explanation) }

    when (type) {
        ActivityType.CROPS, ActivityType.GARDEN -> {
            val harvestLogs = logs.filter { it.metric == "Harvest collected" && it.unit.equals("kg", true) }.sumOf { it.quantity }
            val harvestLedger = records.filter { it.templateId in setOf("crop_harvest", "garden_harvest") }.sumOf { it.quantity }
            val harvest = if (harvestLogs > 0.0) harvestLogs else harvestLedger
            if (harvest > 0.0) add("Harvest recorded", "${fmt(harvest)} kg", "Total harvest in the selected season from available production observations or harvest records.")
            val areaUnits = units.filter { it.size > 0.0 && it.sizeUnit.lowercase() in setOf("acre", "acres", "ha", "hectare", "hectares") }
            val harvestUnitIds = logs.filter { it.metric == "Harvest collected" && it.unit.equals("kg", true) }
                .mapNotNull { it.productionUnitId }.toSet()
            // If harvest records are not linked to plots, only use area when the enterprise has one eligible plot.
            val attributableUnits = when {
                harvestUnitIds.isNotEmpty() -> areaUnits.filter { it.id in harvestUnitIds }
                areaUnits.size == 1 -> areaUnits
                else -> emptyList()
            }
            val areaAcres = attributableUnits.sumOf { if (it.sizeUnit.lowercase().startsWith("ha") || it.sizeUnit.lowercase().startsWith("hectare")) it.size * 2.47105 else it.size }
            if (harvest > 0.0 && areaAcres > 0.0) {
                val kgPerAcre = harvest / areaAcres
                add("Yield per area", "${fmt(kgPerAcre)} kg/acre", "Calculated from ${fmt(harvest)} kg harvest and ${fmt(areaAcres)} acres of recorded production area. Confirm that the selected units represent the area used by this season.")
            }
        }
        ActivityType.POULTRY -> {
            val opening = initialStock(setOf("poultry_bought"))
            val deaths = recordedLoss(setOf("poultry_died"), "Bird mortality")
            if (opening > 0.0 && deaths <= opening) add("Recorded mortality rate", "${fmt(deaths / opening * 100.0)}%", "${fmt(deaths)} recorded deaths against ${fmt(opening)} birds recorded as purchased or hatched in this batch. This is a simple batch comparison, not an adjusted daily or age-specific mortality rate.")
            else if (opening > 0.0) add("Mortality records need review", "${fmt(deaths)} deaths / ${fmt(opening)} recorded additions", "Recorded deaths exceed recorded additions. Check missing opening stock, transfers, duplicate entries and the selected batch before interpreting a mortality rate.")
            val eggs = logTotal("Eggs collected", "eggs")
            if (eggs > 0.0) add("Eggs collected", "${fmt(eggs)} eggs", "Total egg collection observations in this batch.")
            val biomass = latestAndEarliest("Total flock liveweight")
            if (biomass != null) {
                val gain = biomass.second.quantity - biomass.first.quantity
                val feed = logs.filter { it.metric == "Feed consumed" && it.unit.equals("kg", true) && it.productionUnitId == biomass.first.productionUnitId && it.recordedAt in biomass.first.recordedAt..biomass.second.recordedAt }.sumOf { it.quantity }
                if (gain > 0.0 && feed > 0.0) add("Feed conversion ratio (FCR)", "${String.format(java.util.Locale.US, "%.2f", feed / gain)}", "Feed consumed divided by increase in total flock liveweight between the first and latest biomass observations for the same production unit. Confirm feed records cover the same period and flock; changes in flock size can distort this estimate.")
            }
        }
        ActivityType.LIVESTOCK -> {
            val opening = initialStock(setOf("live_bought"))
            val deaths = recordedLoss(setOf("live_died"), "Animal mortality")
            if (opening > 0.0 && deaths <= opening) add("Recorded mortality rate", "${fmt(deaths / opening * 100.0)}%", "Recorded deaths against animals recorded as purchased or born in this batch. This is a simple batch comparison, not a fully adjusted herd mortality rate.")
            else if (opening > 0.0) add("Mortality records need review", "${fmt(deaths)} deaths / ${fmt(opening)} recorded additions", "Recorded deaths exceed recorded additions. Check opening stock, transfers, duplicate entries and the selected batch before interpreting a rate.")
            val milk = logTotal("Milk produced", "litres")
            if (milk > 0.0) add("Milk production", "${fmt(milk)} litres", "Total milk-production observations in this batch.")
            val bred = logTotal("Animals bred", "animals")
            val checks = logTotal("Pregnancy checks", "checks")
            val confirmed = logTotal("Confirmed pregnancies", "animals")
            val births = logTotal("Births", "animals")
            if (bred > 0.0) add("Animals bred", "${fmt(bred)}", "Total breeding activity recorded. This is an event total and may include repeat services for the same animal.")
            if (checks > 0.0) add("Pregnancy checks", "${fmt(checks)}", "Total pregnancy-check observations recorded.")
            if (confirmed > 0.0) add("Confirmed pregnancies", "${fmt(confirmed)}", "Total confirmed-pregnancy observations recorded. Avoid counting the same pregnancy more than once.")
            if (bred > 0.0 && confirmed > 0.0) add("Pregnancy confirmation ratio", "${fmt(confirmed / bred * 100.0)}%", "Confirmed pregnancies divided by animals-bred entries. This is only a meaningful cohort rate when both records refer to the same animals and breeding period; repeat services can distort it.")
            if (births > 0.0) add("Births recorded", "${fmt(births)}", "Total births recorded in this batch. Distinguish individual offspring from birth events when entering records.")
            val weights = latestAndEarliest("Average animal weight")
            if (weights != null) {
                val days = TimeUnit.MILLISECONDS.toDays(weights.second.recordedAt - weights.first.recordedAt).coerceAtLeast(1)
                val gain = weights.second.quantity - weights.first.quantity
                add("Average weight change", "${if (gain >= 0) "+" else ""}${fmt(gain)} kg", "Change between two average-weight observations over $days day(s); approximately ${fmt(gain / days)} kg/day. Compare the same animals or a consistent sample.")
            }
        }
        ActivityType.FISH -> {
            val stocked = initialStock(setOf("fish_stocked"))
            val deaths = recordedLoss(setOf("fish_died"), "Fish mortality")
            if (stocked > 0.0) {
                if (deaths <= stocked) {
                    val survival = ((stocked - deaths) / stocked) * 100.0
                    add("Estimated survival rate", "${fmt(survival)}%", "Based on ${fmt(stocked)} fingerlings stocked and ${fmt(deaths)} recorded deaths. Harvests, transfers and unrecorded stock changes are not adjusted.")
                } else add("Stock and mortality records need review", "${fmt(deaths)} deaths / ${fmt(stocked)} stocked", "Recorded deaths exceed recorded stocking. Check opening stock, transfers and duplicate entries before interpreting survival.")
            }
            val biomass = latestAndEarliest("Total fish biomass")
            if (biomass != null) {
                val gain = biomass.second.quantity - biomass.first.quantity
                val feed = logs.filter { it.metric == "Feed consumed" && it.unit.equals("kg", true) && it.productionUnitId == biomass.first.productionUnitId && it.recordedAt in biomass.first.recordedAt..biomass.second.recordedAt }.sumOf { it.quantity }
                if (gain > 0.0 && feed > 0.0) add("Feed conversion ratio (FCR)", "${String.format(java.util.Locale.US, "%.2f", feed / gain)}", "Feed consumed divided by increase in total fish biomass between the first and latest biomass observations for the same production unit. Confirm feed and biomass observations cover the same pond and period; stocking changes can distort this estimate.")
            }
            val harvest = logTotal("Fish harvested", "kg")
            if (harvest > 0.0) add("Fish harvested", "${fmt(harvest)} kg", "Total fish harvest observations recorded in this batch.")
        }
        ActivityType.OTHER -> {
            val total = logs.sumOf { it.quantity }
            if (total > 0.0) add("Measurements recorded", fmt(total), "Combined measurement quantities; units may differ, so this is not a production total.")
        }
    }
    return result
}
