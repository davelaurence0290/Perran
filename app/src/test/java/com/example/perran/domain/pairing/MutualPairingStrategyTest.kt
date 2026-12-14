package com.example.perran.domain.pairing

import com.example.perran.domain.model.MutualPairing
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.NodePairing
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.model.PairingResult
import com.example.perran.domain.model.ResultsViewMode
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MutualPairingStrategyTest {

    private fun strategy(seed: Int = 42): MutualPairingStrategy =
        MutualPairingStrategy(random = Random(seed))

    @Test
    fun supportedViewModes_containsOnlyRowView() {
        assertEquals(listOf(ResultsViewMode.ROW), strategy().supportedViewModes)
    }

    @Test
    fun generate_whenFewerNodesThanGroupSize_failsWithInsufficientNodes() {
        val nodes = listOf(Node(id = "1", name = "Alice"), Node(id = "2", name = "Bob"))
        val request = PairingRequest(
            nodes = nodes,
            mode = PairingMode.MUTUAL,
            config = PairingConfig.Mutual(groupSize = 3),
        )

        val solvability = strategy().checkSolvability(request)
        assertTrue(solvability is SolvabilityResult.Unsolvable)
        assertEquals(UnsolvableReason.INSUFFICIENT_NODES, (solvability as SolvabilityResult.Unsolvable).reason)

        val result = strategy().generate(request)
        assertTrue(result.isFailure)
    }

    @Test
    fun generate_whenGroupSizeBelowMinimum_failsWithInvalidGroupSize() {
        val nodes = listOf(Node(id = "1", name = "Alice"), Node(id = "2", name = "Bob"))
        val request = PairingRequest(
            nodes = nodes,
            mode = PairingMode.MUTUAL,
            config = PairingConfig.Mutual(groupSize = 1),
        )

        val solvability = strategy().checkSolvability(request)
        assertTrue(solvability is SolvabilityResult.Unsolvable)
        assertEquals(UnsolvableReason.INVALID_GROUP_SIZE, (solvability as SolvabilityResult.Unsolvable).reason)
    }

    @Test
    fun generate_whenOddCountForDefaultPairSize_failsWithOddNodeCountReason() {
        val nodes = listOf(
            Node(id = "1", name = "Alice"),
            Node(id = "2", name = "Bob"),
            Node(id = "3", name = "Charlie"),
        )
        val request = PairingRequest(
            nodes = nodes,
            mode = PairingMode.MUTUAL,
            config = PairingConfig.Mutual(groupSize = 2),
        )

        val solvability = strategy().checkSolvability(request)
        assertTrue(solvability is SolvabilityResult.Unsolvable)
        assertEquals(
            UnsolvableReason.ODD_NODE_COUNT_FOR_MUTUAL,
            (solvability as SolvabilityResult.Unsolvable).reason,
        )
        assertTrue(strategy().generate(request).isFailure)
    }

    @Test
    fun generate_whenNotMultipleOfGroupSizeAboveTwo_failsWithNotMultipleReason() {
        val nodes = (1..5).map { Node(id = "$it", name = "Node $it") }
        val request = PairingRequest(
            nodes = nodes,
            mode = PairingMode.MUTUAL,
            config = PairingConfig.Mutual(groupSize = 3),
        )

        val solvability = strategy().checkSolvability(request)
        assertTrue(solvability is SolvabilityResult.Unsolvable)
        assertEquals(
            UnsolvableReason.NODE_COUNT_NOT_MULTIPLE_OF_GROUP_SIZE,
            (solvability as SolvabilityResult.Unsolvable).reason,
        )
        assertTrue(strategy().generate(request).isFailure)
    }

    @Test
    fun generate_withDefaultGroupSizeTwo_producesDisjointMutualPairings() {
        val nodes = (1..6).map { Node(id = "$it", name = "Player $it") }
        val request = PairingRequest(
            nodes = nodes,
            mode = PairingMode.MUTUAL,
            config = PairingConfig.Mutual(),
        )

        val result = strategy().generate(request).getOrThrow()
        assertEquals(PairingMode.MUTUAL, result.mode)
        assertEquals(3, result.mutualPairings.size)
        assertTrue(result.groupPairings.isEmpty())

        val assignedIds = result.mutualPairings.flatMap { listOf(it.first.id, it.second.id) }
        assertEquals(nodes.size, assignedIds.size)
        assertEquals(nodes.map { it.id }.toSet(), assignedIds.toSet())
        result.mutualPairings.forEach { pair ->
            assertNotEquals(pair.first.id, pair.second.id)
        }
    }

    @Test
    fun generate_withGroupSizeThree_producesDisjointGroupPairings() {
        val nodes = (1..6).map { Node(id = "$it", name = "Player $it") }
        val request = PairingRequest(
            nodes = nodes,
            mode = PairingMode.MUTUAL,
            config = PairingConfig.Mutual(groupSize = 3),
        )

        val result = strategy().generate(request).getOrThrow()
        assertEquals(2, result.groupPairings.size)
        assertTrue(result.mutualPairings.isEmpty())
        assertEquals(listOf(1, 2), result.groupPairings.map { it.groupNumber })
        assertTrue(result.groupPairings.all { it.members.size == 3 })

        val assignedIds = result.groupPairings.flatMap { group -> group.members.map { it.id } }
        assertEquals(nodes.size, assignedIds.size)
        assertEquals(nodes.map { it.id }.toSet(), assignedIds.toSet())
    }

    @Test
    fun generate_enforcesOneWayExclusionsMutuallyViaBacktracking() {
        // Alice one-way excludes Bob and Charlie -> Alice MUST pair with Dana, leaving Bob <-> Charlie
        val alice = Node(id = "1", name = "Alice", exclusionIds = setOf("2", "3"))
        val bob = Node(id = "2", name = "Bob")
        val charlie = Node(id = "3", name = "Charlie")
        val dana = Node(id = "4", name = "Dana")

        val request = PairingRequest(
            nodes = listOf(alice, bob, charlie, dana),
            mode = PairingMode.MUTUAL,
            config = PairingConfig.Mutual(groupSize = 2),
        )

        assertEquals(SolvabilityResult.Solvable, strategy().checkSolvability(request))

        repeat(15) { seed ->
            val result = strategy(seed).generate(request).getOrThrow()
            val pairSets = result.mutualPairings.map { setOf(it.first.id, it.second.id) }.toSet()
            assertEquals(setOf(setOf("1", "4"), setOf("2", "3")), pairSets)
        }
    }

    @Test
    fun checkSolvabilityAndGenerate_detectUnsolvableConflictGraph() {
        // Alice excludes Bob & Charlie (must pair with Dana); Bob also excludes Charlie -> impossible
        val alice = Node(id = "1", name = "Alice", exclusionIds = setOf("2", "3"))
        val bob = Node(id = "2", name = "Bob", exclusionIds = setOf("3"))
        val charlie = Node(id = "3", name = "Charlie")
        val dana = Node(id = "4", name = "Dana")

        val request = PairingRequest(
            nodes = listOf(alice, bob, charlie, dana),
            mode = PairingMode.MUTUAL,
            config = PairingConfig.Mutual(groupSize = 2),
        )

        val solvability = strategy().checkSolvability(request)
        assertTrue(solvability is SolvabilityResult.Unsolvable)
        assertEquals(
            UnsolvableReason.CONSTRAINTS_TOO_RESTRICTIVE,
            (solvability as SolvabilityResult.Unsolvable).reason,
        )

        val result = strategy().generate(request)
        assertTrue(result.isFailure)
    }

    @Test
    fun generate_withPriorResults_doesNotRepeatPriorPairingsOrGroups() {
        val alice = Node(id = "1", name = "Alice")
        val bob = Node(id = "2", name = "Bob")
        val charlie = Node(id = "3", name = "Charlie")
        val dana = Node(id = "4", name = "Dana")

        val priorDirected = PairingResult(
            mode = PairingMode.TARGET,
            assignments = listOf(NodePairing(alice, bob)),
        )
        val priorMutual = PairingResult(
            mode = PairingMode.MUTUAL,
            assignments = listOf(MutualPairing(alice, charlie)),
        )

        val request = PairingRequest(
            nodes = listOf(alice, bob, charlie, dana),
            mode = PairingMode.MUTUAL,
            config = PairingConfig.Mutual(groupSize = 2),
            priorResults = listOf(priorDirected, priorMutual),
        )

        val result = strategy().generate(request).getOrThrow()
        val pairSets = result.mutualPairings.map { setOf(it.first.id, it.second.id) }.toSet()
        // Alice cannot pair with Bob or Charlie, so she must pair with Dana
        assertTrue(setOf("1", "4") in pairSets)
        assertFalse(setOf("1", "2") in pairSets)
        assertFalse(setOf("1", "3") in pairSets)
    }

    @Test
    fun generate_forGroupSizeThree_respectsExclusions() {
        val alice = Node(id = "1", name = "Alice", exclusionIds = setOf("2", "3"))
        val bob = Node(id = "2", name = "Bob")
        val charlie = Node(id = "3", name = "Charlie")
        val dana = Node(id = "4", name = "Dana")
        val evan = Node(id = "5", name = "Evan")
        val fiona = Node(id = "6", name = "Fiona")

        val request = PairingRequest(
            nodes = listOf(alice, bob, charlie, dana, evan, fiona),
            mode = PairingMode.MUTUAL,
            config = PairingConfig.Mutual(groupSize = 3),
        )

        val result = strategy().generate(request).getOrThrow()
        val aliceGroup = result.groupPairings.first { group ->
            group.members.any { it.id == "1" }
        }
        val aliceGroupIds = aliceGroup.members.map { it.id }.toSet()
        assertFalse("2" in aliceGroupIds)
        assertFalse("3" in aliceGroupIds)
    }
}
