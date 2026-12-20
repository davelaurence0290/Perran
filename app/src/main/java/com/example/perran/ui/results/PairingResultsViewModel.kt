package com.example.perran.ui.results

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.model.PairingResult
import com.example.perran.domain.pairing.PairingConfig
import com.example.perran.domain.pairing.PairingEngine
import com.example.perran.domain.pairing.PairingRequest
import com.example.perran.domain.pairing.UnsolvablePairingException
import com.example.perran.domain.repository.SavedResultRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel managing pairing generation via [PairingEngine], view mode selection,
 * saving generated results, and displaying read-only saved results.
 */
class PairingResultsViewModel(
    private val pairingEngine: PairingEngine = PairingEngine.default(),
    private val savedResultRepository: SavedResultRepository? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PairingResultsUiState())
    val uiState: StateFlow<PairingResultsUiState> = _uiState.asStateFlow()

    private val _navigationEvents = Channel<PairingResultsNavigationEvent>(Channel.BUFFERED)
    val navigationEvents = _navigationEvents.receiveAsFlow()

    private var cachedNodes: List<Node> = emptyList()
    private var cachedConfig: PairingConfig = PairingConfig.Target
    private var cachedPriorResults: List<PairingResult> = emptyList()
    private var isInitialized = false

    /**
     * Initializes the results screen by computing initial pairings for the provided node pool.
     */
    fun initialize(
        mode: PairingMode,
        nodes: List<Node>,
        config: PairingConfig = PairingConfig.defaultFor(mode),
        priorResults: List<PairingResult> = emptyList(),
    ) {
        if (isInitialized) return
        isInitialized = true

        cachedNodes = nodes
        cachedConfig = config
        cachedPriorResults = priorResults
        val availableViewModes = pairingEngine.supportedViewModesFor(mode)
        val defaultViewMode = pairingEngine.defaultViewModeFor(mode)

        _uiState.update { current ->
            current.copy(
                mode = mode,
                availableViewModes = availableViewModes,
                viewMode = defaultViewMode,
                isSavedResultView = false,
                savedResultName = null,
            )
        }
        computePairings()
    }

    /**
     * Initializes the results screen in read-only mode from a persisted [savedResultId].
     */
    fun initializeSavedResult(savedResultId: String) {
        if (isInitialized) return
        isInitialized = true

        viewModelScope.launch {
            val savedResult = savedResultRepository?.getSavedResultById(savedResultId)
            if (savedResult == null) {
                _uiState.update { current ->
                    current.copy(
                        isSavedResultView = true,
                        result = null,
                        errorMessage = "Saved result could not be found.",
                    )
                }
                return@launch
            }

            val availableViewModes = pairingEngine.supportedViewModesFor(savedResult.mode)
            val defaultViewMode = pairingEngine.defaultViewModeFor(savedResult.mode)

            _uiState.update { current ->
                current.copy(
                    mode = savedResult.mode,
                    availableViewModes = availableViewModes,
                    viewMode = defaultViewMode,
                    result = savedResult,
                    solvabilityError = null,
                    errorMessage = null,
                    isSavedResultView = true,
                    savedResultName = savedResult.label,
                )
            }
        }
    }

    /**
     * Re-runs pairing generation over the cached nodes pool and constraints.
     */
    fun computePairings() {
        if (_uiState.value.isSavedResultView) return

        val currentMode = _uiState.value.mode
        val request = PairingRequest(
            nodes = cachedNodes,
            mode = currentMode,
            config = cachedConfig,
            priorResults = cachedPriorResults,
        )

        val result = pairingEngine.generate(request)
        result.fold(
            onSuccess = { pairingResult ->
                _uiState.update { current ->
                    current.copy(
                        result = pairingResult,
                        solvabilityError = null,
                        errorMessage = null,
                        isRegenerating = false,
                        savedResultName = null,
                    )
                }
            },
            onFailure = { error ->
                val unsolvable = (error as? UnsolvablePairingException)?.solvability
                _uiState.update { current ->
                    current.copy(
                        result = null,
                        solvabilityError = unsolvable,
                        errorMessage = unsolvable?.message ?: error.localizedMessage ?: "Could not generate pairings.",
                        isRegenerating = false,
                        savedResultName = null,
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
                if (action.viewMode in _uiState.value.availableViewModes && action.viewMode.isAvailable) {
                    _uiState.update { current ->
                        current.copy(viewMode = action.viewMode)
                    }
                }
            }

            is PairingResultsUserAction.Regenerate -> {
                computePairings()
            }

            is PairingResultsUserAction.OpenSaveDialog -> {
                if (_uiState.value.canSaveResult) {
                    _uiState.update { current ->
                        current.copy(isSaveDialogVisible = true)
                    }
                }
            }

            is PairingResultsUserAction.DismissSaveDialog -> {
                _uiState.update { current ->
                    current.copy(isSaveDialogVisible = false)
                }
            }

            is PairingResultsUserAction.SaveResult -> {
                val trimmedName = action.name.trim()
                val currentResult = _uiState.value.result ?: return
                if (trimmedName.isEmpty() || _uiState.value.isSavedResultView) return

                val groupSize = when (val config = cachedConfig) {
                    is PairingConfig.Mutual -> config.groupSize
                    is PairingConfig.Group -> config.groupSize
                    is PairingConfig.Target -> 1
                }

                viewModelScope.launch {
                    val savedSummary = savedResultRepository?.saveResult(
                        name = trimmedName,
                        result = currentResult,
                        groupSize = groupSize,
                    )
                    _uiState.update { current ->
                        current.copy(
                            savedResultName = savedSummary?.name ?: trimmedName,
                            isSaveDialogVisible = false,
                        )
                    }
                }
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
        fun factory(
            pairingEngine: PairingEngine,
            savedResultRepository: SavedResultRepository,
        ): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PairingResultsViewModel(
                        pairingEngine = pairingEngine,
                        savedResultRepository = savedResultRepository,
                    ) as T
                }
            }
        }
    }
}
