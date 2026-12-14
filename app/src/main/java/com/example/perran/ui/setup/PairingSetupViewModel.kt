package com.example.perran.ui.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.pairing.PairingEngine
import com.example.perran.domain.pairing.PairingRequest
import com.example.perran.domain.repository.NodeRepository
import com.example.perran.domain.repository.UserSettingsRepository
import java.util.UUID
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel responsible for managing nodes selected for pairing,
 * syncing changes with [NodeRepository] and [UserSettingsRepository],
 * and evaluating pairing readiness via [PairingEngine].
 */
class PairingSetupViewModel(
    private val nodeRepository: NodeRepository,
    private val userSettingsRepository: UserSettingsRepository,
    private val pairingEngine: PairingEngine = PairingEngine.default(),
) : ViewModel() {

    companion object {
        fun factory(
            nodeRepository: NodeRepository,
            userSettingsRepository: UserSettingsRepository,
            pairingEngine: PairingEngine = PairingEngine.default(),
        ): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PairingSetupViewModel(
                        nodeRepository = nodeRepository,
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

    init {
        observeNodes()
    }

    private fun observeNodes() {
        viewModelScope.launch {
            nodeRepository.nodes.collect { persistedNodes ->
                _uiState.update { current ->
                    val request = PairingRequest(nodes = persistedNodes, mode = current.mode)
                    current.copy(
                        nodes = persistedNodes,
                        isGoEnabled = persistedNodes.size >= current.mode.minNodesRequired,
                        solvability = pairingEngine.checkSolvability(request),
                    )
                }
            }
        }
    }

    /**
     * Sets the active pairing mode for this setup session and persists it in user settings.
     */
    fun setPairingMode(mode: PairingMode) {
        _uiState.update { current ->
            val request = PairingRequest(nodes = current.nodes, mode = mode)
            current.copy(
                mode = mode,
                isGoEnabled = current.nodes.size >= mode.minNodesRequired,
                solvability = pairingEngine.checkSolvability(request),
            )
        }
        viewModelScope.launch {
            userSettingsRepository.setLastSelectedMode(mode)
        }
    }

    /**
     * Persists a new node or updates an existing node in the pairing pool.
     */
    fun upsertNode(node: Node) {
        viewModelScope.launch {
            nodeRepository.upsertNode(node)
        }
    }

    /**
     * Persists [node] and synchronizes mutual exclusions across affected peer nodes.
     */
    fun saveNode(
        node: Node,
        mutualExclusionIds: Set<String> = emptySet(),
        removedMutualExclusionIds: Set<String> = emptySet(),
    ) {
        viewModelScope.launch {
            nodeRepository.saveNodeWithMutualSync(
                node = node,
                mutualExclusionIds = mutualExclusionIds,
                removedMutualExclusionIds = removedMutualExclusionIds,
            )
        }
    }

    /**
     * Removes a node from the pairing pool and cleans up references from other nodes' exclusion lists.
     */
    fun removeNode(nodeId: String) {
        viewModelScope.launch {
            nodeRepository.removeNode(nodeId)
        }
    }

    /**
     * Clears all nodes from the pairing pool.
     */
    fun clearAllNodes() {
        viewModelScope.launch {
            nodeRepository.clearAllNodes()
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
