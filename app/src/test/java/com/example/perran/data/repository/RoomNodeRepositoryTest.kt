package com.example.perran.data.repository

import app.cash.turbine.test
import com.example.perran.domain.model.Node
import com.example.perran.testing.FakeNodeDao
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RoomNodeRepositoryTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeDao: FakeNodeDao
    private lateinit var repository: RoomNodeRepository

    @Before
    fun setUp() {
        fakeDao = FakeNodeDao()
        repository = RoomNodeRepository(
            nodeDao = fakeDao,
            ioDispatcher = testDispatcher,
        )
    }

    @Test
    fun upsertNode_insertsAndEmitsInNodesFlow() = runTest(testDispatcher) {
        val alice = Node(id = "1", name = "  Alice  ", exclusionIds = setOf("2", "1"))

        repository.nodes.test {
            assertEquals(emptyList<Node>(), awaitItem())

            repository.upsertNode(alice)

            val emitted = awaitItem()
            assertEquals(1, emitted.size)
            assertEquals("Alice", emitted.first().name)
            // Self-exclusion ("1") should be stripped on save
            assertEquals(setOf("2"), emitted.first().exclusionIds)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun upsertNode_whenUpdatingExistingNode_preservesCreationOrder() = runTest(testDispatcher) {
        val alice = Node(id = "1", name = "Alice")
        val bob = Node(id = "2", name = "Bob")

        repository.upsertNode(alice)
        repository.upsertNode(bob)

        val initialTimestamp = fakeDao.getNodeById("1")?.createdAtEpoch
        repository.upsertNode(alice.copy(name = "Alice Updated"))

        val updatedTimestamp = fakeDao.getNodeById("1")?.createdAtEpoch
        assertEquals(initialTimestamp, updatedTimestamp)

        val allNodes = repository.getAllNodes()
        assertEquals(listOf("Alice Updated", "Bob"), allNodes.map { it.name })
    }

    @Test(expected = IllegalArgumentException::class)
    fun upsertNode_withBlankId_throwsException() = runTest(testDispatcher) {
        repository.upsertNode(Node(id = "   ", name = "Alice"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun upsertNode_withBlankName_throwsException() = runTest(testDispatcher) {
        repository.upsertNode(Node(id = "1", name = "   "))
    }

    @Test
    fun getAllNodes_and_getNodeById_returnExpectedNodes() = runTest(testDispatcher) {
        val alice = Node(id = "1", name = "Alice")
        repository.upsertNode(alice)

        assertEquals(listOf(alice), repository.getAllNodes())
        assertEquals(alice, repository.getNodeById("1"))
        assertNull(repository.getNodeById("non-existent"))
        assertNull(repository.getNodeById("   "))
    }

    @Test
    fun removeNode_deletesNodeAndCleansExclusionReferences() = runTest(testDispatcher) {
        val alice = Node(id = "1", name = "Alice", exclusionIds = setOf("2"))
        val bob = Node(id = "2", name = "Bob", exclusionIds = setOf("1"))
        val charlie = Node(id = "3", name = "Charlie", exclusionIds = setOf("2"))

        repository.upsertNode(alice)
        repository.upsertNode(bob)
        repository.upsertNode(charlie)

        repository.removeNode("2")

        val remaining = repository.getAllNodes()
        assertEquals(2, remaining.size)
        assertTrue(remaining.none { it.id == "2" })
        assertEquals(emptySet<String>(), remaining.first { it.id == "1" }.exclusionIds)
        assertEquals(emptySet<String>(), remaining.first { it.id == "3" }.exclusionIds)
    }

    @Test
    fun removeNode_withBlankId_doesNothing() = runTest(testDispatcher) {
        repository.upsertNode(Node(id = "1", name = "Alice"))
        repository.removeNode("  ")
        assertEquals(1, repository.getAllNodes().size)
    }

    @Test
    fun clearAllNodes_removesAllEntries() = runTest(testDispatcher) {
        repository.upsertNode(Node(id = "1", name = "Alice"))
        repository.upsertNode(Node(id = "2", name = "Bob"))

        repository.clearAllNodes()

        assertTrue(repository.getAllNodes().isEmpty())
    }

    @Test
    fun saveNodeWithMutualSync_addsMutualExclusionToPeerNode() = runTest(testDispatcher) {
        val bob = Node(id = "2", name = "Bob")
        repository.upsertNode(bob)

        val alice = Node(id = "1", name = "Alice", exclusionIds = setOf("2"))
        repository.saveNodeWithMutualSync(
            node = alice,
            mutualExclusionIds = setOf("2"),
            removedMutualExclusionIds = emptySet(),
        )

        val savedAlice = repository.getNodeById("1")
        val savedBob = repository.getNodeById("2")
        assertEquals(setOf("2"), savedAlice?.exclusionIds)
        assertEquals(setOf("1"), savedBob?.exclusionIds)
    }

    @Test
    fun saveNodeWithMutualSync_whenMutualRemovedOrConvertedToOneWay_removesFromPeerNode() = runTest(testDispatcher) {
        repository.upsertNode(Node(id = "1", name = "Alice", exclusionIds = setOf("2", "3")))
        repository.upsertNode(Node(id = "2", name = "Bob", exclusionIds = setOf("1")))
        repository.upsertNode(Node(id = "3", name = "Charlie", exclusionIds = setOf("1")))

        // Delete Bob ("2") from Alice's exclusions, and convert Charlie ("3") to one-way on Alice
        val updatedAlice = Node(id = "1", name = "Alice", exclusionIds = setOf("3"))
        repository.saveNodeWithMutualSync(
            node = updatedAlice,
            mutualExclusionIds = emptySet(),
            removedMutualExclusionIds = setOf("2", "3"),
        )

        assertEquals(setOf("3"), repository.getNodeById("1")?.exclusionIds)
        assertEquals(emptySet<String>(), repository.getNodeById("2")?.exclusionIds)
        assertEquals(emptySet<String>(), repository.getNodeById("3")?.exclusionIds)
    }
}
