package com.example.perran.domain.pairing

import androidx.compose.runtime.Immutable
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.model.PairingResult

/**
 * Immutable input specification for evaluating solvability or executing a pairing run.
 *
 * @param nodes Participant pool for this pairing session.
 * @param mode Selected [PairingMode] algorithm to execute.
 * @param config Mode-specific execution parameters.
 * @param priorResults Optional historical [PairingResult] runs whose assignments should not repeat.
 */
@Immutable
data class PairingRequest(
    val nodes: List<Node>,
    val mode: PairingMode = PairingMode.DEFAULT_MODE,
    val config: PairingConfig = PairingConfig.defaultFor(mode),
    val priorResults: List<PairingResult> = emptyList(),
)
