package com.example.perran.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room entity representing a saved named group of nodes.
 */
@Entity(tableName = "node_groups")
data class NodeGroupEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val createdAtEpoch: Long = System.currentTimeMillis(),
)
