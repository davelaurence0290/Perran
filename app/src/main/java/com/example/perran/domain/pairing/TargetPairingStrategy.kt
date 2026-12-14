package com.example.perran.domain.pairing

import com.example.perran.domain.model.Node
import com.example.perran.domain.model.NodePairing
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.model.PairingResult
import com.example.perran.domain.model.ResultsViewMode
import kotlin.random.Random

/**
 * [PairingStrategy] implementation for Target Mode.
 * Each node is assigned a unique target node such that:
 * 1. No node targets itself (A != B).
 * 2. Each node is targeted by exactly one node (1-to-1 matching).
 * 3. Direct and historical exclusions from [PairingRequest.priorResults] are strictly respected.
 */
class TargetPairingStrategy(
    private val random: Random = Random.Default,
    private val constraintResolver: PairingConstraintResolver = PairingConstraintResolver(),
) : PairingStrategy {

    override val mode: PairingMode = PairingMode.TARGET

    override val supportedViewModes: List<ResultsViewMode> = listOf(
        ResultsViewMode.ROW,
        ResultsViewMode.NODE,
    )

    companion object {
        private const val MAX_SHUFFLE_ATTEMPTS = 200
    }

    override fun checkSolvability(request: PairingRequest): SolvabilityResult {
        val nodes = request.nodes
        if (nodes.size < mode.minNodesRequired) {
            return SolvabilityResult.Unsolvable(
                reason = UnsolvableReason.INSUFFICIENT_NODES,
                message = "At least ${mode.minNodesRequired} nodes are required to generate pairings.",
            )
        }

        val effectiveExclusions = constraintResolver.resolveEffectiveExclusions(request)
        val blockingIds = findNodesWithNoValidTargets(nodes, effectiveExclusions)
        if (blockingIds.isNotEmpty()) {
            return SolvabilityResult.Unsolvable(
                reason = UnsolvableReason.CONSTRAINTS_TOO_RESTRICTIVE,
                message = "Could not generate valid pairings because one or more nodes have no valid targets.",
                blockingNodeIds = blockingIds,
            )
        }

        val orderedNodes = orderByFewestCandidates(nodes, effectiveExclusions)
        val solution = solveWithBacktracking(
            nodes = orderedNodes,
            currentIndex = 0,
            effectiveExclusions = effectiveExclusions,
            assignedTargetIds = mutableSetOf(),
            currentPairings = mutableListOf(),
            randomizeCandidates = false,
        )

        return if (solution != null) {
            SolvabilityResult.Solvable
        } else {
            SolvabilityResult.Unsolvable(
                reason = UnsolvableReason.CONSTRAINTS_TOO_RESTRICTIVE,
                message = "Could not generate valid pairings satisfying all exclusion constraints.",
            )
        }
    }

    override fun generate(request: PairingRequest): Result<PairingResult> {
        val nodes = request.nodes
        if (nodes.size < mode.minNodesRequired) {
            return Result.failure(
                UnsolvablePairingException(
                    SolvabilityResult.Unsolvable(
                        reason = UnsolvableReason.INSUFFICIENT_NODES,
                        message = "At least ${mode.minNodesRequired} nodes are required to generate pairings.",
                    )
                )
            )
        }

        val effectiveExclusions = constraintResolver.resolveEffectiveExclusions(request)
        val blockingIds = findNodesWithNoValidTargets(nodes, effectiveExclusions)
        if (blockingIds.isNotEmpty()) {
            return Result.failure(
                UnsolvablePairingException(
                    SolvabilityResult.Unsolvable(
                        reason = UnsolvableReason.CONSTRAINTS_TOO_RESTRICTIVE,
                        message = "Could not generate valid pairings because one or more nodes have no valid targets.",
                        blockingNodeIds = blockingIds,
                    )
                )
            )
        }

        // Try randomized derangement generation first for fast uniform permutations
        repeat(MAX_SHUFFLE_ATTEMPTS) {
            val candidateTargets = nodes.shuffled(random)
            val isValid = nodes.indices.all { i ->
                val source = nodes[i]
                val target = candidateTargets[i]
                source.id != target.id && target.id !in effectiveExclusions[source.id].orEmpty()
            }

            if (isValid) {
                val pairings = nodes.indices.map { i ->
                    NodePairing(source = nodes[i], target = candidateTargets[i])
                }
                return Result.success(
                    PairingResult(
                        mode = PairingMode.TARGET,
                        assignments = pairings,
                    )
                )
            }
        }

        // Fall back to MRV-ordered backtracking with randomized candidate branching for dense graphs
        val orderedNodes = orderByFewestCandidates(nodes, effectiveExclusions)
        val solved = solveWithBacktracking(
            nodes = orderedNodes,
            currentIndex = 0,
            effectiveExclusions = effectiveExclusions,
            assignedTargetIds = mutableSetOf(),
            currentPairings = mutableListOf(),
            randomizeCandidates = true,
        )

        if (solved != null) {
            // Re-align pairings back to the caller's original pool order
            val bySourceId = solved.associateBy { it.source.id }
            val orderedPairings = nodes.mapNotNull { bySourceId[it.id] }
            return Result.success(
                PairingResult(
                    mode = PairingMode.TARGET,
                    assignments = orderedPairings,
                )
            )
        }

        return Result.failure(
            UnsolvablePairingException(
                SolvabilityResult.Unsolvable(
                    reason = UnsolvableReason.CONSTRAINTS_TOO_RESTRICTIVE,
                    message = "Could not generate valid pairings satisfying all exclusion constraints.",
                )
            )
        )
    }

    private fun findNodesWithNoValidTargets(
        nodes: List<Node>,
        effectiveExclusions: Map<String, Set<String>>,
    ): Set<String> {
        return nodes
            .filter { source ->
                val excluded = effectiveExclusions[source.id].orEmpty()
                nodes.none { target -> target.id != source.id && target.id !in excluded }
            }
            .map { it.id }
            .toSet()
    }

    private fun orderByFewestCandidates(
        nodes: List<Node>,
        effectiveExclusions: Map<String, Set<String>>,
    ): List<Node> {
        return nodes.sortedBy { source ->
            val excluded = effectiveExclusions[source.id].orEmpty()
            nodes.count { target -> target.id != source.id && target.id !in excluded }
        }
    }

    private fun solveWithBacktracking(
        nodes: List<Node>,
        currentIndex: Int,
        effectiveExclusions: Map<String, Set<String>>,
        assignedTargetIds: MutableSet<String>,
        currentPairings: MutableList<NodePairing>,
        randomizeCandidates: Boolean,
    ): List<NodePairing>? {
        if (currentIndex == nodes.size) {
            return currentPairings.toList()
        }

        val source = nodes[currentIndex]
        val excluded = effectiveExclusions[source.id].orEmpty()
        val rawCandidates = nodes.filter { target ->
            target.id != source.id &&
                target.id !in excluded &&
                target.id !in assignedTargetIds
        }
        val candidateTargets = if (randomizeCandidates) rawCandidates.shuffled(random) else rawCandidates

        for (target in candidateTargets) {
            assignedTargetIds.add(target.id)
            currentPairings.add(NodePairing(source, target))

            val result = solveWithBacktracking(
                nodes = nodes,
                currentIndex = currentIndex + 1,
                effectiveExclusions = effectiveExclusions,
                assignedTargetIds = assignedTargetIds,
                currentPairings = currentPairings,
                randomizeCandidates = randomizeCandidates,
            )
            if (result != null) return result

            assignedTargetIds.remove(target.id)
            currentPairings.removeAt(currentPairings.lastIndex)
        }

        return null
    }
}
