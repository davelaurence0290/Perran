package com.example.perran.ui.node

import app.cash.turbine.test
import com.example.perran.domain.model.Node
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NodeEditViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var viewModel: NodeEditViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        viewModel = NodeEditViewModel()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initialize_whenNodeToEditIsNull_setsUpNewNodeState() {
        val pool = listOf(Node(id = "1", name = "Alice"), Node(id = "2", name = "Bob"))
        viewModel.initialize(nodeToEdit = null, allPoolNodes = pool)

        val state = viewModel.uiState.value
        assertFalse(state.isEditMode)
        assertTrue(state.nodeId.isNotBlank())
        assertEquals("", state.name)
        assertTrue(state.selectedExclusionIds.isEmpty())
        assertEquals(2, state.availablePoolNodes.size)
        assertFalse(state.isSaveEnabled)
    }

    @Test
    fun initialize_whenNodeToEditIsProvided_populatesExistingNodeData() {
        val alice = Node(id = "1", name = "Alice", exclusionIds = setOf("2"))
        val bob = Node(id = "2", name = "Bob")
        val pool = listOf(alice, bob)

        viewModel.initialize(nodeToEdit = alice, allPoolNodes = pool)

        val state = viewModel.uiState.value
        assertTrue(state.isEditMode)
        assertEquals("1", state.nodeId)
        assertEquals("Alice", state.name)
        assertEquals(setOf("2"), state.selectedExclusionIds)
        // Alice should not be in available exclusions for herself
        assertEquals(listOf(bob), state.availablePoolNodes)
        assertTrue(state.isSaveEnabled)
    }

    @Test
    fun updateName_whenValid_updatesNameAndEnablesSave() {
        viewModel.initialize(nodeToEdit = null, allPoolNodes = emptyList())

        viewModel.onAction(NodeEditUserAction.UpdateName("Charlie"))

        val state = viewModel.uiState.value
        assertEquals("Charlie", state.name)
        assertTrue(state.isSaveEnabled)
    }

    @Test
    fun updateName_whenBlank_disablesSave() {
        viewModel.initialize(nodeToEdit = null, allPoolNodes = emptyList())

        viewModel.onAction(NodeEditUserAction.UpdateName("Charlie"))
        assertTrue(viewModel.uiState.value.isSaveEnabled)

        viewModel.onAction(NodeEditUserAction.UpdateName("   "))
        assertFalse(viewModel.uiState.value.isSaveEnabled)
    }

    @Test
    fun updateSearchQuery_filtersAvailableSearchResults() {
        val pool = listOf(
            Node(id = "1", name = "Alice"),
            Node(id = "2", name = "Bob"),
            Node(id = "3", name = "Alicia")
        )
        viewModel.initialize(nodeToEdit = null, allPoolNodes = pool)

        viewModel.onAction(NodeEditUserAction.UpdateSearchQuery("Ali"))

        val searchResults = viewModel.uiState.value.filteredSearchResults
        assertEquals(2, searchResults.size)
        assertTrue(searchResults.any { it.name == "Alice" })
        assertTrue(searchResults.any { it.name == "Alicia" })
        assertFalse(searchResults.any { it.name == "Bob" })
    }

    @Test
    fun toggleExclusion_addsAndRemovesExclusionId() {
        val pool = listOf(Node(id = "1", name = "Bob"))
        viewModel.initialize(nodeToEdit = null, allPoolNodes = pool)

        // Toggle on
        viewModel.onAction(NodeEditUserAction.ToggleExclusion("1"))
        assertTrue(viewModel.uiState.value.selectedExclusionIds.contains("1"))
        assertEquals(1, viewModel.uiState.value.selectedExclusionNodes.size)

        // Toggle off
        viewModel.onAction(NodeEditUserAction.ToggleExclusion("1"))
        assertFalse(viewModel.uiState.value.selectedExclusionIds.contains("1"))
        assertTrue(viewModel.uiState.value.selectedExclusionNodes.isEmpty())
    }

    @Test
    fun removeExclusion_removesSpecifiedExclusionId() {
        val pool = listOf(Node(id = "1", name = "Bob"), Node(id = "2", name = "Charlie"))
        viewModel.initialize(nodeToEdit = null, allPoolNodes = pool)

        viewModel.onAction(NodeEditUserAction.ToggleExclusion("1"))
        viewModel.onAction(NodeEditUserAction.ToggleExclusion("2"))
        assertEquals(2, viewModel.uiState.value.selectedExclusionIds.size)

        viewModel.onAction(NodeEditUserAction.RemoveExclusion("1"))
        assertEquals(setOf("2"), viewModel.uiState.value.selectedExclusionIds)
    }

    @Test
    fun updateName_inEditMode_persistsImmediatelyWhenValidAndIgnoresBlank() = runTest {
        val alice = Node(id = "node-1", name = "Alice")
        val bob = Node(id = "node-2", name = "Bob")
        viewModel.initialize(nodeToEdit = alice, allPoolNodes = listOf(alice, bob))

        viewModel.navigationEvents.test {
            viewModel.onAction(NodeEditUserAction.UpdateName("   "))
            testDispatcher.scheduler.advanceUntilIdle()
            expectNoEvents()
            assertFalse(viewModel.uiState.value.isSaveEnabled)

            viewModel.onAction(NodeEditUserAction.UpdateName("  Alice Updated  "))
            testDispatcher.scheduler.advanceUntilIdle()

            val event = awaitItem() as NodeEditNavigationEvent.NodeSavedAndContinue
            assertEquals("node-1", event.node.id)
            assertEquals("Alice Updated", event.node.name)
            assertTrue(viewModel.uiState.value.isSaveEnabled)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun toggleExclusion_inEditMode_persistsImmediately() = runTest {
        val alice = Node(id = "node-1", name = "Alice")
        val bob = Node(id = "node-2", name = "Bob")
        viewModel.initialize(nodeToEdit = alice, allPoolNodes = listOf(alice, bob))

        viewModel.navigationEvents.test {
            viewModel.onAction(NodeEditUserAction.ToggleExclusion("node-2"))
            testDispatcher.scheduler.advanceUntilIdle()

            val event = awaitItem() as NodeEditNavigationEvent.NodeSavedAndContinue
            assertEquals("node-1", event.node.id)
            assertEquals(setOf("node-2"), event.node.exclusionIds)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun doneEditing_emitsNavigateBackEvent() = runTest {
        val alice = Node(id = "node-1", name = "Alice")
        viewModel.initialize(nodeToEdit = alice, allPoolNodes = listOf(alice))

        viewModel.navigationEvents.test {
            viewModel.onAction(NodeEditUserAction.DoneEditing)
            testDispatcher.scheduler.advanceUntilIdle()

            val event = awaitItem()
            assertTrue(event is NodeEditNavigationEvent.NavigateBack)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun startAndFinishEditingName_togglesNameEditMode() {
        val alice = Node(id = "node-1", name = "Alice")
        viewModel.initialize(nodeToEdit = alice, allPoolNodes = listOf(alice))
        assertFalse(viewModel.uiState.value.isEditingName)

        viewModel.onAction(NodeEditUserAction.StartEditingName)
        assertTrue(viewModel.uiState.value.isEditingName)

        viewModel.onAction(NodeEditUserAction.UpdateName(""))
        viewModel.onAction(NodeEditUserAction.FinishEditingName)
        // Stays in name edit mode when blank
        assertTrue(viewModel.uiState.value.isEditingName)

        viewModel.onAction(NodeEditUserAction.UpdateName("Alicia"))
        viewModel.onAction(NodeEditUserAction.FinishEditingName)
        assertFalse(viewModel.uiState.value.isEditingName)
    }

    @Test
    fun selectNodeToEdit_switchesActiveNodePreservingInstantEdits() = runTest {
        val alice = Node(id = "1", name = "Alice", exclusionIds = emptySet())
        val bob = Node(id = "2", name = "Bob", exclusionIds = emptySet())
        val charlie = Node(id = "3", name = "Charlie", exclusionIds = emptySet())

        viewModel.initialize(nodeToEdit = alice, allPoolNodes = listOf(alice, bob, charlie))
        viewModel.onAction(NodeEditUserAction.StartEditingName)
        viewModel.onAction(NodeEditUserAction.UpdateSearchQuery("Bo"))
        viewModel.onAction(NodeEditUserAction.ToggleMutualExclusion("2"))
        testDispatcher.scheduler.advanceUntilIdle()

        // Switch via dropdown to Bob
        viewModel.onAction(NodeEditUserAction.SelectNodeToEdit("2"))

        val state = viewModel.uiState.value
        assertEquals("2", state.nodeId)
        assertEquals("Bob", state.name)
        assertFalse(state.isEditingName)
        assertEquals("", state.searchQuery)
        // Bob should now have Alice ("1") mutually excluded from the instant save
        assertEquals(setOf("1"), state.selectedExclusionIds)
        assertTrue(state.isMutualExclusion("1"))
        assertEquals(setOf("1", "3"), state.availablePoolNodes.map { it.id }.toSet())
    }

    @Test
    fun saveAndAddAnother_whenValid_emitsContinueAndResetsFormForNextNode() = runTest {
        val bob = Node(id = "2", name = "Bob")
        viewModel.initialize(nodeToEdit = null, allPoolNodes = listOf(bob))
        val firstId = viewModel.uiState.value.nodeId

        viewModel.onAction(NodeEditUserAction.UpdateName("Alice"))
        viewModel.onAction(NodeEditUserAction.UpdateSearchQuery("Bo"))
        viewModel.onAction(NodeEditUserAction.ToggleExclusion("2"))

        viewModel.navigationEvents.test {
            viewModel.onAction(NodeEditUserAction.SaveAndAddAnother)
            testDispatcher.scheduler.advanceUntilIdle()

            val event = awaitItem()
            assertTrue(event is NodeEditNavigationEvent.NodeSavedAndContinue)
            val savedNode = (event as NodeEditNavigationEvent.NodeSavedAndContinue).node
            assertEquals(firstId, savedNode.id)
            assertEquals("Alice", savedNode.name)
            assertEquals(setOf("2"), savedNode.exclusionIds)

            val nextState = viewModel.uiState.value
            assertNotEquals(firstId, nextState.nodeId)
            assertTrue(nextState.nodeId.isNotBlank())
            assertEquals("", nextState.name)
            assertNull(nextState.nameError)
            assertTrue(nextState.selectedExclusionIds.isEmpty())
            assertEquals("", nextState.searchQuery)
            assertFalse(nextState.isSaveEnabled)
            assertEquals(1, nextState.addedCountInSession)
            assertEquals(1, nextState.formResetCount)
            assertTrue(nextState.availablePoolNodes.any { it.id == savedNode.id && it.name == "Alice" })

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun saveAndAddAnother_whenBlank_doesNothing() = runTest {
        viewModel.initialize(nodeToEdit = null, allPoolNodes = emptyList())

        viewModel.navigationEvents.test {
            viewModel.onAction(NodeEditUserAction.SaveAndAddAnother)
            testDispatcher.scheduler.advanceUntilIdle()

            expectNoEvents()
            assertEquals(0, viewModel.uiState.value.addedCountInSession)
            assertEquals(0, viewModel.uiState.value.formResetCount)
        }
    }

    @Test
    fun doneAdding_whenNameIsNonBlank_emitsNodeSavedAndExit() = runTest {
        viewModel.initialize(nodeToEdit = null, allPoolNodes = listOf(Node(id = "2", name = "Bob")))
        viewModel.onAction(NodeEditUserAction.UpdateName("Charlie"))

        viewModel.navigationEvents.test {
            viewModel.onAction(NodeEditUserAction.DoneAdding)
            testDispatcher.scheduler.advanceUntilIdle()

            val event = awaitItem()
            assertTrue(event is NodeEditNavigationEvent.NodeSavedAndExit)
            assertEquals("Charlie", (event as NodeEditNavigationEvent.NodeSavedAndExit).node.name)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun doneAdding_whenNameIsBlank_emitsNavigateBack() = runTest {
        viewModel.initialize(nodeToEdit = null, allPoolNodes = emptyList())

        viewModel.navigationEvents.test {
            viewModel.onAction(NodeEditUserAction.DoneAdding)
            testDispatcher.scheduler.advanceUntilIdle()

            val event = awaitItem()
            assertTrue(event is NodeEditNavigationEvent.NavigateBack)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun updatePoolNodes_updatesAvailableExclusionsAndExcludesSelfInEditMode() {
        val alice = Node(id = "1", name = "Alice")
        val bob = Node(id = "2", name = "Bob")
        val charlie = Node(id = "3", name = "Charlie")

        viewModel.initialize(nodeToEdit = alice, allPoolNodes = listOf(alice, bob))
        assertEquals(listOf(bob), viewModel.uiState.value.availablePoolNodes)

        viewModel.updatePoolNodes(listOf(alice, bob, charlie))
        assertEquals(listOf(bob, charlie), viewModel.uiState.value.availablePoolNodes)
    }

    @Test
    fun cancel_emitsNavigateBackEvent() = runTest {
        viewModel.initialize(nodeToEdit = null, allPoolNodes = emptyList())

        viewModel.navigationEvents.test {
            viewModel.onAction(NodeEditUserAction.Cancel)
            testDispatcher.scheduler.advanceUntilIdle()

            val event = awaitItem()
            assertTrue(event is NodeEditNavigationEvent.NavigateBack)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun initialize_detectsExistingMutualExclusionsFromPoolNodes() {
        val alice = Node(id = "1", name = "Alice", exclusionIds = setOf("2", "3"))
        val bob = Node(id = "2", name = "Bob", exclusionIds = setOf("1"))
        val charlie = Node(id = "3", name = "Charlie", exclusionIds = emptySet())

        viewModel.initialize(nodeToEdit = alice, allPoolNodes = listOf(alice, bob, charlie))

        val state = viewModel.uiState.value
        assertTrue(state.isMutualExclusion("2"))
        assertFalse(state.isMutualExclusion("3"))
        assertEquals(setOf("2"), state.mutualExclusionIds)
        assertEquals(setOf("2"), state.initialMutualExclusionIds)
    }

    @Test
    fun toggleMutualExclusion_addsUpgradesAndDowngradesCorrectly() {
        val bob = Node(id = "2", name = "Bob")
        viewModel.initialize(nodeToEdit = null, allPoolNodes = listOf(bob))

        // 1-tap adds exclusion and marks mutual
        viewModel.onAction(NodeEditUserAction.ToggleMutualExclusion("2"))
        assertTrue(viewModel.uiState.value.selectedExclusionIds.contains("2"))
        assertTrue(viewModel.uiState.value.isMutualExclusion("2"))

        // Tapping again converts mutual back to one-way while keeping exclusion
        viewModel.onAction(NodeEditUserAction.ToggleMutualExclusion("2"))
        assertTrue(viewModel.uiState.value.selectedExclusionIds.contains("2"))
        assertFalse(viewModel.uiState.value.isMutualExclusion("2"))

        // Tapping again upgrades one-way back to mutual
        viewModel.onAction(NodeEditUserAction.ToggleMutualExclusion("2"))
        assertTrue(viewModel.uiState.value.selectedExclusionIds.contains("2"))
        assertTrue(viewModel.uiState.value.isMutualExclusion("2"))
    }

    @Test
    fun removeOrConvertMutual_inEditMode_immediatelyEmitsRemovedMutualIds() = runTest {
        val alice = Node(id = "1", name = "Alice", exclusionIds = setOf("2", "3"))
        val bob = Node(id = "2", name = "Bob", exclusionIds = setOf("1"))
        val charlie = Node(id = "3", name = "Charlie", exclusionIds = setOf("1"))

        viewModel.initialize(nodeToEdit = alice, allPoolNodes = listOf(alice, bob, charlie))

        viewModel.navigationEvents.test {
            // Delete Bob exclusion completely -> instant save removes mutual on Bob
            viewModel.onAction(NodeEditUserAction.RemoveExclusion("2"))
            testDispatcher.scheduler.advanceUntilIdle()

            val removeEvent = awaitItem() as NodeEditNavigationEvent.NodeSavedAndContinue
            assertEquals(setOf("3"), removeEvent.node.exclusionIds)
            assertEquals(setOf("3"), removeEvent.mutualExclusionIds)
            assertEquals(setOf("2"), removeEvent.removedMutualExclusionIds)

            // Convert Charlie to one-way -> instant save removes mutual on Charlie only
            viewModel.onAction(NodeEditUserAction.ToggleMutualExclusion("3"))
            testDispatcher.scheduler.advanceUntilIdle()

            val convertEvent = awaitItem() as NodeEditNavigationEvent.NodeSavedAndContinue
            assertEquals(setOf("3"), convertEvent.node.exclusionIds)
            assertEquals(emptySet<String>(), convertEvent.mutualExclusionIds)
            assertEquals(setOf("3"), convertEvent.removedMutualExclusionIds)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun saveAndAddAnother_withMutualExclusion_emitsMutualIdsAndUpdatesPool() = runTest {
        val bob = Node(id = "2", name = "Bob")
        viewModel.initialize(nodeToEdit = null, allPoolNodes = listOf(bob))
        val firstId = viewModel.uiState.value.nodeId

        viewModel.onAction(NodeEditUserAction.UpdateName("Alice"))
        viewModel.onAction(NodeEditUserAction.ToggleMutualExclusion("2"))

        viewModel.navigationEvents.test {
            viewModel.onAction(NodeEditUserAction.SaveAndAddAnother)
            testDispatcher.scheduler.advanceUntilIdle()

            val event = awaitItem() as NodeEditNavigationEvent.NodeSavedAndContinue
            assertEquals(setOf("2"), event.mutualExclusionIds)
            assertEquals(emptySet<String>(), event.removedMutualExclusionIds)

            val nextState = viewModel.uiState.value
            val updatedBobInPool = nextState.availablePoolNodes.first { it.id == "2" }
            assertTrue(firstId in updatedBobInPool.exclusionIds)
            assertTrue(nextState.mutualExclusionIds.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
