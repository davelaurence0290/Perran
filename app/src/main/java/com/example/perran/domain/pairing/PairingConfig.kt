package com.example.perran.domain.pairing

import androidx.compose.runtime.Immutable
import com.example.perran.domain.model.PairingMode

/**
 * Mode-specific configuration parameters passed to a [PairingStrategy] via [PairingRequest].
 * Allows future modes (such as Group Mode with a user-selected group size) to carry typed options
 * without polluting core [PairingMode] definitions.
 */
@Immutable
sealed interface PairingConfig {
    data object Target : PairingConfig

    data class Mutual(
        val groupSize: Int = DEFAULT_GROUP_SIZE,
    ) : PairingConfig {
        companion object {
            const val MIN_GROUP_SIZE = 2
            const val DEFAULT_GROUP_SIZE = 2
        }
    }

    data class Group(val groupSize: Int) : PairingConfig

    companion object {
        fun defaultFor(mode: PairingMode): PairingConfig {
            return when (mode) {
                PairingMode.TARGET -> Target
                PairingMode.MUTUAL -> Mutual()
            }
        }
    }
}
