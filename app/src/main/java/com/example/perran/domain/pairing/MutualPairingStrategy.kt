package com.example.perran.domain.pairing

import com.example.perran.domain.model.GroupPairing
import com.example.perran.domain.model.MutualPairing
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.PairingAssignment
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.model.PairingResult
import com.example.perran.domain.model.ResultsViewMode
import kotlin.random.Random

/**
 * [PairingStrategy] implementation for Mutual Mode.
 * Partitions all pool nodes into equal-sized mutual groups of [PairingConfig.Mutual.groupSize]
 * (defaulting to 2) such that:
 * 1. Every node belongs to exactly one group of exact size `groupSize`.
 * 2. Exclusions are enforced reciprocally: if A excludes B OR B excludes A (including prior
 *    pairings in [PairingRequest.priorResults]), they cannot be placed in the same group.
 * 3. When `groupSize == 2`, produces [MutualPairing] entries; when `groupSize > 2`, produces
 *    1-indexed [GroupPairing] entries.
 */
class MutualPairingStrategy(
    private val random: Random = Random.Default,
    private val constraintResolver: PairingConstraintResolver = PairingConstraintResolver(),
) : PairingStrategy {

    override val mode: PairingMode = PairingMode.MUTUAL

    override val supportedViewModes: List<ResultsViewMode> = listOf(ResultsViewMode.ROW)

    companion object {
        private const val MAX_SHUFFLE_ATTEMPTS = 150
    }

    override fun checkSolvability(request: PairingRequest): SolvabilityResult {
        val groupSize = resolveGroupSize(request)
        val validationError = validateRequirements(request.nodes, groupSize)
        if (validationError != null) return validationError

        val symmetricConflicts = buildSymmetricConflicts(request)
        val blockingIds = findNodesWithInsufficientCompatiblePeers(
            nodes = request.nodes,
            groupSize = groupSize,
            symmetricConflicts = symmetricConflicts,
        )
        if (blockingIds.isNotEmpty()) {
            return SolvabilityResult.Unsolvable(
                reason = UnsolvableReason.CONSTRAINTS_TOO_RESTRICTIVE,
                message = "One or more nodes do not have enough compatible peers for groups of $groupSize.",
                blockingNodeIds = blockingIds,
            )
        }

        val groups = solvePartition(
            nodes = request.nodes,
            groupSize = groupSize,
            symmetricConflicts = symmetricConflicts,
        )

        return if (groups != null) {
            SolvabilityResult.Solvable
        } else {
            SolvabilityResult.Unsolvable(
                reason = UnsolvableReason.CONSTRAINTS_TOO_RESTRICTIVE,
                message = "Could not partition nodes into conflict-free groups of $groupSize.",
            )
        }
    }

    override fun generate(request: PairingRequest): Result<PairingResult> {
        val groupSize = resolveGroupSize(request)
        val validationError = validateRequirements(request.nodes, groupSize)
        if (validationError != null) {
            return Result.failure(UnsolvablePairingException(validationError))
        }

        val nodes = request.nodes
        val symmetricConflicts = buildSymmetricConflicts(request)
        val blockingIds = findNodesWithInsufficientCompatiblePeers(
            nodes = nodes,
            groupSize = groupSize,
            symmetricConflicts = symmetricConflicts,
        )
        if (blockingIds.isNotEmpty()) {
            return Result.failure(
                UnsolvablePairingException(
                    SolvabilityResult.Unsolvable(
                        reason = UnsolvableReason.CONSTRAINTS_TOO_RESTRICTIVE,
                        message = "One or more nodes do not have enough compatible peers for groups of $groupSize.",
                        blockingNodeIds = blockingIds,
                    )
                )
            )
        }

        // Fast path: uniform random shuffle & chunking for unconstrained or sparse conflict graphs
        repeat(MAX_SHUFFLE_ATTEMPTS) {
            val shuffled = nodes.shuffled(random)
            val candidateGroups = shuffled.chunked(groupSize)
            val allConflictFree = candidateGroups.all { group ->
                isGroupConflictFree(group, symmetricConflicts)
            }
            if (allConflictFree) {
                return Result.success(buildPairingResult(candidateGroups, groupSize))
            }
        }

        // Fallback: exact MRV backtracking over a shuffled node ordering for dense conflict graphs
        val shuffledNodes = nodes.shuffled(random)
        val solvedGroups = solvePartition(
            nodes = shuffledNodes,
            groupSize = groupSize,
            symmetricConflicts = symmetricConflicts,
        )

        if (solvedGroups != null) {
            return Result.success(buildPairingResult(solvedGroups, groupSize))
        }

        return Result.failure(
            UnsolvablePairingException(
                SolvabilityResult.Unsolvable(
                    reason = UnsolvableReason.CONSTRAINTS_TOO_RESTRICTIVE,
                    message = "Could not partition nodes into conflict-free groups of $groupSize.",
                )
            )
        )
    }

    private fun resolveGroupSize(request: PairingRequest): Int {
        return when (val config = request.config) {
            is PairingConfig.Mutual -> config.groupSize
            is PairingConfig.Group -> config.groupSize
            is PairingConfig.Target -> PairingConfig.Mutual.DEFAULT_GROUP_SIZE
        }
    }

    private fun validateRequirements(
        nodes: List<Node>,
        groupSize: Int,
    ): SolvabilityResult.Unsolvable? {
        if (groupSize < PairingConfig.Mutual.MIN_GROUP_SIZE) {
            return SolvabilityResult.Unsolvable(
                reason = UnsolvableReason.INVALID_GROUP_SIZE,
                message = "Group size must be at least ${PairingConfig.Mutual.MIN_GROUP_SIZE}.",
            )
        }
        if (nodes.size < groupSize) {
            return SolvabilityResult.Unsolvable(
                reason = UnsolvableReason.INSUFFICIENT_NODES,
                message = "At least $groupSize nodes are required for mutual groups of $groupSize.",
            )
        }
        if (nodes.size % groupSize != 0) {
            val reason = if (groupSize == PairingConfig.Mutual.DEFAULT_GROUP_SIZE) {
                UnsolvableReason.ODD_NODE_COUNT_FOR_MUTUAL
            } else {
                UnsolvableReason.NODE_COUNT_NOT_MULTIPLE_OF_GROUP_SIZE
            }
            return SolvabilityResult.Unsolvable(
                reason = reason,
                message = "Number of nodes (${nodes.size}) must be a multiple of group size ($groupSize).",
            )
        }
        return null
    }

    private fun buildSymmetricConflicts(request: PairingRequest): Map<String, Set<String>> {
        val effectiveExclusions = constraintResolver.resolveEffectiveExclusions(request)
        val conflicts = request.nodes.associate { it.id to mutableSetOf<String>() }

        for ((sourceId, excludedIds) in effectiveExclusions) {
            for (targetId in excludedIds) {
                if (sourceId != targetId && targetId in conflicts) {
                    conflicts[sourceId]?.add(targetId)
                    conflicts[targetId]?.add(sourceId)
                }
            }
        }
        return conflicts.mapValues { (_, ids) -> ids.toSet() }
    }

    private fun findNodesWithInsufficientCompatiblePeers(
        nodes: List<Node>,
        groupSize: Int,
        symmetricConflicts: Map<String, Set<String>>,
    ): Set<String> {
        val requiredPeers = groupSize - 1
        return nodes
            .filter { node ->
                val nodeConflicts = symmetricConflicts[node.id].orEmpty()
                val compatibleCount = nodes.count { peer ->
                    peer.id != node.id && peer.id !in nodeConflicts
                }
                compatibleCount < requiredPeers
            }
            .map { it.id }
            .toSet()
    }

    private fun isGroupConflictFree(
        group: List<Node>,
        symmetricConflicts: Map<String, Set<String>>,
    ): Boolean {
        for (i in group.indices) {
            val conflicts = symmetricConflicts[group[i].id].orEmpty()
            for (j in i + 1 until group.size) {
                if (group[j].id in conflicts) return false
            }
        }
        return true
    }

    private fun solvePartition(
        nodes: List<Node>,
        groupSize: Int,
        symmetricConflicts: Map<String, Set<String>>,
    ): List<List<Node>>? {
        val n = nodes.size
        val conflictMatrix = Array(n) { i ->
            val conflicts = symmetricConflicts[nodes[i].id].orEmpty()
            BooleanArray(n) { j -> i == j || nodes[j].id in conflicts }
        }
        val used = BooleanArray(n)
        val resultIndices = mutableListOf<IntArray>()

        fun search(remainingCount: Int): Boolean {
            if (remainingCount == 0) return true

            // Forward check & MRV selection: every unused node must have >= groupSize - 1 unused compatible peers
            var anchorIdx = -1
            var minCompatibleCount = Int.MAX_VALUE
            val requiredPeers = groupSize - 1

            for (i in 0 until n) {
                if (used[i]) continue
                var compatible = 0
                for (j in 0 until n) {
                    if (!used[j] && !conflictMatrix[i][j]) {
                        compatible++
                    }
                }
                if (compatible < requiredPeers) return false
                if (compatible < minCompatibleCount) {
                    minCompatibleCount = compatible
                    anchorIdx = i
                }
            }

            if (anchorIdx == -1) return false

            val compatiblePeers = buildList {
                for (j in 0 until n) {
                    if (!used[j] && j != anchorIdx && !conflictMatrix[anchorIdx][j]) {
                        add(j)
                    }
                }
            }

            val currentGroup = IntArray(groupSize)
            currentGroup[0] = anchorIdx
            used[anchorIdx] = true

            fun fillGroup(slot: Int, startPeerIdx: Int): Boolean {
                if (slot == groupSize) {
                    resultIndices.add(currentGroup.copyOf())
                    if (search(remainingCount - groupSize)) {
                        return true
                    }
                    resultIndices.removeAt(resultIndices.lastIndex)
                    return false
                }

                val slotsRemaining = groupSize - slot
                val maxStart = compatiblePeers.size - slotsRemaining
                for (peerPos in startPeerIdx..maxStart) {
                    val candidateIdx = compatiblePeers[peerPos]
                    var compatibleWithGroup = true
                    for (prevSlot in 1 until slot) {
                        if (conflictMatrix[candidateIdx][currentGroup[prevSlot]]) {
                            compatibleWithGroup = false
                            break
                        }
                    }
                    if (compatibleWithGroup) {
                        currentGroup[slot] = candidateIdx
                        used[candidateIdx] = true
                        if (fillGroup(slot + 1, peerPos + 1)) {
                            return true
                        }
                        used[candidateIdx] = false
                    }
                }
                return false
            }

            val solved = fillGroup(slot = 1, startPeerIdx = 0)
            used[anchorIdx] = false
            return solved
        }

        return if (search(n)) {
            resultIndices.map { groupIndices -> groupIndices.map { idx -> nodes[idx] } }
        } else {
            null
        }
    }

    private fun buildPairingResult(
        groups: List<List<Node>>,
        groupSize: Int,
    ): PairingResult {
        val assignments: List<PairingAssignment> = if (groupSize == PairingConfig.Mutual.DEFAULT_GROUP_SIZE) {
            groups.map { pair -> MutualPairing(first = pair[0], second = pair[1]) }
        } else {
            groups.mapIndexed { index, members ->
                GroupPairing(groupNumber = index + 1, members = members)
            }
        }
        return PairingResult(
            mode = PairingMode.MUTUAL,
            assignments = assignments,
        )
    }
}
