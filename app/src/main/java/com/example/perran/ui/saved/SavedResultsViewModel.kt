package com.example.perran.ui.saved

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.perran.domain.repository.SavedResultRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel for listing, opening, renaming, and deleting saved pairing result sets.
 */
class SavedResultsViewModel(
    private val savedResultRepository: SavedResultRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SavedResultsUiState())
    val uiState: StateFlow<SavedResultsUiState> = _uiState.asStateFlow()

    private val _navigationEvents = Channel<SavedResultsNavigationEvent>(Channel.BUFFERED)
    val navigationEvents = _navigationEvents.receiveAsFlow()

    init {
        observeSavedResults()
    }

    private fun observeSavedResults() {
        viewModelScope.launch {
            savedResultRepository.savedResults.collect { items ->
                _uiState.update { current ->
                    current.copy(
                        results = items,
                        isLoading = false,
                    )
                }
            }
        }
    }

    fun onAction(action: SavedResultsUserAction) {
        when (action) {
            is SavedResultsUserAction.OpenResult -> {
                viewModelScope.launch {
                    _navigationEvents.send(
                        SavedResultsNavigationEvent.NavigateToSavedResult(action.resultId)
                    )
                }
            }

            is SavedResultsUserAction.RenameResult -> {
                val trimmed = action.newName.trim()
                if (trimmed.isNotEmpty()) {
                    viewModelScope.launch {
                        savedResultRepository.renameSavedResult(
                            resultId = action.resultId,
                            newName = trimmed,
                        )
                    }
                }
            }

            is SavedResultsUserAction.DeleteResult -> {
                viewModelScope.launch {
                    savedResultRepository.deleteSavedResult(action.resultId)
                }
            }

            is SavedResultsUserAction.Back -> {
                viewModelScope.launch {
                    _navigationEvents.send(SavedResultsNavigationEvent.NavigateBack)
                }
            }
        }
    }

    companion object {
        fun factory(savedResultRepository: SavedResultRepository): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SavedResultsViewModel(savedResultRepository) as T
                }
            }
        }
    }
}
