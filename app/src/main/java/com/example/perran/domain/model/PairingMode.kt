package com.example.perran.domain.model

import androidx.annotation.StringRes
import com.example.perran.R

/**
 * Represents the pairing strategies supported by the Perran application.
 * Designed for extensibility so additional modes (such as mutual/reciprocal pairing)
 * can be added seamlessly in the future.
 */
enum class PairingMode(
    val id: String,
    @get:StringRes val titleRes: Int,
    @get:StringRes val descriptionRes: Int,
    val isAvailable: Boolean
) {
    /**
     * Target mode: Each node is assigned a single target, forming a directed cycle or chain.
     */
    TARGET(
        id = "target",
        titleRes = R.string.mode_target_title,
        descriptionRes = R.string.mode_target_description,
        isAvailable = true
    ),

    /**
     * Mutual mode: Two-way reciprocal matching (reserved for future release).
     */
    MUTUAL(
        id = "mutual",
        titleRes = R.string.mode_mutual_title,
        descriptionRes = R.string.mode_mutual_description,
        isAvailable = false
    );

    companion object {
        val DEFAULT_MODE: PairingMode = TARGET

        fun fromId(id: String?): PairingMode {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: DEFAULT_MODE
        }
    }
}
