package com.example.perran.ui.setup

import androidx.compose.runtime.Immutable
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.NodeGroup
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.pairing.PairingConfig
import com.example.perran.domain.pairing.SolvabilityResult

/**
 * UI State for the Pairing Setup screen.
 */
@Immutable
data class PairingSetupUiState(
    val mode: PairingMode = PairingMode.DEFAULT_MODE,
    val groupSize: Int = PairingConfig.Mutual.DEFAULT_GROUP_SIZE,
    val savedGroups: List<NodeGroup> = emptyList(),
    val activeGroupId: String? = null,
    val nodes: List<Node> = emptyList(),
    val quickAddName: String = "",
    val isGoEnabled: Boolean = false,
    val solvability: SolvabilityResult = SolvabilityResult.Solvable,
) {
    /**
     * Currently active [NodeGroup], or null when editing the unsaved pool.
     */
    val activeGroup: NodeGroup?
        get() = activeGroupId?.let { id -> savedGroups.firstOrNull { it.id == id } }

    /**
     * Minimum number of nodes required by the active [mode] and [groupSize].
     */
    val minNodesRequired: Int
        get() = when (mode) {
            PairingMode.TARGET -> mode.minNodesRequired
            PairingMode.MUTUAL -> groupSize
        }

    /**
     * Mode-specific [PairingConfig] built from the current setup options.
     */
    val pairingConfig: PairingConfig
        get() = when (mode) {
            PairingMode.TARGET -> PairingConfig.Target
            PairingMode.MUTUAL -> PairingConfig.Mutual(groupSize = groupSize)
        }

    /**
     * True when the node count satisfies the group-size divisibility requirement for [PairingMode.MUTUAL].
     */
    val isPoolMultipleOfGroupSize: Boolean
        get() = mode != PairingMode.MUTUAL || (nodes.isNotEmpty() && nodes.size % groupSize == 0)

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
    data class UpdateGroupSize(val groupSize: Int) : PairingSetupUserAction
    data class SelectGroup(val groupId: String?) : PairingSetupUserAction
    data class SavePoolAsNewGroup(val name: String) : PairingSetupUserAction
    data class CreateNewEmptyGroup(val name: String) : PairingSetupUserAction
    data class RenameActiveGroup(val newName: String) : PairingSetupUserAction
    data object DeleteActiveGroup : PairingSetupUserAction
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
