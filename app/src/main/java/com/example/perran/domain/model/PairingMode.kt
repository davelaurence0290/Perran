package com.example.perran.domain.model

import androidx.annotation.StringRes
import com.example.perran.R

/**
 * Represents the pairing modes supported by the Perran application.
 * Each mode declares its minimum pool requirement and supported result views so UI layers
 * can adapt dynamically as new modes are enabled.
 */
enum class PairingMode(
    val id: String,
    @get:StringRes val titleRes: Int,
    @get:StringRes val descriptionRes: Int,
    val isAvailable: Boolean,
    val minNodesRequired: Int = 2,
    val supportedViewModes: List<ResultsViewMode> = listOf(ResultsViewMode.ROW),
) {
    /**
     * Target mode: Each node is assigned a single target, forming directed cycles.
     */
    TARGET(
        id = "target",
        titleRes = R.string.mode_target_title,
        descriptionRes = R.string.mode_target_description,
        isAvailable = true,
        minNodesRequired = 2,
        supportedViewModes = listOf(ResultsViewMode.ROW, ResultsViewMode.NODE),
    ),

    /**
     * Mutual mode: Two-way reciprocal matching (reserved for future release).
     */
    MUTUAL(
        id = "mutual",
        titleRes = R.string.mode_mutual_title,
        descriptionRes = R.string.mode_mutual_description,
        isAvailable = false,
        minNodesRequired = 2,
        supportedViewModes = listOf(ResultsViewMode.ROW),
    );

    companion object {
        val DEFAULT_MODE: PairingMode = TARGET

        fun fromId(id: String?): PairingMode {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: DEFAULT_MODE
        }
    }
}
