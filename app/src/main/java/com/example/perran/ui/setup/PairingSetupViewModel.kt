package com.example.perran.ui.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.PairingMode
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel responsible for managing nodes selected for pairing and validating readiness to execute.
 */
class PairingSetupViewModel : ViewModel() {

    companion object {
        const val MIN_NODES_REQUIRED = 2
    }

    private val _uiState = MutableStateFlow(PairingSetupUiState())
    val uiState: StateFlow<PairingSetupUiState> = _uiState.asStateFlow()

    private val _navigationEvents = Channel<PairingSetupNavigationEvent>(Channel.BUFFERED)
    val navigationEvents = _navigationEvents.receiveAsFlow()

    /**
     * Sets the active pairing mode for this setup session.
     */
    fun setPairingMode(mode: PairingMode) {
        _uiState.update { current ->
            current.copy(mode = mode)
        }
    }

    /**
     * Adds a new node or updates an existing node in the pool.
     */
    fun upsertNode(node: Node) {
        _uiState.update { current ->
            val updatedNodes = current.nodes.toMutableList()
            val existingIndex = updatedNodes.indexOfFirst { it.id == node.id }
            if (existingIndex >= 0) {
                updatedNodes[existingIndex] = node
            } else {
                updatedNodes.add(node)
            }
            current.copy(
                nodes = updatedNodes,
                isGoEnabled = updatedNodes.size >= MIN_NODES_REQUIRED
            )
        }
    }

    /**
     * Populates initial nodes (useful for preview, testing, or restoring state).
     */
    fun setNodes(nodes: List<Node>) {
        _uiState.update { current ->
            current.copy(
                nodes = nodes,
                isGoEnabled = nodes.size >= MIN_NODES_REQUIRED
            )
        }
    }

    /**
     * Removes a node from the pairing pool and cleans up references from other nodes' exclusion lists.
     */
    fun removeNode(nodeId: String) {
        _uiState.update { current ->
            val filteredNodes = current.nodes
                .filterNot { it.id == nodeId }
                .map { node ->
                    if (node.exclusionIds.contains(nodeId)) {
                        node.copy(exclusionIds = node.exclusionIds - nodeId)
                    } else {
                        node
                    }
                }
            current.copy(
                nodes = filteredNodes,
                isGoEnabled = filteredNodes.size >= MIN_NODES_REQUIRED
            )
        }
    }

    /**
     * Clears all nodes from the pairing pool.
     */
    fun clearAllNodes() {
        _uiState.update { current ->
            current.copy(
                nodes = emptyList(),
                isGoEnabled = false
            )
        }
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

            is PairingSetupUserAction.ClickAddNode -> {
                viewModelScope.launch {
                    _navigationEvents.send(PairingSetupNavigationEvent.NavigateToAddNode)
                }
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
