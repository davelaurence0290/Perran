package com.example.perran.data.repository

import com.example.perran.data.local.dao.NodeGroupDao
import com.example.perran.data.local.entity.NodeEntity
import com.example.perran.data.local.entity.NodeGroupEntity
import com.example.perran.data.local.entity.NodeGroupMemberEntity
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.NodeGroup
import com.example.perran.domain.repository.NodeGroupRepository
import java.util.UUID
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Room-backed implementation of [NodeGroupRepository].
 * Manages saved named groups and their linked node pools via [NodeGroupDao].
 */
class RoomNodeGroupRepository(
    private val nodeGroupDao: NodeGroupDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : NodeGroupRepository {

    override val groups: Flow<List<NodeGroup>> = nodeGroupDao.observeAllGroups()
        .map { entities -> entities.map { it.toDomain() } }
        .flowOn(ioDispatcher)

    override fun observeNodesInGroup(groupId: String?): Flow<List<Node>> {
        val sourceFlow = if (groupId.isNullOrBlank()) {
            nodeGroupDao.observeUngroupedNodes()
        } else {
            nodeGroupDao.observeNodesForGroup(groupId)
        }
        return sourceFlow
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(ioDispatcher)
    }

    override suspend fun getGroupById(groupId: String): NodeGroup? = withContext(ioDispatcher) {
        if (groupId.isBlank()) return@withContext null
        nodeGroupDao.getGroupById(groupId)?.toDomain()
    }

    override suspend fun saveUnsavedPoolAsGroup(name: String): NodeGroup = withContext(ioDispatcher) {
        val trimmedName = name.trim()
        require(trimmedName.isNotBlank()) { "Group name must not be blank" }

        val groupEntity = NodeGroupEntity(
            id = UUID.randomUUID().toString(),
            name = trimmedName,
            createdAtEpoch = System.currentTimeMillis(),
        )
        nodeGroupDao.saveUnsavedPoolAsGroup(groupEntity)
        groupEntity.toDomain()
    }

    override suspend fun createEmptyGroup(name: String): NodeGroup = withContext(ioDispatcher) {
        val trimmedName = name.trim()
        require(trimmedName.isNotBlank()) { "Group name must not be blank" }

        val groupEntity = NodeGroupEntity(
            id = UUID.randomUUID().toString(),
            name = trimmedName,
            createdAtEpoch = System.currentTimeMillis(),
        )
        nodeGroupDao.upsertGroup(groupEntity)
        groupEntity.toDomain()
    }

    override suspend fun cloneNodesIntoNewGroup(
        name: String,
        sourceNodes: List<Node>,
    ): NodeGroup = withContext(ioDispatcher) {
        val trimmedName = name.trim()
        require(trimmedName.isNotBlank()) { "Group name must not be blank" }

        val now = System.currentTimeMillis()
        val groupId = UUID.randomUUID().toString()
        val groupEntity = NodeGroupEntity(
            id = groupId,
            name = trimmedName,
            createdAtEpoch = now,
        )

        val idMapping = sourceNodes.associate { it.id to UUID.randomUUID().toString() }
        val clonedEntities = sourceNodes.mapIndexed { index, sourceNode ->
            val newId = idMapping.getValue(sourceNode.id)
            val remappedExclusions = sourceNode.exclusionIds
                .mapNotNull { excludedId -> idMapping[excludedId] }
                .filter { it != newId }
                .toSet()

            NodeEntity(
                id = newId,
                name = sourceNode.name.trim(),
                exclusionIds = remappedExclusions,
                createdAtEpoch = now + index,
            )
        }
        val memberEntities = clonedEntities.mapIndexed { index, nodeEntity ->
            NodeGroupMemberEntity(
                groupId = groupId,
                nodeId = nodeEntity.id,
                addedAtEpoch = now + index,
            )
        }

        nodeGroupDao.createGroupWithNodes(
            group = groupEntity,
            nodes = clonedEntities,
            members = memberEntities,
        )
        groupEntity.toDomain()
    }

    override suspend fun renameGroup(groupId: String, newName: String) {
        withContext(ioDispatcher) {
            val trimmedName = newName.trim()
            require(groupId.isNotBlank()) { "Group ID must not be blank" }
            require(trimmedName.isNotBlank()) { "Group name must not be blank" }
            nodeGroupDao.updateGroupName(groupId = groupId, name = trimmedName)
        }
    }

    override suspend fun deleteGroup(groupId: String) {
        withContext(ioDispatcher) {
            if (groupId.isBlank()) return@withContext
            nodeGroupDao.deleteGroupAndCleanOrphans(groupId)
        }
    }

    override suspend fun upsertNodeInGroup(node: Node, groupId: String?) {
        withContext(ioDispatcher) {
            require(node.id.isNotBlank()) { "Node ID must not be blank" }
            require(node.name.isNotBlank()) { "Node name must not be blank" }

            val existingTimestamp = nodeGroupDao.getNodeRecordById(node.id)?.createdAtEpoch
            val entity = node.toEntity(
                createdAtEpoch = existingTimestamp ?: System.currentTimeMillis()
            )
            nodeGroupDao.upsertNodeInGroup(
                node = entity,
                groupId = groupId?.takeIf { it.isNotBlank() },
            )
        }
    }

    override suspend fun saveNodeWithMutualSyncInGroup(
        node: Node,
        groupId: String?,
        mutualExclusionIds: Set<String>,
        removedMutualExclusionIds: Set<String>,
    ) {
        withContext(ioDispatcher) {
            require(node.id.isNotBlank()) { "Node ID must not be blank" }
            require(node.name.isNotBlank()) { "Node name must not be blank" }

            val existingTimestamp = nodeGroupDao.getNodeRecordById(node.id)?.createdAtEpoch
            val entity = node.toEntity(
                createdAtEpoch = existingTimestamp ?: System.currentTimeMillis()
            )
            nodeGroupDao.saveNodeWithMutualSyncInGroup(
                node = entity,
                groupId = groupId?.takeIf { it.isNotBlank() },
                mutualExclusionIds = mutualExclusionIds - node.id,
                removedMutualExclusionIds = removedMutualExclusionIds - node.id,
            )
        }
    }

    override suspend fun removeNodeFromGroup(nodeId: String, groupId: String?) {
        withContext(ioDispatcher) {
            if (nodeId.isBlank()) return@withContext
            nodeGroupDao.removeNodeFromGroupAndClean(
                nodeId = nodeId,
                groupId = groupId?.takeIf { it.isNotBlank() },
            )
        }
    }

    override suspend fun clearNodesInGroup(groupId: String?) {
        withContext(ioDispatcher) {
            nodeGroupDao.clearNodesInGroup(groupId?.takeIf { it.isNotBlank() })
        }
    }

    private fun NodeGroupEntity.toDomain(): NodeGroup {
        return NodeGroup(
            id = id,
            name = name,
        )
    }

    private fun NodeEntity.toDomain(): Node {
        return Node(
            id = id,
            name = name,
            exclusionIds = exclusionIds,
        )
    }

    private fun Node.toEntity(createdAtEpoch: Long): NodeEntity {
        return NodeEntity(
            id = id,
            name = name.trim(),
            exclusionIds = exclusionIds - id,
            createdAtEpoch = createdAtEpoch,
        )
    }
}
