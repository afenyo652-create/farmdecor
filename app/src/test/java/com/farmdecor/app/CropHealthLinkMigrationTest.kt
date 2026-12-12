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
    fun fullBackupV4PreservesAssessmentToCycleAssociation() {
        val backup = createFullBackup(
            profile = null,
            activities = emptyList(), batches = emptyList(), records = emptyList(),
            units = emptyList(), tasks = emptyList(), inventory = emptyList(), movements = emptyList(),
            cropHealthAssessmentLinks = listOf(CropHealthAssessmentLink("health-check-2", 44L, 5678L))
        )
        val root = org.json.JSONObject(backup)
        assertEquals(4, root.getInt("schemaVersion"))
        val link = root.getJSONArray("cropHealthAssessmentLinks").getJSONObject(0)
        assertEquals("health-check-2", link.getString("assessmentId"))
        assertEquals(44L, link.getLong("cropProductionCycleId"))
        assertEquals(5678L, link.getLong("linkedAt"))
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
}
