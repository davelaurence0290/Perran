package com.example.perran.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.perran.data.local.entity.NodeEntity
import com.example.perran.data.local.entity.SavedResultEntity
import com.example.perran.data.local.entity.SavedResultParticipantEntity
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for persisting and retrieving saved pairing result sets.
 */
@Dao
interface SavedResultDao {

    @Query("SELECT * FROM saved_results ORDER BY createdAtEpoch DESC")
    fun observeAllSavedResults(): Flow<List<SavedResultEntity>>

    @Query("SELECT * FROM saved_results WHERE id = :resultId LIMIT 1")
    suspend fun getSavedResultById(resultId: String): SavedResultEntity?

    @Query(
        """
        SELECT * FROM saved_result_participants
        WHERE resultId = :resultId
        ORDER BY assignmentIndex ASC, memberOrder ASC
        """
    )
    suspend fun getParticipantsForResult(resultId: String): List<SavedResultParticipantEntity>

    @Query("SELECT DISTINCT nodeId FROM saved_result_participants WHERE resultId = :resultId")
    suspend fun getParticipantNodeIdsForResult(resultId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissingNodes(nodes: List<NodeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedResult(result: SavedResultEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertParticipants(participants: List<SavedResultParticipantEntity>)

    @Query("UPDATE saved_results SET name = :name WHERE id = :resultId")
    suspend fun updateSavedResultName(resultId: String, name: String)

    @Query("DELETE FROM saved_results WHERE id = :resultId")
    suspend fun deleteSavedResultDirectly(resultId: String)

    @Query(
        """
        DELETE FROM nodes
        WHERE id = :nodeId
          AND isArchived = 1
          AND id NOT IN (SELECT nodeId FROM node_group_members)
          AND id NOT IN (SELECT nodeId FROM saved_result_participants)
        """
    )
    suspend fun deleteNodeIfArchivedAndUnreferenced(nodeId: String)

    /**
     * Atomically ensures every referenced [NodeEntity] exists in `nodes`, persists [result],
     * and inserts all [participants].
     */
    @Transaction
    suspend fun saveResultWithParticipants(
        result: SavedResultEntity,
        missingFallbackNodes: List<NodeEntity>,
        participants: List<SavedResultParticipantEntity>,
    ) {
        if (missingFallbackNodes.isNotEmpty()) {
            insertMissingNodes(missingFallbackNodes)
        }
        upsertSavedResult(result)
        if (participants.isNotEmpty()) {
            insertParticipants(participants)
        }
    }

    /**
     * Deletes [resultId] and removes any archived nodes that were only kept alive for this result.
     */
    @Transaction
    suspend fun deleteSavedResultAndCleanOrphans(resultId: String) {
        val nodeIds = getParticipantNodeIdsForResult(resultId)
        deleteSavedResultDirectly(resultId)
        for (nodeId in nodeIds) {
            deleteNodeIfArchivedAndUnreferenced(nodeId)
        }
    }
}
