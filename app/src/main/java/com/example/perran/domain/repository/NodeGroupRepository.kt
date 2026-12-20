package com.example.perran.domain.repository

import com.example.perran.domain.model.Node
import com.example.perran.domain.model.NodeGroup
import kotlinx.coroutines.flow.Flow

/**
 * Contract for managing persisted [NodeGroup]s and their linked [Node] pools.
 * When `groupId` is `null`, operations apply to the unsaved scratchpad pool.
 */
interface NodeGroupRepository {

    /**
     * Reactive stream of all saved [NodeGroup]s ordered by creation time.
     */
    val groups: Flow<List<NodeGroup>>

    /**
     * Observes the [Node]s belonging to [groupId], or unlinked nodes when [groupId] is null.
     */
    fun observeNodesInGroup(groupId: String?): Flow<List<Node>>

    /**
     * Returns the [NodeGroup] matching [groupId], or null if not found.
     */
    suspend fun getGroupById(groupId: String): NodeGroup?

    /**
     * Creates a new [NodeGroup] named [name] and links all currently ungrouped nodes into it.
     */
    suspend fun saveUnsavedPoolAsGroup(name: String): NodeGroup

    /**
     * Creates a new empty [NodeGroup] named [name].
     */
    suspend fun createEmptyGroup(name: String): NodeGroup

    /**
     * Clones [sourceNodes] (with fresh node IDs and remapped internal exclusions)
     * into a newly created [NodeGroup] named [name].
     */
    suspend fun cloneNodesIntoNewGroup(name: String, sourceNodes: List<Node>): NodeGroup

    /**
     * Renames the [NodeGroup] identified by [groupId] to [newName].
     */
    suspend fun renameGroup(groupId: String, newName: String)

    /**
     * Deletes the [NodeGroup] identified by [groupId] along with any nodes no longer linked to other groups.
     */
    suspend fun deleteGroup(groupId: String)

    /**
     * Inserts or updates [node] and ensures it is linked to [groupId] when [groupId] is non-null.
     */
    suspend fun upsertNodeInGroup(node: Node, groupId: String?)

    /**
     * Inserts or updates [node], links it to [groupId] when non-null, and synchronizes
     * bidirectional mutual exclusions across peer nodes within the same pool.
     */
    suspend fun saveNodeWithMutualSyncInGroup(
        node: Node,
        groupId: String?,
        mutualExclusionIds: Set<String>,
        removedMutualExclusionIds: Set<String> = emptySet(),
    )

    /**
     * Removes [nodeId] from [groupId] (or deletes it from the unsaved pool if [groupId] is null),
     * cleaning up exclusion references and deleting orphaned node records.
     */
    suspend fun removeNodeFromGroup(nodeId: String, groupId: String?)

    /**
     * Removes all nodes from [groupId] (or clears the unsaved pool when [groupId] is null)
     * without deleting the group record itself.
     */
    suspend fun clearNodesInGroup(groupId: String?)
}
