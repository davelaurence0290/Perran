package com.example.perran.domain.repository

import com.example.perran.domain.model.PairingResult
import com.example.perran.domain.model.SavedResultSummary
import kotlinx.coroutines.flow.Flow

/**
 * Repository contract for persisting, listing, renaming, viewing, and deleting saved pairing results.
 */
interface SavedResultRepository {

    /**
     * Reactive stream of all saved result summaries ordered from newest to oldest.
     */
    val savedResults: Flow<List<SavedResultSummary>>

    /**
     * Loads a complete [PairingResult] with all assignments for [resultId], or null if not found.
     */
    suspend fun getSavedResultById(resultId: String): PairingResult?

    /**
     * Persists [result] under the user-supplied [name] and returns the created [SavedResultSummary].
     */
    suspend fun saveResult(
        name: String,
        result: PairingResult,
        groupSize: Int = 1,
    ): SavedResultSummary

    /**
     * Renames an existing saved result set identified by [resultId].
     */
    suspend fun renameSavedResult(resultId: String, newName: String)

    /**
     * Deletes a saved result set identified by [resultId] and cleans up any archived orphan nodes.
     */
    suspend fun deleteSavedResult(resultId: String)
}
