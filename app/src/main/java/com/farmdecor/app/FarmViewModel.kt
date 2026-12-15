package com.farmdecor.app
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.*

/** All database access goes through here, so screens never touch Room directly. */
class FarmRepository(private val db: FarmDb) {
    private val dao = db.dao()
    private val gpsDraftWriteMutex = Mutex()
    val landPlots = dao.landPlots()
    val cropProductionCycles = dao.cropProductionCycles()
    val cropHealthAssessmentLinks = dao.cropHealthAssessmentLinks()
    val cropGrowthObservations = dao.cropGrowthObservationsAll()
    suspend fun linkHealthAssessmentToCycle(assessmentId: String, cycleId: Long) = db.withTransaction {
        require(assessmentId.isNotBlank() && assessmentId.length <= 128) { "This health assessment reference is invalid." }
        require(dao.cropProductionCycleOnce(cycleId) != null) { "The selected crop cycle no longer exists." }
        dao.saveCropHealthAssessmentLink(CropHealthAssessmentLink(assessmentId = assessmentId, cropProductionCycleId = cycleId))
    }
    suspend fun unlinkHealthAssessment(assessmentId: String) = db.withTransaction {
        require(assessmentId.isNotBlank() && assessmentId.length <= 128)
        dao.deleteCropHealthAssessmentLink(assessmentId)
    }
    suspend fun saveLandPlot(plot: LandPlot) = db.withTransaction {
        require(plot.name.isNotBlank()) { "Enter a name for this plot." }
        require(plot.areaSquareMetres.isFinite() && plot.areaSquareMetres > 0.0)
        require(plot.perimeterMetres.isFinite() && plot.perimeterMetres > 0.0)
        if (plot.productionUnitId != null) require(dao.unitsOnce().any { it.id == plot.productionUnitId }) {
            "The selected production unit no longer exists."
        }
        val now = System.currentTimeMillis()
        if (plot.id == 0L) dao.insertLandPlot(plot.copy(name = plot.name.trim(), updatedAt = now))
        else {
            require(dao.landPlotOnce(plot.id) != null) { "This plot no longer exists." }
            dao.updateLandPlot(plot.copy(name = plot.name.trim(), updatedAt = now))
        }
    }
    suspend fun saveCropProductionCycle(cycle: CropProductionCycle) = db.withTransaction {
        val crop = CropCatalogue.crops.firstOrNull { it.key == cycle.cropKey }
            ?: throw IllegalArgumentException("Choose a crop from the catalogue.")
        require(cycle.cropName == crop.name) { "The selected crop details are invalid." }
        require(cycle.varietyName.length <= 120 && cycle.seedSource.length <= 160 && cycle.notes.length <= 2000)
        require(cycle.plantedAt > 0L && (cycle.plannedHarvestAt == null || cycle.plannedHarvestAt > cycle.plantedAt))
        require(cycle.cultivatedAreaSqm.isFinite() && cycle.cultivatedAreaSqm > 0.0)
        require(cycle.targetYield == null || (cycle.targetYield.isFinite() && cycle.targetYield > 0.0))
        require(cycle.status in listOf("PLANNED", "ACTIVE", "COMPLETED", "ABANDONED"))
        val plot = dao.landPlotOnce(cycle.plotId) ?: throw IllegalArgumentException("The selected plot no longer exists.")
        require(cycle.cultivatedAreaSqm <= plot.areaSquareMetres + 0.01) { "Cultivated area cannot exceed the measured plot area." }
        if (cycle.productionUnitId != null) require(dao.unitsOnce().any { it.id == cycle.productionUnitId }) { "The linked production unit no longer exists." }
        val now = System.currentTimeMillis()
        if (cycle.id == 0L) {
            dao.insertCropProductionCycle(cycle.copy(cropName = crop.name, varietyName = cycle.varietyName.trim(), seedSource = cycle.seedSource.trim(), notes = cycle.notes.trim(), updatedAt = now))
        } else {
            require(dao.cropProductionCycleOnce(cycle.id) != null) { "This crop cycle no longer exists." }
            dao.updateCropProductionCycle(cycle.copy(cropName = crop.name, varietyName = cycle.varietyName.trim(), seedSource = cycle.seedSource.trim(), notes = cycle.notes.trim(), updatedAt = now))
            cycle.id
        }
    }
    val cropHarvestRecords = dao.cropHarvestRecordsAll()
    private suspend fun validateGrowthObservation(observation: CropGrowthObservation): CropProductionCycle {
        val cycle = dao.cropProductionCycleOnce(observation.cropProductionCycleId)
            ?: throw IllegalArgumentException("This crop cycle no longer exists.")
        require(observation.observedAt >= cycle.plantedAt) { "Observation date cannot be before planting." }
        require(observation.observation.isNotBlank() && observation.observation.length <= 120) { "Enter a short observation (up to 120 characters)." }
        require(observation.notes.length <= 2000) { "Notes are too long." }
        return cycle
    }
    suspend fun addCropGrowthObservation(observation: CropGrowthObservation) = db.withTransaction {
        validateGrowthObservation(observation)
        dao.insertCropGrowthObservation(observation.copy(observation = observation.observation.trim(), notes = observation.notes.trim()))
    }
    suspend fun updateCropGrowthObservation(observation: CropGrowthObservation) = db.withTransaction {
        require(observation.id > 0L) { "This observation cannot be updated." }
        val existing = dao.cropGrowthObservationsOnce().firstOrNull { it.id == observation.id }
            ?: throw IllegalArgumentException("This observation no longer exists.")
        require(existing.cropProductionCycleId == observation.cropProductionCycleId) { "An observation cannot be moved to another crop cycle." }
        validateGrowthObservation(observation)
        dao.updateCropGrowthObservation(observation.copy(observation = observation.observation.trim(), notes = observation.notes.trim()))
    }
    suspend fun deleteCropGrowthObservation(id: Long) = db.withTransaction {
        val existing = dao.cropGrowthObservationsOnce().firstOrNull { it.id == id }
            ?: throw IllegalArgumentException("This observation no longer exists.")
        dao.deleteCropGrowthObservation(existing)
    }
    private suspend fun validateCropHarvestRecord(record: CropHarvestRecord): CropProductionCycle {
        val cycle = dao.cropProductionCycleOnce(record.cropProductionCycleId)
            ?: throw IllegalArgumentException("This crop cycle no longer exists.")
        require(record.harvestedAt >= cycle.plantedAt) { "Harvest date cannot be before the planting date." }
        require(record.quantity.isFinite() && record.quantity > 0.0) { "Enter a harvest quantity greater than zero." }
        require(record.lossQuantity.isFinite() && record.lossQuantity >= 0.0 && record.lossQuantity <= record.quantity) { "Loss quantity must be between zero and the harvested quantity." }
        require(record.unit in listOf("kg", "g", "bag", "crate", "basket", "bunch", "pieces")) { "Choose a supported harvest unit." }
        require(record.qualityGrade.length <= 80 && record.storageNotes.length <= 500 && record.notes.length <= 2000)
        return cycle
    }
    private suspend fun refreshCycleFirstHarvest(cycleId: Long) {
        val cycle = dao.cropProductionCycleOnce(cycleId) ?: return
        val firstHarvest = dao.cropHarvestRecordsOnce(cycleId).minOfOrNull { it.harvestedAt }
        dao.updateCropProductionCycle(cycle.copy(actualHarvestAt = firstHarvest, updatedAt = System.currentTimeMillis()))
    }
    suspend fun addCropHarvestRecord(record: CropHarvestRecord) = db.withTransaction {
        validateCropHarvestRecord(record)
        dao.insertCropHarvestRecord(record.copy(qualityGrade = record.qualityGrade.trim(), storageNotes = record.storageNotes.trim(), notes = record.notes.trim()))
        refreshCycleFirstHarvest(record.cropProductionCycleId)
    }
    suspend fun updateCropHarvestRecord(record: CropHarvestRecord) = db.withTransaction {
        require(record.id > 0L) { "This harvest record cannot be updated." }
        val existing = dao.cropHarvestRecordsAllOnce().firstOrNull { it.id == record.id }
            ?: throw IllegalArgumentException("This harvest record no longer exists.")
        require(record.cropProductionCycleId == existing.cropProductionCycleId) {
            "A harvest record cannot be moved to another crop cycle. Delete it and record it under the correct cycle instead."
        }
        validateCropHarvestRecord(record)
        dao.updateCropHarvestRecord(record.copy(qualityGrade = record.qualityGrade.trim(), storageNotes = record.storageNotes.trim(), notes = record.notes.trim()))
        refreshCycleFirstHarvest(existing.cropProductionCycleId)
    }
    suspend fun deleteCropHarvestRecord(recordId: Long) = db.withTransaction {
        val record = dao.cropHarvestRecordsAllOnce().firstOrNull { it.id == recordId }
            ?: throw IllegalArgumentException("This harvest record no longer exists.")
        dao.deleteCropHarvestRecord(record)
        val cycle = dao.cropProductionCycleOnce(record.cropProductionCycleId)
        if (cycle != null) {
            val remaining = dao.cropHarvestRecordsOnce(cycle.id)
            dao.updateCropProductionCycle(cycle.copy(actualHarvestAt = remaining.minOfOrNull { it.harvestedAt }, updatedAt = System.currentTimeMillis()))
        }
    }
    suspend fun deleteCropProductionCycle(cycle: CropProductionCycle) = db.withTransaction {
        require(dao.cropProductionCycleOnce(cycle.id) != null) { "This crop cycle no longer exists." }
        dao.deleteCropProductionCycle(cycle)
    }

    suspend fun loadGpsDraft(): Pair<GpsMeasurementDraft, List<GeoPoint>>? = gpsDraftWriteMutex.withLock {
        db.withTransaction {
            val draft = dao.gpsDraftOnce() ?: return@withTransaction null
            val points = dao.gpsDraftPoints().map { GeoPoint(it.latitude, it.longitude, it.accuracyMetres, it.recordedAt) }
            draft to points
        }
    }
    suspend fun persistGpsDraft(draft: GpsMeasurementDraft, points: List<GeoPoint>) {
        gpsDraftWriteMutex.withLock {
            db.withTransaction {
                require(points.size <= 10000) { "This GPS measurement contains too many points." }
                dao.saveGpsDraft(draft.copy(id = 1, updatedAt = System.currentTimeMillis()))
                dao.clearGpsDraftPoints()
                if (points.isNotEmpty()) dao.insertGpsDraftPoints(points.mapIndexed { index, point ->
                    GpsDraftBoundaryPoint(sequenceNumber = index, latitude = point.latitude, longitude = point.longitude,
                        accuracyMetres = point.accuracyMetres, recordedAt = point.timestamp ?: System.currentTimeMillis())
                })
            }
        }
    }
    suspend fun clearGpsDraft() = db.withTransaction {
        dao.deleteGpsDraft()
    }
    suspend fun saveGpsLandPlot(plot: LandPlot, points: List<GeoPoint>) = gpsDraftWriteMutex.withLock { db.withTransaction {
        require(plot.name.isNotBlank()) { "Enter a name for this plot." }
        require(plot.areaSquareMetres.isFinite() && plot.areaSquareMetres > 0.0)
        require(plot.perimeterMetres.isFinite() && plot.perimeterMetres > 0.0)
        LandMeasurementCalculator.validatePolygon(points)
        if (plot.productionUnitId != null) require(dao.unitsOnce().any { it.id == plot.productionUnitId }) {
            "The selected production unit no longer exists."
        }
        val now = System.currentTimeMillis()
        val plotId = if (plot.id == 0L) {
            dao.insertLandPlot(plot.copy(name = plot.name.trim(), measurementMethod = "GPS", shapeType = "POLYGON", updatedAt = now))
        } else {
            require(dao.landPlotOnce(plot.id) != null) { "This plot no longer exists." }
            dao.updateLandPlot(plot.copy(name = plot.name.trim(), measurementMethod = "GPS", shapeType = "POLYGON", updatedAt = now))
            plot.id
        }
        dao.deleteLandBoundaryPoints(plotId)
        dao.insertLandBoundaryPoints(points.mapIndexed { index, point ->
            LandBoundaryPoint(plotId = plotId, sequenceNumber = index, latitude = point.latitude,
                longitude = point.longitude, accuracyMetres = point.accuracyMetres, recordedAt = point.timestamp ?: now)
        })
        // Saving the plot and clearing its recovery draft are one atomic operation.
        dao.deleteGpsDraft()
    } }
    suspend fun deleteLandPlot(plot: LandPlot) = db.withTransaction {
        val current = dao.landPlotOnce(plot.id) ?: throw IllegalArgumentException("This plot no longer exists.")
        require(dao.cropProductionCyclesOnce().none { it.plotId == current.id }) {
            "This plot has crop-production history. Complete or retain its crop cycles before deleting the plot."
        }
        // Boundary points are retained while the plot exists, but are removed together
        // with an otherwise-unused plot so the RESTRICT relationship remains safe.
        dao.deleteLandBoundaryPoints(current.id)
        dao.deleteLandPlot(current)
    }
    val productionLogs = dao.productionLogs()
    val parties = dao.parties()
    val financeEntries = dao.financeEntries()
    val budgets = dao.budgets()
    val marketPrices = dao.marketPrices()
    val animals = dao.animals()
    val archivedAnimals = dao.archivedAnimals()
    val animalEvents = dao.animalEvents()
    suspend fun addAnimal(animal: LivestockAnimal) = db.withTransaction {
        require(animal.tag.isNotBlank() && dao.animalsOnce().none { it.activityId == animal.activityId && it.tag.equals(animal.tag.trim(), true) })
        if (animal.productionUnitId != null) require(dao.unitsOnce().any { it.id == animal.productionUnitId && it.activityId == animal.activityId })
        dao.insertAnimal(animal.copy(tag = animal.tag.trim()))
    }
    suspend fun updateAnimal(animal: LivestockAnimal) = db.withTransaction {
        require(animal.tag.isNotBlank() && dao.animalsOnce().none { it.id != animal.id && it.activityId == animal.activityId && it.tag.equals(animal.tag.trim(), true) })
        if (animal.productionUnitId != null) require(dao.unitsOnce().any { it.id == animal.productionUnitId && it.activityId == animal.activityId })
        dao.updateAnimal(animal.copy(tag = animal.tag.trim()))
    }
    suspend fun archiveAnimal(animal: LivestockAnimal) = db.withTransaction {
        val current = dao.animalOnce(animal.id) ?: throw IllegalArgumentException("Animal record no longer exists")
        if (!current.isArchived) dao.updateAnimal(current.copy(isArchived = true))
    }
    suspend fun restoreAnimal(animal: LivestockAnimal) = db.withTransaction {
        val current = dao.animalOnce(animal.id) ?: throw IllegalArgumentException("Animal record no longer exists")
        if (current.isArchived) dao.updateAnimal(current.copy(isArchived = false))
    }
    suspend fun addAnimalEvent(event: AnimalEvent) = db.withTransaction {
        require(event.eventType.isNotBlank() && event.quantity.isFinite() && event.quantity >= 0.0)
        val animal = dao.animalOnce(event.animalId) ?: throw IllegalArgumentException("Animal record no longer exists")
        dao.insertAnimalEvent(event)
        when (event.eventType) {
            "Death" -> dao.updateAnimal(animal.copy(status = "Deceased"))
            "Sale" -> dao.updateAnimal(animal.copy(status = "Sold"))
        }
    }
    suspend fun deleteAnimalEvent(event: AnimalEvent) = dao.deleteAnimalEvent(event)
    suspend fun saveParty(party: TradingParty) { require(party.name.isNotBlank() && party.role in listOf("BUYER", "SUPPLIER", "BOTH")); if (party.id == 0L) dao.insertParty(party) else dao.updateParty(party) }
    suspend fun deleteParty(party: TradingParty) = dao.deleteParty(party)
    suspend fun saveFinanceEntry(entry: FinanceEntry) {
        require(entry.entryType in listOf("SALE", "PURCHASE", "INCOME", "EXPENSE") && entry.category.isNotBlank() && entry.amountPesewas > 0 && entry.paidPesewas in 0..entry.amountPesewas && entry.quantity.isFinite() && entry.quantity >= 0.0)
        if (entry.batchId != null) require(entry.activityId != null && dao.batchesOnce().any { it.id == entry.batchId && it.activityId == entry.activityId })
        if (entry.productionUnitId != null) require(entry.activityId != null && dao.unitsOnce().any { it.id == entry.productionUnitId && it.activityId == entry.activityId })
        if (entry.includeInProfitability) require(entry.entryType in listOf("PURCHASE", "EXPENSE"))
        if (entry.id == 0L) dao.insertFinanceEntry(entry) else dao.updateFinanceEntry(entry)
    }
    suspend fun deleteFinanceEntry(entry: FinanceEntry) = dao.deleteFinanceEntry(entry)
    suspend fun saveBudget(budget: FarmBudget) = db.withTransaction {
        require(budget.month.matches(Regex("\\d{4}-\\d{2}")) && budget.month.substringAfter("-").toIntOrNull()?.let { it in 1..12 } == true && budget.category.isNotBlank() && budget.budgetPesewas >= 0)
        val existing = dao.budgetFor(budget.month, budget.category)
        if (existing == null) dao.insertBudget(budget) else dao.updateBudget(existing.copy(budgetPesewas = budget.budgetPesewas, notes = budget.notes))
    }
    suspend fun deleteBudget(budget: FarmBudget) = dao.deleteBudget(budget)
    suspend fun addMarketPrice(price: MarketPrice) { require(price.pricePesewas > 0 && price.commodity.isNotBlank() && price.unit.isNotBlank() && price.market.isNotBlank() && price.source.isNotBlank()); dao.insertMarketPrice(price) }
    suspend fun deleteMarketPrice(price: MarketPrice) = dao.deleteMarketPrice(price)
    suspend fun addProductionLog(log: ProductionLog) {
        require(log.metric.isNotBlank() && log.unit.isNotBlank() && log.quantity.isFinite() && log.quantity >= 0.0)
        if (log.batchId != null) require(dao.batchesOnce().any { it.id == log.batchId && it.activityId == log.activityId })
        if (log.productionUnitId != null) require(dao.unitsOnce().any { it.id == log.productionUnitId && it.activityId == log.activityId })
        dao.insertProductionLog(log)
    }
    suspend fun updateProductionLog(log: ProductionLog) {
        require(log.metric.isNotBlank() && log.unit.isNotBlank() && log.quantity.isFinite() && log.quantity >= 0.0)
        if (log.batchId != null) require(dao.batchesOnce().any { it.id == log.batchId && it.activityId == log.activityId })
        if (log.productionUnitId != null) require(dao.unitsOnce().any { it.id == log.productionUnitId && it.activityId == log.activityId })
        dao.updateProductionLog(log)
    }
    suspend fun deleteProductionLog(log: ProductionLog) = dao.deleteProductionLog(log)
    val profile = dao.farmProfile()
    val units = dao.productionUnits()
    val tasks = dao.tasks()
    val inventory = dao.inventory()
    val archivedInventory = dao.archivedInventory()
    val movements = dao.inventoryMovements()
    val activities = dao.activities(); val batches = dao.batches(); val records = dao.records()
    suspend fun saveProfile(profile: FarmProfile) = dao.saveFarmProfile(profile)
    suspend fun saveFarmType(type: FarmType) {
        require(type != FarmType.UNSPECIFIED) { "Choose a farm type." }
        val existing = dao.farmProfileOnce() ?: FarmProfile()
        dao.saveFarmProfile(existing.copy(farmType = type.name))
    }
    suspend fun addUnit(unit: ProductionUnit) { require(unit.name.isNotBlank() && unit.size.isFinite() && unit.size >= 0.0); dao.insertProductionUnit(unit) }
    suspend fun updateUnit(unit: ProductionUnit) { require(unit.name.isNotBlank() && unit.size.isFinite() && unit.size >= 0.0); dao.updateProductionUnit(unit) }
    suspend fun deleteUnit(unit: ProductionUnit) = dao.deleteProductionUnit(unit)
    suspend fun addTask(task: FarmTask) {
        require(task.title.isNotBlank() && task.repeatRule in listOf("NONE", "DAILY", "WEEKLY", "MONTHLY"))
        if (task.productionUnitId != null) require(task.activityId != null && dao.unitsOnce().any { it.id == task.productionUnitId && it.activityId == task.activityId })
        if (task.cropProductionCycleId != null) require(dao.cropProductionCycleOnce(task.cropProductionCycleId) != null) { "The linked crop cycle no longer exists." }
        db.withTransaction { if (!isDuplicateTask(dao.tasksOnce(), task)) dao.insertTask(task) }
    }
    suspend fun addTasks(tasks: List<FarmTask>) = db.withTransaction {
        require(tasks.isNotEmpty() && tasks.size <= 20) { "Choose a valid crop calendar." }
        val existing = dao.tasksOnce().toMutableList()
        val units = dao.unitsOnce()
        tasks.forEach { task ->
            require(task.title.isNotBlank() && task.repeatRule in listOf("NONE", "DAILY", "WEEKLY", "MONTHLY"))
            if (task.productionUnitId != null) require(task.activityId != null && units.any { it.id == task.productionUnitId && it.activityId == task.activityId }) {
                "The linked production unit no longer exists."
            }
            if (task.cropProductionCycleId != null) require(dao.cropProductionCycleOnce(task.cropProductionCycleId) != null) {
                "The linked crop cycle no longer exists."
            }
            if (!isDuplicateTask(existing, task)) {
                dao.insertTask(task)
                existing.add(task)
            }
        }
    }
    suspend fun updateTask(task: FarmTask) {
        require(task.title.isNotBlank() && task.repeatRule in listOf("NONE", "DAILY", "WEEKLY", "MONTHLY"))
        if (task.productionUnitId != null) require(task.activityId != null && dao.unitsOnce().any { it.id == task.productionUnitId && it.activityId == task.activityId })
        if (task.cropProductionCycleId != null) require(dao.cropProductionCycleOnce(task.cropProductionCycleId) != null) { "The linked crop cycle no longer exists." }
        db.withTransaction {
            require(!isDuplicateTask(dao.tasksOnce(), task)) { "An identical unfinished task already exists" }
            dao.updateTask(task)
        }
    }
    suspend fun deleteTask(task: FarmTask) = dao.deleteTask(task)
    suspend fun completeTask(task: FarmTask, completed: Boolean) = db.withTransaction {
        dao.updateTask(task.copy(completed = completed))
        if (completed) {
            val nextDate = nextRecurringDueDate(task.dueDate, task.repeatRule)
            if (nextDate != null) {
                val nextTask = task.copy(id = 0, dueDate = nextDate, completed = false)
                if (!isDuplicateTask(dao.tasksOnce(), nextTask)) dao.insertTask(nextTask)
            }
        }
    }
    suspend fun addInventory(item: InventoryItem): Long = db.withTransaction {
        require(item.name.isNotBlank() && item.quantity.isFinite() && item.quantity >= 0.0 && item.reorderLevel.isFinite() && item.reorderLevel >= 0.0)
        if (item.productionUnitId != null) require(item.activityId != null && dao.unitsOnce().any { it.id == item.productionUnitId && it.activityId == item.activityId })
        val id = dao.insertInventoryItem(item)
        dao.insertInventoryMovement(InventoryMovement(inventoryItemId = id, movementType = "OPENING", quantity = item.quantity, reason = "Opening balance"))
        id
    }
    suspend fun updateInventory(item: InventoryItem) = db.withTransaction {
        require(item.id > 0L && item.name.isNotBlank() && item.quantity.isFinite() && item.quantity >= 0.0 && item.reorderLevel.isFinite() && item.reorderLevel >= 0.0)
        if (item.productionUnitId != null) require(item.activityId != null && dao.unitsOnce().any { it.id == item.productionUnitId && it.activityId == item.activityId })
        val current = dao.inventoryItemOnce(item.id) ?: throw IllegalArgumentException("Inventory item no longer exists")
        val delta = item.quantity - current.quantity
        dao.updateInventoryItem(item.copy(quantity = item.quantity))
        if (delta != 0.0) {
            dao.insertInventoryMovement(InventoryMovement(
                inventoryItemId = item.id,
                movementType = if (delta > 0.0) "STOCK_IN" else "STOCK_OUT",
                quantity = kotlin.math.abs(delta),
                reason = "Manual quantity correction"
            ))
        }
    }
    suspend fun adjustInventory(item: InventoryItem, delta: Double, reason: String, activityId: Long? = null) = db.withTransaction {
        require(item.id > 0L && delta.isFinite() && delta != 0.0 && reason.isNotBlank())
        require(activityId == null || dao.activitiesOnce().any { it.id == activityId })
        val current = dao.inventoryItemOnce(item.id) ?: throw IllegalArgumentException("Inventory item no longer exists")
        val updatedQuantity = current.quantity + delta
        require(current.quantity.isFinite() && updatedQuantity.isFinite() && updatedQuantity >= 0.0)
        dao.updateInventoryItem(current.copy(quantity = updatedQuantity))
        dao.insertInventoryMovement(InventoryMovement(
            inventoryItemId = current.id,
            movementType = if (delta > 0.0) "STOCK_IN" else "STOCK_OUT",
            quantity = kotlin.math.abs(delta),
            reason = reason.trim(),
            activityId = activityId
        ))
    }
    suspend fun archiveInventory(item: InventoryItem) = db.withTransaction {
        val current = dao.inventoryItemOnce(item.id) ?: throw IllegalArgumentException("Inventory item no longer exists")
        if (!current.isArchived) dao.updateInventoryItem(current.copy(isArchived = true))
    }
    suspend fun restoreInventory(item: InventoryItem) = db.withTransaction {
        val current = dao.inventoryItemOnce(item.id) ?: throw IllegalArgumentException("Inventory item no longer exists")
        if (current.isArchived) dao.updateInventoryItem(current.copy(isArchived = false))
    }

    suspend fun addActivity(name: String, type: ActivityType) = db.withTransaction {
        val cleanName = name.trim()
        require(cleanName.isNotBlank()) { "Activity name is required" }
        val id = dao.insertActivity(FarmActivity(name = cleanName, type = type))
        dao.insertBatch(Batch(activityId = id, name = defaultBatchName(type), startDate = System.currentTimeMillis())) }
    suspend fun updateActivity(activity: FarmActivity) = db.withTransaction {
        val cleanName = activity.name.trim()
        require(cleanName.isNotBlank()) { "Activity name is required" }
        require(dao.activitiesOnce().any { it.id == activity.id }) { "This activity is no longer available" }
        dao.updateActivity(activity.copy(name = cleanName))
    }
    /** Used by first-run setup: creates the activity, its first batch and (for stock-keeping types) the starting count. */
    suspend fun addActivityWithStock(name: String, type: ActivityType, count: Double) = db.withTransaction {
        val cleanName = name.trim()
        require(cleanName.isNotBlank()) { "Activity name is required" }
        val id = dao.insertActivity(FarmActivity(name = cleanName, type = type))
        val bid = dao.insertBatch(Batch(activityId = id, name = defaultBatchName(type), startDate = System.currentTimeMillis()))
        val t = templatesFor(type).firstOrNull { it.effect == StockEffect.ADD }
        if (t != null && count > 0.0 && count.isFinite()) dao.insertRecord(FarmRecord(batchId = bid, kind = t.kind, templateId = t.id, label = t.label,
            amountPesewas = 0, quantity = count, unit = t.unit, note = "Starting count", date = System.currentTimeMillis()))
    }
    /** Completes first-run setup atomically so the farm type is saved before the app enters its main UI. */
    suspend fun completeOnboarding(name: String, type: ActivityType, count: Double, farmType: FarmType) = db.withTransaction {
        require(farmType != FarmType.UNSPECIFIED) { "Choose a farm type." }
        val cleanName = name.trim()
        require(cleanName.isNotBlank()) { "Activity name is required" }
        val id = dao.insertActivity(FarmActivity(name = cleanName, type = type))
        val batchId = dao.insertBatch(Batch(activityId = id, name = defaultBatchName(type), startDate = System.currentTimeMillis()))
        val stockTemplate = templatesFor(type).firstOrNull { it.effect == StockEffect.ADD }
        if (stockTemplate != null && count > 0.0 && count.isFinite()) {
            dao.insertRecord(FarmRecord(batchId = batchId, kind = stockTemplate.kind, templateId = stockTemplate.id, label = stockTemplate.label,
                amountPesewas = 0, quantity = count, unit = stockTemplate.unit, note = "Starting count", date = System.currentTimeMillis()))
        }
        val profile = dao.farmProfileOnce() ?: FarmProfile()
        dao.saveFarmProfile(profile.copy(farmType = farmType.name))
    }
    /** Adds a confirmed Grow Assistant identification to the existing Crops/Garden model in one transaction. */
    suspend fun addIdentifiedPlantToFarm(plantName: String, existingActivityId: Long?, newActivityType: ActivityType) = db.withTransaction {
        val cleanName = plantName.trim()
        require(cleanName.isNotBlank()) { "Plant name is required" }
        require(newActivityType == ActivityType.CROPS || newActivityType == ActivityType.GARDEN) { "Choose a Crops or Garden activity" }
        val allowedTypes = setOf(ActivityType.CROPS, ActivityType.GARDEN)
        val target = if (existingActivityId != null) {
            dao.activitiesOnce().firstOrNull { it.id == existingActivityId && it.type in allowedTypes }
                ?: throw IllegalArgumentException("The selected farm activity is no longer available")
        } else {
            val activityName = cleanName
            val id = dao.insertActivity(FarmActivity(name = activityName, type = newActivityType))
            dao.insertBatch(Batch(activityId = id, name = defaultBatchName(newActivityType), startDate = System.currentTimeMillis()))
            FarmActivity(id = id, name = activityName, type = newActivityType)
        }
        require(dao.unitsOnce().none { it.activityId == target.id && it.unitType == "Plant" && it.name.equals(cleanName, ignoreCase = true) }) {
            "This plant is already listed in the selected activity"
        }
        dao.insertProductionUnit(
            ProductionUnit(
                activityId = target.id,
                name = cleanName,
                unitType = "Plant",
                varietySpeciesBreed = cleanName,
                notes = "Added from Grow Assistant"
            )
        )
    }
    suspend fun addBatch(activityId: Long, name: String) { dao.insertBatch(Batch(activityId = activityId, name = name, startDate = System.currentTimeMillis())) }
    suspend fun saveRecord(r: FarmRecord) { require(r.label.isNotBlank() && r.amountPesewas >= 0 && r.quantity.isFinite() && r.quantity >= 0.0); templateById(r.templateId)?.let { require(it.kind == r.kind) }; if (r.id == 0L) dao.insertRecord(r) else dao.updateRecord(r) }
    suspend fun setBatchClosed(b: Batch, closed: Boolean) { dao.updateBatch(b.copy(closed = closed)) }
    suspend fun deleteRecord(r: FarmRecord) = dao.deleteRecord(r)
    suspend fun deleteActivity(id: Long) = dao.deleteActivity(id)

    /** Restores a backup made by Export. Returns (added, skipped). Skips invalid rows and records already present. */
    /** Read every table in one SQLite snapshot so concurrent edits cannot produce a mixed-time backup. */
    suspend fun fullBackup(): String = db.withTransaction {
        createFullBackup(dao.profileOnceForBackup(), dao.activitiesOnce(), dao.batchesOnce(), dao.recordsOnce(), dao.unitsOnce(), dao.tasksOnce(), dao.inventoryOnce(), dao.inventoryMovementsOnce(), dao.productionLogsOnce(), dao.animalsOnce(), dao.animalEventsOnce(), dao.partiesOnce(), dao.financeEntriesOnce(), dao.budgetsOnce(), dao.marketPricesOnce(), dao.landPlotsOnce(), dao.landBoundaryPointsOnce(), dao.cropProductionCyclesOnce(), dao.cropHealthAssessmentLinksOnce(), dao.cropHarvestRecordsAllOnce(), dao.cropGrowthObservationsOnce())
    }

    suspend fun importFullBackup(text: String): Pair<Int, Int> = db.withTransaction {
        val root = org.json.JSONObject(text)
        var added = 0; var skipped = 0
        require(root.optString("format") == "farmdecor-full-backup") { "Unsupported FarmDecor backup" }
        val backupVersion = root.optInt("schemaVersion", 1)
        require(backupVersion in 1..9) { "Unsupported FarmDecor backup version" }
        // A schema-versioned full backup must contain every collection. Reject incomplete
        // documents before touching the database instead of silently restoring partial data.
        val requiredCollections = listOf("activities", "batches", "records", "units", "tasks", "inventory",
            "inventoryMovements", "productionLogs", "animals", "animalEvents", "parties", "financeEntries",
            "budgets", "marketPrices") + (if (backupVersion >= 2) listOf("landPlots", "landBoundaryPoints", "cropProductionCycles") else emptyList()) + (if (backupVersion >= 4) listOf("cropHealthAssessmentLinks") else emptyList()) + (if (backupVersion >= 5) listOf("cropHarvestRecords") else emptyList()) + (if (backupVersion >= 9) listOf("cropGrowthObservations") else emptyList())
        require(requiredCollections.all { root.optJSONArray(it) != null }) {
            "This backup is incomplete or damaged. No data was changed."
        }
        // Import is an additive merge: never replace profile data already on this device.
        if (dao.farmProfileOnce() == null) {
            root.optJSONObject("profile")?.let { p -> dao.saveFarmProfile(FarmProfile(farmName = p.optString("farmName"), ownerName = p.optString("ownerName"), location = p.optString("location"), description = p.optString("description"), currencyCode = p.optString("currencyCode", "GHS"), farmType = FarmType.entries.firstOrNull { it.name == p.optString("farmType") }?.name ?: FarmType.UNSPECIFIED.name)) }
        } else if (root.has("profile")) skipped++
        val partyMap = mutableMapOf<Long, Long>()
        val existingParties = dao.partiesOnce().toMutableList()
        val partyRows = root.optJSONArray("parties") ?: org.json.JSONArray()
        for (i in 0 until partyRows.length()) {
            val row = partyRows.getJSONObject(i); val oldId = row.optLong("id")
            val name = row.optString("name").trim(); val role = row.optString("role")
            if (name.isBlank() || role !in listOf("BUYER", "SUPPLIER", "BOTH")) { skipped++; continue }
            val found = existingParties.firstOrNull { it.name.equals(name, true) && it.role == role }
            val party = found ?: TradingParty(name = name, role = role, phone = row.optString("phone"), location = row.optString("location"), notes = row.optString("notes")).let { it.copy(id = dao.insertParty(it)) }.also { existingParties.add(it); added++ }
            if (found != null) skipped++
            partyMap[oldId] = party.id
        }
        val activityMap = mutableMapOf<Long, Long>()
        val existingActivities = dao.activitiesOnce().toMutableList()
        val activityRows = root.optJSONArray("activities") ?: org.json.JSONArray()
        for (i in 0 until activityRows.length()) {
            val row = activityRows.getJSONObject(i); val oldId = row.optLong("id")
            val type = ActivityType.entries.firstOrNull { it.name == row.optString("type") }
            if (type == null) { skipped++; continue }
            val name = row.optString("name").trim()
            if (name.isBlank()) { skipped++; continue }
            val found = existingActivities.firstOrNull { it.name == name && it.type == type }
            val id = found?.id ?: dao.insertActivity(FarmActivity(name = name, type = type)).also { existingActivities.add(FarmActivity(id = it, name = name, type = type)) }
            if (found != null) skipped++
            activityMap[oldId] = id
        }
        val batchMap = mutableMapOf<Long, Long>()
        val existingBatches = dao.batchesOnce().toMutableList()
        val batchRows = root.optJSONArray("batches") ?: org.json.JSONArray()
        for (i in 0 until batchRows.length()) {
            val row = batchRows.getJSONObject(i); val oldId = row.optLong("id"); val activityId = activityMap[row.optLong("activityId")] ?: continue
            val name = row.optString("name").trim()
            val startDate = row.optLong("startDate")
            if (name.isBlank() || startDate <= 0L) { skipped++; continue }
            val found = existingBatches.firstOrNull { it.activityId == activityId && it.name == name }
            // Keep the existing batch's dates and open/closed state on merge.
            val id = if (found != null) {
                skipped++; found.id
            } else dao.insertBatch(Batch(activityId = activityId, name = name, startDate = startDate, closed = row.optBoolean("closed"))).also { existingBatches.add(Batch(id = it, activityId = activityId, name = name, startDate = startDate, closed = row.optBoolean("closed"))) }
            batchMap[oldId] = id
        }
        val recordsRows = root.optJSONArray("records") ?: org.json.JSONArray()
        val haveRecords = dao.recordsOnce().map { "${it.batchId}|${it.date}|${it.kind.name}|${it.templateId}|${it.label}|${it.amountPesewas}|${it.quantity}" }.toMutableSet()
        for (i in 0 until recordsRows.length()) {
            val row = recordsRows.getJSONObject(i); val batchId = batchMap[row.optLong("batchId")] ?: continue
            val kind = RecordKind.entries.firstOrNull { it.name == row.optString("kind") } ?: continue
            val template = row.optString("templateId").takeIf { it.isNotEmpty() }
            val label = row.optString("label"); val date = row.optLong("date"); val amount = row.optLong("amountPesewas"); val qty = row.optDouble("quantity")
            if (label.isBlank() || date <= 0L || amount < 0L || !qty.isFinite() || qty < 0.0 || templateById(template)?.let { it.kind != kind } == true) { skipped++; continue }
            val key = "$batchId|$date|${kind.name}|$template|$label|$amount|$qty"
            if (!haveRecords.add(key)) { skipped++; continue }
            dao.insertRecord(FarmRecord(batchId = batchId, kind = kind, templateId = template, label = label, amountPesewas = amount, quantity = qty, unit = row.optString("unit"), note = row.optString("note"), date = date)); added++
        }
        val unitMap = mutableMapOf<Long, Long>()
        val existingUnits = dao.unitsOnce().toMutableList()
        val unitRows = root.optJSONArray("units") ?: org.json.JSONArray()
        for (i in 0 until unitRows.length()) {
            val row = unitRows.getJSONObject(i); val oldUnitId = row.optLong("id"); val activityId = activityMap[row.optLong("activityId")] ?: continue
            val name = row.optString("name").trim(); val type = row.optString("unitType").trim(); val size = row.optDouble("size")
            if (name.isBlank() || type.isBlank() || !size.isFinite() || size < 0.0) { skipped++; continue }
            val found = existingUnits.firstOrNull { it.activityId == activityId && it.name == name && it.unitType == type }
            // Do not overwrite locally edited production-unit details during a merge.
            val unit = if (found != null) {
                skipped++; found
            } else ProductionUnit(activityId = activityId, name = name, unitType = type, varietySpeciesBreed = row.optString("varietySpeciesBreed"), size = size, sizeUnit = row.optString("sizeUnit"), locationNote = row.optString("locationNote"), notes = row.optString("notes")).let { it.copy(id = dao.insertProductionUnit(it)) }.also { existingUnits.add(it); added++ }
            unitMap[oldUnitId] = unit.id
        }
        // Restore measured plots before crop cycles; preserve local plots and remap backup IDs.
        val plotMap = mutableMapOf<Long, Long>()
        val existingPlots = dao.landPlotsOnce().toMutableList()
        val plotRows = root.optJSONArray("landPlots") ?: org.json.JSONArray()
        for (i in 0 until plotRows.length()) {
            val row = plotRows.getJSONObject(i); val oldId = row.optLong("id")
            val name = row.optString("name").trim(); val area = row.optDouble("areaSquareMetres"); val perimeter = row.optDouble("perimeterMetres")
            if (name.isBlank() || !area.isFinite() || area <= 0.0 || !perimeter.isFinite() || perimeter <= 0.0) { skipped++; continue }
            val unitId = if (row.isNull("productionUnitId")) null else unitMap[row.optLong("productionUnitId")]
            val found = existingPlots.firstOrNull { it.name.equals(name, true) && kotlin.math.abs(it.areaSquareMetres - area) < 0.01 }
            val plot = found ?: LandPlot(name = name, description = row.optString("description"), plotType = row.optString("plotType", "Field"), soilTexture = row.optString("soilTexture", "UNKNOWN"), drainage = row.optString("drainage", "UNKNOWN"), waterAvailability = row.optString("waterAvailability", "UNKNOWN"), sunlight = row.optString("sunlight", "UNKNOWN"), shapeType = row.optString("shapeType", "RECTANGLE"), measurementMethod = row.optString("measurementMethod", "MANUAL"), areaSquareMetres = area, perimeterMetres = perimeter, lengthMetres = if (row.isNull("lengthMetres")) null else row.optDouble("lengthMetres"), widthMetres = if (row.isNull("widthMetres")) null else row.optDouble("widthMetres"), sideAMetres = if (row.isNull("sideAMetres")) null else row.optDouble("sideAMetres"), sideBMetres = if (row.isNull("sideBMetres")) null else row.optDouble("sideBMetres"), sideCMetres = if (row.isNull("sideCMetres")) null else row.optDouble("sideCMetres"), productionUnitId = unitId, createdAt = row.optLong("createdAt", System.currentTimeMillis()), updatedAt = row.optLong("updatedAt", System.currentTimeMillis())).let { it.copy(id = dao.insertLandPlot(it)) }.also { existingPlots.add(it); added++ }
            if (found != null) skipped++
            plotMap[oldId] = plot.id
        }
        val existingBoundaryPoints = dao.landBoundaryPointsOnce().toMutableList()
        val boundaryRows = root.optJSONArray("landBoundaryPoints") ?: org.json.JSONArray()
        for (i in 0 until boundaryRows.length()) {
            val row = boundaryRows.getJSONObject(i); val plotId = plotMap[row.optLong("plotId")] ?: continue
            val seq = row.optInt("sequenceNumber"); val lat = row.optDouble("latitude"); val lon = row.optDouble("longitude")
            if (seq < 0 || !lat.isFinite() || lat !in -90.0..90.0 || !lon.isFinite() || lon !in -180.0..180.0) { skipped++; continue }
            if (existingBoundaryPoints.none { it.plotId == plotId && it.sequenceNumber == seq }) {
                val point = LandBoundaryPoint(plotId = plotId, sequenceNumber = seq, latitude = lat, longitude = lon, accuracyMetres = if (row.isNull("accuracyMetres")) null else row.optDouble("accuracyMetres"), recordedAt = row.optLong("recordedAt", System.currentTimeMillis()))
                dao.insertLandBoundaryPoints(listOf(point)); existingBoundaryPoints.add(point); added++
            } else skipped++
        }
        val existingCycles = dao.cropProductionCyclesOnce().toMutableList()
        val cropCycleMap = mutableMapOf<Long, Long>()
        val cycleRows = root.optJSONArray("cropProductionCycles") ?: org.json.JSONArray()
        for (i in 0 until cycleRows.length()) {
            val row = cycleRows.getJSONObject(i); val plotId = plotMap[row.optLong("plotId")] ?: continue
            val cropKey = row.optString("cropKey"); val crop = CropCatalogue.crops.firstOrNull { it.key == cropKey }
            val plantedAt = row.optLong("plantedAt"); val area = row.optDouble("cultivatedAreaSqm"); val status = row.optString("status", "ACTIVE")
            if (crop == null || plantedAt <= 0L || !area.isFinite() || area <= 0.0 || status !in listOf("PLANNED", "ACTIVE", "COMPLETED", "ABANDONED")) { skipped++; continue }
            val plot = existingPlots.firstOrNull { it.id == plotId } ?: continue
            if (area > plot.areaSquareMetres + 0.01) { skipped++; continue }
            val plantedCycle = existingCycles.firstOrNull { it.plotId == plotId && it.cropKey == cropKey && it.plantedAt == plantedAt }
            if (plantedCycle != null) { cropCycleMap[row.optLong("id")] = plantedCycle.id; skipped++; continue }
            val unitId = if (row.isNull("productionUnitId")) null else unitMap[row.optLong("productionUnitId")]
            val target = if (row.isNull("targetYield")) null else row.optDouble("targetYield").takeIf { it.isFinite() && it > 0.0 }
            val cycle = CropProductionCycle(plotId = plotId, productionUnitId = unitId, cropKey = crop.key, cropName = crop.name, varietyName = row.optString("varietyName"), plantedAt = plantedAt, plannedHarvestAt = if (row.isNull("plannedHarvestAt")) null else row.optLong("plannedHarvestAt"), actualHarvestAt = if (row.isNull("actualHarvestAt")) null else row.optLong("actualHarvestAt"), cultivatedAreaSqm = area, targetYield = target, targetYieldUnit = row.optString("targetYieldUnit", "kg"), seedSource = row.optString("seedSource"), status = status, productionPurpose = CropProductionPurpose.entries.firstOrNull { it.name == row.optString("productionPurpose") }?.name ?: CropProductionPurpose.UNSPECIFIED.name, standCountPlants = if (row.isNull("standCountPlants")) null else row.optInt("standCountPlants"), standCountSampleAreaSqm = if (row.isNull("standCountSampleAreaSqm")) null else row.optDouble("standCountSampleAreaSqm"), notes = row.optString("notes"), createdAt = row.optLong("createdAt", System.currentTimeMillis()), updatedAt = row.optLong("updatedAt", System.currentTimeMillis()))
            val newCycleId = dao.insertCropProductionCycle(cycle)
            existingCycles.add(cycle.copy(id = newCycleId))
            cropCycleMap[row.optLong("id")] = newCycleId
            added++
        }
        if (backupVersion >= 4) {
            val existingHealthLinks = dao.cropHealthAssessmentLinksOnce().associateBy { it.assessmentId }.toMutableMap()
            val healthLinkRows = root.optJSONArray("cropHealthAssessmentLinks") ?: org.json.JSONArray()
            for (i in 0 until healthLinkRows.length()) {
                val row = healthLinkRows.getJSONObject(i)
                val assessmentId = row.optString("assessmentId").trim()
                val cycleId = if (row.isNull("cropProductionCycleId")) null else cropCycleMap[row.optLong("cropProductionCycleId")]
                if (assessmentId.isBlank() || assessmentId.length > 128 || cycleId == null) { skipped++; continue }
                if (existingHealthLinks.containsKey(assessmentId)) { skipped++; continue }
                val link = CropHealthAssessmentLink(assessmentId = assessmentId, cropProductionCycleId = cycleId, linkedAt = row.optLong("linkedAt", System.currentTimeMillis()))
                dao.saveCropHealthAssessmentLink(link)
                existingHealthLinks[assessmentId] = link
                added++
            }
        }
        if (backupVersion >= 5) {
            val existingHarvestRecords = dao.cropHarvestRecordsAllOnce().toMutableList()
            val harvestRows = root.optJSONArray("cropHarvestRecords") ?: org.json.JSONArray()
            for (i in 0 until harvestRows.length()) {
                val row = harvestRows.getJSONObject(i)
                val cycleId = cropCycleMap[row.optLong("cropProductionCycleId")]
                val harvestedAt = row.optLong("harvestedAt")
                val quantity = row.optDouble("quantity")
                val unit = row.optString("unit", "kg")
                val loss = row.optDouble("lossQuantity", 0.0)
                if (cycleId == null || harvestedAt <= 0L || !quantity.isFinite() || quantity <= 0.0 || unit !in listOf("kg", "g", "bag", "crate", "basket", "bunch", "pieces") || !loss.isFinite() || loss < 0.0 || loss > quantity) { skipped++; continue }
                val duplicate = existingHarvestRecords.any { it.cropProductionCycleId == cycleId && it.harvestedAt == harvestedAt && it.quantity == quantity && it.unit == unit && it.lossQuantity == loss }
                if (duplicate) { skipped++; continue }
                val record = CropHarvestRecord(cropProductionCycleId = cycleId, harvestedAt = harvestedAt, quantity = quantity, unit = unit, lossQuantity = loss, qualityGrade = row.optString("qualityGrade").take(80), storageNotes = row.optString("storageNotes").take(500), notes = row.optString("notes").take(2000), createdAt = row.optLong("createdAt", System.currentTimeMillis()))
                val id = dao.insertCropHarvestRecord(record)
                existingHarvestRecords.add(record.copy(id = id))
                val cycle = dao.cropProductionCycleOnce(cycleId)
                if (cycle != null && (cycle.actualHarvestAt == null || harvestedAt < cycle.actualHarvestAt)) dao.updateCropProductionCycle(cycle.copy(actualHarvestAt = harvestedAt, updatedAt = System.currentTimeMillis()))
                added++
            }
        }
        if (backupVersion >= 9) {
            val existingObservations = dao.cropGrowthObservationsOnce().toMutableList()
            val observationRows = root.optJSONArray("cropGrowthObservations") ?: org.json.JSONArray()
            for (i in 0 until observationRows.length()) {
                val row = observationRows.getJSONObject(i)
                val cycleId = cropCycleMap[row.optLong("cropProductionCycleId")]
                val observedAt = row.optLong("observedAt")
                val observation = row.optString("observation").trim().take(120)
                val notes = row.optString("notes").take(2000)
                val cycle = cycleId?.let { dao.cropProductionCycleOnce(it) }
                if (cycleId == null || cycle == null || observedAt < cycle.plantedAt || observation.isBlank()) { skipped++; continue }
                val duplicate = existingObservations.any { it.cropProductionCycleId == cycleId && it.observedAt == observedAt && it.observation.equals(observation, true) && it.notes == notes }
                if (duplicate) { skipped++; continue }
                val record = CropGrowthObservation(cropProductionCycleId = cycleId, observedAt = observedAt, observation = observation, notes = notes, createdAt = row.optLong("createdAt", System.currentTimeMillis()))
                val id = dao.insertCropGrowthObservation(record)
                existingObservations.add(record.copy(id = id))
                added++
            }
        }
        val taskRows = root.optJSONArray("tasks") ?: org.json.JSONArray()
        val existingTasks = dao.tasksOnce().toMutableList()
        for (i in 0 until taskRows.length()) {
            val row = taskRows.getJSONObject(i); val title = row.optString("title").trim(); val due = row.optLong("dueDate"); val repeat = row.optString("repeatRule", "NONE")
            if (title.isBlank() || due <= 0L || repeat !in listOf("NONE", "DAILY", "WEEKLY", "MONTHLY")) { skipped++; continue }
            val activityId = if (row.isNull("activityId")) null else activityMap[row.optLong("activityId")]
            val unitId = if (row.isNull("productionUnitId")) null else unitMap[row.optLong("productionUnitId")]
            val cycleId = if (row.isNull("cropProductionCycleId")) null else cropCycleMap[row.optLong("cropProductionCycleId")]
            // A crop-linked task and an otherwise identical general task are distinct
            // records. Include the remapped crop-cycle relationship in merge deduplication.
            val found = existingTasks.firstOrNull {
                it.title == title && it.dueDate == due && it.cropProductionCycleId == cycleId
            }
            val task = FarmTask(id = found?.id ?: 0, title = title, category = row.optString("category"), dueDate = due, activityId = activityId, productionUnitId = unitId, completed = row.optBoolean("completed"), repeatRule = repeat, notes = row.optString("notes"), reminderEnabled = row.optBoolean("reminderEnabled", true), cropProductionCycleId = cycleId)
            // An imported duplicate must never roll back a locally completed/edited task.
            if (found != null) skipped++ else { dao.insertTask(task); existingTasks.add(task); added++ }
        }


        val animalMap = mutableMapOf<Long, Long>()
        val existingAnimals = dao.animalsOnce().toMutableList()
        val animalRows = root.optJSONArray("animals") ?: org.json.JSONArray()
        for (i in 0 until animalRows.length()) {
            val row = animalRows.getJSONObject(i)
            val oldId = row.optLong("id")
            val activityId = activityMap[row.optLong("activityId")] ?: continue
            val unitId = if (row.isNull("productionUnitId")) null else unitMap[row.optLong("productionUnitId")]
            val tag = row.optString("tag").trim()
            if (tag.isBlank()) { skipped++; continue }
            val found = existingAnimals.firstOrNull { it.activityId == activityId && it.tag.equals(tag, true) }
            // Preserve the local animal profile when its tag already exists.
            val animal = if (found != null) {
                skipped++; found
            } else LivestockAnimal(activityId = activityId, productionUnitId = unitId, tag = tag, name = row.optString("name"), species = row.optString("species"), sex = row.optString("sex", "Unknown"), birthDate = if (row.isNull("birthDate")) null else row.optLong("birthDate"), acquiredDate = row.optLong("acquiredDate"), status = row.optString("status", "Active"), notes = row.optString("notes"), isArchived = row.optBoolean("isArchived", false)).let { it.copy(id = dao.insertAnimal(it)) }.also { existingAnimals.add(it); added++ }
            animalMap[oldId] = animal.id
        }
        val existingAnimalEvents = dao.animalEventsOnce().toMutableList()
        val animalEventRows = root.optJSONArray("animalEvents") ?: org.json.JSONArray()
        for (i in 0 until animalEventRows.length()) {
            val row = animalEventRows.getJSONObject(i)
            val animalId = animalMap[row.optLong("animalId")] ?: continue
            val eventType = row.optString("eventType").trim()
            val date = row.optLong("date")
            val quantity = row.optDouble("quantity")
            val unit = row.optString("unit")
            val details = row.optString("details")
            val notes = row.optString("notes")
            if (eventType.isBlank() || !quantity.isFinite() || quantity < 0) { skipped++; continue }
            if (existingAnimalEvents.none { it.animalId == animalId && it.eventType == eventType && it.date == date && it.quantity == quantity && it.unit == unit && it.details == details && it.notes == notes }) {
                val event = AnimalEvent(animalId = animalId, eventType = eventType, date = date, quantity = quantity, unit = unit, details = details, notes = notes)
                dao.insertAnimalEvent(event); existingAnimalEvents.add(event); added++
            } else skipped++
        }

        val inventoryMap = mutableMapOf<Long, Long>()
        // Movement history is imported only for newly restored items. Existing local
        // balances are preserved, so attaching an older backup's ledger to them would
        // make the displayed balance disagree with the movement history.
        val newlyAddedInventoryIds = mutableSetOf<Long>()
        val existingInventory = dao.inventoryOnce().toMutableList()
        val inventoryRows = root.optJSONArray("inventory") ?: org.json.JSONArray()
        for (i in 0 until inventoryRows.length()) {
            val row = inventoryRows.getJSONObject(i); val oldInventoryId = row.optLong("id"); val name = row.optString("name").trim(); val category = row.optString("category").trim()
            val importedQuantity = row.optDouble("quantity"); val importedReorder = row.optDouble("reorderLevel")
            if (name.isBlank() || !importedQuantity.isFinite() || importedQuantity < 0.0 || !importedReorder.isFinite() || importedReorder < 0.0) { skipped++; continue }
            val found = existingInventory.firstOrNull { it.name == name && it.category == category }
            val activityId = if (row.isNull("activityId")) null else activityMap[row.optLong("activityId")]
            val unitId = if (row.isNull("productionUnitId")) null else unitMap[row.optLong("productionUnitId")]
            // Most importantly, do not reset a live stock balance from an older backup.
            // The local quantity and its movement ledger must remain in agreement.
            val item = if (found != null) {
                skipped++; found
            } else InventoryItem(name = name, category = category, quantity = importedQuantity, unit = row.optString("unit"), reorderLevel = importedReorder, activityId = activityId, productionUnitId = unitId, notes = row.optString("notes"), isArchived = row.optBoolean("isArchived", false)).let { it.copy(id = dao.insertInventoryItem(it)) }.also {
                existingInventory.add(it)
                newlyAddedInventoryIds.add(it.id)
                added++
            }
            inventoryMap[oldInventoryId] = item.id
        }
        val movementRows = root.optJSONArray("inventoryMovements") ?: org.json.JSONArray()
        val existingMovements = dao.inventoryMovementsOnce().toMutableList()
        for (i in 0 until movementRows.length()) {
            val row = movementRows.getJSONObject(i); val itemId = inventoryMap[row.optLong("inventoryItemId")] ?: continue
            // Do not merge backup movements into a pre-existing local item: its current
            // quantity and local movement history are intentionally kept together.
            if (itemId !in newlyAddedInventoryIds) { skipped++; continue }
            val date = row.optLong("date"); val type = row.optString("movementType"); val qty = row.optDouble("quantity"); val reason = row.optString("reason")
            if (type.isBlank() || !qty.isFinite() || qty < 0.0) { skipped++; continue }
            if (existingMovements.none { it.inventoryItemId == itemId && it.date == date && it.movementType == type && it.quantity == qty && it.reason == reason }) { val movement = InventoryMovement(inventoryItemId = itemId, activityId = if (row.isNull("activityId")) null else activityMap[row.optLong("activityId")], movementType = type, quantity = qty, date = date, reason = reason); dao.insertInventoryMovement(movement); existingMovements.add(movement); added++ } else skipped++
        }
        val productionRows = root.optJSONArray("productionLogs") ?: org.json.JSONArray()
        val existingProduction = dao.productionLogsOnce().toMutableList()
        for (i in 0 until productionRows.length()) {
            val row = productionRows.getJSONObject(i)
            val activityId = activityMap[row.optLong("activityId")] ?: continue
            val batchId = if (row.isNull("batchId")) null else batchMap[row.optLong("batchId")]
            val unitId = if (row.isNull("productionUnitId")) null else unitMap[row.optLong("productionUnitId")]
            val metric = row.optString("metric"); val date = row.optLong("recordedAt"); val qty = row.optDouble("quantity"); val unit = row.optString("unit"); val notes = row.optString("notes")
            if (metric.isBlank() || !qty.isFinite() || qty < 0 || unit.isBlank()) { skipped++; continue }
            if (existingProduction.none { it.activityId == activityId && it.batchId == batchId && it.metric == metric && it.recordedAt == date && it.quantity == qty && it.unit == unit && it.notes == notes }) {
                val log = ProductionLog(activityId = activityId, batchId = batchId, productionUnitId = unitId, metric = metric, quantity = qty, unit = unit, recordedAt = date, notes = notes)
                dao.insertProductionLog(log); existingProduction.add(log); added++
            } else skipped++
        }
        val financeRows = root.optJSONArray("financeEntries") ?: org.json.JSONArray()
        val haveFinance = dao.financeEntriesOnce().toMutableList()
        for (i in 0 until financeRows.length()) {
            val row = financeRows.getJSONObject(i)
            val type = row.optString("entryType"); val category = row.optString("category").trim()
            val amount = row.optLong("amountPesewas"); val paid = row.optLong("paidPesewas"); val quantity = row.optDouble("quantity")
            val date = row.optLong("date"); val description = row.optString("description")
            if (date <= 0L || description.isBlank() || type !in listOf("SALE", "PURCHASE", "INCOME", "EXPENSE") || category.isBlank() || amount <= 0 || paid !in 0..amount || !quantity.isFinite() || quantity < 0.0) { skipped++; continue }
            val partyId = if (row.isNull("partyId")) null else partyMap[row.optLong("partyId")]
            val activityId = if (row.isNull("activityId")) null else activityMap[row.optLong("activityId")]
            val batchId = if (row.isNull("batchId")) null else batchMap[row.optLong("batchId")]
            val unitId = if (row.isNull("productionUnitId")) null else unitMap[row.optLong("productionUnitId")]
            val entry = FinanceEntry(entryType = type, category = category, description = description, amountPesewas = amount, paidPesewas = paid, quantity = quantity, unit = row.optString("unit"), date = date, dueDate = if (row.isNull("dueDate")) null else row.optLong("dueDate"), partyId = partyId, activityId = activityId, batchId = batchId, productionUnitId = unitId, paymentMethod = row.optString("paymentMethod", "Cash"), reference = row.optString("reference"), notes = row.optString("notes"), includeInProfitability = row.optBoolean("includeInProfitability", false) && type in listOf("PURCHASE", "EXPENSE") && batchId != null)
            val duplicate = haveFinance.any { it.entryType == entry.entryType && it.category == entry.category && it.description == entry.description && it.amountPesewas == entry.amountPesewas && it.date == entry.date && it.reference == entry.reference }
            if (duplicate) skipped++ else { dao.insertFinanceEntry(entry); haveFinance.add(entry); added++ }
        }
        val budgetRows = root.optJSONArray("budgets") ?: org.json.JSONArray()
        val haveBudgets = dao.budgetsOnce().toMutableList()
        for (i in 0 until budgetRows.length()) {
            val row = budgetRows.getJSONObject(i); val month = row.optString("month"); val category = row.optString("category"); val amount = row.optLong("budgetPesewas")
            if (!month.matches(Regex("\\d{4}-\\d{2}")) || month.substringAfter("-").toIntOrNull()?.let { it in 1..12 } != true || category.isBlank() || amount < 0) { skipped++; continue }
            if (haveBudgets.none { it.month == month && it.category == category }) { val b = FarmBudget(month = month, category = category, budgetPesewas = amount, notes = row.optString("notes")); dao.insertBudget(b); haveBudgets.add(b); added++ } else skipped++
        }
        val priceRows = root.optJSONArray("marketPrices") ?: org.json.JSONArray()
        val havePrices = dao.marketPricesOnce().toMutableList()
        for (i in 0 until priceRows.length()) {
            val row = priceRows.getJSONObject(i); val commodity = row.optString("commodity").trim(); val market = row.optString("market").trim(); val source = row.optString("source").trim(); val amount = row.optLong("pricePesewas")
            if (commodity.isBlank() || market.isBlank() || source.isBlank() || amount <= 0 || row.optString("unit").isBlank() || row.optLong("observedAt") <= 0L) { skipped++; continue }
            val m = MarketPrice(commodity = commodity, pricePesewas = amount, unit = row.optString("unit"), market = market, source = source, observedAt = row.optLong("observedAt"), notes = row.optString("notes"))
            if (havePrices.none { it.commodity == m.commodity && it.market == m.market && it.observedAt == m.observedAt && it.pricePesewas == m.pricePesewas }) { dao.insertMarketPrice(m); havePrices.add(m); added++ } else skipped++
        }
        added to skipped
    }

    suspend fun importCsv(text: String): Pair<Int, Int> = db.withTransaction {
        val df = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val (rows, bad) = parseBackup(text)
        val acts = dao.activitiesOnce().toMutableList(); val bs = dao.batchesOnce().toMutableList()
        fun key(b: Long, day: String, k: RecordKind, t: String?, l: String, a: Long, q: Double) = "$b|$day|${k.name}|$t|$l|$a|$q"
        val have = dao.recordsOnce().map { key(it.batchId, df.format(Date(it.date)), it.kind, it.templateId, it.label, it.amountPesewas, it.quantity) }.toMutableSet()
        var added = 0; var skipped = bad
        for (row in rows) {
            val a = acts.find { it.name == row.activity && it.type == row.type } ?: FarmActivity(name = row.activity, type = row.type).let { it.copy(id = dao.insertActivity(it)) }.also { acts.add(it) }
            val b = bs.find { it.activityId == a.id && it.name == row.batch } ?: Batch(activityId = a.id, name = row.batch, startDate = row.date, closed = row.closed).let { it.copy(id = dao.insertBatch(it)) }.also { bs.add(it) }
            val kind = row.kind ?: continue
            if (!have.add(key(b.id, df.format(Date(row.date)), kind, row.templateId, row.label, row.amountPesewas, row.quantity))) { skipped++; continue }
            dao.insertRecord(FarmRecord(batchId = b.id, kind = kind, templateId = row.templateId, label = row.label, amountPesewas = row.amountPesewas, quantity = row.quantity, unit = row.unit, note = row.note, date = row.date)); added++
        }
        added to skipped }
}

class FarmViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = FarmRepository(FarmDb.get(app))
    private val addIdentifiedPlantMutex = Mutex()
    private fun <T> kotlinx.coroutines.flow.Flow<List<T>>.state() = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val productionLogs = repo.productionLogs.state()
    val landPlots = repo.landPlots.state()
    val cropProductionCycles = repo.cropProductionCycles.state()
    val cropHealthAssessmentLinks = repo.cropHealthAssessmentLinks.state()
    val cropHarvestRecords = repo.cropHarvestRecords.state()
    val cropGrowthObservations = repo.cropGrowthObservations.state()
    fun addCropGrowthObservation(observation: CropGrowthObservation, onDone: () -> Unit = {}, onError: (String) -> Unit = {}) = viewModelScope.launch {
        runCatching { repo.addCropGrowthObservation(observation) }.onSuccess { onDone() }.onFailure { onError(it.message ?: "Could not save this observation.") }
    }
    fun updateCropGrowthObservation(observation: CropGrowthObservation, onDone: () -> Unit = {}, onError: (String) -> Unit = {}) = viewModelScope.launch {
        runCatching { repo.updateCropGrowthObservation(observation) }.onSuccess { onDone() }.onFailure { onError(it.message ?: "Could not update this observation.") }
    }
    fun deleteCropGrowthObservation(id: Long, onDone: () -> Unit = {}, onError: (String) -> Unit = {}) = viewModelScope.launch {
        runCatching { repo.deleteCropGrowthObservation(id) }.onSuccess { onDone() }.onFailure { onError(it.message ?: "Could not delete this observation.") }
    }
    fun addCropHarvestRecord(record: CropHarvestRecord, onDone: () -> Unit = {}, onError: (String) -> Unit = {}) = viewModelScope.launch {
        runCatching { repo.addCropHarvestRecord(record) }.onSuccess { onDone() }.onFailure { onError(it.message ?: "Could not save this harvest record.") }
    }
    fun updateCropHarvestRecord(record: CropHarvestRecord, onDone: () -> Unit = {}, onError: (String) -> Unit = {}) = viewModelScope.launch {
        runCatching { repo.updateCropHarvestRecord(record) }.onSuccess { onDone() }.onFailure { onError(it.message ?: "Could not update this harvest record.") }
    }
    fun deleteCropHarvestRecord(recordId: Long, onDone: () -> Unit = {}, onError: (String) -> Unit = {}) = viewModelScope.launch {
        runCatching { repo.deleteCropHarvestRecord(recordId) }.onSuccess { onDone() }.onFailure { onError(it.message ?: "Could not delete this harvest record.") }
    }
    fun linkHealthAssessmentToCycle(assessmentId: String, cycleId: Long, onDone: () -> Unit = {}, onError: (String) -> Unit = {}) = viewModelScope.launch {
        runCatching { repo.linkHealthAssessmentToCycle(assessmentId, cycleId) }.onSuccess { onDone() }.onFailure { onError(it.message ?: "Could not link this health assessment.") }
    }
    fun unlinkHealthAssessment(assessmentId: String, onDone: () -> Unit = {}, onError: (String) -> Unit = {}) = viewModelScope.launch {
        runCatching { repo.unlinkHealthAssessment(assessmentId) }.onSuccess { onDone() }.onFailure { onError(it.message ?: "Could not remove this crop-cycle link.") }
    }
    val parties = repo.parties.state()
    val financeEntries = repo.financeEntries.state()
    val budgets = repo.budgets.state()
    val marketPrices = repo.marketPrices.state()
    val animals = repo.animals.state()
    val animalEvents = repo.animalEvents.state()
    val profile = repo.profile.stateOne()
    val units = repo.units.state()
    val tasks = repo.tasks.state()
    val inventory = repo.inventory.state()
    val archivedInventory = repo.archivedInventory.state()
    val inventoryMovements = repo.movements.state()
    /** null = still loading, so existing users never see the first-run setup by mistake. */
    val hasActivities = repo.activities.map<List<FarmActivity>, Boolean?> { it.isNotEmpty() }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val activities = repo.activities.state(); val batches = repo.batches.state(); val records = repo.records.state()
    private fun <T> kotlinx.coroutines.flow.Flow<T>.stateOne() = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    fun saveLandPlot(plot: LandPlot, onError: (String) -> Unit = {}) = viewModelScope.launch {
        runCatching { repo.saveLandPlot(plot) }.onFailure { onError(it.message ?: "Could not save this plot.") }
    }
    fun saveCropProductionCycle(cycle: CropProductionCycle, onDone: (Long) -> Unit = {}, onError: (String) -> Unit = {}) = viewModelScope.launch {
        runCatching { repo.saveCropProductionCycle(cycle) }.onSuccess { onDone(it) }.onFailure { onError(it.message ?: "Could not save this crop cycle.") }
    }
    fun deleteCropProductionCycle(cycle: CropProductionCycle, onError: (String) -> Unit = {}) = viewModelScope.launch {
        runCatching { repo.deleteCropProductionCycle(cycle) }.onFailure { onError(it.message ?: "Could not delete this crop cycle.") }
    }
    fun loadGpsDraft(onLoaded: (Pair<GpsMeasurementDraft, List<GeoPoint>>?) -> Unit) = viewModelScope.launch {
        runCatching { repo.loadGpsDraft() }.onSuccess(onLoaded)
    }
    fun persistGpsDraft(draft: GpsMeasurementDraft, points: List<GeoPoint>) = viewModelScope.launch {
        runCatching { repo.persistGpsDraft(draft, points) }
    }
    fun clearGpsDraft() = viewModelScope.launch { runCatching { repo.clearGpsDraft() } }
    fun saveGpsLandPlot(plot: LandPlot, points: List<GeoPoint>, onError: (String) -> Unit = {}) = viewModelScope.launch {
        runCatching { repo.saveGpsLandPlot(plot, points) }.onFailure { onError(it.message ?: "Could not save this GPS plot.") }
    }
    fun deleteLandPlot(plot: LandPlot, onError: (String) -> Unit = {}) = viewModelScope.launch {
        runCatching { repo.deleteLandPlot(plot) }.onFailure { onError(it.message ?: "Could not delete this plot.") }
    }
    fun saveParty(party: TradingParty) = viewModelScope.launch { repo.saveParty(party) }
    fun deleteParty(party: TradingParty) = viewModelScope.launch { repo.deleteParty(party) }
    fun saveFinanceEntry(entry: FinanceEntry) = viewModelScope.launch { repo.saveFinanceEntry(entry) }
    fun deleteFinanceEntry(entry: FinanceEntry) = viewModelScope.launch { repo.deleteFinanceEntry(entry) }
    fun saveBudget(budget: FarmBudget) = viewModelScope.launch { repo.saveBudget(budget) }
    fun deleteBudget(budget: FarmBudget) = viewModelScope.launch { repo.deleteBudget(budget) }
    fun addMarketPrice(price: MarketPrice) = viewModelScope.launch { repo.addMarketPrice(price) }
    fun deleteMarketPrice(price: MarketPrice) = viewModelScope.launch { repo.deleteMarketPrice(price) }
    fun addAnimal(animal: LivestockAnimal) = viewModelScope.launch { repo.addAnimal(animal) }
    fun updateAnimal(animal: LivestockAnimal) = viewModelScope.launch { repo.updateAnimal(animal) }
    val archivedAnimals = repo.archivedAnimals.state()
    fun archiveAnimal(animal: LivestockAnimal) = viewModelScope.launch { repo.archiveAnimal(animal) }
    fun restoreAnimal(animal: LivestockAnimal) = viewModelScope.launch { repo.restoreAnimal(animal) }
    fun addAnimalEvent(event: AnimalEvent) = viewModelScope.launch { repo.addAnimalEvent(event) }
    fun deleteAnimalEvent(event: AnimalEvent) = viewModelScope.launch { repo.deleteAnimalEvent(event) }
    fun addProductionLog(log: ProductionLog) = viewModelScope.launch { repo.addProductionLog(log) }
    fun updateProductionLog(log: ProductionLog) = viewModelScope.launch { repo.updateProductionLog(log) }
    fun deleteProductionLog(log: ProductionLog) = viewModelScope.launch { repo.deleteProductionLog(log) }
    fun saveProfile(p: FarmProfile) = viewModelScope.launch { repo.saveProfile(p) }
    fun saveFarmType(type: FarmType, onDone: () -> Unit = {}, onError: (String) -> Unit = {}) = viewModelScope.launch {
        runCatching { repo.saveFarmType(type) }.onSuccess { onDone() }.onFailure { onError(it.message ?: "Could not save the farm type.") }
    }
    fun completeOnboarding(name: String, type: ActivityType, count: Double, farmType: FarmType, onDone: () -> Unit, onError: (String) -> Unit) = viewModelScope.launch {
        runCatching { repo.completeOnboarding(name, type, count, farmType) }
            .onSuccess { onDone() }
            .onFailure { onError(it.message ?: "Could not complete farm setup.") }
    }
    fun addUnit(u: ProductionUnit) = viewModelScope.launch { repo.addUnit(u) }
    fun updateUnit(u: ProductionUnit) = viewModelScope.launch { repo.updateUnit(u) }
    fun deleteUnit(u: ProductionUnit) = viewModelScope.launch { repo.deleteUnit(u) }
    fun addTask(t: FarmTask, onDone: () -> Unit = {}, onError: (String) -> Unit = {}) = viewModelScope.launch {
        runCatching { repo.addTask(t); refreshTaskReminders(getApplication()) }
            .onSuccess { onDone() }
            .onFailure { onError(it.message ?: "Could not schedule this farm task.") }
    }
    fun addTasks(tasks: List<FarmTask>, onDone: () -> Unit = {}, onError: (String) -> Unit = {}) = viewModelScope.launch {
        runCatching { repo.addTasks(tasks); refreshTaskReminders(getApplication()) }
            .onSuccess { onDone() }
            .onFailure { onError(it.message ?: "Could not create the crop calendar.") }
    }
    fun updateTask(t: FarmTask, onDone: () -> Unit = {}, onError: (String) -> Unit = {}) = viewModelScope.launch {
        runCatching { repo.updateTask(t); refreshTaskReminders(getApplication()) }
            .onSuccess { onDone() }
            .onFailure { onError(it.message ?: "Could not update this farm task.") }
    }
    fun deleteTask(t: FarmTask) = viewModelScope.launch { repo.deleteTask(t); cancelTaskReminder(getApplication(), t.id); refreshTaskReminders(getApplication()) }
    fun completeTask(t: FarmTask, completed: Boolean) = viewModelScope.launch { repo.completeTask(t, completed); if (completed) cancelTaskReminder(getApplication(), t.id); refreshTaskReminders(getApplication()) }
    fun addInventory(i: InventoryItem) = viewModelScope.launch { repo.addInventory(i) }
    fun updateInventory(i: InventoryItem) = viewModelScope.launch { repo.updateInventory(i) }
    fun adjustInventory(i: InventoryItem, delta: Double, reason: String, activityId: Long? = null) = viewModelScope.launch { repo.adjustInventory(i, delta, reason, activityId) }
    fun archiveInventory(i: InventoryItem) = viewModelScope.launch { repo.archiveInventory(i) }
    fun restoreInventory(i: InventoryItem) = viewModelScope.launch { repo.restoreInventory(i) }
    fun addIdentifiedPlantToFarm(
        plantName: String,
        existingActivityId: Long?,
        newActivityType: ActivityType,
        onDone: () -> Unit,
        onError: (String) -> Unit
    ) = viewModelScope.launch {
        if (!addIdentifiedPlantMutex.tryLock()) {
            onError("A plant is already being added. Please wait for it to finish.")
            return@launch
        }
        try {
            runCatching { repo.addIdentifiedPlantToFarm(plantName, existingActivityId, newActivityType) }
                .onSuccess { onDone() }
                .onFailure { onError(it.message ?: "The plant could not be added to My Farm.") }
        } finally {
            addIdentifiedPlantMutex.unlock()
        }
    }
    fun addActivity(n: String, t: ActivityType) = viewModelScope.launch { repo.addActivity(n, t) }
    fun updateActivity(activity: FarmActivity) = viewModelScope.launch { repo.updateActivity(activity) }
    fun addActivityWithStock(n: String, t: ActivityType, count: Double) = viewModelScope.launch { repo.addActivityWithStock(n, t, count) }
    fun addBatch(activityId: Long, name: String) = viewModelScope.launch { repo.addBatch(activityId, name) }
    fun saveRecord(r: FarmRecord) = viewModelScope.launch { repo.saveRecord(r) }
    fun setBatchClosed(b: Batch, c: Boolean) = viewModelScope.launch { repo.setBatchClosed(b, c) }
    fun deleteRecord(r: FarmRecord) = viewModelScope.launch { repo.deleteRecord(r) }
    fun deleteActivity(id: Long) = viewModelScope.launch { repo.deleteActivity(id) }
    fun exportFullBackup(onDone: (String) -> Unit) = viewModelScope.launch { onDone(repo.fullBackup()) }
    fun importCsv(text: String, onDone: (Int, Int) -> Unit, onError: (String) -> Unit = {}) = viewModelScope.launch {
        runCatching { if (isFullBackup(text)) repo.importFullBackup(text) else repo.importCsv(text) }
            .onSuccess { (added, skipped) -> refreshTaskReminders(getApplication()); onDone(added, skipped) }
            .onFailure { error -> onError(error.message ?: "The selected backup could not be restored.") }
    }
}
