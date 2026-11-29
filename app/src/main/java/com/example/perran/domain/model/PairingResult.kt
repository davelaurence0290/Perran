package com.example.perran.domain.model

import androidx.compose.runtime.Immutable

/**
 * Encapsulates the complete results of a generated pairing execution.
 *
 * @param pairings List of generated source-to-target node pairings.
 * @param mode The pairing mode strategy used for the generation run.
 * @param generatedAtEpochMillis Epoch timestamp when this pairing was produced.
 */
@Immutable
data class PairingResult(
    val pairings: List<NodePairing> = emptyList(),
    val mode: PairingMode = PairingMode.DEFAULT_MODE,
    val generatedAtEpochMillis: Long = System.currentTimeMillis()
)
