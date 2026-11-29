package com.example.perran.ui.setup

import androidx.compose.runtime.Immutable
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.PairingMode

/**
 * UI State for the Pairing Setup screen.
 */
@Immutable
data class PairingSetupUiState(
    val mode: PairingMode = PairingMode.DEFAULT_MODE,
    val nodes: List<Node> = emptyList(),
    val isGoEnabled: Boolean = false
) {
    /**
     * Map of nodeId to nodeName for resolving human-readable exclusion names.
     */
    val nodeNamesMap: Map<String, String>
        get() = nodes.associate { it.id to it.name }
}

/**
 * User actions that can be triggered on the Pairing Setup screen.
 */
sealed interface PairingSetupUserAction {
    data object ClickBack : PairingSetupUserAction
    data object ClickAddNode : PairingSetupUserAction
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
