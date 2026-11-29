package com.example.perran.domain.pairing

import com.example.perran.domain.model.Node
import com.example.perran.domain.model.NodePairing
import kotlin.random.Random

/**
 * Strategy responsible for generating randomized target pairings.
 * In Target Mode, each node is assigned a single target node such that:
 * 1. No node targets itself (A != B).
 * 2. Each node is targeted by exactly one node (1-to-1 matching).
 * 3. Exclusions are strictly respected (A cannot target B if B is in A.exclusionIds).
 */
class TargetPairingStrategy(
    private val random: Random = Random.Default
) {
    companion object {
        private const val MAX_SHUFFLE_ATTEMPTS = 200
    }

    /**
     * Generates a valid list of pairings for the given nodes pool, or returns a failure
     * if no valid pairing can satisfy the exclusion constraints.
     */
    fun generatePairings(nodes: List<Node>): Result<List<NodePairing>> {
        if (nodes.size < 2) {
            return Result.failure(IllegalArgumentException("At least 2 nodes are required to generate pairings."))
        }

        // Try randomized derangement generation
        repeat(MAX_SHUFFLE_ATTEMPTS) {
            val candidateTargets = nodes.shuffled(random)
            val isValid = nodes.indices.all { i ->
                val source = nodes[i]
                val target = candidateTargets[i]
                source.id != target.id && !source.exclusionIds.contains(target.id)
            }

            if (isValid) {
                val pairings = nodes.indices.map { i ->
                    NodePairing(source = nodes[i], target = candidateTargets[i])
                }
                return Result.success(pairings)
            }
        }

        // If simple shuffling fails due to dense exclusions, try recursive backtracking
        val backtrackingResult = solveWithBacktracking(
            nodes = nodes,
            currentIndex = 0,
            assignedTargetIds = mutableSetOf(),
            currentPairings = mutableListOf()
        )

        return backtrackingResult ?: Result.failure(
            IllegalStateException("Could not generate valid pairings satisfying all exclusion constraints.")
        )
    }

    private fun solveWithBacktracking(
        nodes: List<Node>,
        currentIndex: Int,
        assignedTargetIds: MutableSet<String>,
        currentPairings: MutableList<NodePairing>
    ): Result<List<NodePairing>>? {
        if (currentIndex == nodes.size) {
            return Result.success(currentPairings.toList())
        }

        val source = nodes[currentIndex]
        val candidateTargets = nodes
            .filter { target ->
                target.id != source.id &&
                    !source.exclusionIds.contains(target.id) &&
                    !assignedTargetIds.contains(target.id)
            }
            .shuffled(random)

        for (target in candidateTargets) {
            assignedTargetIds.add(target.id)
            currentPairings.add(NodePairing(source, target))

            val result = solveWithBacktracking(nodes, currentIndex + 1, assignedTargetIds, currentPairings)
            if (result != null) return result

            assignedTargetIds.remove(target.id)
            currentPairings.removeAt(currentPairings.lastIndex)
        }

        return null
    }
}
