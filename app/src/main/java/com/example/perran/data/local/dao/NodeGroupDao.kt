package com.example.perran.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.perran.data.local.entity.NodeEntity
import com.example.perran.data.local.entity.NodeGroupEntity
import com.example.perran.data.local.entity.NodeGroupMemberEntity
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for [NodeGroupEntity] and [NodeGroupMemberEntity] linker persistence.
 */
@Dao
interface NodeGroupDao {

    @Query("SELECT * FROM node_groups ORDER BY createdAtEpoch ASC")
    fun observeAllGroups(): Flow<List<NodeGroupEntity>>

    @Query("SELECT * FROM node_groups WHERE id = :groupId LIMIT 1")
    suspend fun getGroupById(groupId: String): NodeGroupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGroup(group: NodeGroupEntity)

    @Query("UPDATE node_groups SET name = :name WHERE id = :groupId")
    suspend fun updateGroupName(groupId: String, name: String)

    @Query("DELETE FROM node_groups WHERE id = :groupId")
    suspend fun deleteGroupDirectly(groupId: String)

    @Query(
        """
        SELECT nodes.* FROM nodes
        INNER JOIN node_group_members ON nodes.id = node_group_members.nodeId
        WHERE node_group_members.groupId = :groupId
        ORDER BY node_group_members.addedAtEpoch ASC, nodes.createdAtEpoch ASC
        """
    )
    fun observeNodesForGroup(groupId: String): Flow<List<NodeEntity>>

    @Query(
        """
        SELECT * FROM nodes
        WHERE id NOT IN (SELECT nodeId FROM node_group_members)
        ORDER BY createdAtEpoch ASC
        """
    )
    fun observeUngroupedNodes(): Flow<List<NodeEntity>>

    @Query(
        """
        SELECT nodes.* FROM nodes
        INNER JOIN node_group_members ON nodes.id = node_group_members.nodeId
        WHERE node_group_members.groupId = :groupId
        ORDER BY node_group_members.addedAtEpoch ASC, nodes.createdAtEpoch ASC
        """
    )
    suspend fun getNodesForGroupDirectly(groupId: String): List<NodeEntity>

    @Query(
        """
        SELECT * FROM nodes
        WHERE id NOT IN (SELECT nodeId FROM node_group_members)
        ORDER BY createdAtEpoch ASC
        """
    )
    suspend fun getUngroupedNodesDirectly(): List<NodeEntity>

    @Query("SELECT * FROM nodes WHERE id = :nodeId LIMIT 1")
    suspend fun getNodeRecordById(nodeId: String): NodeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNodeRecord(node: NodeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNodeRecords(nodes: List<NodeEntity>)

    @Query("DELETE FROM nodes WHERE id = :nodeId")
    suspend fun deleteNodeRecord(nodeId: String)

    @Query("DELETE FROM nodes WHERE id NOT IN (SELECT nodeId FROM node_group_members)")
    suspend fun deleteAllUngroupedNodes()

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGroupMember(member: NodeGroupMemberEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGroupMembers(members: List<NodeGroupMemberEntity>)

    @Query("DELETE FROM node_group_members WHERE groupId = :groupId AND nodeId = :nodeId")
    suspend fun deleteGroupMember(groupId: String, nodeId: String)

    @Query("DELETE FROM node_group_members WHERE groupId = :groupId")
    suspend fun deleteAllMembersForGroup(groupId: String)

    @Query("SELECT COUNT(*) FROM node_group_members WHERE nodeId = :nodeId")
    suspend fun countGroupsForNode(nodeId: String): Int

    /**
     * Atomically creates [group] and links all currently ungrouped nodes into it.
     */
    @Transaction
    suspend fun saveUnsavedPoolAsGroup(group: NodeGroupEntity) {
        upsertGroup(group)
        val ungroupedNodes = getUngroupedNodesDirectly()
        val now = System.currentTimeMillis()
        val memberships = ungroupedNodes.mapIndexed { index, node ->
            NodeGroupMemberEntity(
                groupId = group.id,
                nodeId = node.id,
                addedAtEpoch = now + index,
            )
        }
        if (memberships.isNotEmpty()) {
            insertGroupMembers(memberships)
        }
    }

    /**
     * Atomically creates [group] with cloned [nodes] and their [members] links.
     */
    @Transaction
    suspend fun createGroupWithNodes(
        group: NodeGroupEntity,
        nodes: List<NodeEntity>,
        members: List<NodeGroupMemberEntity>,
    ) {
        upsertGroup(group)
        if (nodes.isNotEmpty()) {
            upsertNodeRecords(nodes)
        }
        if (members.isNotEmpty()) {
            insertGroupMembers(members)
        }
    }

    /**
     * Atomically upserts [node] and links it to [groupId] when [groupId] is non-null.
     */
    @Transaction
    suspend fun upsertNodeInGroup(node: NodeEntity, groupId: String?) {
        upsertNodeRecord(node)
        if (groupId != null) {
            insertGroupMember(
                NodeGroupMemberEntity(
                    groupId = groupId,
                    nodeId = node.id,
                )
            )
        }
    }

    /**
     * Atomically saves [node], links it to [groupId] when non-null, and updates
     * bidirectional mutual exclusions on peer nodes.
     */
    @Transaction
    suspend fun saveNodeWithMutualSyncInGroup(
        node: NodeEntity,
        groupId: String?,
        mutualExclusionIds: Set<String>,
        removedMutualExclusionIds: Set<String>,
    ) {
        upsertNodeInGroup(node = node, groupId = groupId)

        val nodesToUpdate = mutableListOf<NodeEntity>()
        val targetPeerIds = (mutualExclusionIds + removedMutualExclusionIds) - node.id

        for (peerId in targetPeerIds) {
            val peer = getNodeRecordById(peerId) ?: continue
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
            upsertNodeRecords(nodesToUpdate)
        }
    }

    /**
     * Unlinks [nodeId] from [groupId] (or deletes it from the unsaved pool), strips [nodeId]
     * from peer exclusion lists in that pool, and deletes [nodeId] if unreferenced elsewhere.
     */
    @Transaction
    suspend fun removeNodeFromGroupAndClean(nodeId: String, groupId: String?) {
        if (groupId != null) {
            deleteGroupMember(groupId = groupId, nodeId = nodeId)
            val remainingInGroup = getNodesForGroupDirectly(groupId)
            val updatedPeers = remainingInGroup
                .filter { it.exclusionIds.contains(nodeId) }
                .map { it.copy(exclusionIds = it.exclusionIds - nodeId) }
            if (updatedPeers.isNotEmpty()) {
                upsertNodeRecords(updatedPeers)
            }
            if (countGroupsForNode(nodeId) == 0) {
                deleteNodeRecord(nodeId)
            }
        } else {
            deleteNodeRecord(nodeId)
            val remainingUngrouped = getUngroupedNodesDirectly()
            val updatedPeers = remainingUngrouped
                .filter { it.exclusionIds.contains(nodeId) }
                .map { it.copy(exclusionIds = it.exclusionIds - nodeId) }
            if (updatedPeers.isNotEmpty()) {
                upsertNodeRecords(updatedPeers)
            }
        }
    }

    /**
     * Clears all members from [groupId] (or deletes ungrouped nodes when [groupId] is null)
     * and removes any orphaned node records.
     */
    @Transaction
    suspend fun clearNodesInGroup(groupId: String?) {
        if (groupId != null) {
            val members = getNodesForGroupDirectly(groupId)
            deleteAllMembersForGroup(groupId)
            for (member in members) {
                if (countGroupsForNode(member.id) == 0) {
                    deleteNodeRecord(member.id)
                }
            }
        } else {
            deleteAllUngroupedNodes()
        }
    }

    /**
     * Deletes [groupId] and cleans up any node records that were only members of this group.
     */
    @Transaction
    suspend fun deleteGroupAndCleanOrphans(groupId: String) {
        val members = getNodesForGroupDirectly(groupId)
        deleteGroupDirectly(groupId)
        for (member in members) {
            if (countGroupsForNode(member.id) == 0) {
                deleteNodeRecord(member.id)
            }
        }
    }
}
