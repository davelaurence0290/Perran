package com.example.perran.data.repository

import com.example.perran.data.local.dao.NodeDao
import com.example.perran.data.local.entity.NodeEntity
import com.example.perran.domain.model.Node
import com.example.perran.domain.repository.NodeRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Room-backed implementation of [NodeRepository].
 * Handles mapping between Room [NodeEntity] objects and domain [Node] models,
 * ensuring all database operations are main-safe on [ioDispatcher].
 */
class RoomNodeRepository(
    private val nodeDao: NodeDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : NodeRepository {

    override val nodes: Flow<List<Node>> = nodeDao.getAllNodes()
        .map { entities -> entities.map { it.toDomain() } }
        .flowOn(ioDispatcher)

    override suspend fun getAllNodes(): List<Node> = withContext(ioDispatcher) {
        nodeDao.getAllNodesDirectly().map { it.toDomain() }
    }

    override suspend fun getNodeById(id: String): Node? = withContext(ioDispatcher) {
        if (id.isBlank()) return@withContext null
        nodeDao.getNodeById(id)?.toDomain()
    }

    override suspend fun upsertNode(node: Node) {
        withContext(ioDispatcher) {
            require(node.id.isNotBlank()) { "Node ID must not be blank" }
            require(node.name.isNotBlank()) { "Node name must not be blank" }

            // Preserve original creation timestamp when editing an existing node so list order stays stable
            val existingTimestamp = nodeDao.getNodeById(node.id)?.createdAtEpoch
            val entity = node.toEntity(
                createdAtEpoch = existingTimestamp ?: System.currentTimeMillis()
            )
            nodeDao.upsertNode(entity)
        }
    }

    override suspend fun saveNodeWithMutualSync(
        node: Node,
        mutualExclusionIds: Set<String>,
        removedMutualExclusionIds: Set<String>,
    ) {
        withContext(ioDispatcher) {
            require(node.id.isNotBlank()) { "Node ID must not be blank" }
            require(node.name.isNotBlank()) { "Node name must not be blank" }

            val existingTimestamp = nodeDao.getNodeById(node.id)?.createdAtEpoch
            val entity = node.toEntity(
                createdAtEpoch = existingTimestamp ?: System.currentTimeMillis()
            )
            nodeDao.saveNodeWithMutualSync(
                node = entity,
                mutualExclusionIds = mutualExclusionIds - node.id,
                removedMutualExclusionIds = removedMutualExclusionIds - node.id,
            )
        }
    }

    override suspend fun removeNode(nodeId: String) {
        withContext(ioDispatcher) {
            if (nodeId.isBlank()) return@withContext
            nodeDao.deleteNodeAndCleanExclusions(nodeId)
        }
    }

    override suspend fun clearAllNodes() {
        withContext(ioDispatcher) {
            nodeDao.clearAllNodes()
        }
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
