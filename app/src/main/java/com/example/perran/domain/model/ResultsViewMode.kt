package com.example.perran.domain.model

import androidx.annotation.StringRes
import com.example.perran.R

/**
 * Supported visual representations for displaying generated pairing results.
 * New result visualizations (such as the graphical circuit Node View or Group Cards)
 * can be registered here and advertised per [PairingMode] or [com.example.perran.domain.pairing.PairingStrategy].
 */
enum class ResultsViewMode(
    val id: String,
    @get:StringRes val labelRes: Int,
    val isAvailable: Boolean = true,
) {
    /**
     * Linear list of pairing rows or cards.
     */
    ROW(
        id = "row",
        labelRes = R.string.results_tab_row_view,
        isAvailable = true,
    ),

    /**
     * Graphical circuit map displaying nodes and directed target edges (reserved for future release).
     */
    NODE(
        id = "node",
        labelRes = R.string.results_tab_node_view,
        isAvailable = false,
    );

    companion object {
        val DEFAULT_VIEW_MODE: ResultsViewMode = ROW

        fun fromId(id: String?): ResultsViewMode {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: DEFAULT_VIEW_MODE
        }
    }
}
