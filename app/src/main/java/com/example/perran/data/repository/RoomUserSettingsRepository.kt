package com.example.perran.data.repository

import com.example.perran.data.local.dao.UserSettingsDao
import com.example.perran.data.local.entity.UserSettingsEntity
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.model.UserSettings
import com.example.perran.domain.repository.UserSettingsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Room-backed implementation of [UserSettingsRepository].
 * Persists user preferences as key-value records in the `user_settings` table.
 */
class RoomUserSettingsRepository(
    private val userSettingsDao: UserSettingsDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : UserSettingsRepository {

    companion object {
        const val KEY_LAST_SELECTED_MODE = "last_selected_mode"
        const val KEY_LAST_SELECTED_GROUP_ID = "last_selected_group_id"
    }

    override fun observeSettings(): Flow<UserSettings> = userSettingsDao.observeAllSettings()
        .map { entries ->
            val settingsMap = entries.associate { it.key to it.value }
            val mode = PairingMode.fromId(settingsMap[KEY_LAST_SELECTED_MODE])
            val groupId = settingsMap[KEY_LAST_SELECTED_GROUP_ID]?.takeIf { it.isNotBlank() }
            UserSettings(
                lastSelectedMode = if (mode.isAvailable) mode else PairingMode.DEFAULT_MODE,
                lastSelectedGroupId = groupId,
            )
        }
        .flowOn(ioDispatcher)

    override suspend fun getLastSelectedMode(): PairingMode = withContext(ioDispatcher) {
        val storedId = userSettingsDao.getSetting(KEY_LAST_SELECTED_MODE)
        val resolved = PairingMode.fromId(storedId)
        if (resolved.isAvailable) resolved else PairingMode.DEFAULT_MODE
    }

    override suspend fun setLastSelectedMode(mode: PairingMode) {
        withContext(ioDispatcher) {
            val modeToStore = if (mode.isAvailable) mode else PairingMode.DEFAULT_MODE
            userSettingsDao.setSetting(
                UserSettingsEntity(
                    key = KEY_LAST_SELECTED_MODE,
                    value = modeToStore.id,
                )
            )
        }
    }

    override suspend fun getLastSelectedGroupId(): String? = withContext(ioDispatcher) {
        userSettingsDao.getSetting(KEY_LAST_SELECTED_GROUP_ID)?.takeIf { it.isNotBlank() }
    }

    override suspend fun setLastSelectedGroupId(groupId: String?) {
        withContext(ioDispatcher) {
            val normalizedId = groupId?.trim()?.takeIf { it.isNotBlank() }
            if (normalizedId == null) {
                userSettingsDao.deleteSetting(KEY_LAST_SELECTED_GROUP_ID)
            } else {
                userSettingsDao.setSetting(
                    UserSettingsEntity(
                        key = KEY_LAST_SELECTED_GROUP_ID,
                        value = normalizedId,
                    )
                )
            }
        }
    }
}
