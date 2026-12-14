package com.example.perran.ui.node

import androidx.compose.runtime.Immutable
import com.example.perran.domain.model.Node

/**
 * UI State representing the New / Edit Node screen.
 */
@Immutable
data class NodeEditUiState(
    val nodeId: String = "",
    val isEditMode: Boolean = false,
    val isEditingName: Boolean = false,
    val name: String = "",
    val nameError: String? = null,
    val selectedExclusionIds: Set<String> = emptySet(),
    val mutualExclusionIds: Set<String> = emptySet(),
    val initialMutualExclusionIds: Set<String> = emptySet(),
    val availablePoolNodes: List<Node> = emptyList(),
    val searchQuery: String = "",
    val isSaveEnabled: Boolean = false,
    val addedCountInSession: Int = 0,
    val formResetCount: Int = 0,
) {
    /**
     * Resolves the list of [Node] objects currently selected as exclusions.
     */
    val selectedExclusionNodes: List<Node>
        get() = availablePoolNodes.filter { it.id in selectedExclusionIds }

    /**
     * Returns available pool nodes filtered by the user's active search query.
     */
    val filteredSearchResults: List<Node>
        get() = if (searchQuery.isBlank()) {
            availablePoolNodes
        } else {
            availablePoolNodes.filter { it.name.contains(searchQuery.trim(), ignoreCase = true) }
        }

    /**
     * Returns true when [nodeId] is excluded mutually with the current node.
     */
    fun isMutualExclusion(nodeId: String): Boolean {
        return nodeId in selectedExclusionIds && nodeId in mutualExclusionIds
    }
}

/**
 * User actions that can be triggered from the Node Edit UI.
 */
sealed interface NodeEditUserAction {
    data class UpdateName(val name: String) : NodeEditUserAction
    data class SelectNodeToEdit(val nodeId: String) : NodeEditUserAction
    data object StartEditingName : NodeEditUserAction
    data object FinishEditingName : NodeEditUserAction
    data class UpdateSearchQuery(val query: String) : NodeEditUserAction
    data class ToggleExclusion(val nodeId: String) : NodeEditUserAction
    data class ToggleMutualExclusion(val nodeId: String) : NodeEditUserAction
    data class RemoveExclusion(val nodeId: String) : NodeEditUserAction
    data object DoneEditing : NodeEditUserAction
    data object SaveAndAddAnother : NodeEditUserAction
    data object DoneAdding : NodeEditUserAction
    data object Cancel : NodeEditUserAction
}

/**
 * One-off navigation events emitted by [NodeEditViewModel].
 */
sealed interface NodeEditNavigationEvent {
    data class NodeSavedAndContinue(
        val node: Node,
        val mutualExclusionIds: Set<String> = emptySet(),
        val removedMutualExclusionIds: Set<String> = emptySet(),
    ) : NodeEditNavigationEvent

    data class NodeSavedAndExit(
        val node: Node,
        val mutualExclusionIds: Set<String> = emptySet(),
        val removedMutualExclusionIds: Set<String> = emptySet(),
    ) : NodeEditNavigationEvent

    data object NavigateBack : NodeEditNavigationEvent
}
