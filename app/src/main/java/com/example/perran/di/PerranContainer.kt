package com.example.perran.di

import android.content.Context
import com.example.perran.data.local.PerranDatabase
import com.example.perran.data.repository.RoomNodeRepository
import com.example.perran.data.repository.RoomUserSettingsRepository
import com.example.perran.domain.pairing.MutualPairingStrategy
import com.example.perran.domain.pairing.PairingConstraintResolver
import com.example.perran.domain.pairing.PairingEngine
import com.example.perran.domain.pairing.TargetPairingStrategy
import com.example.perran.domain.repository.NodeRepository
import com.example.perran.domain.repository.UserSettingsRepository

/**
 * Dependency injection container interface providing application-wide repositories and services.
 */
interface PerranContainer {
    val nodeRepository: NodeRepository
    val userSettingsRepository: UserSettingsRepository
    val pairingEngine: PairingEngine
}

/**
 * Default [PerranContainer] backed by the local Room database.
 */
class DefaultPerranContainer(private val context: Context) : PerranContainer {

    private val database: PerranDatabase by lazy {
        PerranDatabase.getInstance(context)
    }

    override val nodeRepository: NodeRepository by lazy {
        RoomNodeRepository(nodeDao = database.nodeDao())
    }

    override val userSettingsRepository: UserSettingsRepository by lazy {
        RoomUserSettingsRepository(userSettingsDao = database.userSettingsDao())
    }

    private val constraintResolver: PairingConstraintResolver by lazy {
        PairingConstraintResolver()
    }

    override val pairingEngine: PairingEngine by lazy {
        PairingEngine(
            strategies = setOf(
                TargetPairingStrategy(constraintResolver = constraintResolver),
                MutualPairingStrategy(constraintResolver = constraintResolver),
            ),
        )
    }
}
