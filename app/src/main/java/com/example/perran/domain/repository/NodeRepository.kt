package com.example.perran.domain.repository

import com.example.perran.domain.model.Node
import kotlinx.coroutines.flow.Flow

/**
 * Contract for managing [Node] persistence and pairing pool queries.
 */
interface NodeRepository {

    /**
     * Reactive stream of all nodes currently in the pairing pool, ordered deterministically.
     */
    val nodes: Flow<List<Node>>

    /**
     * Returns a snapshot of all nodes currently stored in the pairing pool.
     */
    suspend fun getAllNodes(): List<Node>

    /**
     * Finds a single node by its unique [id], or returns null if not found.
     */
    suspend fun getNodeById(id: String): Node?

    /**
     * Inserts a new node or updates an existing node with the same ID.
     */
    suspend fun upsertNode(node: Node)

    /**
     * Inserts or updates [node] and synchronizes bidirectional mutual exclusions
     * across affected peer nodes.
     */
    suspend fun saveNodeWithMutualSync(
        node: Node,
        mutualExclusionIds: Set<String>,
        removedMutualExclusionIds: Set<String> = emptySet(),
    )

    /**
     * Removes a node from the pool and strips its ID from all other nodes' exclusion lists.
     */
    suspend fun removeNode(nodeId: String)

    /**
     * Removes all nodes from the pairing pool.
     */
    suspend fun clearAllNodes()
}
