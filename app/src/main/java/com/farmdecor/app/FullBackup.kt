package com.farmdecor.app

import org.json.JSONArray
import org.json.JSONObject

/** Versioned, complete offline backup. CSV backups remain importable for older FarmDecor versions. */
fun createFullBackup(
    profile: FarmProfile?, activities: List<FarmActivity>, batches: List<Batch>, records: List<FarmRecord>,
    units: List<ProductionUnit>, tasks: List<FarmTask>, inventory: List<InventoryItem>, movements: List<InventoryMovement>, productionLogs: List<ProductionLog> = emptyList(),
    animals: List<LivestockAnimal> = emptyList(), animalEvents: List<AnimalEvent> = emptyList(),
    parties: List<TradingParty> = emptyList(), financeEntries: List<FinanceEntry> = emptyList(),
    budgets: List<FarmBudget> = emptyList(), marketPrices: List<MarketPrice> = emptyList(),
    landPlots: List<LandPlot> = emptyList(), landBoundaryPoints: List<LandBoundaryPoint> = emptyList(),
    cropProductionCycles: List<CropProductionCycle> = emptyList(), cropHealthAssessmentLinks: List<CropHealthAssessmentLink> = emptyList(), cropHarvestRecords: List<CropHarvestRecord> = emptyList()
): String {
    val root = JSONObject().put("format", "farmdecor-full-backup").put("schemaVersion", 7)
    profile?.let { root.put("profile", JSONObject().put("farmName", it.farmName).put("ownerName", it.ownerName).put("location", it.location).put("description", it.description).put("currencyCode", it.currencyCode).put("farmType", it.farmType)) }
    fun arr(values: List<JSONObject>) = JSONArray().apply { values.forEach { put(it) } }
    root.put("activities", arr(activities.map { JSONObject().put("id", it.id).put("name", it.name).put("type", it.type.name) }))
    root.put("batches", arr(batches.map { JSONObject().put("id", it.id).put("activityId", it.activityId).put("name", it.name).put("startDate", it.startDate).put("closed", it.closed) }))
    root.put("records", arr(records.map { JSONObject().put("batchId", it.batchId).put("kind", it.kind.name).put("templateId", it.templateId).put("label", it.label).put("amountPesewas", it.amountPesewas).put("quantity", it.quantity).put("unit", it.unit).put("note", it.note).put("date", it.date) }))
    root.put("units", arr(units.map { JSONObject().put("id", it.id).put("activityId", it.activityId).put("name", it.name).put("unitType", it.unitType).put("varietySpeciesBreed", it.varietySpeciesBreed).put("size", it.size).put("sizeUnit", it.sizeUnit).put("locationNote", it.locationNote).put("notes", it.notes) }))
    root.put("tasks", arr(tasks.map { JSONObject().put("title", it.title).put("category", it.category).put("dueDate", it.dueDate).put("activityId", it.activityId).put("productionUnitId", it.productionUnitId).put("completed", it.completed).put("repeatRule", it.repeatRule).put("notes", it.notes).put("reminderEnabled", it.reminderEnabled).put("cropProductionCycleId", it.cropProductionCycleId) }))
    root.put("inventory", arr(inventory.map { JSONObject().put("id", it.id).put("name", it.name).put("category", it.category).put("quantity", it.quantity).put("unit", it.unit).put("reorderLevel", it.reorderLevel).put("activityId", it.activityId).put("productionUnitId", it.productionUnitId).put("notes", it.notes).put("isArchived", it.isArchived) }))
    root.put("inventoryMovements", arr(movements.map { JSONObject().put("inventoryItemId", it.inventoryItemId).put("movementType", it.movementType).put("quantity", it.quantity).put("date", it.date).put("reason", it.reason).put("activityId", it.activityId) }))
    root.put("productionLogs", arr(productionLogs.map { JSONObject().put("activityId", it.activityId).put("batchId", it.batchId).put("productionUnitId", it.productionUnitId).put("metric", it.metric).put("quantity", it.quantity).put("unit", it.unit).put("recordedAt", it.recordedAt).put("notes", it.notes) }))
    root.put("animals", arr(animals.map { JSONObject().put("id", it.id).put("activityId", it.activityId).put("productionUnitId", it.productionUnitId).put("tag", it.tag).put("name", it.name).put("species", it.species).put("sex", it.sex).put("birthDate", it.birthDate).put("acquiredDate", it.acquiredDate).put("status", it.status).put("notes", it.notes).put("isArchived", it.isArchived) }))
    root.put("animalEvents", arr(animalEvents.map { JSONObject().put("animalId", it.animalId).put("eventType", it.eventType).put("date", it.date).put("quantity", it.quantity).put("unit", it.unit).put("details", it.details).put("notes", it.notes) }))
    root.put("parties", arr(parties.map { JSONObject().put("id", it.id).put("name", it.name).put("role", it.role).put("phone", it.phone).put("location", it.location).put("notes", it.notes) }))
    root.put("financeEntries", arr(financeEntries.map { JSONObject().put("id", it.id).put("entryType", it.entryType).put("category", it.category).put("description", it.description).put("amountPesewas", it.amountPesewas).put("paidPesewas", it.paidPesewas).put("quantity", it.quantity).put("unit", it.unit).put("date", it.date).put("dueDate", it.dueDate).put("partyId", it.partyId).put("activityId", it.activityId).put("batchId", it.batchId).put("productionUnitId", it.productionUnitId).put("paymentMethod", it.paymentMethod).put("reference", it.reference).put("notes", it.notes).put("includeInProfitability", it.includeInProfitability) }))
    root.put("budgets", arr(budgets.map { JSONObject().put("month", it.month).put("category", it.category).put("budgetPesewas", it.budgetPesewas).put("notes", it.notes) }))
    root.put("marketPrices", arr(marketPrices.map { JSONObject().put("commodity", it.commodity).put("pricePesewas", it.pricePesewas).put("unit", it.unit).put("market", it.market).put("source", it.source).put("observedAt", it.observedAt).put("notes", it.notes) }))
    root.put("landPlots", arr(landPlots.map { JSONObject().put("id", it.id).put("name", it.name).put("description", it.description).put("plotType", it.plotType).put("shapeType", it.shapeType).put("measurementMethod", it.measurementMethod).put("areaSquareMetres", it.areaSquareMetres).put("perimeterMetres", it.perimeterMetres).put("lengthMetres", it.lengthMetres).put("widthMetres", it.widthMetres).put("sideAMetres", it.sideAMetres).put("sideBMetres", it.sideBMetres).put("sideCMetres", it.sideCMetres).put("productionUnitId", it.productionUnitId).put("createdAt", it.createdAt).put("updatedAt", it.updatedAt) }))
    root.put("landBoundaryPoints", arr(landBoundaryPoints.map { JSONObject().put("plotId", it.plotId).put("sequenceNumber", it.sequenceNumber).put("latitude", it.latitude).put("longitude", it.longitude).put("accuracyMetres", it.accuracyMetres).put("recordedAt", it.recordedAt) }))
    root.put("cropProductionCycles", arr(cropProductionCycles.map { JSONObject().put("id", it.id).put("plotId", it.plotId).put("productionUnitId", it.productionUnitId).put("cropKey", it.cropKey).put("cropName", it.cropName).put("varietyName", it.varietyName).put("plantedAt", it.plantedAt).put("plannedHarvestAt", it.plannedHarvestAt).put("actualHarvestAt", it.actualHarvestAt).put("cultivatedAreaSqm", it.cultivatedAreaSqm).put("targetYield", it.targetYield).put("targetYieldUnit", it.targetYieldUnit).put("seedSource", it.seedSource).put("status", it.status).put("productionPurpose", it.productionPurpose).put("standCountPlants", it.standCountPlants).put("standCountSampleAreaSqm", it.standCountSampleAreaSqm).put("notes", it.notes).put("createdAt", it.createdAt).put("updatedAt", it.updatedAt) }))
    root.put("cropHealthAssessmentLinks", arr(cropHealthAssessmentLinks.map { JSONObject().put("assessmentId", it.assessmentId).put("cropProductionCycleId", it.cropProductionCycleId).put("linkedAt", it.linkedAt) }))
    root.put("cropHarvestRecords", arr(cropHarvestRecords.map { JSONObject().put("id", it.id).put("cropProductionCycleId", it.cropProductionCycleId).put("harvestedAt", it.harvestedAt).put("quantity", it.quantity).put("unit", it.unit).put("lossQuantity", it.lossQuantity).put("qualityGrade", it.qualityGrade).put("storageNotes", it.storageNotes).put("notes", it.notes).put("createdAt", it.createdAt) }))
    return root.toString(2)
}

fun isFullBackup(text: String) = text.trimStart().startsWith("{") && runCatching { JSONObject(text).optString("format") == "farmdecor-full-backup" }.getOrDefault(false)
