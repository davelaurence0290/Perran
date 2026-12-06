package com.example.perran.testing

import com.example.perran.data.local.dao.NodeDao
import com.example.perran.data.local.dao.UserSettingsDao
import com.example.perran.data.local.entity.NodeEntity
import com.example.perran.data.local.entity.UserSettingsEntity
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.model.UserSettings
import com.example.perran.domain.repository.NodeRepository
import com.example.perran.domain.repository.UserSettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory fake implementation of [NodeDao] for deterministic repository unit tests.
 */
class FakeNodeDao : NodeDao {
    private val store = MutableStateFlow<List<NodeEntity>>(emptyList())

    override fun getAllNodes(): Flow<List<NodeEntity>> {
        return store.map { list -> list.sortedBy { it.createdAtEpoch } }
    }

    override suspend fun getAllNodesDirectly(): List<NodeEntity> {
        return store.value.sortedBy { it.createdAtEpoch }
    }

    override suspend fun getNodeById(id: String): NodeEntity? {
        return store.value.firstOrNull { it.id == id }
    }

    override suspend fun upsertNode(node: NodeEntity) {
        store.update { current ->
            val mutable = current.toMutableList()
            val idx = mutable.indexOfFirst { it.id == node.id }
            if (idx >= 0) {
                mutable[idx] = node
            } else {
                mutable.add(node)
            }
            mutable
        }
    }

    override suspend fun upsertNodes(nodes: List<NodeEntity>) {
        nodes.forEach { upsertNode(it) }
    }

    override suspend fun deleteNodeDirectly(id: String) {
        store.update { current -> current.filterNot { it.id == id } }
    }

    override suspend fun clearAllNodes() {
        store.value = emptyList()
    }
}

/**
 * In-memory fake implementation of [UserSettingsDao] for unit tests.
 */
class FakeUserSettingsDao : UserSettingsDao {
    private val store = MutableStateFlow<Map<String, String>>(emptyMap())

    override fun observeAllSettings(): Flow<List<UserSettingsEntity>> {
        return store.map { map ->
            map.entries.map { (key, value) -> UserSettingsEntity(key = key, value = value) }
        }
    }

    override suspend fun getSetting(key: String): String? {
        return store.value[key]
    }

    override suspend fun setSetting(setting: UserSettingsEntity) {
        store.update { current -> current + (setting.key to setting.value) }
    }
}

/**
 * In-memory fake [NodeRepository] for ViewModel unit tests.
 */
class FakeNodeRepository : NodeRepository {
    private val _nodes = MutableStateFlow<List<Node>>(emptyList())
    override val nodes: Flow<List<Node>> = _nodes.asStateFlow()

    override suspend fun getAllNodes(): List<Node> = _nodes.value

    override suspend fun getNodeById(id: String): Node? = _nodes.value.firstOrNull { it.id == id }

    override suspend fun upsertNode(node: Node) {
        _nodes.update { current ->
            val updated = current.toMutableList()
            val index = updated.indexOfFirst { it.id == node.id }
            if (index >= 0) {
                updated[index] = node
            } else {
                updated.add(node)
            }
            updated
        }
    }

    override suspend fun saveNodeWithMutualSync(
        node: Node,
        mutualExclusionIds: Set<String>,
        removedMutualExclusionIds: Set<String>,
    ) {
        _nodes.update { current ->
            val sanitizedNode = node.copy(exclusionIds = node.exclusionIds - node.id)
            val updated = current.map { peer ->
                when {
                    peer.id in mutualExclusionIds && peer.id in sanitizedNode.exclusionIds -> {
                        peer.copy(exclusionIds = peer.exclusionIds + sanitizedNode.id)
                    }
                    peer.id in removedMutualExclusionIds -> {
                        peer.copy(exclusionIds = peer.exclusionIds - sanitizedNode.id)
                    }
                    else -> peer
                }
            }.toMutableList()

            val index = updated.indexOfFirst { it.id == sanitizedNode.id }
            if (index >= 0) {
                updated[index] = sanitizedNode
            } else {
                updated.add(sanitizedNode)
            }
            updated
        }
    }

    override suspend fun removeNode(nodeId: String) {
        _nodes.update { current ->
            current
                .filterNot { it.id == nodeId }
                .map { node ->
                    if (node.exclusionIds.contains(nodeId)) {
                        node.copy(exclusionIds = node.exclusionIds - nodeId)
                    } else {
                        node
                    }
                }
        }
    }

    override suspend fun clearAllNodes() {
        _nodes.value = emptyList()
    }

    fun seedNodes(initialNodes: List<Node>) {
        _nodes.value = initialNodes
    }
}

/**
 * In-memory fake [UserSettingsRepository] for ViewModel unit tests.
 */
class FakeUserSettingsRepository(
    initialMode: PairingMode = PairingMode.DEFAULT_MODE,
) : UserSettingsRepository {
    private val settingsFlow = MutableStateFlow(UserSettings(lastSelectedMode = initialMode))

    override fun observeSettings(): Flow<UserSettings> = settingsFlow.asStateFlow()

    override suspend fun getLastSelectedMode(): PairingMode = settingsFlow.value.lastSelectedMode

    override suspend fun setLastSelectedMode(mode: PairingMode) {
        settingsFlow.update { it.copy(lastSelectedMode = mode) }
    }
}
