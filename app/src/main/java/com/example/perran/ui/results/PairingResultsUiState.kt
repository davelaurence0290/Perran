package com.example.perran.ui.results

import androidx.compose.runtime.Immutable
import com.example.perran.domain.model.NodePairing
import com.example.perran.domain.model.PairingAssignment
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.model.PairingResult
import com.example.perran.domain.model.ResultsViewMode
import com.example.perran.domain.pairing.SolvabilityResult

/**
 * UI State for the Pairing Results screen.
 */
@Immutable
data class PairingResultsUiState(
    val mode: PairingMode = PairingMode.DEFAULT_MODE,
    val viewMode: ResultsViewMode = ResultsViewMode.DEFAULT_VIEW_MODE,
    val availableViewModes: List<ResultsViewMode> = mode.supportedViewModes,
    val result: PairingResult? = null,
    val solvabilityError: SolvabilityResult.Unsolvable? = null,
    val errorMessage: String? = null,
    val isRegenerating: Boolean = false,
    val isSavedResultView: Boolean = false,
    val savedResultName: String? = null,
    val isSaveDialogVisible: Boolean = false,
) {
    /**
     * All generated assignments regardless of pairing mode.
     */
    val assignments: List<PairingAssignment>
        get() = result?.assignments.orEmpty()

    /**
     * Convenience view of directed pairings when running Target Mode.
     */
    val pairings: List<NodePairing>
        get() = result?.directedPairings.orEmpty()

    /**
     * Whether the current live run can be saved.
     */
    val canSaveResult: Boolean
        get() = !isSavedResultView && errorMessage == null && assignments.isNotEmpty()
}

/**
 * User actions that can be triggered on the Results UI.
 */
sealed interface PairingResultsUserAction {
    data class SelectViewMode(val viewMode: ResultsViewMode) : PairingResultsUserAction
    data object Regenerate : PairingResultsUserAction
    data object OpenSaveDialog : PairingResultsUserAction
    data object DismissSaveDialog : PairingResultsUserAction
    data class SaveResult(val name: String) : PairingResultsUserAction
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
