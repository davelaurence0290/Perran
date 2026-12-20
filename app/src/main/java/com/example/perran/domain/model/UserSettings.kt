package com.example.perran.domain.model

import androidx.compose.runtime.Immutable

/**
 * Domain model representing user preferences and persisted application settings.
 *
 * @param lastSelectedMode The pairing mode most recently chosen by the user.
 * @param preferredResultsViewMode Preferred layout mode on the results screen.
 * @param lastSelectedGroupId Identifier of the last loaded [NodeGroup], or null for the unsaved pool.
 */
@Immutable
data class UserSettings(
    val lastSelectedMode: PairingMode = PairingMode.DEFAULT_MODE,
    val preferredResultsViewMode: ResultsViewMode = ResultsViewMode.DEFAULT_VIEW_MODE,
    val lastSelectedGroupId: String? = null,
)
