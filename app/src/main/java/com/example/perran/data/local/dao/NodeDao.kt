package com.example.perran.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.perran.data.local.entity.NodeEntity
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for Node persistence.
 */
@Dao
interface NodeDao {

    @Query("SELECT * FROM nodes ORDER BY createdAtEpoch ASC")
    fun getAllNodes(): Flow<List<NodeEntity>>

    @Query("SELECT * FROM nodes ORDER BY createdAtEpoch ASC")
    suspend fun getAllNodesDirectly(): List<NodeEntity>

    @Query("SELECT * FROM nodes WHERE id = :id LIMIT 1")
    suspend fun getNodeById(id: String): NodeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNode(node: NodeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNodes(nodes: List<NodeEntity>)

    @Query("DELETE FROM nodes WHERE id = :id")
    suspend fun deleteNodeDirectly(id: String)

    @Query("DELETE FROM nodes")
    suspend fun clearAllNodes()

    /**
     * Deletes a node and safely purges references to it from other nodes' exclusions.
     */
    @Transaction
    suspend fun deleteNodeAndCleanExclusions(nodeId: String) {
        deleteNodeDirectly(nodeId)
        val allRemaining = getAllNodesDirectly()
        val nodesToUpdate = allRemaining
            .filter { it.exclusionIds.contains(nodeId) }
            .map { it.copy(exclusionIds = it.exclusionIds - nodeId) }

        if (nodesToUpdate.isNotEmpty()) {
            upsertNodes(nodesToUpdate)
        }
    }
}
