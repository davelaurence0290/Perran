package com.example.perran.domain.pairing

import com.example.perran.domain.model.GroupPairing
import com.example.perran.domain.model.MutualPairing
import com.example.perran.domain.model.NodePairing
import com.example.perran.domain.model.PairingMode

/**
 * Combines explicit per-node exclusions with dynamic constraints derived from prior [com.example.perran.domain.model.PairingResult] runs.
 * Keeping dynamic historical constraints separate from persisted [com.example.perran.domain.model.Node.exclusionIds]
 * ensures prior-year non-repeat rules never mutate the user's saved node definitions.
 */
class PairingConstraintResolver {

    /**
     * Computes a map of node ID -> effective excluded target node IDs for the given [request].
     */
    fun resolveEffectiveExclusions(request: PairingRequest): Map<String, Set<String>> {
        val poolIds = request.nodes.map { it.id }.toSet()
        val effectiveMap = request.nodes.associate { node ->
            // Filter to active pool IDs and always disallow self-pairing
            node.id to ((node.exclusionIds intersect poolIds) - node.id).toMutableSet()
        }

        for (priorResult in request.priorResults) {
            for (assignment in priorResult.assignments) {
                when (assignment) {
                    is NodePairing -> {
                        val sourceId = assignment.source.id
                        val targetId = assignment.target.id
                        if (sourceId in poolIds && targetId in poolIds && sourceId != targetId) {
                            effectiveMap[sourceId]?.add(targetId)
                            // In Mutual mode, repeating a prior directed pairing in either direction is disallowed
                            if (request.mode == PairingMode.MUTUAL) {
                                effectiveMap[targetId]?.add(sourceId)
                            }
                        }
                    }

                    is MutualPairing -> {
                        val firstId = assignment.first.id
                        val secondId = assignment.second.id
                        if (firstId in poolIds && secondId in poolIds && firstId != secondId) {
                            effectiveMap[firstId]?.add(secondId)
                            effectiveMap[secondId]?.add(firstId)
                        }
                    }

                    is GroupPairing -> {
                        val activeMemberIds = assignment.members
                            .map { it.id }
                            .filter { it in poolIds }
                        for (memberId in activeMemberIds) {
                            for (peerId in activeMemberIds) {
                                if (memberId != peerId) {
                                    effectiveMap[memberId]?.add(peerId)
                                }
                            }
                        }
                    }
                }
            }
        }

        return effectiveMap.mapValues { (_, exclusions) -> exclusions.toSet() }
    }
}
