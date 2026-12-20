package com.example.perran.domain.model

import androidx.compose.runtime.Immutable

/**
 * Represents a named, persisted collection of [Node]s that can be loaded
 * and edited on the Pairing Setup screen across any pairing mode.
 *
 * @param id Unique identifier for the group.
 * @param name User-visible group name.
 */
@Immutable
data class NodeGroup(
    val id: String,
    val name: String,
)
