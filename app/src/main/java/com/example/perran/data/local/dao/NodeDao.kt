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

    @Query("SELECT * FROM nodes WHERE isArchived = 0 ORDER BY createdAtEpoch ASC")
    fun getAllNodes(): Flow<List<NodeEntity>>

    @Query("SELECT * FROM nodes WHERE isArchived = 0 ORDER BY createdAtEpoch ASC")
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
     * Atomically upserts [node] and synchronizes bidirectional mutual exclusions
     * on any affected peer nodes in a single transaction.
     */
    @Transaction
    suspend fun saveNodeWithMutualSync(
        node: NodeEntity,
        mutualExclusionIds: Set<String>,
        removedMutualExclusionIds: Set<String>,
    ) {
        upsertNode(node)

        val nodesToUpdate = mutableListOf<NodeEntity>()
        val targetPeerIds = (mutualExclusionIds + removedMutualExclusionIds) - node.id

        for (peerId in targetPeerIds) {
            val peer = getNodeById(peerId) ?: continue
            val shouldExcludeCurrent = peerId in mutualExclusionIds && peerId in node.exclusionIds
            val updatedExclusions = if (shouldExcludeCurrent) {
                peer.exclusionIds + node.id
            } else {
                peer.exclusionIds - node.id
            }

            if (updatedExclusions != peer.exclusionIds) {
                nodesToUpdate.add(peer.copy(exclusionIds = updatedExclusions))
            }
        }

        if (nodesToUpdate.isNotEmpty()) {
            upsertNodes(nodesToUpdate)
        }
    }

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
