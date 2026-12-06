package com.example.perran.ui.results

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.pairing.TargetPairingStrategy
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel managing the pairing results presentation, view mode toggling, and re-running pairings.
 */
class PairingResultsViewModel(
    private val pairingStrategy: TargetPairingStrategy = TargetPairingStrategy(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(PairingResultsUiState())
    val uiState: StateFlow<PairingResultsUiState> = _uiState.asStateFlow()

    private val _navigationEvents = Channel<PairingResultsNavigationEvent>(Channel.BUFFERED)
    val navigationEvents = _navigationEvents.receiveAsFlow()

    private var cachedNodes: List<Node> = emptyList()
    private var isInitialized = false

    /**
     * Initializes the results screen by computing initial pairings for the provided node pool.
     */
    fun initialize(mode: PairingMode, nodes: List<Node>) {
        if (isInitialized) return
        isInitialized = true

        cachedNodes = nodes
        _uiState.update { current ->
            current.copy(mode = mode)
        }
        computePairings()
    }

    /**
     * Re-runs the pairing calculation over the cached nodes pool.
     */
    fun computePairings() {
        val result = pairingStrategy.generatePairings(cachedNodes)
        result.fold(
            onSuccess = { pairings ->
                _uiState.update { current ->
                    current.copy(
                        pairings = pairings,
                        errorMessage = null,
                        isRegenerating = false,
                    )
                }
            },
            onFailure = { error ->
                _uiState.update { current ->
                    current.copy(
                        pairings = emptyList(),
                        errorMessage = error.localizedMessage ?: "Could not generate pairings.",
                        isRegenerating = false,
                    )
                }
            },
        )
    }

    /**
     * Handles user actions dispatched from the Results UI.
     */
    fun onAction(action: PairingResultsUserAction) {
        when (action) {
            is PairingResultsUserAction.SelectViewMode -> {
                _uiState.update { current ->
                    current.copy(viewMode = action.viewMode)
                }
            }

            is PairingResultsUserAction.Regenerate -> {
                computePairings()
            }

            is PairingResultsUserAction.Done -> {
                viewModelScope.launch {
                    _navigationEvents.send(PairingResultsNavigationEvent.NavigateToDone)
                }
            }

            is PairingResultsUserAction.Back -> {
                viewModelScope.launch {
                    _navigationEvents.send(PairingResultsNavigationEvent.NavigateBack)
                }
            }
        }
    }

    companion object {
        fun factory(pairingStrategy: TargetPairingStrategy): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PairingResultsViewModel(pairingStrategy) as T
                }
            }
        }
    }
}
