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
    val name: String = "",
    val nameError: String? = null,
    val selectedExclusionIds: Set<String> = emptySet(),
    val availablePoolNodes: List<Node> = emptyList(),
    val searchQuery: String = "",
    val isSaveEnabled: Boolean = false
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
}

/**
 * User actions that can be triggered from the Node Edit UI.
 */
sealed interface NodeEditUserAction {
    data class UpdateName(val name: String) : NodeEditUserAction
    data class UpdateSearchQuery(val query: String) : NodeEditUserAction
    data class ToggleExclusion(val nodeId: String) : NodeEditUserAction
    data class RemoveExclusion(val nodeId: String) : NodeEditUserAction
    data object Save : NodeEditUserAction
    data object Cancel : NodeEditUserAction
}

/**
 * One-off navigation events emitted by [NodeEditViewModel].
 */
sealed interface NodeEditNavigationEvent {
    data class NodeSaved(val node: Node) : NodeEditNavigationEvent
    data object NavigateBack : NodeEditNavigationEvent
}
