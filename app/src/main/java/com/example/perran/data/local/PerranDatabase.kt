package com.example.perran.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.perran.data.local.dao.NodeDao
import com.example.perran.data.local.dao.UserSettingsDao
import com.example.perran.data.local.entity.Converters
import com.example.perran.data.local.entity.NodeEntity
import com.example.perran.data.local.entity.UserSettingsEntity

/**
 * Main Room Database for Perran local storage.
 */
@Database(
    entities = [NodeEntity::class, UserSettingsEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class PerranDatabase : RoomDatabase() {

    abstract fun nodeDao(): NodeDao
    abstract fun userSettingsDao(): UserSettingsDao

    companion object {
        private const val DATABASE_NAME = "perran_database"

        @Volatile
        private var instance: PerranDatabase? = null

        fun getInstance(context: Context): PerranDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PerranDatabase::class.java,
                    DATABASE_NAME
                ).build().also { instance = it }
            }
        }
    }
}
