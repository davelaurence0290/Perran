package com.example.perran.ui.saved

import androidx.compose.runtime.Immutable
import com.example.perran.domain.model.SavedResultSummary

/**
 * UI state for the Saved Results management screen.
 */
@Immutable
data class SavedResultsUiState(
    val results: List<SavedResultSummary> = emptyList(),
    val isLoading: Boolean = true,
)

/**
 * User actions dispatched from the Saved Results UI.
 */
sealed interface SavedResultsUserAction {
    data class OpenResult(val resultId: String) : SavedResultsUserAction
    data class RenameResult(val resultId: String, val newName: String) : SavedResultsUserAction
    data class DeleteResult(val resultId: String) : SavedResultsUserAction
    data object Back : SavedResultsUserAction
}

/**
 * One-time navigation events emitted by [SavedResultsViewModel].
 */
sealed interface SavedResultsNavigationEvent {
    data object NavigateBack : SavedResultsNavigationEvent
    data class NavigateToSavedResult(val resultId: String) : SavedResultsNavigationEvent
}
