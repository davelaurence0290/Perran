package com.example.perran.domain.repository

import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow

/**
 * Contract for managing user preferences and application settings.
 */
interface UserSettingsRepository {

    /**
     * Reactive stream of the current [UserSettings].
     */
    fun observeSettings(): Flow<UserSettings>

    /**
     * Retrieves the last selected [PairingMode], falling back to [PairingMode.DEFAULT_MODE].
     */
    suspend fun getLastSelectedMode(): PairingMode

    /**
     * Persists the user's selected [PairingMode].
     */
    suspend fun setLastSelectedMode(mode: PairingMode)

    /**
     * Retrieves the ID of the last selected [com.example.perran.domain.model.NodeGroup],
     * or null when the unsaved pool was last active.
     */
    suspend fun getLastSelectedGroupId(): String?

    /**
     * Persists the ID of the active [com.example.perran.domain.model.NodeGroup],
     * or null when switching to the unsaved pool.
     */
    suspend fun setLastSelectedGroupId(groupId: String?)
}
