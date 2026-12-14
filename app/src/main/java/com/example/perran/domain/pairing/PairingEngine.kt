package com.example.perran.domain.pairing

import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.model.PairingResult
import com.example.perran.domain.model.ResultsViewMode

/**
 * Central coordinator dispatching pairing validation and generation requests
 * to the registered [PairingStrategy] for a given [PairingMode].
 *
 * Adding a new pairing mode only requires implementing [PairingStrategy] and registering it here.
 */
class PairingEngine(
    strategies: Set<PairingStrategy>,
) {
    private val strategiesByMode: Map<PairingMode, PairingStrategy> =
        strategies.associateBy { it.mode }

    /**
     * Returns the registered [PairingStrategy] for [mode], or null if unsupported.
     */
    fun strategyFor(mode: PairingMode): PairingStrategy? = strategiesByMode[mode]

    /**
     * Returns the [ResultsViewMode] options supported by [mode].
     */
    fun supportedViewModesFor(mode: PairingMode): List<ResultsViewMode> {
        return strategyFor(mode)?.supportedViewModes ?: mode.supportedViewModes
    }

    /**
     * Returns the default [ResultsViewMode] for [mode].
     */
    fun defaultViewModeFor(mode: PairingMode): ResultsViewMode {
        return strategyFor(mode)?.defaultViewMode ?: ResultsViewMode.DEFAULT_VIEW_MODE
    }

    /**
     * Checks whether [request] can be solved under its active constraints.
     */
    fun checkSolvability(request: PairingRequest): SolvabilityResult {
        val strategy = strategyFor(request.mode)
            ?: return SolvabilityResult.Unsolvable(
                reason = UnsolvableReason.UNSUPPORTED_MODE,
                message = "Pairing mode ${request.mode.name} is not supported yet.",
            )
        return strategy.checkSolvability(request)
    }

    /**
     * Generates a [PairingResult] using the strategy matching [PairingRequest.mode].
     */
    fun generate(request: PairingRequest): Result<PairingResult> {
        val strategy = strategyFor(request.mode)
            ?: return Result.failure(
                UnsolvablePairingException(
                    SolvabilityResult.Unsolvable(
                        reason = UnsolvableReason.UNSUPPORTED_MODE,
                        message = "Pairing mode ${request.mode.name} is not supported yet.",
                    )
                )
            )
        return strategy.generate(request)
    }

    companion object {
        /**
         * Creates a default [PairingEngine] pre-configured with all active strategies.
         */
        fun default(
            targetStrategy: TargetPairingStrategy = TargetPairingStrategy(),
            mutualStrategy: MutualPairingStrategy = MutualPairingStrategy(),
        ): PairingEngine {
            return PairingEngine(
                strategies = setOf(targetStrategy, mutualStrategy),
            )
        }
    }
}
