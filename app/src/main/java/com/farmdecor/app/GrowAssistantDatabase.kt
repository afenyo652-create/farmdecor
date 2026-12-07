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
    /** Plain text for bundled fallback guides; structured JSON payloads can use the same field later. */
    val content: String,
    val contentFormat: String = "plain",
    val contentVersion: Int = 1,
    val lastFetchedAt: Long = 0L,
    val isBookmarked: Boolean = false,
    val isSavedOffline: Boolean = true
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

@Database(entities = [GrowGuideEntity::class], version = 1, exportSchema = true)
abstract class GrowAssistantDb : RoomDatabase() {
    abstract fun guides(): GrowGuideDao

    companion object {
        @Volatile private var instance: GrowAssistantDb? = null

        fun get(context: Context): GrowAssistantDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                GrowAssistantDb::class.java,
                "growassistant.db"
            ).build().also { instance = it }
        }
    }
}
