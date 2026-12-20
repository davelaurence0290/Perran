package com.example.perran.data.repository

import app.cash.turbine.test
import com.example.perran.domain.model.GroupPairing
import com.example.perran.domain.model.MutualPairing
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.NodePairing
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.model.PairingResult
import com.example.perran.testing.FakeDatabaseState
import com.example.perran.testing.FakeNodeGroupDao
import com.example.perran.testing.FakeSavedResultDao
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RoomSavedResultRepositoryTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var dbState: FakeDatabaseState
    private lateinit var nodeGroupDao: FakeNodeGroupDao
    private lateinit var savedResultDao: FakeSavedResultDao
    private lateinit var nodeGroupRepository: RoomNodeGroupRepository
    private lateinit var savedResultRepository: RoomSavedResultRepository

    @Before
    fun setUp() {
        dbState = FakeDatabaseState()
        nodeGroupDao = FakeNodeGroupDao(dbState)
        savedResultDao = FakeSavedResultDao(dbState)
        nodeGroupRepository = RoomNodeGroupRepository(
            nodeGroupDao = nodeGroupDao,
            ioDispatcher = testDispatcher,
        )
        savedResultRepository = RoomSavedResultRepository(
            savedResultDao = savedResultDao,
            ioDispatcher = testDispatcher,
        )
    }

    @Test
    fun saveAndLoadTargetResult_preservesAssignmentsAndMetadata() = runTest(testDispatcher) {
        val alice = Node(id = "1", name = "Alice")
        val bob = Node(id = "2", name = "Bob")
        val charlie = Node(id = "3", name = "Charlie")

        val summary = savedResultRepository.saveResult(
            name = "  Holiday Exchange  ",
            result = PairingResult(
                mode = PairingMode.TARGET,
                assignments = listOf(
                    NodePairing(source = alice, target = bob),
                    NodePairing(source = bob, target = charlie),
                    NodePairing(source = charlie, target = alice),
                ),
            ),
        )

        assertEquals("Holiday Exchange", summary.name)
        assertEquals(PairingMode.TARGET, summary.mode)
        assertEquals(3, summary.assignmentCount)

        val loaded = savedResultRepository.getSavedResultById(summary.id)
        assertNotNull(loaded)
        assertEquals("Holiday Exchange", loaded?.label)
        assertEquals(PairingMode.TARGET, loaded?.mode)
        assertEquals(
            listOf(
                NodePairing(source = alice, target = bob),
                NodePairing(source = bob, target = charlie),
                NodePairing(source = charlie, target = alice),
            ),
            loaded?.assignments,
        )
    }

    @Test
    fun saveAndLoadMutualGroupResult_preservesGroupSizeAndMembers() = runTest(testDispatcher) {
        val nodes = (1..6).map { Node(id = "$it", name = "Node $it") }
        val groupAssignments = listOf(
            GroupPairing(groupNumber = 1, members = nodes.subList(0, 3)),
            GroupPairing(groupNumber = 2, members = nodes.subList(3, 6)),
        )

        val summary = savedResultRepository.saveResult(
            name = "Trivia Teams",
            result = PairingResult(mode = PairingMode.MUTUAL, assignments = groupAssignments),
            groupSize = 3,
        )

        assertEquals(PairingMode.MUTUAL, summary.mode)
        assertEquals(3, summary.groupSize)
        assertEquals(2, summary.assignmentCount)

        val loaded = savedResultRepository.getSavedResultById(summary.id)
        assertEquals(groupAssignments, loaded?.assignments)
    }

    @Test
    fun renameSavedResult_updatesNameInStreamAndDetail() = runTest(testDispatcher) {
        val alice = Node(id = "1", name = "Alice")
        val bob = Node(id = "2", name = "Bob")
        val summary = savedResultRepository.saveResult(
            name = "Old Name",
            result = PairingResult(
                mode = PairingMode.MUTUAL,
                assignments = listOf(MutualPairing(first = alice, second = bob)),
            ),
            groupSize = 2,
        )

        savedResultRepository.renameSavedResult(summary.id, "  New Name  ")

        savedResultRepository.savedResults.test {
            val list = awaitItem()
            assertEquals(1, list.size)
            assertEquals("New Name", list.first().name)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals("New Name", savedResultRepository.getSavedResultById(summary.id)?.label)
    }

    @Test
    fun deletingGroup_doesNotCascadeDeleteNodesFeaturedInSavedResult() = runTest(testDispatcher) {
        val group = nodeGroupRepository.createEmptyGroup("Family")
        val alice = Node(id = "1", name = "Alice")
        val bob = Node(id = "2", name = "Bob")
        nodeGroupRepository.upsertNodeInGroup(alice, group.id)
        nodeGroupRepository.upsertNodeInGroup(bob, group.id)

        val saved = savedResultRepository.saveResult(
            name = "Family 2026",
            result = PairingResult(
                mode = PairingMode.TARGET,
                assignments = listOf(
                    NodePairing(source = alice, target = bob),
                    NodePairing(source = bob, target = alice),
                ),
            ),
        )

        // Delete the parent node group
        nodeGroupRepository.deleteGroup(group.id)

        // Nodes are archived rather than deleted, and do not leak into the unsaved pool
        assertNotNull(nodeGroupDao.getNodeRecordById("1"))
        assertTrue(nodeGroupDao.getNodeRecordById("1")?.isArchived == true)
        assertTrue(nodeGroupDao.getUngroupedNodesDirectly().isEmpty())

        // Saved result still renders all nodes intact
        val loaded = savedResultRepository.getSavedResultById(saved.id)
        assertNotNull(loaded)
        assertEquals(2, loaded?.assignments?.size)
        assertEquals("Alice", loaded?.directedPairings?.first()?.source?.name)
        assertEquals("Bob", loaded?.directedPairings?.first()?.target?.name)

        // Deleting the saved result cleans up the now-unreferenced archived nodes
        savedResultRepository.deleteSavedResult(saved.id)
        assertNull(savedResultRepository.getSavedResultById(saved.id))
        assertNull(nodeGroupDao.getNodeRecordById("1"))
        assertNull(nodeGroupDao.getNodeRecordById("2"))
    }
}
