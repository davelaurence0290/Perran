package com.example.perran.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * Room entity storing individual node participations within a [SavedResultEntity].
 *
 * Uses [ForeignKey.RESTRICT] on [nodeId] referencing [NodeEntity] so nodes featured in
 * saved result sets are never cascade-deleted when a parent node group or pool is removed.
 */
@Entity(
    tableName = "saved_result_participants",
    primaryKeys = ["resultId", "assignmentIndex", "memberOrder"],
    foreignKeys = [
        ForeignKey(
            entity = SavedResultEntity::class,
            parentColumns = ["id"],
            childColumns = ["resultId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = NodeEntity::class,
            parentColumns = ["id"],
            childColumns = ["nodeId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["resultId"]),
        Index(value = ["nodeId"]),
    ],
)
data class SavedResultParticipantEntity(
    val resultId: String,
    val assignmentIndex: Int,
    val assignmentType: String,
    val groupNumber: Int,
    val memberOrder: Int,
    val nodeId: String,
    val nodeNameSnapshot: String,
) {
    companion object {
        const val TYPE_TARGET = "TARGET"
        const val TYPE_MUTUAL = "MUTUAL"
        const val TYPE_GROUP = "GROUP"
    }
}
