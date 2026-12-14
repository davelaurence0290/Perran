package com.example.perran.ui.setup

import androidx.compose.runtime.Immutable
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.pairing.SolvabilityResult

/**
 * UI State for the Pairing Setup screen.
 */
@Immutable
data class PairingSetupUiState(
    val mode: PairingMode = PairingMode.DEFAULT_MODE,
    val nodes: List<Node> = emptyList(),
    val quickAddName: String = "",
    val isGoEnabled: Boolean = false,
    val solvability: SolvabilityResult = SolvabilityResult.Solvable,
) {
    /**
     * Minimum number of nodes required by the active [mode].
     */
    val minNodesRequired: Int
        get() = mode.minNodesRequired

    /**
     * Map of nodeId to [Node] for resolving exclusion names and mutual relationships.
     */
    val nodesById: Map<String, Node>
        get() = nodes.associateBy { it.id }

    /**
     * True when the inline quick-add input has a non-blank name ready to submit.
     */
    val isQuickAddSubmittable: Boolean
        get() = quickAddName.isNotBlank()
}

/**
 * User actions that can be triggered on the Pairing Setup screen.
 */
sealed interface PairingSetupUserAction {
    data object ClickBack : PairingSetupUserAction
    data object ClickAddNode : PairingSetupUserAction
    data class UpdateQuickAddName(val name: String) : PairingSetupUserAction
    data object SubmitQuickAddNode : PairingSetupUserAction
    data class ClickEditNode(val nodeId: String) : PairingSetupUserAction
    data class RemoveNode(val nodeId: String) : PairingSetupUserAction
    data object ClearAllNodes : PairingSetupUserAction
    data object ClickGo : PairingSetupUserAction
}

/**
 * Navigation side effects emitted by the PairingSetupViewModel.
 */
sealed interface PairingSetupNavigationEvent {
    data object NavigateBack : PairingSetupNavigationEvent
    data object NavigateToAddNode : PairingSetupNavigationEvent
    data class NavigateToEditNode(val nodeId: String) : PairingSetupNavigationEvent
    data class NavigateToResults(val mode: PairingMode) : PairingSetupNavigationEvent
}
