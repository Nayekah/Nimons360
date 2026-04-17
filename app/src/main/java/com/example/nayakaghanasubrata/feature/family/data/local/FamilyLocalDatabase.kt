package com.example.nayakaghanasubrata.feature.family.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [PinnedFamilyEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class FamilyLocalDatabase : RoomDatabase() {
    abstract fun pinnedFamilyDao(): PinnedFamilyDao

    companion object {
        @Volatile
        private var instance: FamilyLocalDatabase? = null

        fun getInstance(context: Context): FamilyLocalDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FamilyLocalDatabase::class.java,
                    "family_local.db",
                ).fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
