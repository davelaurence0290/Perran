package com.example.perran.ui.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.NodeGroup
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.pairing.PairingConfig
import com.example.perran.domain.pairing.PairingEngine
import com.example.perran.domain.pairing.PairingRequest
import com.example.perran.domain.repository.NodeGroupRepository
import com.example.perran.domain.repository.UserSettingsRepository
import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel responsible for managing nodes selected for pairing,
 * managing saved [NodeGroup] pools via [NodeGroupRepository],
 * syncing preferences with [UserSettingsRepository],
 * and evaluating pairing readiness via [PairingEngine].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PairingSetupViewModel(
    private val nodeGroupRepository: NodeGroupRepository,
    private val userSettingsRepository: UserSettingsRepository,
    private val pairingEngine: PairingEngine = PairingEngine.default(),
) : ViewModel() {

    companion object {
        fun factory(
            nodeGroupRepository: NodeGroupRepository,
            userSettingsRepository: UserSettingsRepository,
            pairingEngine: PairingEngine = PairingEngine.default(),
        ): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PairingSetupViewModel(
                        nodeGroupRepository = nodeGroupRepository,
                        userSettingsRepository = userSettingsRepository,
                        pairingEngine = pairingEngine,
                    ) as T
                }
            }
        }
    }

    private val _uiState = MutableStateFlow(PairingSetupUiState())
    val uiState: StateFlow<PairingSetupUiState> = _uiState.asStateFlow()

    private val _navigationEvents = Channel<PairingSetupNavigationEvent>(Channel.BUFFERED)
    val navigationEvents = _navigationEvents.receiveAsFlow()

    private val activeGroupIdFlow = MutableStateFlow<String?>(null)
    private val hasLoadedSavedGroup = MutableStateFlow(false)

    init {
        loadSavedGroupPreference()
        observeGroupsAndActivePool()
    }

    private fun loadSavedGroupPreference() {
        viewModelScope.launch {
            val savedGroupId = userSettingsRepository.getLastSelectedGroupId()
            val resolvedGroupId = if (
                savedGroupId != null && nodeGroupRepository.getGroupById(savedGroupId) != null
            ) {
                savedGroupId
            } else {
                if (savedGroupId != null) {
                    userSettingsRepository.setLastSelectedGroupId(null)
                }
                null
            }
            activeGroupIdFlow.value = resolvedGroupId
            hasLoadedSavedGroup.value = true
        }
    }

    private fun observeGroupsAndActivePool() {
        viewModelScope.launch {
            combine(
                hasLoadedSavedGroup,
                activeGroupIdFlow,
                nodeGroupRepository.groups,
            ) { loaded, activeGroupId, groups ->
                Triple(loaded, activeGroupId, groups)
            }
                .filter { (loaded, _, _) -> loaded }
                .flatMapLatest { (_, activeGroupId, groups) ->
                    nodeGroupRepository.observeNodesInGroup(activeGroupId).map { persistedNodes ->
                        Triple(activeGroupId, groups, persistedNodes)
                    }
                }
                .collect { (activeGroupId, groups, persistedNodes) ->
                    _uiState.update { current ->
                        buildUpdatedState(
                            current = current,
                            nodes = persistedNodes,
                            savedGroups = groups,
                            activeGroupId = activeGroupId,
                        )
                    }
                }
        }
    }

    private fun buildUpdatedState(
        current: PairingSetupUiState,
        nodes: List<Node> = current.nodes,
        mode: PairingMode = current.mode,
        groupSize: Int = current.groupSize,
        savedGroups: List<NodeGroup> = current.savedGroups,
        activeGroupId: String? = current.activeGroupId,
    ): PairingSetupUiState {
        val normalizedGroupSize = groupSize.coerceAtLeast(PairingConfig.Mutual.MIN_GROUP_SIZE)
        val config = when (mode) {
            PairingMode.TARGET -> PairingConfig.Target
            PairingMode.MUTUAL -> PairingConfig.Mutual(groupSize = normalizedGroupSize)
        }
        val isGoEnabled = when (mode) {
            PairingMode.TARGET -> nodes.size >= mode.minNodesRequired
            PairingMode.MUTUAL -> nodes.size >= normalizedGroupSize && nodes.size % normalizedGroupSize == 0
        }
        val request = PairingRequest(
            nodes = nodes,
            mode = mode,
            config = config,
        )
        return current.copy(
            mode = mode,
            groupSize = normalizedGroupSize,
            savedGroups = savedGroups,
            activeGroupId = activeGroupId,
            nodes = nodes,
            isGoEnabled = isGoEnabled,
            solvability = pairingEngine.checkSolvability(request),
        )
    }

    /**
     * Sets the active pairing mode for this setup session and persists it in user settings.
     */
    fun setPairingMode(mode: PairingMode) {
        _uiState.update { current ->
            buildUpdatedState(
                current = current,
                mode = mode,
            )
        }
        viewModelScope.launch {
            userSettingsRepository.setLastSelectedMode(mode)
        }
    }

    /**
     * Persists a new node or updates an existing node in the active pool or group.
     */
    fun upsertNode(node: Node) {
        val targetGroupId = activeGroupIdFlow.value
        viewModelScope.launch {
            nodeGroupRepository.upsertNodeInGroup(
                node = node,
                groupId = targetGroupId,
            )
        }
    }

    /**
     * Persists [node] in the active pool or group and synchronizes mutual exclusions across peer nodes.
     */
    fun saveNode(
        node: Node,
        mutualExclusionIds: Set<String> = emptySet(),
        removedMutualExclusionIds: Set<String> = emptySet(),
    ) {
        val targetGroupId = activeGroupIdFlow.value
        viewModelScope.launch {
            nodeGroupRepository.saveNodeWithMutualSyncInGroup(
                node = node,
                groupId = targetGroupId,
                mutualExclusionIds = mutualExclusionIds,
                removedMutualExclusionIds = removedMutualExclusionIds,
            )
        }
    }

    /**
     * Removes a node from the active pool or group and cleans up peer exclusion references.
     */
    fun removeNode(nodeId: String) {
        val targetGroupId = activeGroupIdFlow.value
        viewModelScope.launch {
            nodeGroupRepository.removeNodeFromGroup(
                nodeId = nodeId,
                groupId = targetGroupId,
            )
        }
    }

    /**
     * Clears all nodes from the active pool or group without deleting the group itself.
     */
    fun clearAllNodes() {
        val targetGroupId = activeGroupIdFlow.value
        viewModelScope.launch {
            nodeGroupRepository.clearNodesInGroup(targetGroupId)
        }
    }

    private fun selectGroup(groupId: String?) {
        activeGroupIdFlow.value = groupId
        viewModelScope.launch {
            userSettingsRepository.setLastSelectedGroupId(groupId)
        }
    }

    private fun savePoolAsNewGroup(name: String) {
        val trimmedName = name.trim()
        if (trimmedName.isBlank()) return

        val currentGroupId = activeGroupIdFlow.value
        val currentNodes = _uiState.value.nodes
        viewModelScope.launch {
            val createdGroup = if (currentGroupId == null) {
                nodeGroupRepository.saveUnsavedPoolAsGroup(trimmedName)
            } else {
                nodeGroupRepository.cloneNodesIntoNewGroup(trimmedName, currentNodes)
            }
            activeGroupIdFlow.value = createdGroup.id
            userSettingsRepository.setLastSelectedGroupId(createdGroup.id)
        }
    }

    private fun createNewEmptyGroup(name: String) {
        val trimmedName = name.trim()
        if (trimmedName.isBlank()) return

        viewModelScope.launch {
            val createdGroup = nodeGroupRepository.createEmptyGroup(trimmedName)
            activeGroupIdFlow.value = createdGroup.id
            userSettingsRepository.setLastSelectedGroupId(createdGroup.id)
        }
    }

    private fun renameActiveGroup(newName: String) {
        val targetGroupId = activeGroupIdFlow.value ?: return
        val trimmedName = newName.trim()
        if (trimmedName.isBlank()) return

        viewModelScope.launch {
            nodeGroupRepository.renameGroup(groupId = targetGroupId, newName = trimmedName)
        }
    }

    private fun deleteActiveGroup() {
        val targetGroupId = activeGroupIdFlow.value ?: return
        activeGroupIdFlow.value = null
        viewModelScope.launch {
            userSettingsRepository.setLastSelectedGroupId(null)
            nodeGroupRepository.deleteGroup(targetGroupId)
        }
    }

    private fun submitQuickAddNode() {
        val trimmedName = _uiState.value.quickAddName.trim()
        if (trimmedName.isBlank()) return

        _uiState.update { current ->
            current.copy(quickAddName = "")
        }

        val newNode = Node(
            id = UUID.randomUUID().toString(),
            name = trimmedName,
        )
        upsertNode(newNode)
    }

    /**
     * Dispatches user actions.
     */
    fun onAction(action: PairingSetupUserAction) {
        when (action) {
            is PairingSetupUserAction.ClickBack -> {
                viewModelScope.launch {
                    _navigationEvents.send(PairingSetupNavigationEvent.NavigateBack)
                }
            }

            is PairingSetupUserAction.UpdateGroupSize -> {
                _uiState.update { current ->
                    buildUpdatedState(
                        current = current,
                        groupSize = action.groupSize,
                    )
                }
            }

            is PairingSetupUserAction.SelectGroup -> {
                selectGroup(action.groupId)
            }

            is PairingSetupUserAction.SavePoolAsNewGroup -> {
                savePoolAsNewGroup(action.name)
            }

            is PairingSetupUserAction.CreateNewEmptyGroup -> {
                createNewEmptyGroup(action.name)
            }

            is PairingSetupUserAction.RenameActiveGroup -> {
                renameActiveGroup(action.newName)
            }

            is PairingSetupUserAction.DeleteActiveGroup -> {
                deleteActiveGroup()
            }

            is PairingSetupUserAction.ClickAddNode -> {
                viewModelScope.launch {
                    _navigationEvents.send(PairingSetupNavigationEvent.NavigateToAddNode)
                }
            }

            is PairingSetupUserAction.UpdateQuickAddName -> {
                _uiState.update { current ->
                    current.copy(quickAddName = action.name)
                }
            }

            is PairingSetupUserAction.SubmitQuickAddNode -> {
                submitQuickAddNode()
            }

            is PairingSetupUserAction.ClickEditNode -> {
                viewModelScope.launch {
                    _navigationEvents.send(PairingSetupNavigationEvent.NavigateToEditNode(action.nodeId))
                }
            }

            is PairingSetupUserAction.RemoveNode -> {
                removeNode(action.nodeId)
            }

            is PairingSetupUserAction.ClearAllNodes -> {
                clearAllNodes()
            }

            is PairingSetupUserAction.ClickGo -> {
                if (_uiState.value.isGoEnabled) {
                    val mode = _uiState.value.mode
                    viewModelScope.launch {
                        _navigationEvents.send(PairingSetupNavigationEvent.NavigateToResults(mode))
                    }
                }
            }
        }
    }
}
