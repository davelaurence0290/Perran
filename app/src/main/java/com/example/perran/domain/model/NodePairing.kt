package com.example.perran.domain.model

import androidx.compose.runtime.Immutable

/**
 * Represents a single pairing assignment where the source node targets the assigned target node.
 *
 * @param source The origin node making the assignment.
 * @param target The recipient node assigned as the target.
 */
@Immutable
data class NodePairing(
    val source: Node,
    val target: Node
)
