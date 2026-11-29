package com.example.perran.domain.model

import androidx.compose.runtime.Immutable

/**
 * Represents an individual participant node in a pairing pool.
 *
 * @param id Unique identifier for the node.
 * @param name The display name of the node.
 * @param exclusionIds Set of IDs representing other nodes that this node cannot be paired with.
 */
@Immutable
data class Node(
    val id: String,
    val name: String,
    val exclusionIds: Set<String> = emptySet()
)
