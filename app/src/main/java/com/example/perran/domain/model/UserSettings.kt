package com.example.perran.domain.model

import androidx.compose.runtime.Immutable

/**
 * Domain model representing user preferences and persisted application settings.
 * Designed to expand as additional configuration options (such as default results view
 * or pairing behavior toggles) are introduced.
 *
 * @param lastSelectedMode The pairing mode most recently chosen by the user.
 */
@Immutable
data class UserSettings(
    val lastSelectedMode: PairingMode = PairingMode.DEFAULT_MODE
)
