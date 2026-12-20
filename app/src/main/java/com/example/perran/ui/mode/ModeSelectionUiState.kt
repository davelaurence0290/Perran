package com.example.perran.ui.mode

import androidx.compose.runtime.Immutable
import com.example.perran.domain.model.PairingMode

/**
 * UI State representing the Pairing Mode selection screen.
 */
@Immutable
data class ModeSelectionUiState(
    val availableModes: List<PairingMode> = PairingMode.entries,
    val selectedMode: PairingMode = PairingMode.DEFAULT_MODE,
    val isContinueEnabled: Boolean = true,
    val savedResultsCount: Int = 0,
)

/**
 * User actions that can be dispatched from the Mode Selection UI.
 */
sealed interface ModeSelectionUserAction {
    data class SelectMode(val mode: PairingMode) : ModeSelectionUserAction
    data object ConfirmModeSelection : ModeSelectionUserAction
    data object OpenSavedResults : ModeSelectionUserAction
}

/**
 * One-time side effects / navigation events emitted by the ModeSelectionViewModel.
 */
sealed interface ModeSelectionNavigationEvent {
    data class NavigateToSetup(val mode: PairingMode) : ModeSelectionNavigationEvent
    data object NavigateToSavedResults : ModeSelectionNavigationEvent
}
