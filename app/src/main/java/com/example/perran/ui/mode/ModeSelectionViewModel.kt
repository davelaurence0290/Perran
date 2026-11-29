package com.example.perran.ui.mode

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel responsible for managing pairing mode selection state and handling user intentions.
 */
class ModeSelectionViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(ModeSelectionUiState())
    val uiState: StateFlow<ModeSelectionUiState> = _uiState.asStateFlow()

    private val _navigationEvents = Channel<ModeSelectionNavigationEvent>(Channel.BUFFERED)
    val navigationEvents = _navigationEvents.receiveAsFlow()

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
                            isContinueEnabled = true
                        )
                    }
                }
            }

            is ModeSelectionUserAction.ConfirmModeSelection -> {
                val currentMode = _uiState.value.selectedMode
                viewModelScope.launch {
                    _navigationEvents.send(ModeSelectionNavigationEvent.NavigateToSetup(currentMode))
                }
            }
        }
    }
}
