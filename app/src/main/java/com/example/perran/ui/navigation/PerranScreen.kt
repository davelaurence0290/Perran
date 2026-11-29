package com.example.perran.ui.navigation

import com.example.perran.domain.model.PairingMode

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
     */
    data class NodeEdit(val nodeId: String? = null) : PerranScreen

    /**
     * Screen displaying the pairing results.
     */
    data class PairingResults(val pairingRunId: String = "") : PerranScreen
}
