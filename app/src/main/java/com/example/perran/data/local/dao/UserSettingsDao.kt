package com.example.perran.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.perran.data.local.entity.UserSettingsEntity
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for User Settings persistence.
 */
@Dao
interface UserSettingsDao {

    @Query("SELECT * FROM user_settings")
    fun observeAllSettings(): Flow<List<UserSettingsEntity>>

    @Query("SELECT value FROM user_settings WHERE `key` = :key LIMIT 1")
    suspend fun getSetting(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setSetting(setting: UserSettingsEntity)

    @Query("DELETE FROM user_settings WHERE `key` = :key")
    suspend fun deleteSetting(key: String)
}
