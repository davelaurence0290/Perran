package com.example.perran.domain.pairing

import com.example.perran.domain.model.Node
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.random.Random

class TargetPairingStrategyTest {

    private lateinit var strategy: TargetPairingStrategy

    @Before
    fun setUp() {
        strategy = TargetPairingStrategy(Random(42))
    }

    @Test
    fun generatePairings_withFewerThanTwoNodes_fails() {
        val result = strategy.generatePairings(listOf(Node(id = "1", name = "Alice")))
        assertTrue(result.isFailure)
    }

    @Test
    fun generatePairings_producesValidAssignmentsWithoutSelfTargeting() {
        val nodes = listOf(
            Node(id = "1", name = "Alice"),
            Node(id = "2", name = "Bob"),
            Node(id = "3", name = "Charlie"),
            Node(id = "4", name = "Dana")
        )

        val result = strategy.generatePairings(nodes)
        assertTrue(result.isSuccess)

        val pairings = result.getOrThrow()
        assertEquals(4, pairings.size)

        // Verify each source is unique
        val sources = pairings.map { it.source.id }.toSet()
        assertEquals(4, sources.size)

        // Verify each target is unique
        val targets = pairings.map { it.target.id }.toSet()
        assertEquals(4, targets.size)

        // Verify no node targets itself
        pairings.forEach { pairing ->
            assertNotEquals(pairing.source.id, pairing.target.id)
        }
    }

    @Test
    fun generatePairings_strictlyRespectsExclusionConstraints() {
        // Alice cannot target Bob, Bob cannot target Charlie
        val alice = Node(id = "1", name = "Alice", exclusionIds = setOf("2"))
        val bob = Node(id = "2", name = "Bob", exclusionIds = setOf("3"))
        val charlie = Node(id = "3", name = "Charlie")

        val nodes = listOf(alice, bob, charlie)

        // Repeat multiple times to ensure randomized runs always respect exclusions
        repeat(20) {
            val result = strategy.generatePairings(nodes)
            assertTrue(result.isSuccess)

            val pairings = result.getOrThrow()
            pairings.forEach { pairing ->
                assertNotEquals(pairing.source.id, pairing.target.id)
                assertTrue(!pairing.source.exclusionIds.contains(pairing.target.id))
            }

            val aliceTarget = pairings.first { it.source.id == "1" }.target
            assertEquals("3", aliceTarget.id) // Alice can only target Charlie

            val bobTarget = pairings.first { it.source.id == "2" }.target
            assertEquals("1", bobTarget.id) // Bob cannot target Charlie, must target Alice
        }
    }

    @Test
    fun generatePairings_whenExclusionsMakePairingImpossible_returnsFailure() {
        // Alice can only target Bob (if Charlie excluded), but Bob is excluded too -> impossible
        val alice = Node(id = "1", name = "Alice", exclusionIds = setOf("2", "3"))
        val bob = Node(id = "2", name = "Bob")
        val charlie = Node(id = "3", name = "Charlie")

        val result = strategy.generatePairings(listOf(alice, bob, charlie))
        assertTrue(result.isFailure)
    }
}
