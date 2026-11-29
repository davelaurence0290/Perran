package com.example.perran.data.local.entity

import androidx.room.TypeConverter

/**
 * Room TypeConverter to serialize and deserialize collections for database storage.
 */
class Converters {

    @TypeConverter
    fun fromStringSet(set: Set<String>?): String {
        return set?.joinToString(",") ?: ""
    }

    @TypeConverter
    fun toStringSet(value: String?): Set<String> {
        if (value.isNullOrBlank()) return emptySet()
        return value.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
    }
}
