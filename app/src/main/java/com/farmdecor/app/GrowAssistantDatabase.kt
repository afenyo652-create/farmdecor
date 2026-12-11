package com.farmdecor.app

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/**
 * Grow Assistant content is deliberately isolated from farmdecor.db.
 * Bookmarks and offline guide copies are disposable content data, not farm records.
 */
@Entity(tableName = "grow_guides")
data class GrowGuideEntity(
    @PrimaryKey val guideId: String,
    val title: String,
    val summary: String,
    val coverPhotoUrl: String? = null,
    /** Plain text for bundled fallback guides; structured JSON payloads can use the same field later. */
    val content: String,
    val contentFormat: String = "plain",
    val contentVersion: Int = 1,
    val lastFetchedAt: Long = 0L,
    val isBookmarked: Boolean = false,
    val isSavedOffline: Boolean = true
)

@Entity(tableName = "plant_identification_history", indices = [androidx.room.Index("createdAt")])
data class PlantIdentificationHistoryEntity(
    @PrimaryKey val id: String,
    val resultJson: String,
    val imagePathsJson: String,
    val createdAt: Long
)

@Entity(tableName = "disease_identification_history", indices = [androidx.room.Index("createdAt")])
data class DiseaseIdentificationHistoryEntity(
    @PrimaryKey val id: String,
    val resultJson: String,
    val imagePathsJson: String,
    val createdAt: Long
)

@Dao
interface GrowGuideDao {
    @Query("SELECT * FROM grow_guides ORDER BY title COLLATE NOCASE")
    fun observeGuides(): Flow<List<GrowGuideEntity>>

    @Query("SELECT * FROM grow_guides WHERE isBookmarked = 1 ORDER BY title COLLATE NOCASE")
    fun observeBookmarkedGuides(): Flow<List<GrowGuideEntity>>

    @Query("SELECT * FROM grow_guides WHERE isSavedOffline = 1 ORDER BY title COLLATE NOCASE")
    fun observeOfflineGuides(): Flow<List<GrowGuideEntity>>

    @Query("SELECT COUNT(*) FROM grow_guides")
    suspend fun count(): Int

    @Query("SELECT * FROM grow_guides WHERE guideId = :guideId LIMIT 1")
    suspend fun getGuide(guideId: String): GrowGuideEntity?

    @Query("DELETE FROM grow_guides WHERE guideId IN ('container-garden', 'compost-basics', 'small-poultry') AND isBookmarked = 0")
    suspend fun removeUnbookmarkedFallbackGuides()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(guide: GrowGuideEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFallbackGuides(guides: List<GrowGuideEntity>)

    @Query("UPDATE grow_guides SET isBookmarked = :bookmarked, content = CASE WHEN :bookmarked = 0 AND isSavedOffline = 0 AND guideId LIKE 'server-%' THEN '' ELSE content END WHERE guideId = :guideId")
    suspend fun setBookmarked(guideId: String, bookmarked: Boolean)

    @Query("UPDATE grow_guides SET isSavedOffline = :saved, content = CASE WHEN :saved = 0 AND isBookmarked = 0 AND guideId LIKE 'server-%' THEN '' ELSE content END WHERE guideId = :guideId")
    suspend fun setSavedOffline(guideId: String, saved: Boolean)
}

@Dao
interface PlantIdentificationHistoryDao {
    @Query("SELECT * FROM plant_identification_history ORDER BY createdAt DESC LIMIT :limit")
    fun observeHistory(limit: Int): Flow<List<PlantIdentificationHistoryEntity>>

    @Query("SELECT COUNT(*) FROM plant_identification_history")
    fun observeCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: PlantIdentificationHistoryEntity)

    @Query("DELETE FROM plant_identification_history WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM plant_identification_history WHERE id IN (:ids)")
    suspend fun deleteMany(ids: List<String>)
}

@Dao
interface DiseaseIdentificationHistoryDao {
    @Query("SELECT * FROM disease_identification_history ORDER BY createdAt DESC LIMIT :limit")
    fun observeHistory(limit: Int): Flow<List<DiseaseIdentificationHistoryEntity>>

    @Query("SELECT COUNT(*) FROM disease_identification_history")
    fun observeCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: DiseaseIdentificationHistoryEntity)

    @Query("DELETE FROM disease_identification_history WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM disease_identification_history WHERE id IN (:ids)")
    suspend fun deleteMany(ids: List<String>)
}

@Database(entities = [GrowGuideEntity::class, PlantIdentificationHistoryEntity::class, DiseaseIdentificationHistoryEntity::class], version = 4, exportSchema = true)
abstract class GrowAssistantDb : RoomDatabase() {
    abstract fun guides(): GrowGuideDao
    abstract fun history(): PlantIdentificationHistoryDao
    abstract fun diseaseHistory(): DiseaseIdentificationHistoryDao

    companion object {
        @Volatile private var instance: GrowAssistantDb? = null

        fun get(context: Context): GrowAssistantDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                GrowAssistantDb::class.java,
                "growassistant.db"
            ).addMigrations(MIGRATION_GROW_1_2, MIGRATION_GROW_2_3, MIGRATION_GROW_3_4).build().also { instance = it }
        }
    }
}

/** v1 -> v2 adds durable plant identification history without touching farm records. */
private val MIGRATION_GROW_1_2 = object : androidx.room.migration.Migration(1, 2) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS plant_identification_history (id TEXT NOT NULL, resultJson TEXT NOT NULL, imagePathsJson TEXT NOT NULL, createdAt INTEGER NOT NULL, PRIMARY KEY(id))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_plant_identification_history_createdAt ON plant_identification_history(createdAt)")
    }
}


/** v2 -> v3 stores remote guide cover images for richer guide cards. */
private val MIGRATION_GROW_2_3 = object : androidx.room.migration.Migration(2, 3) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE grow_guides ADD COLUMN coverPhotoUrl TEXT")
    }
}


/** v3 -> v4 adds independent local Plant Health Check history. */
private val MIGRATION_GROW_3_4 = object : androidx.room.migration.Migration(3, 4) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS disease_identification_history (id TEXT NOT NULL, resultJson TEXT NOT NULL, imagePathsJson TEXT NOT NULL, createdAt INTEGER NOT NULL, PRIMARY KEY(id))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_disease_identification_history_createdAt ON disease_identification_history(createdAt)")
    }
}
