package com.example.perran.ui.navigation

import com.example.perran.domain.model.PairingMode
import java.util.UUID

/**
 * Type-safe representation of all destinations / screens in the Perran application.
 */
sealed interface PerranScreen {
    /**
     * Mode selection screen where user chooses Target Mode (or future modes).
     */
    data object ModeSelection : PerranScreen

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
     * Screen displaying the pairing results.
     * [pairingRunId] isolates ViewModel state per generated run.
     */
    data class PairingResults(
        val pairingRunId: String = UUID.randomUUID().toString(),
    ) : PerranScreen
}
