package com.example.perran.domain.pairing

import com.example.perran.domain.model.GroupPairing
import com.example.perran.domain.model.MutualPairing
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.NodePairing
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.model.PairingResult
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class PairingConstraintResolverTest {

    private lateinit var resolver: PairingConstraintResolver

    @Before
    fun setUp() {
        resolver = PairingConstraintResolver()
    }

    @Test
    fun resolveEffectiveExclusions_combinesDirectAndPriorTargetConstraints() {
        val alice = Node(id = "1", name = "Alice", exclusionIds = setOf("2", "stale-id"))
        val bob = Node(id = "2", name = "Bob")
        val charlie = Node(id = "3", name = "Charlie")

        val prior = PairingResult(
            mode = PairingMode.TARGET,
            assignments = listOf(NodePairing(alice, charlie)),
        )

        val effective = resolver.resolveEffectiveExclusions(
            PairingRequest(
                nodes = listOf(alice, bob, charlie),
                mode = PairingMode.TARGET,
                priorResults = listOf(prior),
            )
        )

        assertEquals(setOf("2", "3"), effective["1"])
        assertEquals(emptySet<String>(), effective["2"])
        assertEquals(emptySet<String>(), effective["3"])
    }

    @Test
    fun resolveEffectiveExclusions_inMutualMode_addsBidirectionalExclusionsFromPriorResults() {
        val alice = Node(id = "1", name = "Alice")
        val bob = Node(id = "2", name = "Bob")
        val charlie = Node(id = "3", name = "Charlie")

        val priorDirected = PairingResult(
            mode = PairingMode.TARGET,
            assignments = listOf(NodePairing(alice, bob)),
        )
        val priorMutual = PairingResult(
            mode = PairingMode.MUTUAL,
            assignments = listOf(MutualPairing(bob, charlie)),
        )

        val effective = resolver.resolveEffectiveExclusions(
            PairingRequest(
                nodes = listOf(alice, bob, charlie),
                mode = PairingMode.MUTUAL,
                priorResults = listOf(priorDirected, priorMutual),
            )
        )

        assertEquals(setOf("2"), effective["1"])
        assertEquals(setOf("1", "3"), effective["2"])
        assertEquals(setOf("2"), effective["3"])
    }

    @Test
    fun resolveEffectiveExclusions_withPriorGroupPairing_excludesFormerGroupmates() {
        val alice = Node(id = "1", name = "Alice")
        val bob = Node(id = "2", name = "Bob")
        val charlie = Node(id = "3", name = "Charlie")
        val dana = Node(id = "4", name = "Dana")

        val priorGroup = PairingResult(
            mode = PairingMode.MUTUAL,
            assignments = listOf(GroupPairing(groupNumber = 1, members = listOf(alice, bob, charlie))),
        )

        val effective = resolver.resolveEffectiveExclusions(
            PairingRequest(
                nodes = listOf(alice, bob, charlie, dana),
                mode = PairingMode.MUTUAL,
                priorResults = listOf(priorGroup),
            )
        )

        assertEquals(setOf("2", "3"), effective["1"])
        assertEquals(setOf("1", "3"), effective["2"])
        assertEquals(setOf("1", "2"), effective["3"])
        assertEquals(emptySet<String>(), effective["4"])
    }
}
