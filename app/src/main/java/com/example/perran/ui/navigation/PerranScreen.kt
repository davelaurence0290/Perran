package com.example.perran.ui.navigation

import com.example.perran.domain.model.PairingMode
import java.util.UUID

/**
 * Type-safe representation of all destinations / screens in the Perran application.
 */
sealed interface PerranScreen {
    /**
     * Mode selection screen where user chooses pairing mode or opens saved results.
     */
    data object ModeSelection : PerranScreen

    /**
     * Screen listing previously saved pairing result sets for viewing, renaming, or deleting.
     */
    data object SavedResults : PerranScreen

    /**
     * Setup screen where user configures nodes and exclusions for the selected pairing mode.
     */
    data class PairingSetup(val mode: PairingMode) : PerranScreen

    /**
     * Screen for adding a new node or editing an existing node and its exclusions.
     * [sessionKey] isolates ViewModel state per navigation visit.
     */
    data class NodeEdit(
        val nodeId: String? = null,
        val sessionKey: String = UUID.randomUUID().toString(),
    ) : PerranScreen

    /**
     * Screen displaying pairing results.
     * When [savedResultId] is non-null, displays a persisted result in read-only mode
     * without regeneration controls.
     * [pairingRunId] isolates ViewModel state per navigation visit.
     */
    data class PairingResults(
        val pairingRunId: String = UUID.randomUUID().toString(),
        val savedResultId: String? = null,
    ) : PerranScreen
}
