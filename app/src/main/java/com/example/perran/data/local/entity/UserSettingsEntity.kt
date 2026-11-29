package com.example.perran.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Key-value pair entity for storing user settings and app configuration.
 */
@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey
    val key: String,
    val value: String
)
