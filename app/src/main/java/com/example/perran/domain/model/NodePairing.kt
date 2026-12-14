package com.example.perran.domain.model

import androidx.compose.runtime.Immutable

/**
 * Polymorphic output unit produced by a pairing run.
 * Allows results rendering and constraint extraction to operate across
 * Target Mode, Mutual Matching Mode, and Group Mode using a single contract.
 */
@Immutable
sealed interface PairingAssignment {
    val participants: List<Node>
}

/**
 * Represents a directed pairing assignment where [source] targets [target].
 *
 * @param source The origin node making the assignment.
 * @param target The recipient node assigned as the target.
 */
@Immutable
data class NodePairing(
    val source: Node,
    val target: Node,
) : PairingAssignment {
    override val participants: List<Node>
        get() = listOf(source, target)
}

/**
 * Represents a reciprocal two-way partnership where [first] and [second] are paired together.
 */
@Immutable
data class MutualPairing(
    val first: Node,
    val second: Node,
) : PairingAssignment {
    override val participants: List<Node>
        get() = listOf(first, second)
}

/**
 * Represents an unordered group partition of [members] produced in Group Mode.
 */
@Immutable
data class GroupPairing(
    val groupNumber: Int,
    val members: List<Node>,
) : PairingAssignment {
    override val participants: List<Node>
        get() = members
}
