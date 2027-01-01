package com.example.data.local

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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "module_states")
data class ModuleStateEntity(
    @PrimaryKey val moduleId: String,
    val enabled: Boolean,
    val sourceUrl: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "module_sources")
data class ModuleSourceEntity(
    @PrimaryKey val normalizedUrl: String,
    val displayName: String,
    val author: String,
    val moduleCount: Int,
    val lastFetchedAt: Long = System.currentTimeMillis(),
    val contentSha256: String = "",
    val integrityStatus: String = "HASH_LOGGED",
    val isCustomServer: Boolean = false
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val rootId: String,
    val pathOrUri: String,
    val providerType: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "mounted_roots")
data class MountedRootEntity(
    @PrimaryKey val id: String,
    val label: String,
    val treeUri: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "recent_files")
data class RecentFileEntity(
    @PrimaryKey val pathOrUri: String,
    val name: String,
    val rootId: String,
    val providerType: String,
    val mimeType: String,
    val sizeBytes: Long,
    val openedAt: Long = System.currentTimeMillis()
)

@Dao
interface ModuleStateDao {
    @Query("SELECT * FROM module_states")
    fun observeAll(): Flow<List<ModuleStateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ModuleStateEntity)

    @Query("DELETE FROM module_states WHERE moduleId = :moduleId")
    suspend fun delete(moduleId: String)

    @Query("DELETE FROM module_states")
    suspend fun clearAll()
}

@Dao
interface ModuleSourceDao {
    @Query("SELECT * FROM module_sources ORDER BY lastFetchedAt DESC")
    fun observeAll(): Flow<List<ModuleSourceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ModuleSourceEntity)

    @Query("DELETE FROM module_sources WHERE normalizedUrl = :url")
    suspend fun deleteByUrl(url: String)
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE pathOrUri = :pathOrUri")
    suspend fun deleteByPath(pathOrUri: String)
}

@Dao
interface MountedRootDao {
    @Query("SELECT * FROM mounted_roots ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<MountedRootEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: MountedRootEntity)

    @Query("DELETE FROM mounted_roots WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface RecentFileDao {
    @Query("SELECT * FROM recent_files ORDER BY openedAt DESC LIMIT 12")
    fun observeRecent(): Flow<List<RecentFileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecentFileEntity)

    @Query("DELETE FROM recent_files WHERE pathOrUri = :pathOrUri")
    suspend fun deleteByPath(pathOrUri: String)

    @Query("DELETE FROM recent_files")
    suspend fun clearAll()
}

@Database(
    entities = [
        ModuleStateEntity::class,
        ModuleSourceEntity::class,
        BookmarkEntity::class,
        MountedRootEntity::class,
        RecentFileEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class TojiDatabase : RoomDatabase() {
    abstract fun moduleStateDao(): ModuleStateDao
    abstract fun moduleSourceDao(): ModuleSourceDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun mountedRootDao(): MountedRootDao
    abstract fun recentFileDao(): RecentFileDao

    companion object {
        @Volatile
        private var instance: TojiDatabase? = null

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE module_sources ADD COLUMN contentSha256 TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE module_sources ADD COLUMN integrityStatus TEXT NOT NULL DEFAULT 'HASH_LOGGED'")
                db.execSQL("ALTER TABLE module_sources ADD COLUMN isCustomServer INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): TojiDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TojiDatabase::class.java,
                    "toji_local.db"
                )
                    .addMigrations(MIGRATION_2_3)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
