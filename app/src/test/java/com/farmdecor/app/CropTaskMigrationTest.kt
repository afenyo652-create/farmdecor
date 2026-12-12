package com.farmdecor

import com.farmdecor.app.MIGRATION_16_17

import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class CropTaskMigrationTest {
    @Test
    fun migration16To17PreservesTasksAndAddsNullableCropCycleLink() {
        val context = RuntimeEnvironment.getApplication()
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(16) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        try {
            val db = helper.writableDatabase
            db.execSQL("PRAGMA foreign_keys=ON")
            db.execSQL("CREATE TABLE FarmActivity (id INTEGER PRIMARY KEY NOT NULL)")
            db.execSQL("CREATE TABLE ProductionUnit (id INTEGER PRIMARY KEY NOT NULL)")
            db.execSQL("CREATE TABLE CropProductionCycle (id INTEGER PRIMARY KEY NOT NULL)")
            db.execSQL("CREATE TABLE FarmTask (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, category TEXT NOT NULL, dueDate INTEGER NOT NULL, activityId INTEGER, productionUnitId INTEGER, completed INTEGER NOT NULL, repeatRule TEXT NOT NULL, notes TEXT NOT NULL, reminderEnabled INTEGER NOT NULL DEFAULT 1, FOREIGN KEY(activityId) REFERENCES FarmActivity(id) ON UPDATE NO ACTION ON DELETE SET NULL, FOREIGN KEY(productionUnitId) REFERENCES ProductionUnit(id) ON UPDATE NO ACTION ON DELETE SET NULL)")
            db.execSQL("CREATE INDEX index_FarmTask_activityId ON FarmTask(activityId)")
            db.execSQL("CREATE INDEX index_FarmTask_productionUnitId ON FarmTask(productionUnitId)")
            db.execSQL("CREATE INDEX index_FarmTask_dueDate ON FarmTask(dueDate)")
            db.execSQL("INSERT INTO FarmActivity(id) VALUES (1)")
            db.execSQL("INSERT INTO ProductionUnit(id) VALUES (1)")
            db.execSQL("INSERT INTO CropProductionCycle(id) VALUES (7)")
            db.execSQL("INSERT INTO FarmTask(id, title, category, dueDate, activityId, productionUnitId, completed, repeatRule, notes, reminderEnabled) VALUES (3, 'Water seedlings', 'Watering', 1000, 1, 1, 0, 'NONE', 'Keep existing task', 1)")

            MIGRATION_16_17.migrate(db)

            db.query("SELECT title, notes, activityId, productionUnitId, reminderEnabled, cropProductionCycleId FROM FarmTask WHERE id = 3").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Water seedlings", cursor.getString(0))
                assertEquals("Keep existing task", cursor.getString(1))
                assertEquals(1L, cursor.getLong(2))
                assertEquals(1L, cursor.getLong(3))
                assertEquals(1, cursor.getInt(4))
                assertTrue(cursor.isNull(5))
            }

            db.execSQL("INSERT INTO FarmTask(title, category, dueDate, activityId, productionUnitId, completed, repeatRule, notes, reminderEnabled, cropProductionCycleId) VALUES ('Inspect crop', 'Crop production', 2000, 1, 1, 0, 'NONE', '', 1, 7)")
            db.execSQL("DELETE FROM CropProductionCycle WHERE id = 7")
            db.query("SELECT cropProductionCycleId FROM FarmTask WHERE title = 'Inspect crop'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertTrue(cursor.isNull(0))
            }

            val indexes = mutableSetOf<String>()
            db.query("PRAGMA index_list(FarmTask)").use { cursor ->
                val nameColumn = cursor.getColumnIndexOrThrow("name")
                while (cursor.moveToNext()) indexes += cursor.getString(nameColumn)
            }
            assertTrue(indexes.contains("index_FarmTask_cropProductionCycleId"))
        } finally {
            helper.close()
        }
    }
}
