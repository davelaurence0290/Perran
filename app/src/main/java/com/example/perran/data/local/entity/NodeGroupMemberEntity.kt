package com.example.perran.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * Junction/linker entity associating persisted [NodeEntity] rows with [NodeGroupEntity] rows.
 */
@Entity(
    tableName = "node_group_members",
    primaryKeys = ["groupId", "nodeId"],
    foreignKeys = [
        ForeignKey(
            entity = NodeGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = NodeEntity::class,
            parentColumns = ["id"],
            childColumns = ["nodeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["groupId"]),
        Index(value = ["nodeId"]),
    ],
)
data class NodeGroupMemberEntity(
    val groupId: String,
    val nodeId: String,
    val addedAtEpoch: Long = System.currentTimeMillis(),
)
