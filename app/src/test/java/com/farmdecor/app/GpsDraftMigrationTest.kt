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
class GpsDraftMigrationTest {
    @Test
    fun migration14To15CreatesRecoverableDraftTablesAndIndexes() {
        val context = RuntimeEnvironment.getApplication()
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(14) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        try {
            val db = helper.writableDatabase
            MIGRATION_14_15.migrate(db)

            fun columns(table: String): Set<String> {
                val result = mutableSetOf<String>()
                db.query("PRAGMA table_info($table)").use { cursor ->
                    val nameColumn = cursor.getColumnIndexOrThrow("name")
                    while (cursor.moveToNext()) result += cursor.getString(nameColumn)
                }
                return result
            }

            assertEquals(
                setOf("id", "name", "plotType", "productionUnitId", "updatedAt"),
                columns("GpsMeasurementDraft")
            )
            assertEquals(
                setOf("id", "draftId", "sequenceNumber", "latitude", "longitude", "accuracyMetres", "recordedAt"),
                columns("GpsDraftBoundaryPoint")
            )

            val foreignKeyTables = mutableSetOf<String>()
            db.query("PRAGMA foreign_key_list(GpsDraftBoundaryPoint)").use { cursor ->
                val tableColumn = cursor.getColumnIndexOrThrow("table")
                while (cursor.moveToNext()) foreignKeyTables += cursor.getString(tableColumn)
            }
            assertTrue(foreignKeyTables.contains("GpsMeasurementDraft"))

            val indexes = mutableSetOf<String>()
            db.query("PRAGMA index_list(GpsDraftBoundaryPoint)").use { cursor ->
                val nameColumn = cursor.getColumnIndexOrThrow("name")
                while (cursor.moveToNext()) indexes += cursor.getString(nameColumn)
            }
            assertTrue(indexes.contains("index_GpsDraftBoundaryPoint_draftId"))
            assertTrue(indexes.contains("index_GpsDraftBoundaryPoint_draftId_sequenceNumber"))
        } finally {
            helper.close()
        }
    }
}
