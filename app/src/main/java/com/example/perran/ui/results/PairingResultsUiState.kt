package com.example.perran.ui.results

import androidx.compose.runtime.Immutable
import com.example.perran.domain.model.NodePairing
import com.example.perran.domain.model.PairingMode

/**
 * Supported view layouts on the Results screen.
 */
enum class ResultsViewMode {
    ROW,
    NODE
}

/**
 * UI State for the Pairing Results screen.
 */
@Immutable
data class PairingResultsUiState(
    val mode: PairingMode = PairingMode.DEFAULT_MODE,
    val viewMode: ResultsViewMode = ResultsViewMode.ROW,
    val pairings: List<NodePairing> = emptyList(),
    val errorMessage: String? = null,
    val isRegenerating: Boolean = false
)

/**
 * User actions that can be triggered on the Results UI.
 */
sealed interface PairingResultsUserAction {
    data class SelectViewMode(val viewMode: ResultsViewMode) : PairingResultsUserAction
    data object Regenerate : PairingResultsUserAction
    data object Done : PairingResultsUserAction
    data object Back : PairingResultsUserAction
}

/**
 * One-time navigation events emitted by PairingResultsViewModel.
 */
sealed interface PairingResultsNavigationEvent {
    data object NavigateBack : PairingResultsNavigationEvent
    data object NavigateToDone : PairingResultsNavigationEvent
}
