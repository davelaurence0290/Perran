package com.example.perran.testing

import com.example.perran.data.local.dao.NodeDao
import com.example.perran.data.local.dao.NodeGroupDao
import com.example.perran.data.local.dao.UserSettingsDao
import com.example.perran.data.local.entity.NodeEntity
import com.example.perran.data.local.entity.NodeGroupEntity
import com.example.perran.data.local.entity.NodeGroupMemberEntity
import com.example.perran.data.local.entity.UserSettingsEntity
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.NodeGroup
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.model.UserSettings
import com.example.perran.domain.repository.NodeGroupRepository
import com.example.perran.domain.repository.NodeRepository
import com.example.perran.domain.repository.UserSettingsRepository
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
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
 * In-memory fake implementation of [NodeGroupDao] for deterministic repository unit tests.
 */
class FakeNodeGroupDao : NodeGroupDao {
    private val groupsStore = MutableStateFlow<List<NodeGroupEntity>>(emptyList())
    private val nodesStore = MutableStateFlow<List<NodeEntity>>(emptyList())
    private val membersStore = MutableStateFlow<List<NodeGroupMemberEntity>>(emptyList())

    override fun observeAllGroups(): Flow<List<NodeGroupEntity>> {
        return groupsStore.map { list -> list.sortedBy { it.createdAtEpoch } }
    }

    override suspend fun getGroupById(groupId: String): NodeGroupEntity? {
        return groupsStore.value.firstOrNull { it.id == groupId }
    }

    override suspend fun upsertGroup(group: NodeGroupEntity) {
        groupsStore.update { current ->
            val mutable = current.toMutableList()
            val idx = mutable.indexOfFirst { it.id == group.id }
            if (idx >= 0) mutable[idx] = group else mutable.add(group)
            mutable
        }
    }

    override suspend fun updateGroupName(groupId: String, name: String) {
        groupsStore.update { current ->
            current.map { if (it.id == groupId) it.copy(name = name) else it }
        }
    }

    override suspend fun deleteGroupDirectly(groupId: String) {
        groupsStore.update { current -> current.filterNot { it.id == groupId } }
        membersStore.update { current -> current.filterNot { it.groupId == groupId } }
    }

    override fun observeNodesForGroup(groupId: String): Flow<List<NodeEntity>> {
        return combine(nodesStore, membersStore) { nodes, members ->
            val nodesById = nodes.associateBy { it.id }
            members
                .filter { it.groupId == groupId }
                .sortedWith(
                    compareBy<NodeGroupMemberEntity> { it.addedAtEpoch }
                        .thenBy { nodesById[it.nodeId]?.createdAtEpoch ?: 0L }
                )
                .mapNotNull { nodesById[it.nodeId] }
        }
    }

    override fun observeUngroupedNodes(): Flow<List<NodeEntity>> {
        return combine(nodesStore, membersStore) { nodes, members ->
            val groupedNodeIds = members.map { it.nodeId }.toSet()
            nodes
                .filterNot { it.id in groupedNodeIds }
                .sortedBy { it.createdAtEpoch }
        }
    }

    override suspend fun getNodesForGroupDirectly(groupId: String): List<NodeEntity> {
        val nodesById = nodesStore.value.associateBy { it.id }
        return membersStore.value
            .filter { it.groupId == groupId }
            .sortedWith(
                compareBy<NodeGroupMemberEntity> { it.addedAtEpoch }
                    .thenBy { nodesById[it.nodeId]?.createdAtEpoch ?: 0L }
            )
            .mapNotNull { nodesById[it.nodeId] }
    }

    override suspend fun getUngroupedNodesDirectly(): List<NodeEntity> {
        val groupedNodeIds = membersStore.value.map { it.nodeId }.toSet()
        return nodesStore.value
            .filterNot { it.id in groupedNodeIds }
            .sortedBy { it.createdAtEpoch }
    }

    override suspend fun getNodeRecordById(nodeId: String): NodeEntity? {
        return nodesStore.value.firstOrNull { it.id == nodeId }
    }

    override suspend fun upsertNodeRecord(node: NodeEntity) {
        nodesStore.update { current ->
            val mutable = current.toMutableList()
            val idx = mutable.indexOfFirst { it.id == node.id }
            if (idx >= 0) mutable[idx] = node else mutable.add(node)
            mutable
        }
    }

    override suspend fun upsertNodeRecords(nodes: List<NodeEntity>) {
        nodes.forEach { upsertNodeRecord(it) }
    }

    override suspend fun deleteNodeRecord(nodeId: String) {
        nodesStore.update { current -> current.filterNot { it.id == nodeId } }
        membersStore.update { current -> current.filterNot { it.nodeId == nodeId } }
    }

    override suspend fun deleteAllUngroupedNodes() {
        val groupedNodeIds = membersStore.value.map { it.nodeId }.toSet()
        nodesStore.update { current -> current.filter { it.id in groupedNodeIds } }
    }

    override suspend fun insertGroupMember(member: NodeGroupMemberEntity) {
        membersStore.update { current ->
            if (current.any { it.groupId == member.groupId && it.nodeId == member.nodeId }) {
                current
            } else {
                current + member
            }
        }
    }

    override suspend fun insertGroupMembers(members: List<NodeGroupMemberEntity>) {
        members.forEach { insertGroupMember(it) }
    }

    override suspend fun deleteGroupMember(groupId: String, nodeId: String) {
        membersStore.update { current ->
            current.filterNot { it.groupId == groupId && it.nodeId == nodeId }
        }
    }

    override suspend fun deleteAllMembersForGroup(groupId: String) {
        membersStore.update { current -> current.filterNot { it.groupId == groupId } }
    }

    override suspend fun countGroupsForNode(nodeId: String): Int {
        return membersStore.value.count { it.nodeId == nodeId }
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

    override suspend fun deleteSetting(key: String) {
        store.update { current -> current - key }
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
 * In-memory fake [NodeGroupRepository] for ViewModel unit tests.
 */
class FakeNodeGroupRepository : NodeGroupRepository {
    private val _groups = MutableStateFlow<List<NodeGroup>>(emptyList())
    private val pools = MutableStateFlow<Map<String?, List<Node>>>(mapOf(null to emptyList()))

    override val groups: Flow<List<NodeGroup>> = _groups.asStateFlow()

    override fun observeNodesInGroup(groupId: String?): Flow<List<Node>> {
        return pools.map { map -> map[groupId].orEmpty() }
    }

    override suspend fun getGroupById(groupId: String): NodeGroup? {
        return _groups.value.firstOrNull { it.id == groupId }
    }

    override suspend fun saveUnsavedPoolAsGroup(name: String): NodeGroup {
        val group = NodeGroup(id = UUID.randomUUID().toString(), name = name.trim())
        val unsavedNodes = pools.value[null].orEmpty()
        _groups.update { it + group }
        pools.update { current ->
            current + (group.id to unsavedNodes) + (null to emptyList())
        }
        return group
    }

    override suspend fun createEmptyGroup(name: String): NodeGroup {
        val group = NodeGroup(id = UUID.randomUUID().toString(), name = name.trim())
        _groups.update { it + group }
        pools.update { current -> current + (group.id to emptyList()) }
        return group
    }

    override suspend fun cloneNodesIntoNewGroup(name: String, sourceNodes: List<Node>): NodeGroup {
        val group = NodeGroup(id = UUID.randomUUID().toString(), name = name.trim())
        val idMapping = sourceNodes.associate { it.id to UUID.randomUUID().toString() }
        val cloned = sourceNodes.map { node ->
            val newId = idMapping.getValue(node.id)
            val remappedExclusions = node.exclusionIds.mapNotNull { idMapping[it] }.toSet()
            Node(id = newId, name = node.name.trim(), exclusionIds = remappedExclusions)
        }
        _groups.update { it + group }
        pools.update { current -> current + (group.id to cloned) }
        return group
    }

    override suspend fun renameGroup(groupId: String, newName: String) {
        val trimmed = newName.trim()
        _groups.update { current ->
            current.map { if (it.id == groupId) it.copy(name = trimmed) else it }
        }
    }

    override suspend fun deleteGroup(groupId: String) {
        _groups.update { current -> current.filterNot { it.id == groupId } }
        pools.update { current -> current - groupId }
    }

    override suspend fun upsertNodeInGroup(node: Node, groupId: String?) {
        pools.update { current ->
            val list = current[groupId].orEmpty().toMutableList()
            val idx = list.indexOfFirst { it.id == node.id }
            if (idx >= 0) list[idx] = node else list.add(node)
            current + (groupId to list)
        }
    }

    override suspend fun saveNodeWithMutualSyncInGroup(
        node: Node,
        groupId: String?,
        mutualExclusionIds: Set<String>,
        removedMutualExclusionIds: Set<String>,
    ) {
        pools.update { current ->
            val sanitizedNode = node.copy(exclusionIds = node.exclusionIds - node.id)
            val updated = current[groupId].orEmpty().map { peer ->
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

            val idx = updated.indexOfFirst { it.id == sanitizedNode.id }
            if (idx >= 0) updated[idx] = sanitizedNode else updated.add(sanitizedNode)
            current + (groupId to updated)
        }
    }

    override suspend fun removeNodeFromGroup(nodeId: String, groupId: String?) {
        pools.update { current ->
            val updated = current[groupId].orEmpty()
                .filterNot { it.id == nodeId }
                .map { node ->
                    if (node.exclusionIds.contains(nodeId)) {
                        node.copy(exclusionIds = node.exclusionIds - nodeId)
                    } else {
                        node
                    }
                }
            current + (groupId to updated)
        }
    }

    override suspend fun clearNodesInGroup(groupId: String?) {
        pools.update { current -> current + (groupId to emptyList()) }
    }

    fun seedNodes(initialNodes: List<Node>, groupId: String? = null) {
        pools.update { current -> current + (groupId to initialNodes) }
    }

    fun seedGroup(group: NodeGroup, initialNodes: List<Node> = emptyList()) {
        _groups.update { current ->
            if (current.any { it.id == group.id }) current else current + group
        }
        pools.update { current -> current + (group.id to initialNodes) }
    }
}

/**
 * In-memory fake [UserSettingsRepository] for ViewModel unit tests.
 */
class FakeUserSettingsRepository(
    initialMode: PairingMode = PairingMode.DEFAULT_MODE,
    initialGroupId: String? = null,
) : UserSettingsRepository {
    private val settingsFlow = MutableStateFlow(
        UserSettings(
            lastSelectedMode = initialMode,
            lastSelectedGroupId = initialGroupId,
        )
    )

    override fun observeSettings(): Flow<UserSettings> = settingsFlow.asStateFlow()

    override suspend fun getLastSelectedMode(): PairingMode = settingsFlow.value.lastSelectedMode

    override suspend fun setLastSelectedMode(mode: PairingMode) {
        settingsFlow.update { it.copy(lastSelectedMode = mode) }
    }

    override suspend fun getLastSelectedGroupId(): String? = settingsFlow.value.lastSelectedGroupId

    override suspend fun setLastSelectedGroupId(groupId: String?) {
        settingsFlow.update { it.copy(lastSelectedGroupId = groupId) }
    }
}
