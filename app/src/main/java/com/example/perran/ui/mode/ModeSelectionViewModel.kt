package com.example.perran.ui.mode

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.perran.domain.repository.SavedResultRepository
import com.example.perran.domain.repository.UserSettingsRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel responsible for managing pairing mode selection state,
 * persisting the user's preferred mode via [UserSettingsRepository],
 * observing saved results count, and handling user intentions.
 */
class ModeSelectionViewModel(
    private val userSettingsRepository: UserSettingsRepository,
    private val savedResultRepository: SavedResultRepository? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ModeSelectionUiState())
    val uiState: StateFlow<ModeSelectionUiState> = _uiState.asStateFlow()

    private val _navigationEvents = Channel<ModeSelectionNavigationEvent>(Channel.BUFFERED)
    val navigationEvents = _navigationEvents.receiveAsFlow()

    init {
        loadSavedMode()
        observeSavedResultsCount()
    }

    private fun loadSavedMode() {
        viewModelScope.launch {
            val savedMode = userSettingsRepository.getLastSelectedMode()
            _uiState.update { current ->
                current.copy(
                    selectedMode = savedMode,
                    isContinueEnabled = savedMode.isAvailable,
                )
            }
        }
    }

    private fun observeSavedResultsCount() {
        val repository = savedResultRepository ?: return
        viewModelScope.launch {
            repository.savedResults.collect { results ->
                _uiState.update { current ->
                    current.copy(savedResultsCount = results.size)
                }
            }
        }
    }

    /**
     * Handles user actions dispatched from the UI layer.
     */
    fun onAction(action: ModeSelectionUserAction) {
        when (action) {
            is ModeSelectionUserAction.SelectMode -> {
                if (action.mode.isAvailable) {
                    _uiState.update { current ->
                        current.copy(
                            selectedMode = action.mode,
                            isContinueEnabled = true,
                        )
                    }
                    viewModelScope.launch {
                        userSettingsRepository.setLastSelectedMode(action.mode)
                    }
                }
            }

            is ModeSelectionUserAction.ConfirmModeSelection -> {
                val currentMode = _uiState.value.selectedMode
                viewModelScope.launch {
                    userSettingsRepository.setLastSelectedMode(currentMode)
                    _navigationEvents.send(ModeSelectionNavigationEvent.NavigateToSetup(currentMode))
                }
            }

            is ModeSelectionUserAction.OpenSavedResults -> {
                viewModelScope.launch {
                    _navigationEvents.send(ModeSelectionNavigationEvent.NavigateToSavedResults)
                }
            }
        }
    }

    companion object {
        fun factory(
            userSettingsRepository: UserSettingsRepository,
            savedResultRepository: SavedResultRepository,
        ): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ModeSelectionViewModel(
                        userSettingsRepository = userSettingsRepository,
                        savedResultRepository = savedResultRepository,
                    ) as T
                }
            }
        }
    }
}
