package com.example.nayakaghanasubrata.feature.family.data.local

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.nayakaghanasubrata.core.database.DatabaseEncryptionHelper
import com.example.nayakaghanasubrata.feature.map.data.local.FavoriteLocationDao
import com.example.nayakaghanasubrata.feature.map.data.local.FavoriteLocationEntity
import com.example.nayakaghanasubrata.feature.map.data.local.LocationHistoryDao
import com.example.nayakaghanasubrata.feature.map.data.local.LocationHistoryEntity
import com.example.nayakaghanasubrata.feature.map.data.local.LocationPhotoEntity
import com.example.nayakaghanasubrata.feature.map.data.local.MarkedLocationDao
import com.example.nayakaghanasubrata.feature.map.data.local.MarkedLocationEntity

@Database(
    entities = [
        PinnedFamilyEntity::class,
        FavoriteLocationEntity::class,
        LocationHistoryEntity::class,
        MarkedLocationEntity::class,
        LocationPhotoEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class FamilyLocalDatabase : RoomDatabase() {
    abstract fun pinnedFamilyDao(): PinnedFamilyDao
    abstract fun favoriteLocationDao(): FavoriteLocationDao
    abstract fun locationHistoryDao(): LocationHistoryDao
    abstract fun markedLocationDao(): MarkedLocationDao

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

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS marked_locations (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        description TEXT NOT NULL,
                        latitude REAL NOT NULL,
                        longitude REAL NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS location_photos (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        locationId INTEGER NOT NULL,
                        filePath TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var instance: FamilyLocalDatabase? = null

        private const val DB_NAME = "family_local.db"
        private const val TAG = "FamilyLocalDatabase"
        private const val SQLITE_HEADER = "SQLite format 3\u0000"

        private fun deletePlaintextDbIfNeeded(context: Context) {
            val dbFile = context.getDatabasePath(DB_NAME)
            if (!dbFile.exists()) return

            val header = ByteArray(16)
            val bytesRead = runCatching {
                dbFile.inputStream().use { it.read(header) }
            }.getOrDefault(0)

            if (bytesRead >= 16 && String(header, 0, 16) == SQLITE_HEADER) {
                Log.w(TAG, "Plaintext DB detected, deleting for SQLCipher migration")
                context.deleteDatabase(DB_NAME)
            }
        }

        fun getInstance(context: Context): FamilyLocalDatabase {
            return instance ?: synchronized(this) {
                instance ?: run {
                    deletePlaintextDbIfNeeded(context)
                    Room.databaseBuilder(
                        context.applicationContext,
                        FamilyLocalDatabase::class.java,
                        DB_NAME,
                    ).openHelperFactory(DatabaseEncryptionHelper.getSupportFactory(context))
                        .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                        .fallbackToDestructiveMigration()
                        .build()
                        .also { instance = it }
                }
            }
        }

        // fun dumpTables(context: Context) {
        //     val db = getInstance(context).openHelper.writableDatabase
        //     val tables = listOf(
        //         "pinned_families",
        //         "favorite_locations",
        //         "location_history",
        //         "marked_locations",
        //         "location_photos",
        //     )
        //     for (table in tables) {
        //         val cursor = db.query("SELECT * FROM $table")
        //         val colCount = cursor.columnCount
        //         val colNames = (0 until colCount).map { cursor.getColumnName(it) }
        //         Log.i(TAG, "=== $table (${colNames.joinToString()}) ===")
        //         while (cursor.moveToNext()) {
        //             val row = (0 until colCount).map { i ->
        //                 when (cursor.getType(i)) {
        //                     0 -> "NULL"
        //                     1 -> cursor.getLong(i).toString()
        //                     2 -> cursor.getDouble(i).toString()
        //                     3 -> cursor.getString(i)
        //                     4 -> "BLOB(${cursor.getBlob(i)?.size ?: 0})"
        //                     else -> "?"
        //                 }
        //             }
        //             Log.i(TAG, "  ${row.joinToString(" | ")}")
        //         }
        //         Log.i(TAG, "  (${cursor.count} rows)")
        //         cursor.close()
        //     }
        // }
    }
}
