package com.example.perran.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room entity representing an individual node in local storage.
 *
 * @param id Unique identifier.
 * @param name User-provided node name.
 * @param exclusionIds Set of node IDs that cannot be paired with this node.
 * @param createdAtEpoch Timestamp used for ordered queries.
 * @param isArchived True when removed from active pools/groups but retained for saved results.
 */
@Entity(tableName = "nodes")
data class NodeEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val exclusionIds: Set<String> = emptySet(),
    val createdAtEpoch: Long = System.currentTimeMillis(),
    val isArchived: Boolean = false,
)
