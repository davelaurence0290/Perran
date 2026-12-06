package com.example.perran.ui.node

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.perran.domain.model.Node
import java.util.UUID
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel managing the creation or editing of a node and its pairing exclusions.
 * Supports continuous multi-node entry when creating new nodes.
 */
class NodeEditViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(NodeEditUiState())
    val uiState: StateFlow<NodeEditUiState> = _uiState.asStateFlow()

    private val _navigationEvents = Channel<NodeEditNavigationEvent>(Channel.BUFFERED)
    val navigationEvents = _navigationEvents.receiveAsFlow()

    private var isInitialized = false

    /**
     * Initializes the screen with either an existing node to edit or sets up a brand new node.
     */
    fun initialize(nodeToEdit: Node?, allPoolNodes: List<Node>) {
        if (isInitialized) return
        isInitialized = true

        if (nodeToEdit != null) {
            val otherNodes = allPoolNodes.filterNot { it.id == nodeToEdit.id }
            val detectedMutualIds = nodeToEdit.exclusionIds
                .filter { excludedId ->
                    otherNodes.any { it.id == excludedId && nodeToEdit.id in it.exclusionIds }
                }
                .toSet()

            _uiState.update { current ->
                current.copy(
                    nodeId = nodeToEdit.id,
                    isEditMode = true,
                    name = nodeToEdit.name,
                    selectedExclusionIds = nodeToEdit.exclusionIds,
                    mutualExclusionIds = detectedMutualIds,
                    initialMutualExclusionIds = detectedMutualIds,
                    availablePoolNodes = otherNodes,
                    isSaveEnabled = nodeToEdit.name.isNotBlank(),
                )
            }
        } else {
            _uiState.update { current ->
                current.copy(
                    nodeId = UUID.randomUUID().toString(),
                    isEditMode = false,
                    name = "",
                    selectedExclusionIds = emptySet(),
                    mutualExclusionIds = emptySet(),
                    initialMutualExclusionIds = emptySet(),
                    availablePoolNodes = allPoolNodes,
                    isSaveEnabled = false,
                )
            }
        }
    }

    /**
     * Keeps the exclusion candidate pool synchronized as new nodes are saved during continuous add mode.
     */
    fun updatePoolNodes(allPoolNodes: List<Node>) {
        if (!isInitialized) return
        _uiState.update { current ->
            val filtered = if (current.isEditMode) {
                allPoolNodes.filterNot { it.id == current.nodeId }
            } else {
                allPoolNodes
            }
            current.copy(availablePoolNodes = filtered)
        }
    }

    /**
     * Handles user actions dispatched from the UI.
     */
    fun onAction(action: NodeEditUserAction) {
        when (action) {
            is NodeEditUserAction.UpdateName -> {
                val rawName = action.name
                val isNotBlank = rawName.isNotBlank()
                _uiState.update { current ->
                    current.copy(
                        name = rawName,
                        nameError = if (!isNotBlank && current.name.isNotEmpty()) "Name cannot be blank" else null,
                        isSaveEnabled = isNotBlank,
                    )
                }
            }

            is NodeEditUserAction.UpdateSearchQuery -> {
                _uiState.update { current ->
                    current.copy(searchQuery = action.query)
                }
            }

            is NodeEditUserAction.ToggleExclusion -> {
                _uiState.update { current ->
                    val isCurrentlyExcluded = current.selectedExclusionIds.contains(action.nodeId)
                    val updatedExclusions = if (isCurrentlyExcluded) {
                        current.selectedExclusionIds - action.nodeId
                    } else {
                        current.selectedExclusionIds + action.nodeId
                    }
                    val updatedMutuals = if (isCurrentlyExcluded) {
                        current.mutualExclusionIds - action.nodeId
                    } else {
                        current.mutualExclusionIds
                    }
                    current.copy(
                        selectedExclusionIds = updatedExclusions,
                        mutualExclusionIds = updatedMutuals,
                    )
                }
            }

            is NodeEditUserAction.ToggleMutualExclusion -> {
                _uiState.update { current ->
                    val isCurrentlyExcluded = action.nodeId in current.selectedExclusionIds
                    val isCurrentlyMutual = action.nodeId in current.mutualExclusionIds

                    if (!isCurrentlyExcluded) {
                        // 1-tap: add exclusion and mark mutual simultaneously
                        current.copy(
                            selectedExclusionIds = current.selectedExclusionIds + action.nodeId,
                            mutualExclusionIds = current.mutualExclusionIds + action.nodeId,
                        )
                    } else if (isCurrentlyMutual) {
                        // Convert mutual exclusion back to a one-way exclusion
                        current.copy(
                            mutualExclusionIds = current.mutualExclusionIds - action.nodeId,
                        )
                    } else {
                        // Upgrade existing one-way exclusion to mutual
                        current.copy(
                            mutualExclusionIds = current.mutualExclusionIds + action.nodeId,
                        )
                    }
                }
            }

            is NodeEditUserAction.RemoveExclusion -> {
                _uiState.update { current ->
                    current.copy(
                        selectedExclusionIds = current.selectedExclusionIds - action.nodeId,
                        mutualExclusionIds = current.mutualExclusionIds - action.nodeId,
                    )
                }
            }

            is NodeEditUserAction.Save -> {
                val payload = buildSavePayloadOrNull() ?: return
                viewModelScope.launch {
                    _navigationEvents.send(
                        NodeEditNavigationEvent.NodeSavedAndExit(
                            node = payload.node,
                            mutualExclusionIds = payload.mutualExclusionIds,
                            removedMutualExclusionIds = payload.removedMutualExclusionIds,
                        )
                    )
                }
            }

            is NodeEditUserAction.SaveAndAddAnother -> {
                val payload = buildSavePayloadOrNull() ?: return
                viewModelScope.launch {
                    _navigationEvents.send(
                        NodeEditNavigationEvent.NodeSavedAndContinue(
                            node = payload.node,
                            mutualExclusionIds = payload.mutualExclusionIds,
                            removedMutualExclusionIds = payload.removedMutualExclusionIds,
                        )
                    )
                }
                _uiState.update { current ->
                    val updatedExistingPool = current.availablePoolNodes.map { peer ->
                        if (peer.id in payload.mutualExclusionIds) {
                            peer.copy(exclusionIds = peer.exclusionIds + payload.node.id)
                        } else {
                            peer
                        }
                    }
                    val updatedPool = (updatedExistingPool + payload.node).distinctBy { it.id }
                    current.copy(
                        nodeId = UUID.randomUUID().toString(),
                        name = "",
                        nameError = null,
                        selectedExclusionIds = emptySet(),
                        mutualExclusionIds = emptySet(),
                        initialMutualExclusionIds = emptySet(),
                        availablePoolNodes = updatedPool,
                        searchQuery = "",
                        isSaveEnabled = false,
                        addedCountInSession = current.addedCountInSession + 1,
                        formResetCount = current.formResetCount + 1,
                    )
                }
            }

            is NodeEditUserAction.DoneAdding -> {
                val payload = buildSavePayloadOrNull()
                viewModelScope.launch {
                    if (payload != null) {
                        _navigationEvents.send(
                            NodeEditNavigationEvent.NodeSavedAndExit(
                                node = payload.node,
                                mutualExclusionIds = payload.mutualExclusionIds,
                                removedMutualExclusionIds = payload.removedMutualExclusionIds,
                            )
                        )
                    } else {
                        _navigationEvents.send(NodeEditNavigationEvent.NavigateBack)
                    }
                }
            }

            is NodeEditUserAction.Cancel -> {
                viewModelScope.launch {
                    _navigationEvents.send(NodeEditNavigationEvent.NavigateBack)
                }
            }
        }
    }

    private fun buildSavePayloadOrNull(): SavePayload? {
        val state = _uiState.value
        val trimmedName = state.name.trim()
        if (trimmedName.isBlank()) return null

        val savedNode = Node(
            id = state.nodeId.ifBlank { UUID.randomUUID().toString() },
            name = trimmedName,
            exclusionIds = state.selectedExclusionIds,
        )
        val activeMutualIds = state.mutualExclusionIds.intersect(state.selectedExclusionIds)
        val removedMutualIds = state.initialMutualExclusionIds - activeMutualIds

        return SavePayload(
            node = savedNode,
            mutualExclusionIds = activeMutualIds,
            removedMutualExclusionIds = removedMutualIds,
        )
    }

    private data class SavePayload(
        val node: Node,
        val mutualExclusionIds: Set<String>,
        val removedMutualExclusionIds: Set<String>,
    )
}
