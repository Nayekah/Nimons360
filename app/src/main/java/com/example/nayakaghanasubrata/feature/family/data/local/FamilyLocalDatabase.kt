package com.example.nayakaghanasubrata.feature.family.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.nayakaghanasubrata.feature.map.data.local.FavoriteLocationDao
import com.example.nayakaghanasubrata.feature.map.data.local.FavoriteLocationEntity
import com.example.nayakaghanasubrata.feature.map.data.local.LocationHistoryDao
import com.example.nayakaghanasubrata.feature.map.data.local.LocationHistoryEntity

@Database(
    entities = [PinnedFamilyEntity::class, FavoriteLocationEntity::class, LocationHistoryEntity::class],
    version = 3,
    exportSchema = false,
)
abstract class FamilyLocalDatabase : RoomDatabase() {
    abstract fun pinnedFamilyDao(): PinnedFamilyDao
    abstract fun favoriteLocationDao(): FavoriteLocationDao
    abstract fun locationHistoryDao(): LocationHistoryDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS favorite_locations (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        criteria TEXT NOT NULL,
                        name TEXT NOT NULL,
                        description TEXT NOT NULL,
                        latitude REAL NOT NULL,
                        longitude REAL NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS location_history (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        latitude REAL NOT NULL,
                        longitude REAL NOT NULL,
                        recordedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var instance: FamilyLocalDatabase? = null

        fun getInstance(context: Context): FamilyLocalDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FamilyLocalDatabase::class.java,
                    "family_local.db",
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
