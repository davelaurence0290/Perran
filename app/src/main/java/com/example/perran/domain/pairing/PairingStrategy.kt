package com.example.perran.domain.pairing

import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.model.PairingResult
import com.example.perran.domain.model.ResultsViewMode

/**
 * Contract for a pairing algorithm implementation associated with a specific [PairingMode].
 * Implementations handle constraint solvability checks, pairing generation, and supported result visualizations.
 */
interface PairingStrategy {
    val mode: PairingMode
    val supportedViewModes: List<ResultsViewMode>
    val defaultViewMode: ResultsViewMode
        get() = supportedViewModes.firstOrNull { it.isAvailable } ?: ResultsViewMode.DEFAULT_VIEW_MODE

    /**
     * Deterministically checks whether [request] admits at least one valid solution.
     */
    fun checkSolvability(request: PairingRequest): SolvabilityResult

    /**
     * Generates a randomized [PairingResult] satisfying all constraints in [request],
     * or returns a failure wrapping [UnsolvablePairingException].
     */
    fun generate(request: PairingRequest): Result<PairingResult>
}
