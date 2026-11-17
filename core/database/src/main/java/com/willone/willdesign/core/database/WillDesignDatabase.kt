package com.willone.willdesign.core.database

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
import androidx.room.Upsert
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import javax.inject.Singleton

/** Index of fully downloaded, integrity-checked model files. */
@Entity(tableName = "cached_models")
data class CachedModelEntity(
    @PrimaryKey val designId: String,
    val version: Int,
    val path: String,
    val sizeBytes: Long,
    val sha256: String,
    val lastModified: Long,
    val lastAccess: Long,
)

@Entity(tableName = "pins")
data class PinEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val designId: String,
    val title: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val createdAt: Long,
)

@Dao
interface CachedModelDao {
    @Query("SELECT * FROM cached_models WHERE designId = :designId")
    suspend fun get(designId: String): CachedModelEntity?

    @Query("SELECT * FROM cached_models WHERE designId = :designId")
    fun observe(designId: String): Flow<CachedModelEntity?>

    @Query("SELECT * FROM cached_models ORDER BY lastAccess ASC")
    suspend fun allByLeastRecent(): List<CachedModelEntity>

    @Upsert
    suspend fun upsert(entity: CachedModelEntity)

    @Query("UPDATE cached_models SET lastAccess = :now WHERE designId = :designId")
    suspend fun touch(designId: String, now: Long)

    @Query("DELETE FROM cached_models WHERE designId = :designId")
    suspend fun delete(designId: String)
}

@Dao
interface PinDao {
    @Query("SELECT * FROM pins WHERE designId = :designId ORDER BY createdAt")
    fun observe(designId: String): Flow<List<PinEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(pin: PinEntity): Long

    @Query("DELETE FROM pins WHERE id = :id")
    suspend fun delete(id: Long)
}

@Database(entities = [CachedModelEntity::class, PinEntity::class], version = 1, exportSchema = false)
abstract class WillDesignDatabase : RoomDatabase() {
    abstract fun cachedModels(): CachedModelDao
    abstract fun pins(): PinDao
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): WillDesignDatabase =
        Room.databaseBuilder(context, WillDesignDatabase::class.java, "willdesign.db").build()

    @Provides fun cachedModelDao(db: WillDesignDatabase) = db.cachedModels()

    @Provides fun pinDao(db: WillDesignDatabase) = db.pins()
}
