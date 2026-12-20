package com.example.perran.domain.model

import androidx.compose.runtime.Immutable

/**
 * Lightweight summary of a persisted pairing result set for listing and management.
 *
 * @param id Unique identifier of the saved result set.
 * @param name User-supplied display name.
 * @param mode The [PairingMode] used to generate the result set.
 * @param groupSize Group size configured when generated (relevant for [PairingMode.MUTUAL]).
 * @param assignmentCount Number of pairings or groups in the result set.
 * @param createdAtEpochMillis Epoch timestamp when the result set was saved.
 */
@Immutable
data class SavedResultSummary(
    val id: String,
    val name: String,
    val mode: PairingMode,
    val groupSize: Int = 1,
    val assignmentCount: Int = 0,
    val createdAtEpochMillis: Long = 0L,
)
