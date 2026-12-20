package com.example.perran.testing

import com.example.perran.data.local.dao.NodeDao
import com.example.perran.data.local.dao.NodeGroupDao
import com.example.perran.data.local.dao.SavedResultDao
import com.example.perran.data.local.dao.UserSettingsDao
import com.example.perran.data.local.entity.NodeEntity
import com.example.perran.data.local.entity.NodeGroupEntity
import com.example.perran.data.local.entity.NodeGroupMemberEntity
import com.example.perran.data.local.entity.SavedResultEntity
import com.example.perran.data.local.entity.SavedResultParticipantEntity
import com.example.perran.data.local.entity.UserSettingsEntity
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.NodeGroup
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.model.PairingResult
import com.example.perran.domain.model.SavedResultSummary
import com.example.perran.domain.model.UserSettings
import com.example.perran.domain.repository.NodeGroupRepository
import com.example.perran.domain.repository.NodeRepository
import com.example.perran.domain.repository.SavedResultRepository
import com.example.perran.domain.repository.UserSettingsRepository
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Shared in-memory Room table state for testing cross-DAO interactions
 * between [FakeNodeGroupDao] and [FakeSavedResultDao] (e.g., non-cascade node retention).
 */
class FakeDatabaseState {
    val groupsStore = MutableStateFlow<List<NodeGroupEntity>>(emptyList())
    val nodesStore = MutableStateFlow<List<NodeEntity>>(emptyList())
    val membersStore = MutableStateFlow<List<NodeGroupMemberEntity>>(emptyList())
    val savedResultsStore = MutableStateFlow<List<SavedResultEntity>>(emptyList())
    val savedParticipantsStore = MutableStateFlow<List<SavedResultParticipantEntity>>(emptyList())
}

/**
 * In-memory fake implementation of [NodeDao] for deterministic repository unit tests.
 */
class FakeNodeDao : NodeDao {
    private val store = MutableStateFlow<List<NodeEntity>>(emptyList())

    override fun getAllNodes(): Flow<List<NodeEntity>> {
        return store.map { list -> list.filterNot { it.isArchived }.sortedBy { it.createdAtEpoch } }
    }

    override suspend fun getAllNodesDirectly(): List<NodeEntity> {
        return store.value.filterNot { it.isArchived }.sortedBy { it.createdAtEpoch }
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
class FakeNodeGroupDao(
    private val state: FakeDatabaseState = FakeDatabaseState(),
) : NodeGroupDao {

    override fun observeAllGroups(): Flow<List<NodeGroupEntity>> {
        return state.groupsStore.map { list -> list.sortedBy { it.createdAtEpoch } }
    }

    override suspend fun getGroupById(groupId: String): NodeGroupEntity? {
        return state.groupsStore.value.firstOrNull { it.id == groupId }
    }

    override suspend fun upsertGroup(group: NodeGroupEntity) {
        state.groupsStore.update { current ->
            val mutable = current.toMutableList()
            val idx = mutable.indexOfFirst { it.id == group.id }
            if (idx >= 0) mutable[idx] = group else mutable.add(group)
            mutable
        }
    }

    override suspend fun updateGroupName(groupId: String, name: String) {
        state.groupsStore.update { current ->
            current.map { if (it.id == groupId) it.copy(name = name) else it }
        }
    }

    override suspend fun deleteGroupDirectly(groupId: String) {
        state.groupsStore.update { current -> current.filterNot { it.id == groupId } }
        state.membersStore.update { current -> current.filterNot { it.groupId == groupId } }
    }

    override fun observeNodesForGroup(groupId: String): Flow<List<NodeEntity>> {
        return combine(state.nodesStore, state.membersStore) { nodes, members ->
            val nodesById = nodes.filterNot { it.isArchived }.associateBy { it.id }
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
        return combine(state.nodesStore, state.membersStore) { nodes, members ->
            val groupedNodeIds = members.map { it.nodeId }.toSet()
            nodes
                .filter { !it.isArchived && it.id !in groupedNodeIds }
                .sortedBy { it.createdAtEpoch }
        }
    }

    override suspend fun getNodesForGroupDirectly(groupId: String): List<NodeEntity> {
        val nodesById = state.nodesStore.value.filterNot { it.isArchived }.associateBy { it.id }
        return state.membersStore.value
            .filter { it.groupId == groupId }
            .sortedWith(
                compareBy<NodeGroupMemberEntity> { it.addedAtEpoch }
                    .thenBy { nodesById[it.nodeId]?.createdAtEpoch ?: 0L }
            )
            .mapNotNull { nodesById[it.nodeId] }
    }

    override suspend fun getUngroupedNodesDirectly(): List<NodeEntity> {
        val groupedNodeIds = state.membersStore.value.map { it.nodeId }.toSet()
        return state.nodesStore.value
            .filter { !it.isArchived && it.id !in groupedNodeIds }
            .sortedBy { it.createdAtEpoch }
    }

    override suspend fun getNodeRecordById(nodeId: String): NodeEntity? {
        return state.nodesStore.value.firstOrNull { it.id == nodeId }
    }

    override suspend fun upsertNodeRecord(node: NodeEntity) {
        state.nodesStore.update { current ->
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
        state.nodesStore.update { current -> current.filterNot { it.id == nodeId } }
        state.membersStore.update { current -> current.filterNot { it.nodeId == nodeId } }
    }

    override suspend fun archiveNodeRecord(nodeId: String) {
        state.nodesStore.update { current ->
            current.map { if (it.id == nodeId) it.copy(isArchived = true) else it }
        }
    }

    override suspend fun archiveAllUngroupedReferencedNodes() {
        val groupedNodeIds = state.membersStore.value.map { it.nodeId }.toSet()
        val referencedNodeIds = state.savedParticipantsStore.value.map { it.nodeId }.toSet()
        state.nodesStore.update { current ->
            current.map { node ->
                if (!node.isArchived && node.id !in groupedNodeIds && node.id in referencedNodeIds) {
                    node.copy(isArchived = true)
                } else {
                    node
                }
            }
        }
    }

    override suspend fun deleteAllUnreferencedUngroupedNodes() {
        val groupedNodeIds = state.membersStore.value.map { it.nodeId }.toSet()
        val referencedNodeIds = state.savedParticipantsStore.value.map { it.nodeId }.toSet()
        state.nodesStore.update { current ->
            current.filter { node ->
                node.id in groupedNodeIds || node.id in referencedNodeIds
            }
        }
    }

    override suspend fun insertGroupMember(member: NodeGroupMemberEntity) {
        state.membersStore.update { current ->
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
        state.membersStore.update { current ->
            current.filterNot { it.groupId == groupId && it.nodeId == nodeId }
        }
    }

    override suspend fun deleteAllMembersForGroup(groupId: String) {
        state.membersStore.update { current -> current.filterNot { it.groupId == groupId } }
    }

    override suspend fun countGroupsForNode(nodeId: String): Int {
        return state.membersStore.value.count { it.nodeId == nodeId }
    }

    override suspend fun countSavedResultReferences(nodeId: String): Int {
        return state.savedParticipantsStore.value.count { it.nodeId == nodeId }
    }
}

/**
 * In-memory fake implementation of [SavedResultDao] sharing [FakeDatabaseState].
 */
class FakeSavedResultDao(
    private val state: FakeDatabaseState = FakeDatabaseState(),
) : SavedResultDao {

    override fun observeAllSavedResults(): Flow<List<SavedResultEntity>> {
        return state.savedResultsStore.map { list -> list.sortedByDescending { it.createdAtEpoch } }
    }

    override suspend fun getSavedResultById(resultId: String): SavedResultEntity? {
        return state.savedResultsStore.value.firstOrNull { it.id == resultId }
    }

    override suspend fun getParticipantsForResult(resultId: String): List<SavedResultParticipantEntity> {
        return state.savedParticipantsStore.value
            .filter { it.resultId == resultId }
            .sortedWith(compareBy<SavedResultParticipantEntity> { it.assignmentIndex }.thenBy { it.memberOrder })
    }

    override suspend fun getParticipantNodeIdsForResult(resultId: String): List<String> {
        return state.savedParticipantsStore.value
            .filter { it.resultId == resultId }
            .map { it.nodeId }
            .distinct()
    }

    override suspend fun insertMissingNodes(nodes: List<NodeEntity>) {
        state.nodesStore.update { current ->
            val existingIds = current.map { it.id }.toSet()
            current + nodes.filter { it.id !in existingIds }
        }
    }

    override suspend fun upsertSavedResult(result: SavedResultEntity) {
        state.savedResultsStore.update { current ->
            val mutable = current.toMutableList()
            val idx = mutable.indexOfFirst { it.id == result.id }
            if (idx >= 0) mutable[idx] = result else mutable.add(result)
            mutable
        }
    }

    override suspend fun insertParticipants(participants: List<SavedResultParticipantEntity>) {
        state.savedParticipantsStore.update { current ->
            val remaining = current.filterNot { existing ->
                participants.any {
                    it.resultId == existing.resultId &&
                        it.assignmentIndex == existing.assignmentIndex &&
                        it.memberOrder == existing.memberOrder
                }
            }
            remaining + participants
        }
    }

    override suspend fun updateSavedResultName(resultId: String, name: String) {
        state.savedResultsStore.update { current ->
            current.map { if (it.id == resultId) it.copy(name = name) else it }
        }
    }

    override suspend fun deleteSavedResultDirectly(resultId: String) {
        state.savedResultsStore.update { current -> current.filterNot { it.id == resultId } }
        state.savedParticipantsStore.update { current -> current.filterNot { it.resultId == resultId } }
    }

    override suspend fun deleteNodeIfArchivedAndUnreferenced(nodeId: String) {
        val isGrouped = state.membersStore.value.any { it.nodeId == nodeId }
        val isInSavedResult = state.savedParticipantsStore.value.any { it.nodeId == nodeId }
        if (!isGrouped && !isInSavedResult) {
            state.nodesStore.update { current ->
                current.filterNot { it.id == nodeId && it.isArchived }
            }
        }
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
 * In-memory fake [SavedResultRepository] for ViewModel unit tests.
 */
class FakeSavedResultRepository : SavedResultRepository {
    private val summaries = MutableStateFlow<List<SavedResultSummary>>(emptyList())
    private val resultsById = mutableMapOf<String, PairingResult>()

    override val savedResults: Flow<List<SavedResultSummary>> = summaries.asStateFlow()

    override suspend fun getSavedResultById(resultId: String): PairingResult? {
        return resultsById[resultId]
    }

    override suspend fun saveResult(
        name: String,
        result: PairingResult,
        groupSize: Int,
    ): SavedResultSummary {
        val trimmedName = name.trim()
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val savedResult = result.copy(
            id = id,
            generatedAtEpochMillis = now,
            label = trimmedName,
        )
        val summary = SavedResultSummary(
            id = id,
            name = trimmedName,
            mode = result.mode,
            groupSize = groupSize,
            assignmentCount = result.assignments.size,
            createdAtEpochMillis = now,
        )
        resultsById[id] = savedResult
        summaries.update { current -> listOf(summary) + current }
        return summary
    }

    override suspend fun renameSavedResult(resultId: String, newName: String) {
        val trimmedName = newName.trim()
        summaries.update { current ->
            current.map { if (it.id == resultId) it.copy(name = trimmedName) else it }
        }
        resultsById[resultId]?.let { existing ->
            resultsById[resultId] = existing.copy(label = trimmedName)
        }
    }

    override suspend fun deleteSavedResult(resultId: String) {
        summaries.update { current -> current.filterNot { it.id == resultId } }
        resultsById.remove(resultId)
    }

    fun seedSavedResult(summary: SavedResultSummary, result: PairingResult) {
        resultsById[summary.id] = result.copy(id = summary.id, label = summary.name)
        summaries.update { current -> listOf(summary) + current }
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
