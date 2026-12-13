package com.farmdecor.app

import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class CropHealthLinkMigrationTest {
    @Test
    fun fullBackupV5PreservesHarvestRecordsAndAssessmentLinks() {
        val backup = createFullBackup(
            profile = FarmProfile(farmName = "Home garden", farmType = FarmType.HOME_BASED.name),
            activities = emptyList(), batches = emptyList(), records = emptyList(),
            units = emptyList(), tasks = emptyList(), inventory = emptyList(), movements = emptyList(),
            cropProductionCycles = listOf(CropProductionCycle(id = 44L, plotId = 9L, cropKey = "beans", cropName = "Beans", plantedAt = 123L, cultivatedAreaSqm = 30.0, productionPurpose = CropProductionPurpose.BOTH.name, standCountPlants = 18, standCountSampleAreaSqm = 6.0)),
            cropHealthAssessmentLinks = listOf(CropHealthAssessmentLink("health-check-2", 44L, 5678L)),
            cropHarvestRecords = listOf(CropHarvestRecord(7L, 44L, 9876L, 25.5, "kg", 1.5, "Grade A", "Cool dry store", "First picking", 12345L))
        )
        val root = org.json.JSONObject(backup)
        assertEquals(9, root.getInt("schemaVersion"))
        assertEquals(FarmType.HOME_BASED.name, root.getJSONObject("profile").getString("farmType"))
        assertEquals(CropProductionPurpose.BOTH.name, root.getJSONArray("cropProductionCycles").getJSONObject(0).getString("productionPurpose"))
        assertEquals(18, root.getJSONArray("cropProductionCycles").getJSONObject(0).getInt("standCountPlants"))
        assertEquals(6.0, root.getJSONArray("cropProductionCycles").getJSONObject(0).getDouble("standCountSampleAreaSqm"), 0.001)
        val link = root.getJSONArray("cropHealthAssessmentLinks").getJSONObject(0)
        assertEquals("health-check-2", link.getString("assessmentId"))
        assertEquals(44L, link.getLong("cropProductionCycleId"))
        assertEquals(5678L, link.getLong("linkedAt"))
        val harvest = root.getJSONArray("cropHarvestRecords").getJSONObject(0)
        assertEquals(7L, harvest.getLong("id"))
        assertEquals(44L, harvest.getLong("cropProductionCycleId"))
        assertEquals(25.5, harvest.getDouble("quantity"), 0.001)
        assertEquals("kg", harvest.getString("unit"))
        assertEquals(1.5, harvest.getDouble("lossQuantity"), 0.001)
        assertEquals("Grade A", harvest.getString("qualityGrade"))
    }

    @Test
    fun migration17To18CreatesAssessmentLinksAndKeepsThemWhenCycleIsDeleted() {
        val context = RuntimeEnvironment.getApplication()
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(17) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        try {
            val db = helper.writableDatabase
            db.execSQL("PRAGMA foreign_keys=ON")
            db.execSQL("CREATE TABLE CropProductionCycle (id INTEGER PRIMARY KEY NOT NULL)")
            db.execSQL("INSERT INTO CropProductionCycle(id) VALUES (12)")

            MIGRATION_17_18.migrate(db)

            db.execSQL("INSERT INTO crop_health_assessment_links(assessmentId, cropProductionCycleId, linkedAt) VALUES ('health-check-1', 12, 1234)")
            db.execSQL("DELETE FROM CropProductionCycle WHERE id = 12")
            db.query("SELECT assessmentId, cropProductionCycleId, linkedAt FROM crop_health_assessment_links").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("health-check-1", cursor.getString(0))
                assertTrue(cursor.isNull(1))
                assertEquals(1234L, cursor.getLong(2))
            }

            val indexes = mutableSetOf<String>()
            db.query("PRAGMA index_list(crop_health_assessment_links)").use { cursor ->
                val nameColumn = cursor.getColumnIndexOrThrow("name")
                while (cursor.moveToNext()) indexes += cursor.getString(nameColumn)
            }
            assertTrue(indexes.contains("index_crop_health_assessment_links_cropProductionCycleId"))
        } finally {
            helper.close()
        }
    }
    @Test
    fun migration19To20AddsFarmTypeAndCyclePurposeWithoutChangingExistingRows() {
        val context = RuntimeEnvironment.getApplication()
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context).name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(19) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }).build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        try {
            val db = helper.writableDatabase
            db.execSQL("CREATE TABLE FarmProfile (id INTEGER NOT NULL, farmName TEXT NOT NULL, ownerName TEXT NOT NULL, location TEXT NOT NULL, description TEXT NOT NULL, currencyCode TEXT NOT NULL, PRIMARY KEY(id))")
            db.execSQL("INSERT INTO FarmProfile VALUES (1, 'Existing', '', '', '', 'GHS')")
            db.execSQL("CREATE TABLE CropProductionCycle (id INTEGER PRIMARY KEY NOT NULL, plotId INTEGER NOT NULL, productionUnitId INTEGER, cropKey TEXT NOT NULL, cropName TEXT NOT NULL, varietyName TEXT NOT NULL, plantedAt INTEGER NOT NULL, plannedHarvestAt INTEGER, actualHarvestAt INTEGER, cultivatedAreaSqm REAL NOT NULL, targetYield REAL, targetYieldUnit TEXT NOT NULL, seedSource TEXT NOT NULL, status TEXT NOT NULL, notes TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
            db.execSQL("INSERT INTO CropProductionCycle(id, plotId, cropKey, cropName, varietyName, plantedAt, cultivatedAreaSqm, targetYieldUnit, seedSource, status, notes, createdAt, updatedAt) VALUES (3, 1, 'maize', 'Maize', '', 100, 25.0, 'kg', '', 'ACTIVE', '', 100, 100)")
            MIGRATION_19_20.migrate(db)
            db.query("SELECT farmType FROM FarmProfile WHERE id = 1").use { cursor -> assertTrue(cursor.moveToFirst()); assertEquals("UNSPECIFIED", cursor.getString(0)) }
            db.query("SELECT productionPurpose FROM CropProductionCycle WHERE id = 3").use { cursor -> assertTrue(cursor.moveToFirst()); assertEquals("UNSPECIFIED", cursor.getString(0)) }
        } finally { helper.close() }
    }

    @Test
    fun migration18To19CreatesHarvestLedgerWithCycleCascade() {
        val context = RuntimeEnvironment.getApplication()
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(18) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        try {
            val db = helper.writableDatabase
            db.execSQL("PRAGMA foreign_keys=ON")
            db.execSQL("CREATE TABLE CropProductionCycle (id INTEGER PRIMARY KEY NOT NULL)")
            db.execSQL("INSERT INTO CropProductionCycle(id) VALUES (21)")
            MIGRATION_18_19.migrate(db)
            db.execSQL("INSERT INTO CropHarvestRecord(cropProductionCycleId, harvestedAt, quantity, unit, lossQuantity, qualityGrade, storageNotes, notes, createdAt) VALUES (21, 1000, 12.5, 'kg', 0.5, 'Grade A', '', '', 1000)")
            db.query("SELECT quantity, unit, lossQuantity FROM CropHarvestRecord WHERE cropProductionCycleId = 21").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(12.5, cursor.getDouble(0), 0.001)
                assertEquals("kg", cursor.getString(1))
                assertEquals(0.5, cursor.getDouble(2), 0.001)
            }
            db.execSQL("DELETE FROM CropProductionCycle WHERE id = 21")
            db.query("SELECT COUNT(*) FROM CropHarvestRecord").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
            }
        } finally {
            helper.close()
        }
    }

    @Test
    fun migration20To21AddsNullableStandCountFieldsAndPreservesExistingCycles() {
        val context = RuntimeEnvironment.getApplication()
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context).name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(20) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }).build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        try {
            val db = helper.writableDatabase
            db.execSQL("CREATE TABLE CropProductionCycle (id INTEGER PRIMARY KEY NOT NULL, cropName TEXT NOT NULL)")
            db.execSQL("INSERT INTO CropProductionCycle(id, cropName) VALUES (8, 'Maize')")
            MIGRATION_20_21.migrate(db)
            db.query("SELECT cropName, standCountPlants, standCountSampleAreaSqm FROM CropProductionCycle WHERE id = 8").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Maize", cursor.getString(0))
                assertTrue(cursor.isNull(1))
                assertTrue(cursor.isNull(2))
            }
        } finally {
            helper.close()
        }
    }

    @Test
    fun migration21To22AddsUnknownPlotConditionsWithoutChangingExistingPlots() {
        val context = RuntimeEnvironment.getApplication()
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context).name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(21) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }).build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        try {
            val db = helper.writableDatabase
            db.execSQL("CREATE TABLE LandPlot (id INTEGER PRIMARY KEY NOT NULL, name TEXT NOT NULL)")
            db.execSQL("INSERT INTO LandPlot(id, name) VALUES (4, 'Home garden')")
            MIGRATION_21_22.migrate(db)
            db.query("SELECT name, soilTexture, drainage, waterAvailability, sunlight FROM LandPlot WHERE id = 4").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Home garden", cursor.getString(0))
                for (column in 1..4) assertEquals("UNKNOWN", cursor.getString(column))
            }
        } finally { helper.close() }
    }
    @Test
    fun migration22To23CreatesCropGrowthJournalWithCycleCascade() {
        val context = RuntimeEnvironment.getApplication()
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context).name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(22) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }).build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        try {
            val db = helper.writableDatabase
            db.execSQL("PRAGMA foreign_keys=ON")
            db.execSQL("CREATE TABLE CropProductionCycle (id INTEGER PRIMARY KEY NOT NULL)")
            db.execSQL("INSERT INTO CropProductionCycle(id) VALUES (31)")
            MIGRATION_22_23.migrate(db)
            db.execSQL("INSERT INTO CropGrowthObservation(cropProductionCycleId, observedAt, observation, notes, createdAt) VALUES (31, 1500, \"Leaves visible\", \"Field note\", 1500)")
            db.query("SELECT observation, notes FROM CropGrowthObservation WHERE cropProductionCycleId = 31").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Leaves visible", cursor.getString(0))
                assertEquals("Field note", cursor.getString(1))
            }
            db.execSQL("DELETE FROM CropProductionCycle WHERE id = 31")
            db.query("SELECT COUNT(*) FROM CropGrowthObservation").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
            }
        } finally { helper.close() }
    }

}


