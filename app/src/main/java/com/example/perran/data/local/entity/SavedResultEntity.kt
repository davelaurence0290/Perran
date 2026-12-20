package com.example.perran.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room entity representing metadata for a saved pairing result set.
 */
@Entity(tableName = "saved_results")
data class SavedResultEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val modeId: String,
    val groupSize: Int = 1,
    val assignmentCount: Int = 0,
    val createdAtEpoch: Long = System.currentTimeMillis(),
)
