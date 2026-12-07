package com.farmdecor.app

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class InventoryIntegrityTest {
    private lateinit var db: FarmDb
    private lateinit var repository: FarmRepository

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            FarmDb::class.java
        ).allowMainThreadQueries().build()
        repository = FarmRepository(db)
    }

    @After fun tearDown() {
        db.close()
    }

    private suspend fun newItem(quantity: Double = 10.0): InventoryItem {
        val id = repository.addInventory(
            InventoryItem(name = "Feed", category = "Feed", quantity = quantity, unit = "kg")
        )
        return requireNotNull(db.dao().inventoryItemOnce(id))
    }

    @Test fun deathAndSaleEventsUpdateAnimalStatusInSameTransaction() = runBlocking {
        val activityId = db.dao().insertActivity(FarmActivity(name = "Goats", type = ActivityType.LIVESTOCK))
        val animalId = db.dao().insertAnimal(LivestockAnimal(activityId = activityId, tag = "G-002", species = "Goat"))
        repository.addAnimalEvent(AnimalEvent(animalId = animalId, eventType = "Death", details = "Illness"))
        assertEquals("Deceased", requireNotNull(db.dao().animalOnce(animalId)).status)
        val saleId = db.dao().insertAnimal(LivestockAnimal(activityId = activityId, tag = "G-003", species = "Goat"))
        repository.addAnimalEvent(AnimalEvent(animalId = saleId, eventType = "Sale", details = "Market"))
        assertEquals("Sold", requireNotNull(db.dao().animalOnce(saleId)).status)
        assertEquals(2, db.dao().animalEventsOnce().size)
    }

    @Test fun livestockArchivePreservesAnimalAndEventHistoryAndCanBeRestored() = runBlocking {
        val activityId = db.dao().insertActivity(FarmActivity(name = "Goats", type = ActivityType.LIVESTOCK))
        val animalId = db.dao().insertAnimal(LivestockAnimal(activityId = activityId, tag = "G-001", species = "Goat"))
        db.dao().insertAnimalEvent(AnimalEvent(animalId = animalId, eventType = "Vaccination", details = "PPR"))
        val animal = requireNotNull(db.dao().animalOnce(animalId))

        repository.archiveAnimal(animal)
        assertTrue(db.dao().animals().first().isEmpty())
        assertEquals(1, db.dao().archivedAnimals().first().size)
        assertEquals(1, db.dao().animalEventsOnce().size)

        repository.restoreAnimal(animal)
        assertEquals(1, db.dao().animals().first().size)
        assertTrue(db.dao().archivedAnimals().first().isEmpty())
        assertEquals("Vaccination", db.dao().animalEventsOnce().single().eventType)
    }

    @Test fun taskEditCannotCreateDuplicateAndKeepsOriginalRows() = runBlocking {
        val firstId = db.dao().insertTask(FarmTask(title = "Water", category = "General", dueDate = 1000))
        val secondId = db.dao().insertTask(FarmTask(title = "Feed", category = "General", dueDate = 2000))
        val second = requireNotNull(db.dao().tasksOnce().first { it.id == secondId })
        val result = runCatching { repository.updateTask(second.copy(title = "Water", dueDate = 1000)) }
        assertTrue(result.isFailure)
        assertEquals(2, db.dao().tasksOnce().size)
        assertEquals("Water", db.dao().tasksOnce().first { it.id == firstId }.title)
        assertEquals("Feed", db.dao().tasksOnce().first { it.id == secondId }.title)
    }

    @Test fun archivedLivestockAndItsHistorySurviveBackupRestore() = runBlocking {
        val backup = createFullBackup(
            profile = null,
            activities = listOf(FarmActivity(id = 5, name = "Goats", type = ActivityType.LIVESTOCK)),
            batches = emptyList(), records = emptyList(), units = emptyList(), tasks = emptyList(),
            inventory = emptyList(), movements = emptyList(),
            animals = listOf(LivestockAnimal(id = 9, activityId = 5, tag = "G-009", species = "Goat", isArchived = true)),
            animalEvents = listOf(AnimalEvent(animalId = 9, eventType = "Vaccination", details = "PPR"))
        )
        repository.importFullBackup(backup)
        assertTrue(db.dao().animals().first().isEmpty())
        assertEquals(1, db.dao().archivedAnimals().first().size)
        assertEquals("Vaccination", db.dao().animalEventsOnce().single().eventType)
    }

    @Test fun openingBalanceIsRecordedInMovementLedger() = runBlocking {
        val item = newItem(12.5)
        val movements = db.dao().inventoryMovementsOnce()
        assertEquals(1, movements.size)
        assertEquals(item.id, movements.single().inventoryItemId)
        assertEquals("OPENING", movements.single().movementType)
        assertEquals(12.5, movements.single().quantity, 0.000001)
    }

    @Test fun quantityEditRecordsTheDifferenceAsAStockMovement() = runBlocking {
        val item = newItem(10.0)
        repository.updateInventory(item.copy(quantity = 7.0))

        val saved = requireNotNull(db.dao().inventoryItemOnce(item.id))
        val movements = db.dao().inventoryMovementsOnce()
        assertEquals(7.0, saved.quantity, 0.000001)
        assertEquals(2, movements.size)
        val correction = movements.first { it.movementType == "STOCK_OUT" }
        assertEquals(3.0, correction.quantity, 0.000001)
        assertEquals("Manual quantity correction", correction.reason)
    }

    @Test fun adjustmentUsesCurrentDatabaseBalanceNotStaleScreenValue() = runBlocking {
        val staleItem = newItem(10.0)
        repository.adjustInventory(staleItem, 5.0, "Received delivery")
        repository.adjustInventory(staleItem, 2.0, "Found extra stock")

        val saved = requireNotNull(db.dao().inventoryItemOnce(staleItem.id))
        assertEquals(17.0, saved.quantity, 0.000001)
        val movements = db.dao().inventoryMovementsOnce()
        assertEquals(3, movements.size)
        assertEquals(5.0, movements.first { it.reason == "Received delivery" }.quantity, 0.000001)
        assertEquals(2.0, movements.first { it.reason == "Found extra stock" }.quantity, 0.000001)
    }

    @Test fun invalidStockOutDoesNotChangeBalanceOrLedger() = runBlocking {
        val item = newItem(10.0)
        val result = runCatching { repository.adjustInventory(item, -11.0, "Invalid issue") }

        assertTrue(result.isFailure)
        assertEquals(10.0, requireNotNull(db.dao().inventoryItemOnce(item.id)).quantity, 0.000001)
        assertEquals(1, db.dao().inventoryMovementsOnce().size)
    }

    @Test fun zeroQuantityDifferenceDoesNotCreateSpuriousMovement() = runBlocking {
        val item = newItem(10.0)
        repository.updateInventory(item.copy(name = "Feed - updated"))
        val movements = db.dao().inventoryMovementsOnce()
        assertEquals(1, movements.size)
        assertEquals("Feed - updated", requireNotNull(db.dao().inventoryItemOnce(item.id)).name)
    }

    @Test fun archiveAndRestorePreserveBalanceAndMovementHistory() = runBlocking {
        val item = newItem(8.0)
        repository.adjustInventory(item, 3.0, "Delivery")
        repository.archiveInventory(item)
        assertTrue(requireNotNull(db.dao().inventoryItemOnce(item.id)).isArchived)
        assertTrue(db.dao().inventory().first().isEmpty())
        assertEquals(2, db.dao().inventoryMovementsOnce().size)

        repository.restoreInventory(item)
        assertFalse(requireNotNull(db.dao().inventoryItemOnce(item.id)).isArchived)
        assertEquals(1, db.dao().inventory().first().size)
        assertEquals(2, db.dao().inventoryMovementsOnce().size)
    }

    @Test fun backupRestoreRetainsArchivedInventoryStateAndHistory() = runBlocking {
        val archived = InventoryItem(name = "Old feed", category = "Feed", quantity = 4.0, unit = "bags", isArchived = true)
        val backup = createFullBackup(
            profile = null, activities = emptyList(), batches = emptyList(), records = emptyList(),
            units = emptyList(), tasks = emptyList(), inventory = listOf(archived),
            movements = listOf(InventoryMovement(inventoryItemId = 0, movementType = "OPENING",
                quantity = 4.0, reason = "Opening balance"))
        )

        repository.importFullBackup(backup)

        val restored = db.dao().inventoryOnce().single()
        assertTrue(restored.isArchived)
        assertEquals(4.0, restored.quantity, 0.000001)
        assertEquals(1, db.dao().inventoryMovementsOnce().size)
    }

    @Test fun backupMergeDoesNotAttachOldMovementsToExistingLiveStock() = runBlocking {
        val localItem = newItem(15.0)
        val backupItem = InventoryItem(id = 44, name = localItem.name, category = localItem.category,
            quantity = 10.0, unit = localItem.unit)
        val backup = createFullBackup(
            profile = null,
            activities = emptyList(),
            batches = emptyList(),
            records = emptyList(),
            units = emptyList(),
            tasks = emptyList(),
            inventory = listOf(backupItem),
            movements = listOf(InventoryMovement(inventoryItemId = 44, movementType = "OPENING",
                quantity = 10.0, reason = "Opening balance"))
        )

        repository.importFullBackup(backup)

        assertEquals(15.0, requireNotNull(db.dao().inventoryItemOnce(localItem.id)).quantity, 0.000001)
        val movements = db.dao().inventoryMovementsOnce()
        assertEquals(1, movements.size)
        assertEquals(15.0, movements.single().quantity, 0.000001)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigrationEightToNineTest {
    @Test fun existingFinanceRowsReceiveFalseProfitabilityDefault() {
        val context = RuntimeEnvironment.getApplication() as Context
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(8) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE FinanceEntry (id INTEGER NOT NULL PRIMARY KEY, entryType TEXT NOT NULL)")
                    db.execSQL("INSERT INTO FinanceEntry (id, entryType) VALUES (1, 'EXPENSE')")
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        try {
            val database = helper.writableDatabase
            MIGRATION_8_9.migrate(database)
            database.query("SELECT includeInProfitability FROM FinanceEntry WHERE id = 1").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
                assertFalse(cursor.isNull(0))
            }
            database.query("PRAGMA table_info(FinanceEntry)").use { cursor ->
                var found = false
                while (cursor.moveToNext()) if (cursor.getString(cursor.getColumnIndexOrThrow("name")) == "includeInProfitability") found = true
                assertTrue(found)
            }
        } finally {
            helper.close()
        }
    }
}


@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigrationNineToTenTest {
    @Test fun existingInventoryDefaultsToActiveAndMovementHistorySurvives() {
        val context = RuntimeEnvironment.getApplication() as Context
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(9) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE InventoryItem (id INTEGER NOT NULL PRIMARY KEY, name TEXT NOT NULL, category TEXT NOT NULL, quantity REAL NOT NULL, unit TEXT NOT NULL, reorderLevel REAL NOT NULL, activityId INTEGER, productionUnitId INTEGER, notes TEXT NOT NULL)")
                    db.execSQL("CREATE TABLE InventoryMovement (id INTEGER NOT NULL PRIMARY KEY, inventoryItemId INTEGER NOT NULL, movementType TEXT NOT NULL, quantity REAL NOT NULL, date INTEGER NOT NULL, reason TEXT NOT NULL)")
                    db.execSQL("INSERT INTO InventoryItem (id, name, category, quantity, unit, reorderLevel, notes) VALUES (1, 'Feed', 'Feed', 6.0, 'bags', 0.0, '')")
                    db.execSQL("INSERT INTO InventoryMovement (id, inventoryItemId, movementType, quantity, date, reason) VALUES (1, 1, 'OPENING', 6.0, 100, 'Opening balance')")
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        try {
            val database = helper.writableDatabase
            MIGRATION_9_10.migrate(database)
            database.query("SELECT isArchived, quantity FROM InventoryItem WHERE id = 1").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
                assertEquals(6.0, cursor.getDouble(1), 0.000001)
            }
            database.query("SELECT COUNT(*) FROM InventoryMovement WHERE inventoryItemId = 1").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }
        } finally {
            helper.close()
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigrationTwelveToThirteenTest {
    @Test fun existingLivestockDefaultsToActiveAndRetainsAnimalEvents() {
        val context = RuntimeEnvironment.getApplication() as Context
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(12) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE LivestockAnimal (id INTEGER NOT NULL PRIMARY KEY, activityId INTEGER NOT NULL, productionUnitId INTEGER, tag TEXT NOT NULL, name TEXT NOT NULL, species TEXT NOT NULL, sex TEXT NOT NULL, birthDate INTEGER, acquiredDate INTEGER NOT NULL, status TEXT NOT NULL, notes TEXT NOT NULL)")
                    db.execSQL("CREATE TABLE AnimalEvent (id INTEGER NOT NULL PRIMARY KEY, animalId INTEGER NOT NULL, eventType TEXT NOT NULL, date INTEGER NOT NULL, quantity REAL NOT NULL, unit TEXT NOT NULL, details TEXT NOT NULL, notes TEXT NOT NULL)")
                    db.execSQL("INSERT INTO LivestockAnimal (id, activityId, tag, name, species, sex, acquiredDate, status, notes) VALUES (1, 1, 'G-001', '', 'Goat', 'Unknown', 100, 'Active', '')")
                    db.execSQL("INSERT INTO AnimalEvent (id, animalId, eventType, date, quantity, unit, details, notes) VALUES (1, 1, 'Vaccination', 100, 0, '', 'PPR', '')")
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }).build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        try {
            val database = helper.writableDatabase
            MIGRATION_12_13.migrate(database)
            database.query("SELECT isArchived FROM LivestockAnimal WHERE id = 1").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
            }
            database.query("SELECT COUNT(*) FROM AnimalEvent WHERE animalId = 1").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }
        } finally { helper.close() }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigrationTenToElevenTest {
    @Test fun addsReminderDefaultAndConvertsOnlyKnownPlantingEventsToExpenses() {
        val context = RuntimeEnvironment.getApplication() as Context
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context).name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(10) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE FarmTask (id INTEGER NOT NULL PRIMARY KEY, title TEXT NOT NULL, category TEXT NOT NULL, dueDate INTEGER NOT NULL, activityId INTEGER, productionUnitId INTEGER, completed INTEGER NOT NULL, repeatRule TEXT NOT NULL, notes TEXT NOT NULL)")
                    db.execSQL("CREATE TABLE FarmRecord (id INTEGER NOT NULL PRIMARY KEY, batchId INTEGER NOT NULL, kind TEXT NOT NULL, templateId TEXT, label TEXT NOT NULL, amountPesewas INTEGER NOT NULL, quantity REAL NOT NULL, unit TEXT NOT NULL, note TEXT NOT NULL, date INTEGER NOT NULL)")
                    db.execSQL("INSERT INTO FarmTask (id, title, category, dueDate, completed, repeatRule, notes) VALUES (1, 'Water', 'General', 100, 0, 'NONE', '')")
                    db.execSQL("INSERT INTO FarmRecord (id, batchId, kind, templateId, label, amountPesewas, quantity, unit, note, date) VALUES (1, 1, 'EVENT', 'crop_plant', 'Planting', 500, 0, '', '', 100)")
                    db.execSQL("INSERT INTO FarmRecord (id, batchId, kind, templateId, label, amountPesewas, quantity, unit, note, date) VALUES (2, 1, 'EVENT', 'crop_harvest', 'Harvest', 0, 1, 'kg', '', 100)")
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }).build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        try {
            val database = helper.writableDatabase
            MIGRATION_10_11.migrate(database)
            database.query("SELECT reminderEnabled FROM FarmTask WHERE id = 1").use { cursor ->
                assertTrue(cursor.moveToFirst()); assertEquals(1, cursor.getInt(0))
            }
            database.query("SELECT kind FROM FarmRecord WHERE id = 1").use { cursor ->
                assertTrue(cursor.moveToFirst()); assertEquals("EXPENSE", cursor.getString(0))
            }
            database.query("SELECT kind FROM FarmRecord WHERE id = 2").use { cursor ->
                assertTrue(cursor.moveToFirst()); assertEquals("EVENT", cursor.getString(0))
            }
        } finally { helper.close() }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigrationElevenToTwelveTest {
    @Test fun addsOptionalActivityToMovementWithoutChangingExistingStockHistory() {
        val context = RuntimeEnvironment.getApplication() as Context
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context).name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(11) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE InventoryMovement (id INTEGER NOT NULL PRIMARY KEY, inventoryItemId INTEGER NOT NULL, movementType TEXT NOT NULL, quantity REAL NOT NULL, date INTEGER NOT NULL, reason TEXT NOT NULL)")
                    db.execSQL("INSERT INTO InventoryMovement (id, inventoryItemId, movementType, quantity, date, reason) VALUES (1, 7, 'STOCK_OUT', 2.5, 100, 'Used')")
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }).build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        try {
            val database = helper.writableDatabase
            MIGRATION_11_12.migrate(database)
            database.query("SELECT activityId, quantity, reason FROM InventoryMovement WHERE id = 1").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertTrue(cursor.isNull(0))
                assertEquals(2.5, cursor.getDouble(1), 0.000001)
                assertEquals("Used", cursor.getString(2))
            }
        } finally { helper.close() }
    }
}
