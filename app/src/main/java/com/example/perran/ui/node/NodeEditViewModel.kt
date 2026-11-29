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
            _uiState.update { current ->
                current.copy(
                    nodeId = nodeToEdit.id,
                    isEditMode = true,
                    name = nodeToEdit.name,
                    selectedExclusionIds = nodeToEdit.exclusionIds,
                    availablePoolNodes = allPoolNodes.filterNot { it.id == nodeToEdit.id },
                    isSaveEnabled = nodeToEdit.name.isNotBlank()
                )
            }
        } else {
            _uiState.update { current ->
                current.copy(
                    nodeId = UUID.randomUUID().toString(),
                    isEditMode = false,
                    name = "",
                    selectedExclusionIds = emptySet(),
                    availablePoolNodes = allPoolNodes,
                    isSaveEnabled = false
                )
            }
        }
    }

    /**
     * Handles user actions dispatched from the UI.
     */
    fun onAction(action: NodeEditUserAction) {
        when (action) {
            is NodeEditUserAction.UpdateName -> {
                val trimmed = action.name
                val isNotBlank = trimmed.isNotBlank()
                _uiState.update { current ->
                    current.copy(
                        name = trimmed,
                        nameError = if (!isNotBlank && current.name.isNotEmpty()) "Name cannot be blank" else null,
                        isSaveEnabled = isNotBlank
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
                    val updatedExclusions = if (current.selectedExclusionIds.contains(action.nodeId)) {
                        current.selectedExclusionIds - action.nodeId
                    } else {
                        current.selectedExclusionIds + action.nodeId
                    }
                    current.copy(selectedExclusionIds = updatedExclusions)
                }
            }

            is NodeEditUserAction.RemoveExclusion -> {
                _uiState.update { current ->
                    current.copy(selectedExclusionIds = current.selectedExclusionIds - action.nodeId)
                }
            }

            is NodeEditUserAction.Save -> {
                val state = _uiState.value
                val trimmedName = state.name.trim()
                if (trimmedName.isNotBlank()) {
                    val savedNode = Node(
                        id = state.nodeId.ifBlank { UUID.randomUUID().toString() },
                        name = trimmedName,
                        exclusionIds = state.selectedExclusionIds
                    )
                    viewModelScope.launch {
                        _navigationEvents.send(NodeEditNavigationEvent.NodeSaved(savedNode))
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
}
