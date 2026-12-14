package com.example.perran.domain.pairing

import com.example.perran.domain.model.Node
import com.example.perran.domain.model.PairingMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingEngineTest {

    @Test
    fun defaultEngine_registersTargetAndMutualStrategies() {
        val engine = PairingEngine.default()
        val nodes = listOf(Node(id = "1", name = "Alice"), Node(id = "2", name = "Bob"))

        assertNotNull(engine.strategyFor(PairingMode.TARGET))
        assertNotNull(engine.strategyFor(PairingMode.MUTUAL))

        val targetResult = engine.generate(PairingRequest(nodes = nodes, mode = PairingMode.TARGET))
        assertTrue(targetResult.isSuccess)
        assertEquals(2, targetResult.getOrThrow().directedPairings.size)

        val mutualSolvability = engine.checkSolvability(
            PairingRequest(nodes = nodes, mode = PairingMode.MUTUAL, config = PairingConfig.Mutual(2))
        )
        assertEquals(SolvabilityResult.Solvable, mutualSolvability)

        val mutualResult = engine.generate(
            PairingRequest(nodes = nodes, mode = PairingMode.MUTUAL, config = PairingConfig.Mutual(2))
        )
        assertTrue(mutualResult.isSuccess)
        assertEquals(1, mutualResult.getOrThrow().mutualPairings.size)
    }

    @Test
    fun emptyEngine_rejectsUnregisteredModes() {
        val engine = PairingEngine(strategies = emptySet())
        val nodes = listOf(Node(id = "1", name = "Alice"), Node(id = "2", name = "Bob"))

        val solvability = engine.checkSolvability(PairingRequest(nodes = nodes, mode = PairingMode.TARGET))
        assertTrue(solvability is SolvabilityResult.Unsolvable)
        assertEquals(
            UnsolvableReason.UNSUPPORTED_MODE,
            (solvability as SolvabilityResult.Unsolvable).reason,
        )
        assertTrue(engine.generate(PairingRequest(nodes = nodes, mode = PairingMode.TARGET)).isFailure)
    }
}
