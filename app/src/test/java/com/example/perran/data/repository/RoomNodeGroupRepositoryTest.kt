package com.example.perran.data.repository

import app.cash.turbine.test
import com.example.perran.domain.model.Node
import com.example.perran.testing.FakeNodeGroupDao
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RoomNodeGroupRepositoryTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeDao: FakeNodeGroupDao
    private lateinit var repository: RoomNodeGroupRepository

    @Before
    fun setUp() {
        fakeDao = FakeNodeGroupDao()
        repository = RoomNodeGroupRepository(
            nodeGroupDao = fakeDao,
            ioDispatcher = testDispatcher,
        )
    }

    @Test
    fun saveUnsavedPoolAsGroup_movesUngroupedNodesIntoNamedGroup() = runTest(testDispatcher) {
        val alice = Node(id = "1", name = "Alice")
        val bob = Node(id = "2", name = "Bob")
        repository.upsertNodeInGroup(alice, groupId = null)
        repository.upsertNodeInGroup(bob, groupId = null)

        val savedGroup = repository.saveUnsavedPoolAsGroup("  Family Pool  ")
        assertEquals("Family Pool", savedGroup.name)

        repository.observeNodesInGroup(savedGroup.id).test {
            val groupNodes = awaitItem()
            assertEquals(listOf("Alice", "Bob"), groupNodes.map { it.name })
            cancelAndIgnoreRemainingEvents()
        }

        repository.observeNodesInGroup(null).test {
            assertTrue(awaitItem().isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun renameGroup_updatesGroupNameAndPreservesMembers() = runTest(testDispatcher) {
        val group = repository.createEmptyGroup("Old Name")
        repository.upsertNodeInGroup(Node(id = "1", name = "Alice"), groupId = group.id)

        repository.renameGroup(group.id, "  New Name  ")

        assertEquals("New Name", repository.getGroupById(group.id)?.name)
        repository.observeNodesInGroup(group.id).test {
            assertEquals(listOf("Alice"), awaitItem().map { it.name })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun deleteGroup_removesGroupAndOrphanedNodes() = runTest(testDispatcher) {
        val group = repository.createEmptyGroup("Temp Group")
        repository.upsertNodeInGroup(Node(id = "1", name = "Alice"), groupId = group.id)

        repository.deleteGroup(group.id)

        assertNull(repository.getGroupById(group.id))
        assertNull(fakeDao.getNodeRecordById("1"))
    }

    @Test
    fun saveNodeWithMutualSyncInGroup_updatesPeerExclusionsInstantly() = runTest(testDispatcher) {
        val group = repository.createEmptyGroup("Team")
        val bob = Node(id = "2", name = "Bob")
        repository.upsertNodeInGroup(bob, groupId = group.id)

        val alice = Node(id = "1", name = "Alice", exclusionIds = setOf("2"))
        repository.saveNodeWithMutualSyncInGroup(
            node = alice,
            groupId = group.id,
            mutualExclusionIds = setOf("2"),
            removedMutualExclusionIds = emptySet(),
        )

        repository.observeNodesInGroup(group.id).test {
            val members = awaitItem().associateBy { it.id }
            assertEquals(setOf("2"), members["1"]?.exclusionIds)
            assertEquals(setOf("1"), members["2"]?.exclusionIds)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun cloneNodesIntoNewGroup_createsIndependentCopyWithRemappedExclusions() = runTest(testDispatcher) {
        val alice = Node(id = "1", name = "Alice", exclusionIds = setOf("2"))
        val bob = Node(id = "2", name = "Bob", exclusionIds = setOf("1"))

        val clonedGroup = repository.cloneNodesIntoNewGroup("Copy Group", listOf(alice, bob))

        repository.observeNodesInGroup(clonedGroup.id).test {
            val clonedNodes = awaitItem()
            assertEquals(2, clonedNodes.size)
            val clonedAlice = clonedNodes.first { it.name == "Alice" }
            val clonedBob = clonedNodes.first { it.name == "Bob" }
            assertNotEquals("1", clonedAlice.id)
            assertNotEquals("2", clonedBob.id)
            assertEquals(setOf(clonedBob.id), clonedAlice.exclusionIds)
            assertEquals(setOf(clonedAlice.id), clonedBob.exclusionIds)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun removeNodeFromGroup_and_clearNodesInGroup_cleanUpNodesWithoutDeletingGroup() = runTest(testDispatcher) {
        val group = repository.createEmptyGroup("League")
        val alice = Node(id = "1", name = "Alice", exclusionIds = setOf("2"))
        val bob = Node(id = "2", name = "Bob", exclusionIds = setOf("1"))
        repository.upsertNodeInGroup(alice, groupId = group.id)
        repository.upsertNodeInGroup(bob, groupId = group.id)

        repository.removeNodeFromGroup("2", group.id)

        repository.observeNodesInGroup(group.id).test {
            val remaining = awaitItem()
            assertEquals(1, remaining.size)
            assertEquals(emptySet<String>(), remaining.first().exclusionIds)
            cancelAndIgnoreRemainingEvents()
        }

        repository.clearNodesInGroup(group.id)

        assertEquals("League", repository.getGroupById(group.id)?.name)
        repository.observeNodesInGroup(group.id).test {
            assertTrue(awaitItem().isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun removeNodeAndClearGroup_preserveNodesReferencedBySavedResult() = runTest(testDispatcher) {
        val dbState = com.example.perran.testing.FakeDatabaseState()
        val groupDao = FakeNodeGroupDao(dbState)
        val savedResultDao = com.example.perran.testing.FakeSavedResultDao(dbState)
        val groupRepo = RoomNodeGroupRepository(groupDao, testDispatcher)
        val savedRepo = RoomSavedResultRepository(savedResultDao, testDispatcher)

        val group = groupRepo.createEmptyGroup("Club")
        val alice = Node(id = "1", name = "Alice")
        val bob = Node(id = "2", name = "Bob")
        groupRepo.upsertNodeInGroup(alice, group.id)
        groupRepo.upsertNodeInGroup(bob, group.id)

        val saved = savedRepo.saveResult(
            name = "Club Match",
            result = com.example.perran.domain.model.PairingResult(
                mode = com.example.perran.domain.model.PairingMode.MUTUAL,
                assignments = listOf(com.example.perran.domain.model.MutualPairing(alice, bob)),
            ),
            groupSize = 2,
        )

        groupRepo.removeNodeFromGroup("1", group.id)
        groupRepo.clearNodesInGroup(group.id)

        // Both nodes should still exist in archived form and remain readable in the saved result
        assertEquals(true, groupDao.getNodeRecordById("1")?.isArchived)
        assertEquals(true, groupDao.getNodeRecordById("2")?.isArchived)
        assertTrue(groupDao.getUngroupedNodesDirectly().isEmpty())
        assertEquals(1, savedRepo.getSavedResultById(saved.id)?.assignments?.size)
    }
}
