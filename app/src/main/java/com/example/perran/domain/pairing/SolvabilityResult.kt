package com.example.perran.domain.pairing

import androidx.compose.runtime.Immutable

/**
 * Classifies why a [PairingRequest] cannot be satisfied under its current constraints.
 */
enum class UnsolvableReason {
    INSUFFICIENT_NODES,
    ODD_NODE_COUNT_FOR_MUTUAL,
    NODE_COUNT_NOT_MULTIPLE_OF_GROUP_SIZE,
    INVALID_GROUP_SIZE,
    CONSTRAINTS_TOO_RESTRICTIVE,
    UNSUPPORTED_MODE,
}

/**
 * Outcome of checking whether a [PairingRequest] has at least one valid solution.
 */
@Immutable
sealed interface SolvabilityResult {
    data object Solvable : SolvabilityResult

    data class Unsolvable(
        val reason: UnsolvableReason,
        val message: String,
        val blockingNodeIds: Set<String> = emptySet(),
    ) : SolvabilityResult
}

/**
 * Domain exception wrapping an [SolvabilityResult.Unsolvable] failure returned from generation.
 */
class UnsolvablePairingException(
    val solvability: SolvabilityResult.Unsolvable,
) : IllegalStateException(solvability.message)
