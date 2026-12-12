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
            profile = null,
            activities = emptyList(), batches = emptyList(), records = emptyList(),
            units = emptyList(), tasks = emptyList(), inventory = emptyList(), movements = emptyList(),
            cropHealthAssessmentLinks = listOf(CropHealthAssessmentLink("health-check-2", 44L, 5678L)),
            cropHarvestRecords = listOf(CropHarvestRecord(7L, 44L, 9876L, 25.5, "kg", 1.5, "Grade A", "Cool dry store", "First picking", 12345L))
        )
        val root = org.json.JSONObject(backup)
        assertEquals(5, root.getInt("schemaVersion"))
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
}
