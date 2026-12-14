package com.example.perran.domain.pairing

import com.example.perran.domain.model.Node
import com.example.perran.domain.model.NodePairing
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.model.PairingResult
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TargetPairingStrategyTest {

    private lateinit var strategy: TargetPairingStrategy

    @Before
    fun setUp() {
        strategy = TargetPairingStrategy(Random(42))
    }

    @Test
    fun generate_withFewerThanTwoNodes_failsWithInsufficientNodes() {
        val request = PairingRequest(
            nodes = listOf(Node(id = "1", name = "Alice")),
            mode = PairingMode.TARGET,
        )

        val solvability = strategy.checkSolvability(request)
        assertTrue(solvability is SolvabilityResult.Unsolvable)
        assertEquals(
            UnsolvableReason.INSUFFICIENT_NODES,
            (solvability as SolvabilityResult.Unsolvable).reason,
        )

        val result = strategy.generate(request)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is UnsolvablePairingException)
    }

    @Test
    fun generate_producesValidAssignmentsWithoutSelfTargeting() {
        val nodes = listOf(
            Node(id = "1", name = "Alice"),
            Node(id = "2", name = "Bob"),
            Node(id = "3", name = "Charlie"),
            Node(id = "4", name = "Dana"),
        )

        val result = strategy.generate(PairingRequest(nodes = nodes, mode = PairingMode.TARGET))
        assertTrue(result.isSuccess)

        val pairings = result.getOrThrow().directedPairings
        assertEquals(4, pairings.size)

        val sources = pairings.map { it.source.id }.toSet()
        assertEquals(4, sources.size)

        val targets = pairings.map { it.target.id }.toSet()
        assertEquals(4, targets.size)

        pairings.forEach { pairing ->
            assertNotEquals(pairing.source.id, pairing.target.id)
        }
    }

    @Test
    fun generate_strictlyRespectsExclusionConstraints() {
        val alice = Node(id = "1", name = "Alice", exclusionIds = setOf("2"))
        val bob = Node(id = "2", name = "Bob", exclusionIds = setOf("3"))
        val charlie = Node(id = "3", name = "Charlie")
        val nodes = listOf(alice, bob, charlie)

        repeat(20) {
            val result = strategy.generate(PairingRequest(nodes = nodes, mode = PairingMode.TARGET))
            assertTrue(result.isSuccess)

            val pairings = result.getOrThrow().directedPairings
            pairings.forEach { pairing ->
                assertNotEquals(pairing.source.id, pairing.target.id)
                assertTrue(!pairing.source.exclusionIds.contains(pairing.target.id))
            }

            val aliceTarget = pairings.first { it.source.id == "1" }.target
            assertEquals("3", aliceTarget.id)

            val bobTarget = pairings.first { it.source.id == "2" }.target
            assertEquals("1", bobTarget.id)
        }
    }

    @Test
    fun checkSolvabilityAndGenerate_whenNodeHasNoValidTargets_returnsBlockingNodeId() {
        val alice = Node(id = "1", name = "Alice", exclusionIds = setOf("2", "3"))
        val bob = Node(id = "2", name = "Bob")
        val charlie = Node(id = "3", name = "Charlie")
        val request = PairingRequest(nodes = listOf(alice, bob, charlie), mode = PairingMode.TARGET)

        val solvability = strategy.checkSolvability(request)
        assertTrue(solvability is SolvabilityResult.Unsolvable)
        val unsolvable = solvability as SolvabilityResult.Unsolvable
        assertEquals(UnsolvableReason.CONSTRAINTS_TOO_RESTRICTIVE, unsolvable.reason)
        assertEquals(setOf("1"), unsolvable.blockingNodeIds)

        val result = strategy.generate(request)
        assertTrue(result.isFailure)
    }

    @Test
    fun checkSolvability_whenNodesCompeteForSameSingleTarget_detectsUnsolvable() {
        // Both Alice and Bob can ONLY target Charlie -> impossible 1-to-1 matching
        val alice = Node(id = "1", name = "Alice", exclusionIds = setOf("2", "4"))
        val bob = Node(id = "2", name = "Bob", exclusionIds = setOf("1", "4"))
        val charlie = Node(id = "3", name = "Charlie")
        val dana = Node(id = "4", name = "Dana")
        val request = PairingRequest(
            nodes = listOf(alice, bob, charlie, dana),
            mode = PairingMode.TARGET,
        )

        val solvability = strategy.checkSolvability(request)
        assertTrue(solvability is SolvabilityResult.Unsolvable)
        assertEquals(
            UnsolvableReason.CONSTRAINTS_TOO_RESTRICTIVE,
            (solvability as SolvabilityResult.Unsolvable).reason,
        )
        assertTrue(strategy.generate(request).isFailure)
    }

    @Test
    fun generate_respectsPriorPairingResultsWithoutMutatingNodes() {
        val alice = Node(id = "1", name = "Alice")
        val bob = Node(id = "2", name = "Bob")
        val charlie = Node(id = "3", name = "Charlie")
        val nodes = listOf(alice, bob, charlie)

        // Prior year: Alice -> Bob, Bob -> Charlie, Charlie -> Alice
        val priorResult = PairingResult(
            mode = PairingMode.TARGET,
            assignments = listOf(
                NodePairing(alice, bob),
                NodePairing(bob, charlie),
                NodePairing(charlie, alice),
            ),
        )
        val request = PairingRequest(
            nodes = nodes,
            mode = PairingMode.TARGET,
            priorResults = listOf(priorResult),
        )

        assertEquals(SolvabilityResult.Solvable, strategy.checkSolvability(request))

        repeat(20) {
            val pairings = strategy.generate(request).getOrThrow().directedPairings
            assertEquals("3", pairings.first { it.source.id == "1" }.target.id)
            assertEquals("1", pairings.first { it.source.id == "2" }.target.id)
            assertEquals("2", pairings.first { it.source.id == "3" }.target.id)
        }
    }
}
