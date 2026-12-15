package com.farmdecor.app
import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

// Enum constant names are stored in the database and in backup files: NEVER rename them, only add new ones.
enum class ActivityType(val label: String) { CROPS("Crops"), POULTRY("Poultry"), LIVESTOCK("Livestock"), FISH("Fish"), GARDEN("Garden"), OTHER("Other") }
enum class RecordKind(val label: String) { EXPENSE("Expense"), INCOME("Income"), PRODUCTION("Production"), STOCK("Stock"), EVENT("Event"), HOME_USE("Used at home") }
enum class FarmType(val label: String) { HOME_BASED("Domestic"), COMMERCIAL("Commercial"), MIXED("Mixed"), UNSPECIFIED("Not set") }
enum class CropProductionPurpose(val label: String) { HOUSEHOLD("Household consumption"), SALE("Sale"), BOTH("Both"), UNSPECIFIED("Not specified") }

@Entity data class FarmProfile(
    @PrimaryKey val id: Int = 1,
    val farmName: String = "",
    val ownerName: String = "",
    val location: String = "",
    val description: String = "",
    val currencyCode: String = "GHS",
    @ColumnInfo(defaultValue = "'UNSPECIFIED'") val farmType: String = "UNSPECIFIED"
)

@Entity(
    foreignKeys = [ForeignKey(FarmActivity::class, ["id"], ["activityId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("activityId")]
)
data class ProductionUnit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val activityId: Long,
    val name: String,
    val unitType: String,
    @ColumnInfo(defaultValue = "''") val varietySpeciesBreed: String = "",
    val size: Double = 0.0,
    val sizeUnit: String = "",
    val locationNote: String = "",
    val notes: String = ""
)

@Entity(
    foreignKeys = [
        ForeignKey(FarmActivity::class, ["id"], ["activityId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(ProductionUnit::class, ["id"], ["productionUnitId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(CropProductionCycle::class, ["id"], ["cropProductionCycleId"], onDelete = ForeignKey.SET_NULL)
    ], indices = [Index("activityId"), Index("productionUnitId"), Index("dueDate"), Index("cropProductionCycleId")]
)
data class FarmTask(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String,
    val dueDate: Long,
    val activityId: Long? = null,
    val productionUnitId: Long? = null,
    val completed: Boolean = false,
    val repeatRule: String = "NONE",
    val notes: String = "",
    @ColumnInfo(defaultValue = "1") val reminderEnabled: Boolean = true,
    val cropProductionCycleId: Long? = null
)

@Entity(
    foreignKeys = [
        ForeignKey(FarmActivity::class, ["id"], ["activityId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(ProductionUnit::class, ["id"], ["productionUnitId"], onDelete = ForeignKey.SET_NULL)
    ], indices = [Index("activityId"), Index("productionUnitId"), Index("name")]
)
data class InventoryItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String,
    val quantity: Double,
    val unit: String,
    val reorderLevel: Double = 0.0,
    val activityId: Long? = null,
    val productionUnitId: Long? = null,
    val notes: String = "",
    @ColumnInfo(defaultValue = "0") val isArchived: Boolean = false
)

@Entity(
    foreignKeys = [ForeignKey(InventoryItem::class, ["id"], ["inventoryItemId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("inventoryItemId"), Index("date")]
)
data class InventoryMovement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val inventoryItemId: Long,
    val movementType: String,
    val quantity: Double,
    val date: Long = System.currentTimeMillis(),
    val reason: String = "",
    /** Optional: which activity the stock was used for. A plain label, no money and no link to records. */
    val activityId: Long? = null
)

@Entity data class FarmActivity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val type: ActivityType)

/** One batch (poultry, fish, livestock) or season (crops, garden). Profit is judged per batch. */
@Entity(foreignKeys = [ForeignKey(FarmActivity::class, ["id"], ["activityId"], onDelete = ForeignKey.CASCADE)], indices = [Index("activityId")])
data class Batch(@PrimaryKey(autoGenerate = true) val id: Long = 0, val activityId: Long, val name: String, val startDate: Long,
    @ColumnInfo(defaultValue = "0") val closed: Boolean = false)

/** Money is stored in whole pesewas (GH₵1 = 100) to avoid decimal rounding errors. templateId is a stable ID that drives stock logic. */
@Entity(foreignKeys = [ForeignKey(Batch::class, ["id"], ["batchId"], onDelete = ForeignKey.CASCADE)], indices = [Index("batchId")])
data class FarmRecord(@PrimaryKey(autoGenerate = true) val id: Long = 0, val batchId: Long, val kind: RecordKind, val templateId: String?,
    val label: String, val amountPesewas: Long, val quantity: Double, val unit: String, val note: String, val date: Long)


/** Enterprise-specific production observations. Metric names are stable user-facing labels, e.g. eggs collected, feed used, average weight, harvest yield, water pH. */
@Entity(
    foreignKeys = [
        ForeignKey(FarmActivity::class, ["id"], ["activityId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(Batch::class, ["id"], ["batchId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(ProductionUnit::class, ["id"], ["productionUnitId"], onDelete = ForeignKey.SET_NULL)
    ], indices = [Index("activityId"), Index("batchId"), Index("productionUnitId"), Index("recordedAt")]
)
data class ProductionLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val activityId: Long,
    val batchId: Long? = null,
    val productionUnitId: Long? = null,
    val metric: String,
    val quantity: Double,
    val unit: String,
    val recordedAt: Long = System.currentTimeMillis(),
    val notes: String = ""
)

@Entity(
    foreignKeys = [
        ForeignKey(FarmActivity::class, ["id"], ["activityId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ProductionUnit::class, ["id"], ["productionUnitId"], onDelete = ForeignKey.SET_NULL)
    ], indices = [Index("activityId"), Index("productionUnitId"), Index("tag")]
)
data class LivestockAnimal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val activityId: Long,
    val productionUnitId: Long? = null,
    val tag: String,
    val name: String = "",
    val species: String = "",
    val sex: String = "Unknown",
    val birthDate: Long? = null,
    val acquiredDate: Long = System.currentTimeMillis(),
    val status: String = "Active",
    val notes: String = "",
    @ColumnInfo(defaultValue = "0") val isArchived: Boolean = false
)

@Entity(
    foreignKeys = [ForeignKey(LivestockAnimal::class, ["id"], ["animalId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("animalId"), Index("date")]
)
data class AnimalEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val animalId: Long,
    val eventType: String,
    val date: Long = System.currentTimeMillis(),
    val quantity: Double = 0.0,
    val unit: String = "",
    val details: String = "",
    val notes: String = ""
)



/** A farm trading contact. Role is BUYER, SUPPLIER or BOTH. */
@Entity(indices = [Index("name"), Index("role")])
data class TradingParty(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val role: String,
    val phone: String = "",
    val location: String = "",
    val notes: String = ""
)

/**
 * Commercial ledger entry. Types: SALE, PURCHASE, INCOME, EXPENSE.
 * amountPesewas is the full transaction value; paidPesewas is the amount actually received/paid.
 * includeInProfitability marks only a batch-linked purchase/expense that is recognised as a consumed production cost.
 * Never infer audited profit from this ledger alone: unrecorded costs may exist.
 */
@Entity(
    foreignKeys = [
        ForeignKey(TradingParty::class, ["id"], ["partyId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(FarmActivity::class, ["id"], ["activityId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(Batch::class, ["id"], ["batchId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(ProductionUnit::class, ["id"], ["productionUnitId"], onDelete = ForeignKey.SET_NULL)
    ],
    indices = [Index("partyId"), Index("activityId"), Index("batchId"), Index("productionUnitId"), Index("date"), Index("entryType")]
)
data class FinanceEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryType: String,
    val category: String,
    val description: String,
    val amountPesewas: Long,
    val paidPesewas: Long,
    val quantity: Double = 0.0,
    val unit: String = "",
    val date: Long = System.currentTimeMillis(),
    val dueDate: Long? = null,
    val partyId: Long? = null,
    val activityId: Long? = null,
    val batchId: Long? = null,
    val productionUnitId: Long? = null,
    val paymentMethod: String = "Cash",
    val reference: String = "",
    val notes: String = "",
    @ColumnInfo(defaultValue = "0") val includeInProfitability: Boolean = false
)

/** Monthly budget by category. Month is stored as YYYY-MM to avoid timezone ambiguity. */
@Entity(indices = [Index("month"), Index("category")])
data class FarmBudget(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val month: String,
    val category: String,
    val budgetPesewas: Long,
    val notes: String = ""
)

/** Manually captured market observation; source, market and date are mandatory provenance fields. */
@Entity(indices = [Index("commodity"), Index("market"), Index("observedAt")])
data class MarketPrice(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val commodity: String,
    val pricePesewas: Long,
    val unit: String,
    val market: String,
    val source: String,
    val observedAt: Long = System.currentTimeMillis(),
    val notes: String = ""
)

/** A locally saved measured farm plot. Measurements are always stored in metric units. */
@Entity(
    foreignKeys = [ForeignKey(ProductionUnit::class, ["id"], ["productionUnitId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("productionUnitId"), Index("updatedAt")]
)
data class LandPlot(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val plotType: String = "Field",
    @ColumnInfo(defaultValue = "'UNKNOWN'") val soilTexture: String = "UNKNOWN",
    @ColumnInfo(defaultValue = "'UNKNOWN'") val drainage: String = "UNKNOWN",
    @ColumnInfo(defaultValue = "'UNKNOWN'") val waterAvailability: String = "UNKNOWN",
    @ColumnInfo(defaultValue = "'UNKNOWN'") val sunlight: String = "UNKNOWN",
    val shapeType: String,
    val measurementMethod: String = "MANUAL",
    val areaSquareMetres: Double,
    val perimeterMetres: Double,
    val lengthMetres: Double? = null,
    val widthMetres: Double? = null,
    val sideAMetres: Double? = null,
    val sideBMetres: Double? = null,
    val sideCMetres: Double? = null,
    val productionUnitId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/** Retains original geographic points for future map/GPS measurement methods. */
@Entity(
    foreignKeys = [ForeignKey(LandPlot::class, ["id"], ["plotId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("plotId"), Index(value = ["plotId", "sequenceNumber"], unique = true)]
)
data class LandBoundaryPoint(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val plotId: Long,
    val sequenceNumber: Int,
    val latitude: Double,
    val longitude: Double,
    val accuracyMetres: Double? = null,
    val recordedAt: Long = System.currentTimeMillis()
)


/** Single recoverable in-progress GPS measurement. Draft points are stored separately for map-ready reuse. */
@Entity
data class GpsMeasurementDraft(
    @PrimaryKey val id: Int = 1,
    val name: String = "",
    val plotType: String = "Field",
    val productionUnitId: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    foreignKeys = [ForeignKey(GpsMeasurementDraft::class, ["id"], ["draftId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("draftId"), Index(value = ["draftId", "sequenceNumber"], unique = true)]
)
data class GpsDraftBoundaryPoint(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val draftId: Int = 1,
    val sequenceNumber: Int,
    val latitude: Double,
    val longitude: Double,
    val accuracyMetres: Double?,
    val recordedAt: Long
)

/** A crop season on a measured plot. The plot is permanent; cycles preserve crop rotations and repeat seasons. */
@Entity(
    foreignKeys = [
        ForeignKey(LandPlot::class, ["id"], ["plotId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(ProductionUnit::class, ["id"], ["productionUnitId"], onDelete = ForeignKey.SET_NULL)
    ], indices = [Index("plotId"), Index("productionUnitId"), Index("status"), Index("plantedAt")]
)
data class CropProductionCycle(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val plotId: Long,
    val productionUnitId: Long? = null,
    val cropKey: String,
    val cropName: String,
    val varietyName: String = "",
    val plantedAt: Long,
    val plannedHarvestAt: Long? = null,
    val actualHarvestAt: Long? = null,
    val cultivatedAreaSqm: Double,
    val targetYield: Double? = null,
    val targetYieldUnit: String = "kg",
    val seedSource: String = "",
    val status: String = "ACTIVE",
    @ColumnInfo(defaultValue = "'UNSPECIFIED'") val productionPurpose: String = "UNSPECIFIED",
    val standCountPlants: Int? = null,
    val standCountSampleAreaSqm: Double? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/** One harvest event; repeated pickings are recorded separately for crops with multiple harvests. */
@Entity(
    foreignKeys = [ForeignKey(CropProductionCycle::class, ["id"], ["cropProductionCycleId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("cropProductionCycleId"), Index("harvestedAt")]
)
data class CropHarvestRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cropProductionCycleId: Long,
    val harvestedAt: Long,
    val quantity: Double,
    val unit: String = "kg",
    val lossQuantity: Double = 0.0,
    val qualityGrade: String = "",
    val storageNotes: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

/** Farmer-entered dated observation in a crop cycle. This is a field journal, not a diagnosis or task. */
@Entity(
    foreignKeys = [ForeignKey(CropProductionCycle::class, ["id"], ["cropProductionCycleId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("cropProductionCycleId"), Index("observedAt")]
)
data class CropGrowthObservation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cropProductionCycleId: Long,
    val observedAt: Long,
    val observation: String,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

/** Links a saved Grow Assistant health assessment to the crop cycle it concerns. Assessment content remains in growassistant.db. */
@Entity(
    tableName = "crop_health_assessment_links",
    foreignKeys = [ForeignKey(CropProductionCycle::class, ["id"], ["cropProductionCycleId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("cropProductionCycleId")]
)
data class CropHealthAssessmentLink(
    @PrimaryKey val assessmentId: String,
    val cropProductionCycleId: Long?,
    val linkedAt: Long = System.currentTimeMillis()
)

@Dao interface FarmDao {
    @Query("SELECT * FROM GpsMeasurementDraft WHERE id = 1 LIMIT 1") suspend fun gpsDraftOnce(): GpsMeasurementDraft?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveGpsDraft(draft: GpsMeasurementDraft)
    @Query("SELECT * FROM GpsDraftBoundaryPoint WHERE draftId = 1 ORDER BY sequenceNumber") suspend fun gpsDraftPoints(): List<GpsDraftBoundaryPoint>
    @Query("DELETE FROM GpsDraftBoundaryPoint WHERE draftId = 1") suspend fun clearGpsDraftPoints()
    @Insert suspend fun insertGpsDraftPoints(points: List<GpsDraftBoundaryPoint>)
    @Query("DELETE FROM GpsMeasurementDraft WHERE id = 1") suspend fun deleteGpsDraft()
    @Query("SELECT * FROM LandPlot ORDER BY updatedAt DESC, id DESC") fun landPlots(): Flow<List<LandPlot>>
    @Query("SELECT * FROM LandPlot WHERE id = :plotId LIMIT 1") suspend fun landPlotOnce(plotId: Long): LandPlot?
    @Query("SELECT * FROM LandPlot") suspend fun landPlotsOnce(): List<LandPlot>
    @Query("SELECT * FROM CropProductionCycle ORDER BY plantedAt DESC, id DESC") fun cropProductionCycles(): Flow<List<CropProductionCycle>>
    @Query("SELECT * FROM CropProductionCycle WHERE id = :cycleId LIMIT 1") suspend fun cropProductionCycleOnce(cycleId: Long): CropProductionCycle?
    @Query("SELECT * FROM CropProductionCycle") suspend fun cropProductionCyclesOnce(): List<CropProductionCycle>
    @Insert suspend fun insertCropProductionCycle(cycle: CropProductionCycle): Long
    @Update suspend fun updateCropProductionCycle(cycle: CropProductionCycle)
    @Delete suspend fun deleteCropProductionCycle(cycle: CropProductionCycle)
    @Query("SELECT * FROM CropHarvestRecord ORDER BY harvestedAt, id") fun cropHarvestRecordsAll(): Flow<List<CropHarvestRecord>>
    @Query("SELECT * FROM CropHarvestRecord WHERE cropProductionCycleId = :cycleId ORDER BY harvestedAt, id") fun cropHarvestRecords(cycleId: Long): Flow<List<CropHarvestRecord>>
    @Query("SELECT * FROM CropHarvestRecord WHERE cropProductionCycleId = :cycleId ORDER BY harvestedAt, id") suspend fun cropHarvestRecordsOnce(cycleId: Long): List<CropHarvestRecord>
    @Query("SELECT * FROM CropHarvestRecord") suspend fun cropHarvestRecordsAllOnce(): List<CropHarvestRecord>
    @Insert suspend fun insertCropHarvestRecord(record: CropHarvestRecord): Long
    @Update suspend fun updateCropHarvestRecord(record: CropHarvestRecord)
    @Delete suspend fun deleteCropHarvestRecord(record: CropHarvestRecord)
    @Query("SELECT * FROM CropGrowthObservation WHERE cropProductionCycleId = :cycleId ORDER BY observedAt DESC, id DESC") fun cropGrowthObservations(cycleId: Long): Flow<List<CropGrowthObservation>>
    @Query("SELECT * FROM CropGrowthObservation ORDER BY observedAt DESC, id DESC") fun cropGrowthObservationsAll(): Flow<List<CropGrowthObservation>>
    @Query("SELECT * FROM CropGrowthObservation") suspend fun cropGrowthObservationsOnce(): List<CropGrowthObservation>
    @Insert suspend fun insertCropGrowthObservation(observation: CropGrowthObservation): Long
    @Update suspend fun updateCropGrowthObservation(observation: CropGrowthObservation)
    @Delete suspend fun deleteCropGrowthObservation(observation: CropGrowthObservation)
    @Query("SELECT * FROM crop_health_assessment_links ORDER BY linkedAt DESC") fun cropHealthAssessmentLinks(): Flow<List<CropHealthAssessmentLink>>
    @Query("SELECT * FROM crop_health_assessment_links") suspend fun cropHealthAssessmentLinksOnce(): List<CropHealthAssessmentLink>
    @Query("SELECT * FROM crop_health_assessment_links WHERE assessmentId = :assessmentId LIMIT 1") suspend fun cropHealthAssessmentLinkOnce(assessmentId: String): CropHealthAssessmentLink?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveCropHealthAssessmentLink(link: CropHealthAssessmentLink)
    @Query("DELETE FROM crop_health_assessment_links WHERE assessmentId = :assessmentId") suspend fun deleteCropHealthAssessmentLink(assessmentId: String)
    @Insert suspend fun insertLandPlot(plot: LandPlot): Long
    @Update suspend fun updateLandPlot(plot: LandPlot)
    @Delete suspend fun deleteLandPlot(plot: LandPlot)
    @Query("SELECT * FROM LandBoundaryPoint WHERE plotId = :plotId ORDER BY sequenceNumber") suspend fun landBoundaryPoints(plotId: Long): List<LandBoundaryPoint>
    @Query("SELECT * FROM LandBoundaryPoint") suspend fun landBoundaryPointsOnce(): List<LandBoundaryPoint>
    @Insert suspend fun insertLandBoundaryPoints(points: List<LandBoundaryPoint>)
    @Query("DELETE FROM LandBoundaryPoint WHERE plotId = :plotId") suspend fun deleteLandBoundaryPoints(plotId: Long)

    @Query("SELECT * FROM LivestockAnimal WHERE isArchived = 0 ORDER BY tag COLLATE NOCASE") fun animals(): Flow<List<LivestockAnimal>>
    @Query("SELECT * FROM LivestockAnimal WHERE isArchived = 1 ORDER BY tag COLLATE NOCASE") fun archivedAnimals(): Flow<List<LivestockAnimal>>
    @Query("SELECT * FROM AnimalEvent ORDER BY date DESC") fun animalEvents(): Flow<List<AnimalEvent>>
    @Query("SELECT * FROM LivestockAnimal") suspend fun animalsOnce(): List<LivestockAnimal>
    @Query("SELECT * FROM LivestockAnimal WHERE id = :animalId LIMIT 1") suspend fun animalOnce(animalId: Long): LivestockAnimal?
    @Query("SELECT * FROM AnimalEvent") suspend fun animalEventsOnce(): List<AnimalEvent>
    @Insert suspend fun insertAnimal(animal: LivestockAnimal): Long
    @Update suspend fun updateAnimal(animal: LivestockAnimal)
    @Delete suspend fun deleteAnimal(animal: LivestockAnimal)
    @Insert suspend fun insertAnimalEvent(event: AnimalEvent)
    @Delete suspend fun deleteAnimalEvent(event: AnimalEvent)
    @Query("SELECT * FROM ProductionLog ORDER BY recordedAt DESC") fun productionLogs(): Flow<List<ProductionLog>>
    @Query("SELECT * FROM ProductionLog") suspend fun productionLogsOnce(): List<ProductionLog>
    @Insert suspend fun insertProductionLog(log: ProductionLog)
    @Update suspend fun updateProductionLog(log: ProductionLog)
    @Delete suspend fun deleteProductionLog(log: ProductionLog)
    @Query("SELECT * FROM FarmProfile WHERE id = 1") fun farmProfile(): Flow<FarmProfile?>
    @Query("SELECT * FROM FarmProfile WHERE id = 1") suspend fun farmProfileOnce(): FarmProfile?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveFarmProfile(profile: FarmProfile)
    @Query("SELECT * FROM ProductionUnit ORDER BY id") fun productionUnits(): Flow<List<ProductionUnit>>
    @Insert suspend fun insertProductionUnit(unit: ProductionUnit): Long
    @Update suspend fun updateProductionUnit(unit: ProductionUnit)
    @Delete suspend fun deleteProductionUnit(unit: ProductionUnit)
    @Query("SELECT * FROM FarmTask ORDER BY dueDate, id") fun tasks(): Flow<List<FarmTask>>
    @Insert suspend fun insertTask(task: FarmTask): Long
    @Update suspend fun updateTask(task: FarmTask)
    @Delete suspend fun deleteTask(task: FarmTask)
    @Query("SELECT * FROM InventoryItem WHERE isArchived = 0 ORDER BY name COLLATE NOCASE") fun inventory(): Flow<List<InventoryItem>>
    @Query("SELECT * FROM InventoryItem WHERE isArchived = 1 ORDER BY name COLLATE NOCASE") fun archivedInventory(): Flow<List<InventoryItem>>
    @Insert suspend fun insertInventoryItem(item: InventoryItem): Long
    @Update suspend fun updateInventoryItem(item: InventoryItem)
    @Query("SELECT * FROM InventoryMovement ORDER BY date DESC") fun inventoryMovements(): Flow<List<InventoryMovement>>
    @Query("SELECT * FROM InventoryMovement WHERE inventoryItemId = :itemId ORDER BY date DESC") fun inventoryMovements(itemId: Long): Flow<List<InventoryMovement>>
    @Insert suspend fun insertInventoryMovement(movement: InventoryMovement)
    @Query("SELECT * FROM FarmTask") suspend fun tasksOnce(): List<FarmTask>
    @Query("SELECT * FROM FarmTask WHERE id = :taskId LIMIT 1") suspend fun taskOnce(taskId: Long): FarmTask?
    @Query("SELECT * FROM InventoryItem") suspend fun inventoryOnce(): List<InventoryItem>
    @Query("SELECT * FROM InventoryItem WHERE id = :itemId LIMIT 1") suspend fun inventoryItemOnce(itemId: Long): InventoryItem?
    @Query("SELECT * FROM ProductionUnit") suspend fun unitsOnce(): List<ProductionUnit>
    @Query("SELECT * FROM InventoryMovement") suspend fun inventoryMovementsOnce(): List<InventoryMovement>
    @Query("SELECT * FROM FarmProfile WHERE id = 1") suspend fun profileOnceForBackup(): FarmProfile?
    @Query("SELECT * FROM FarmActivity ORDER BY id") fun activities(): Flow<List<FarmActivity>>
    @Query("SELECT * FROM Batch ORDER BY id") fun batches(): Flow<List<Batch>>
    @Query("SELECT * FROM FarmRecord ORDER BY date DESC") fun records(): Flow<List<FarmRecord>>
    @Query("SELECT * FROM FarmActivity") suspend fun activitiesOnce(): List<FarmActivity>
    @Query("SELECT * FROM Batch") suspend fun batchesOnce(): List<Batch>
    @Query("SELECT * FROM FarmRecord") suspend fun recordsOnce(): List<FarmRecord>
    @Insert suspend fun insertActivity(a: FarmActivity): Long
    @Update suspend fun updateActivity(a: FarmActivity)
    @Insert suspend fun insertBatch(b: Batch): Long
    @Insert suspend fun insertRecord(r: FarmRecord): Long
    @Update suspend fun updateBatch(b: Batch)
    @Update suspend fun updateRecord(r: FarmRecord)
    @Delete suspend fun deleteRecord(r: FarmRecord)
    @Query("DELETE FROM FarmActivity WHERE id = :id") suspend fun deleteActivity(id: Long)

    @Query("SELECT * FROM TradingParty ORDER BY name COLLATE NOCASE") fun parties(): Flow<List<TradingParty>>
    @Query("SELECT * FROM TradingParty") suspend fun partiesOnce(): List<TradingParty>
    @Insert suspend fun insertParty(party: TradingParty): Long
    @Update suspend fun updateParty(party: TradingParty)
    @Delete suspend fun deleteParty(party: TradingParty)
    @Query("SELECT * FROM FinanceEntry ORDER BY date DESC, id DESC") fun financeEntries(): Flow<List<FinanceEntry>>
    @Query("SELECT * FROM FinanceEntry") suspend fun financeEntriesOnce(): List<FinanceEntry>
    @Insert suspend fun insertFinanceEntry(entry: FinanceEntry): Long
    @Update suspend fun updateFinanceEntry(entry: FinanceEntry)
    @Delete suspend fun deleteFinanceEntry(entry: FinanceEntry)
    @Query("SELECT * FROM FarmBudget ORDER BY month DESC, category") fun budgets(): Flow<List<FarmBudget>>
    @Query("SELECT * FROM FarmBudget") suspend fun budgetsOnce(): List<FarmBudget>
    @Query("SELECT * FROM FarmBudget WHERE month = :month AND category = :category LIMIT 1") suspend fun budgetFor(month: String, category: String): FarmBudget?
    @Insert suspend fun insertBudget(budget: FarmBudget): Long
    @Update suspend fun updateBudget(budget: FarmBudget)
    @Delete suspend fun deleteBudget(budget: FarmBudget)
    @Query("SELECT * FROM MarketPrice ORDER BY observedAt DESC") fun marketPrices(): Flow<List<MarketPrice>>
    @Query("SELECT * FROM MarketPrice") suspend fun marketPricesOnce(): List<MarketPrice>
    @Insert suspend fun insertMarketPrice(price: MarketPrice): Long
    @Delete suspend fun deleteMarketPrice(price: MarketPrice)
}

// Schema is exported to app/schemas. When changing entities: bump version AND write a Migration. Never use destructive migration.
@Database(entities = [FarmProfile::class, FarmActivity::class, ProductionUnit::class, Batch::class, FarmRecord::class, FarmTask::class, InventoryItem::class, InventoryMovement::class, ProductionLog::class, LivestockAnimal::class, AnimalEvent::class, TradingParty::class, FinanceEntry::class, FarmBudget::class, MarketPrice::class, LandPlot::class, LandBoundaryPoint::class, GpsMeasurementDraft::class, GpsDraftBoundaryPoint::class, CropProductionCycle::class, CropHealthAssessmentLink::class, CropHarvestRecord::class, CropGrowthObservation::class], version = 23, exportSchema = true)
abstract class FarmDb : RoomDatabase() {
    abstract fun dao(): FarmDao
    companion object {
        @Volatile private var inst: FarmDb? = null
        fun get(ctx: Context): FarmDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(ctx.applicationContext, FarmDb::class.java, "farmdecor.db").addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23).build().also { inst = it } }
    }
}

/** v1 -> v2: batches can be closed. Existing batches stay open. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) { db.execSQL("ALTER TABLE Batch ADD COLUMN closed INTEGER NOT NULL DEFAULT 0") }
}


/** v2 -> v3 adds the farm profile, production locations, tasks and inventory. Existing records remain untouched. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS FarmProfile (id INTEGER NOT NULL, farmName TEXT NOT NULL, ownerName TEXT NOT NULL, location TEXT NOT NULL, description TEXT NOT NULL, currencyCode TEXT NOT NULL, PRIMARY KEY(id))")
        db.execSQL("CREATE TABLE IF NOT EXISTS ProductionUnit (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, activityId INTEGER NOT NULL, name TEXT NOT NULL, unitType TEXT NOT NULL, size REAL NOT NULL, sizeUnit TEXT NOT NULL, locationNote TEXT NOT NULL, notes TEXT NOT NULL, FOREIGN KEY(activityId) REFERENCES FarmActivity(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_ProductionUnit_activityId ON ProductionUnit(activityId)")
        db.execSQL("CREATE TABLE IF NOT EXISTS FarmTask (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, category TEXT NOT NULL, dueDate INTEGER NOT NULL, activityId INTEGER, productionUnitId INTEGER, completed INTEGER NOT NULL, repeatRule TEXT NOT NULL, notes TEXT NOT NULL, FOREIGN KEY(activityId) REFERENCES FarmActivity(id) ON UPDATE NO ACTION ON DELETE SET NULL, FOREIGN KEY(productionUnitId) REFERENCES ProductionUnit(id) ON UPDATE NO ACTION ON DELETE SET NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_FarmTask_activityId ON FarmTask(activityId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_FarmTask_productionUnitId ON FarmTask(productionUnitId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_FarmTask_dueDate ON FarmTask(dueDate)")
        db.execSQL("CREATE TABLE IF NOT EXISTS InventoryItem (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, category TEXT NOT NULL, quantity REAL NOT NULL, unit TEXT NOT NULL, reorderLevel REAL NOT NULL, activityId INTEGER, productionUnitId INTEGER, notes TEXT NOT NULL, FOREIGN KEY(activityId) REFERENCES FarmActivity(id) ON UPDATE NO ACTION ON DELETE SET NULL, FOREIGN KEY(productionUnitId) REFERENCES ProductionUnit(id) ON UPDATE NO ACTION ON DELETE SET NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_InventoryItem_activityId ON InventoryItem(activityId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_InventoryItem_productionUnitId ON InventoryItem(productionUnitId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_InventoryItem_name ON InventoryItem(name)")
    }
}

/** v3 -> v4 adds an auditable inventory movement ledger. Existing quantities are preserved. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS InventoryMovement (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, inventoryItemId INTEGER NOT NULL, movementType TEXT NOT NULL, quantity REAL NOT NULL, date INTEGER NOT NULL, reason TEXT NOT NULL, FOREIGN KEY(inventoryItemId) REFERENCES InventoryItem(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_InventoryMovement_inventoryItemId ON InventoryMovement(inventoryItemId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_InventoryMovement_date ON InventoryMovement(date)")
    }
}


/** v4 -> v5 adds enterprise-specific production observations; existing farm records are untouched. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS ProductionLog (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, activityId INTEGER NOT NULL, batchId INTEGER, productionUnitId INTEGER, metric TEXT NOT NULL, quantity REAL NOT NULL, unit TEXT NOT NULL, recordedAt INTEGER NOT NULL, notes TEXT NOT NULL, FOREIGN KEY(activityId) REFERENCES FarmActivity(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(batchId) REFERENCES Batch(id) ON UPDATE NO ACTION ON DELETE SET NULL, FOREIGN KEY(productionUnitId) REFERENCES ProductionUnit(id) ON UPDATE NO ACTION ON DELETE SET NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_ProductionLog_activityId ON ProductionLog(activityId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_ProductionLog_batchId ON ProductionLog(batchId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_ProductionLog_productionUnitId ON ProductionLog(productionUnitId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_ProductionLog_recordedAt ON ProductionLog(recordedAt)")
    }
}


/** v5 -> v6 adds individual livestock profiles and their dated event history. Existing production logs remain untouched. */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS LivestockAnimal (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, activityId INTEGER NOT NULL, productionUnitId INTEGER, tag TEXT NOT NULL, name TEXT NOT NULL, species TEXT NOT NULL, sex TEXT NOT NULL, birthDate INTEGER, acquiredDate INTEGER NOT NULL, status TEXT NOT NULL, notes TEXT NOT NULL, FOREIGN KEY(activityId) REFERENCES FarmActivity(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(productionUnitId) REFERENCES ProductionUnit(id) ON UPDATE NO ACTION ON DELETE SET NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_LivestockAnimal_activityId ON LivestockAnimal(activityId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_LivestockAnimal_productionUnitId ON LivestockAnimal(productionUnitId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_LivestockAnimal_tag ON LivestockAnimal(tag)")
        db.execSQL("CREATE TABLE IF NOT EXISTS AnimalEvent (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, animalId INTEGER NOT NULL, eventType TEXT NOT NULL, date INTEGER NOT NULL, quantity REAL NOT NULL, unit TEXT NOT NULL, details TEXT NOT NULL, notes TEXT NOT NULL, FOREIGN KEY(animalId) REFERENCES LivestockAnimal(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_AnimalEvent_animalId ON AnimalEvent(animalId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_AnimalEvent_date ON AnimalEvent(date)")
    }
}


/** v6 -> v7 adds a free-text crop variety, fish species or livestock/poultry breed descriptor to each production unit. */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE ProductionUnit ADD COLUMN varietySpeciesBreed TEXT NOT NULL DEFAULT ''")
    }
}


/** v7 -> v8 adds the Stage 3 commercial ledger, trading contacts, budgets and sourced market observations. */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS TradingParty (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, role TEXT NOT NULL, phone TEXT NOT NULL, location TEXT NOT NULL, notes TEXT NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_TradingParty_name ON TradingParty(name)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_TradingParty_role ON TradingParty(role)")
        db.execSQL("CREATE TABLE IF NOT EXISTS FinanceEntry (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, entryType TEXT NOT NULL, category TEXT NOT NULL, description TEXT NOT NULL, amountPesewas INTEGER NOT NULL, paidPesewas INTEGER NOT NULL, quantity REAL NOT NULL, unit TEXT NOT NULL, date INTEGER NOT NULL, dueDate INTEGER, partyId INTEGER, activityId INTEGER, batchId INTEGER, productionUnitId INTEGER, paymentMethod TEXT NOT NULL, reference TEXT NOT NULL, notes TEXT NOT NULL, FOREIGN KEY(partyId) REFERENCES TradingParty(id) ON UPDATE NO ACTION ON DELETE SET NULL, FOREIGN KEY(activityId) REFERENCES FarmActivity(id) ON UPDATE NO ACTION ON DELETE SET NULL, FOREIGN KEY(batchId) REFERENCES Batch(id) ON UPDATE NO ACTION ON DELETE SET NULL, FOREIGN KEY(productionUnitId) REFERENCES ProductionUnit(id) ON UPDATE NO ACTION ON DELETE SET NULL)")
        listOf("partyId", "activityId", "batchId", "productionUnitId", "date", "entryType").forEach { db.execSQL("CREATE INDEX IF NOT EXISTS index_FinanceEntry_$it ON FinanceEntry($it)") }
        db.execSQL("CREATE TABLE IF NOT EXISTS FarmBudget (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, month TEXT NOT NULL, category TEXT NOT NULL, budgetPesewas INTEGER NOT NULL, notes TEXT NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_FarmBudget_month ON FarmBudget(month)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_FarmBudget_category ON FarmBudget(category)")
        db.execSQL("CREATE TABLE IF NOT EXISTS MarketPrice (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, commodity TEXT NOT NULL, pricePesewas INTEGER NOT NULL, unit TEXT NOT NULL, market TEXT NOT NULL, source TEXT NOT NULL, observedAt INTEGER NOT NULL, notes TEXT NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_MarketPrice_commodity ON MarketPrice(commodity)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_MarketPrice_market ON MarketPrice(market)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_MarketPrice_observedAt ON MarketPrice(observedAt)")
    }
}


/** v8 -> v9 marks which purchase/expense entries are recognised as production costs. */
val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE FinanceEntry ADD COLUMN includeInProfitability INTEGER NOT NULL DEFAULT 0")
    }
}


/** v9 -> v10 allows inventory to be archived without deleting its stock movement history. */
val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE InventoryItem ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")
    }
}


/** v10 -> v11: tasks get an on/off reminder switch. Planting used to be an Event, which the spending total ignores, so existing planting records become Expenses and their cost now counts. */
val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE FarmTask ADD COLUMN reminderEnabled INTEGER NOT NULL DEFAULT 1")
        db.execSQL("UPDATE FarmRecord SET kind = 'EXPENSE' WHERE templateId IN ('crop_plant', 'garden_plant') AND kind = 'EVENT'")
    }
}


/** v11 -> v12: stock movements can say which activity the stock was used for. */
val MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) { db.execSQL("ALTER TABLE InventoryMovement ADD COLUMN activityId INTEGER") }
}


/** v12 -> v13 archives individual livestock records without deleting their dated event history. */
val MIGRATION_12_13 = object : Migration(12, 13) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE LivestockAnimal ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")
    }
}


/** v13 -> v14 adds local land plots and retained boundary points; all existing farm data is preserved. */
val MIGRATION_13_14 = object : Migration(13, 14) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS LandPlot (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, description TEXT NOT NULL, plotType TEXT NOT NULL, shapeType TEXT NOT NULL, measurementMethod TEXT NOT NULL, areaSquareMetres REAL NOT NULL, perimeterMetres REAL NOT NULL, lengthMetres REAL, widthMetres REAL, sideAMetres REAL, sideBMetres REAL, sideCMetres REAL, productionUnitId INTEGER, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, FOREIGN KEY(productionUnitId) REFERENCES ProductionUnit(id) ON UPDATE NO ACTION ON DELETE SET NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_LandPlot_productionUnitId ON LandPlot(productionUnitId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_LandPlot_updatedAt ON LandPlot(updatedAt)")
        db.execSQL("CREATE TABLE IF NOT EXISTS LandBoundaryPoint (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, plotId INTEGER NOT NULL, sequenceNumber INTEGER NOT NULL, latitude REAL NOT NULL, longitude REAL NOT NULL, accuracyMetres REAL, recordedAt INTEGER NOT NULL, FOREIGN KEY(plotId) REFERENCES LandPlot(id) ON UPDATE NO ACTION ON DELETE RESTRICT)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_LandBoundaryPoint_plotId ON LandBoundaryPoint(plotId)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_LandBoundaryPoint_plotId_sequenceNumber ON LandBoundaryPoint(plotId, sequenceNumber)")
    }
}

/** v14 -> v15: persist an unfinished GPS boundary independently from saved plots. */
val MIGRATION_14_15 = object : Migration(14, 15) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS GpsMeasurementDraft (id INTEGER NOT NULL, name TEXT NOT NULL, plotType TEXT NOT NULL, productionUnitId INTEGER, updatedAt INTEGER NOT NULL, PRIMARY KEY(id))")
        db.execSQL("CREATE TABLE IF NOT EXISTS GpsDraftBoundaryPoint (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, draftId INTEGER NOT NULL, sequenceNumber INTEGER NOT NULL, latitude REAL NOT NULL, longitude REAL NOT NULL, accuracyMetres REAL, recordedAt INTEGER NOT NULL, FOREIGN KEY(draftId) REFERENCES GpsMeasurementDraft(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_GpsDraftBoundaryPoint_draftId ON GpsDraftBoundaryPoint(draftId)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_GpsDraftBoundaryPoint_draftId_sequenceNumber ON GpsDraftBoundaryPoint(draftId, sequenceNumber)")
    }
}

/** v15 -> v16 adds crop production cycles without changing existing plots or farm records. */
val MIGRATION_15_16 = object : Migration(15, 16) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS CropProductionCycle (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, plotId INTEGER NOT NULL, productionUnitId INTEGER, cropKey TEXT NOT NULL, cropName TEXT NOT NULL, varietyName TEXT NOT NULL, plantedAt INTEGER NOT NULL, plannedHarvestAt INTEGER, actualHarvestAt INTEGER, cultivatedAreaSqm REAL NOT NULL, targetYield REAL, targetYieldUnit TEXT NOT NULL, seedSource TEXT NOT NULL, status TEXT NOT NULL, notes TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, FOREIGN KEY(plotId) REFERENCES LandPlot(id) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(productionUnitId) REFERENCES ProductionUnit(id) ON UPDATE NO ACTION ON DELETE SET NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_CropProductionCycle_plotId ON CropProductionCycle(plotId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_CropProductionCycle_productionUnitId ON CropProductionCycle(productionUnitId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_CropProductionCycle_status ON CropProductionCycle(status)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_CropProductionCycle_plantedAt ON CropProductionCycle(plantedAt)")
    }
}


/** v16 -> v17 links existing farm tasks to an optional crop cycle; old tasks and reminders are preserved. */
val MIGRATION_16_17 = object : Migration(16, 17) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS FarmTask_new (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, category TEXT NOT NULL, dueDate INTEGER NOT NULL, activityId INTEGER, productionUnitId INTEGER, completed INTEGER NOT NULL, repeatRule TEXT NOT NULL, notes TEXT NOT NULL, reminderEnabled INTEGER NOT NULL DEFAULT 1, cropProductionCycleId INTEGER, FOREIGN KEY(activityId) REFERENCES FarmActivity(id) ON UPDATE NO ACTION ON DELETE SET NULL, FOREIGN KEY(productionUnitId) REFERENCES ProductionUnit(id) ON UPDATE NO ACTION ON DELETE SET NULL, FOREIGN KEY(cropProductionCycleId) REFERENCES CropProductionCycle(id) ON UPDATE NO ACTION ON DELETE SET NULL)")
        db.execSQL("INSERT INTO FarmTask_new (id, title, category, dueDate, activityId, productionUnitId, completed, repeatRule, notes, reminderEnabled, cropProductionCycleId) SELECT id, title, category, dueDate, activityId, productionUnitId, completed, repeatRule, notes, reminderEnabled, NULL FROM FarmTask")
        db.execSQL("DROP TABLE FarmTask")
        db.execSQL("ALTER TABLE FarmTask_new RENAME TO FarmTask")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_FarmTask_activityId ON FarmTask(activityId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_FarmTask_productionUnitId ON FarmTask(productionUnitId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_FarmTask_dueDate ON FarmTask(dueDate)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_FarmTask_cropProductionCycleId ON FarmTask(cropProductionCycleId)")
    }
}


/** v17 -> v18 adds optional links from saved Grow Assistant health checks to crop cycles. */
val MIGRATION_17_18 = object : Migration(17, 18) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS crop_health_assessment_links (assessmentId TEXT NOT NULL, cropProductionCycleId INTEGER, linkedAt INTEGER NOT NULL, PRIMARY KEY(assessmentId), FOREIGN KEY(cropProductionCycleId) REFERENCES CropProductionCycle(id) ON UPDATE NO ACTION ON DELETE SET NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_crop_health_assessment_links_cropProductionCycleId ON crop_health_assessment_links(cropProductionCycleId)")
    }
}

/** v19 -> v20 stores farm type and crop-cycle production purpose without reclassifying existing records. */
val MIGRATION_19_20 = object : Migration(19, 20) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE FarmProfile ADD COLUMN farmType TEXT NOT NULL DEFAULT 'UNSPECIFIED'")
        db.execSQL("ALTER TABLE CropProductionCycle ADD COLUMN productionPurpose TEXT NOT NULL DEFAULT 'UNSPECIFIED'")
    }
}

/** v18 -> v19 adds an append-only harvest-event ledger for crop production cycles. */
val MIGRATION_18_19 = object : Migration(18, 19) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS CropHarvestRecord (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, cropProductionCycleId INTEGER NOT NULL, harvestedAt INTEGER NOT NULL, quantity REAL NOT NULL, unit TEXT NOT NULL, lossQuantity REAL NOT NULL, qualityGrade TEXT NOT NULL, storageNotes TEXT NOT NULL, notes TEXT NOT NULL, createdAt INTEGER NOT NULL, FOREIGN KEY(cropProductionCycleId) REFERENCES CropProductionCycle(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_CropHarvestRecord_cropProductionCycleId ON CropHarvestRecord(cropProductionCycleId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_CropHarvestRecord_harvestedAt ON CropHarvestRecord(harvestedAt)")
    }
}


/** v20 -> v21 stores optional field stand-count observations for crop cycles. */
val MIGRATION_20_21 = object : Migration(20, 21) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE CropProductionCycle ADD COLUMN standCountPlants INTEGER")
        db.execSQL("ALTER TABLE CropProductionCycle ADD COLUMN standCountSampleAreaSqm REAL")
    }
}


/** v21 -> v22 stores optional farmer-observed plot conditions for later crop suitability guidance. */
val MIGRATION_21_22 = object : Migration(21, 22) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE LandPlot ADD COLUMN soilTexture TEXT NOT NULL DEFAULT 'UNKNOWN'")
        db.execSQL("ALTER TABLE LandPlot ADD COLUMN drainage TEXT NOT NULL DEFAULT 'UNKNOWN'")
        db.execSQL("ALTER TABLE LandPlot ADD COLUMN waterAvailability TEXT NOT NULL DEFAULT 'UNKNOWN'")
        db.execSQL("ALTER TABLE LandPlot ADD COLUMN sunlight TEXT NOT NULL DEFAULT 'UNKNOWN'")
    }
}


/** v22 -> v23 adds a farmer-entered crop growth journal without changing existing crop records. */
val MIGRATION_22_23 = object : Migration(22, 23) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS CropGrowthObservation (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, cropProductionCycleId INTEGER NOT NULL, observedAt INTEGER NOT NULL, observation TEXT NOT NULL, notes TEXT NOT NULL, createdAt INTEGER NOT NULL, FOREIGN KEY(cropProductionCycleId) REFERENCES CropProductionCycle(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_CropGrowthObservation_cropProductionCycleId ON CropGrowthObservation(cropProductionCycleId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_CropGrowthObservation_observedAt ON CropGrowthObservation(observedAt)")
    }
}
