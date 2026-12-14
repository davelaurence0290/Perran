package com.example.perran.domain.pairing

import com.example.perran.domain.model.Node
import com.example.perran.domain.model.PairingMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingEngineTest {

    @Test
    fun defaultEngine_registersTargetStrategyAndRejectsUnregisteredModes() {
        val engine = PairingEngine.default()
        val nodes = listOf(Node(id = "1", name = "Alice"), Node(id = "2", name = "Bob"))

        assertNotNull(engine.strategyFor(PairingMode.TARGET))
        assertNull(engine.strategyFor(PairingMode.MUTUAL))

        val targetResult = engine.generate(PairingRequest(nodes = nodes, mode = PairingMode.TARGET))
        assertTrue(targetResult.isSuccess)
        assertEquals(2, targetResult.getOrThrow().directedPairings.size)

        val mutualSolvability = engine.checkSolvability(PairingRequest(nodes = nodes, mode = PairingMode.MUTUAL))
        assertTrue(mutualSolvability is SolvabilityResult.Unsolvable)
        assertEquals(
            UnsolvableReason.UNSUPPORTED_MODE,
            (mutualSolvability as SolvabilityResult.Unsolvable).reason,
        )
        assertTrue(engine.generate(PairingRequest(nodes = nodes, mode = PairingMode.MUTUAL)).isFailure)
    }
}
