package com.example.perran.domain.model

import androidx.compose.runtime.Immutable
import java.util.UUID

/**
 * Encapsulates the complete results of a generated pairing execution.
 *
 * @param id Unique identifier for referencing and persisting historical runs.
 * @param mode The [PairingMode] strategy used for the generation run.
 * @param assignments Generated mode-specific [PairingAssignment] entries.
 * @param generatedAtEpochMillis Epoch timestamp when this pairing was produced.
 * @param label Optional user-supplied name when saving results for future reference.
 */
@Immutable
data class PairingResult(
    val id: String = UUID.randomUUID().toString(),
    val mode: PairingMode = PairingMode.DEFAULT_MODE,
    val assignments: List<PairingAssignment> = emptyList(),
    val generatedAtEpochMillis: Long = System.currentTimeMillis(),
    val label: String? = null,
) {
    /**
     * Convenience view of directed pairings when generated in Target Mode.
     */
    val directedPairings: List<NodePairing>
        get() = assignments.filterIsInstance<NodePairing>()

    /**
     * Convenience view of mutual partnerships when generated in Mutual Mode.
     */
    val mutualPairings: List<MutualPairing>
        get() = assignments.filterIsInstance<MutualPairing>()

    /**
     * Convenience view of group partitions when generated in Group Mode.
     */
    val groupPairings: List<GroupPairing>
        get() = assignments.filterIsInstance<GroupPairing>()
}
