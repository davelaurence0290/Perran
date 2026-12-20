package com.example.perran.data.repository

import com.example.perran.data.local.dao.SavedResultDao
import com.example.perran.data.local.entity.NodeEntity
import com.example.perran.data.local.entity.SavedResultEntity
import com.example.perran.data.local.entity.SavedResultParticipantEntity
import com.example.perran.domain.model.GroupPairing
import com.example.perran.domain.model.MutualPairing
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.NodePairing
import com.example.perran.domain.model.PairingAssignment
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.model.PairingResult
import com.example.perran.domain.model.SavedResultSummary
import com.example.perran.domain.repository.SavedResultRepository
import java.util.UUID
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Room-backed implementation of [SavedResultRepository].
 */
class RoomSavedResultRepository(
    private val savedResultDao: SavedResultDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : SavedResultRepository {

    override val savedResults: Flow<List<SavedResultSummary>> = savedResultDao
        .observeAllSavedResults()
        .map { entities -> entities.map { it.toSummary() } }
        .flowOn(ioDispatcher)

    override suspend fun getSavedResultById(resultId: String): PairingResult? = withContext(ioDispatcher) {
        if (resultId.isBlank()) return@withContext null
        val resultEntity = savedResultDao.getSavedResultById(resultId) ?: return@withContext null
        val participants = savedResultDao.getParticipantsForResult(resultId)

        val assignments = participants
            .groupBy { it.assignmentIndex }
            .toSortedMap()
            .values
            .mapNotNull { entryParticipants -> entryParticipants.toPairingAssignment() }

        PairingResult(
            id = resultEntity.id,
            mode = PairingMode.fromId(resultEntity.modeId),
            assignments = assignments,
            generatedAtEpochMillis = resultEntity.createdAtEpoch,
            label = resultEntity.name,
        )
    }

    override suspend fun saveResult(
        name: String,
        result: PairingResult,
        groupSize: Int,
    ): SavedResultSummary = withContext(ioDispatcher) {
        val trimmedName = name.trim()
        require(trimmedName.isNotBlank()) { "Result name must not be blank" }
        require(result.assignments.isNotEmpty()) { "Cannot save an empty pairing result" }

        val savedId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val entity = SavedResultEntity(
            id = savedId,
            name = trimmedName,
            modeId = result.mode.id,
            groupSize = groupSize.coerceAtLeast(1),
            assignmentCount = result.assignments.size,
            createdAtEpoch = now,
        )

        val participantEntities = buildList {
            result.assignments.forEachIndexed { assignmentIndex, assignment ->
                when (assignment) {
                    is NodePairing -> {
                        add(
                            SavedResultParticipantEntity(
                                resultId = savedId,
                                assignmentIndex = assignmentIndex,
                                assignmentType = SavedResultParticipantEntity.TYPE_TARGET,
                                groupNumber = 0,
                                memberOrder = 0,
                                nodeId = assignment.source.id,
                                nodeNameSnapshot = assignment.source.name,
                            )
                        )
                        add(
                            SavedResultParticipantEntity(
                                resultId = savedId,
                                assignmentIndex = assignmentIndex,
                                assignmentType = SavedResultParticipantEntity.TYPE_TARGET,
                                groupNumber = 0,
                                memberOrder = 1,
                                nodeId = assignment.target.id,
                                nodeNameSnapshot = assignment.target.name,
                            )
                        )
                    }

                    is MutualPairing -> {
                        add(
                            SavedResultParticipantEntity(
                                resultId = savedId,
                                assignmentIndex = assignmentIndex,
                                assignmentType = SavedResultParticipantEntity.TYPE_MUTUAL,
                                groupNumber = 0,
                                memberOrder = 0,
                                nodeId = assignment.first.id,
                                nodeNameSnapshot = assignment.first.name,
                            )
                        )
                        add(
                            SavedResultParticipantEntity(
                                resultId = savedId,
                                assignmentIndex = assignmentIndex,
                                assignmentType = SavedResultParticipantEntity.TYPE_MUTUAL,
                                groupNumber = 0,
                                memberOrder = 1,
                                nodeId = assignment.second.id,
                                nodeNameSnapshot = assignment.second.name,
                            )
                        )
                    }

                    is GroupPairing -> {
                        assignment.members.forEachIndexed { memberIndex, member ->
                            add(
                                SavedResultParticipantEntity(
                                    resultId = savedId,
                                    assignmentIndex = assignmentIndex,
                                    assignmentType = SavedResultParticipantEntity.TYPE_GROUP,
                                    groupNumber = assignment.groupNumber,
                                    memberOrder = memberIndex,
                                    nodeId = member.id,
                                    nodeNameSnapshot = member.name,
                                )
                            )
                        }
                    }
                }
            }
        }

        val fallbackNodes = result.assignments
            .flatMap { it.participants }
            .distinctBy { it.id }
            .map { node ->
                NodeEntity(
                    id = node.id,
                    name = node.name,
                    exclusionIds = node.exclusionIds,
                    createdAtEpoch = now,
                    isArchived = true,
                )
            }

        savedResultDao.saveResultWithParticipants(
            result = entity,
            missingFallbackNodes = fallbackNodes,
            participants = participantEntities,
        )

        entity.toSummary()
    }

    override suspend fun renameSavedResult(resultId: String, newName: String) {
        withContext(ioDispatcher) {
            val trimmedName = newName.trim()
            require(resultId.isNotBlank()) { "Result ID must not be blank" }
            require(trimmedName.isNotBlank()) { "Result name must not be blank" }
            savedResultDao.updateSavedResultName(resultId = resultId, name = trimmedName)
        }
    }

    override suspend fun deleteSavedResult(resultId: String) {
        withContext(ioDispatcher) {
            if (resultId.isBlank()) return@withContext
            savedResultDao.deleteSavedResultAndCleanOrphans(resultId)
        }
    }

    private fun SavedResultEntity.toSummary(): SavedResultSummary {
        return SavedResultSummary(
            id = id,
            name = name,
            mode = PairingMode.fromId(modeId),
            groupSize = groupSize,
            assignmentCount = assignmentCount,
            createdAtEpochMillis = createdAtEpoch,
        )
    }

    private fun List<SavedResultParticipantEntity>.toPairingAssignment(): PairingAssignment? {
        if (isEmpty()) return null
        val sorted = sortedBy { it.memberOrder }
        return when (sorted.first().assignmentType) {
            SavedResultParticipantEntity.TYPE_TARGET -> {
                if (sorted.size < 2) return null
                NodePairing(
                    source = sorted[0].toNode(),
                    target = sorted[1].toNode(),
                )
            }

            SavedResultParticipantEntity.TYPE_MUTUAL -> {
                if (sorted.size < 2) return null
                MutualPairing(
                    first = sorted[0].toNode(),
                    second = sorted[1].toNode(),
                )
            }

            SavedResultParticipantEntity.TYPE_GROUP -> {
                GroupPairing(
                    groupNumber = sorted.first().groupNumber,
                    members = sorted.map { it.toNode() },
                )
            }

            else -> null
        }
    }

    private fun SavedResultParticipantEntity.toNode(): Node {
        return Node(
            id = nodeId,
            name = nodeNameSnapshot,
        )
    }
}
