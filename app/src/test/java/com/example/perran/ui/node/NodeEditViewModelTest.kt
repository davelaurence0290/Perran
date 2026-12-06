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
    fun save_whenValid_emitsNodeSavedAndExitEvent() = runTest {
        viewModel.initialize(nodeToEdit = null, allPoolNodes = listOf(Node(id = "2", name = "Bob")))
        viewModel.onAction(NodeEditUserAction.UpdateName("  Alice  "))
        viewModel.onAction(NodeEditUserAction.ToggleExclusion("2"))

        viewModel.navigationEvents.test {
            viewModel.onAction(NodeEditUserAction.Save)
            testDispatcher.scheduler.advanceUntilIdle()

            val event = awaitItem()
            assertTrue(event is NodeEditNavigationEvent.NodeSavedAndExit)
            val savedNode = (event as NodeEditNavigationEvent.NodeSavedAndExit).node
            assertEquals("Alice", savedNode.name)
            assertEquals(setOf("2"), savedNode.exclusionIds)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun save_inEditMode_emitsNodeSavedAndExitWithExistingId() = runTest {
        val alice = Node(id = "node-1", name = "Alice")
        val bob = Node(id = "node-2", name = "Bob")
        viewModel.initialize(nodeToEdit = alice, allPoolNodes = listOf(alice, bob))
        viewModel.onAction(NodeEditUserAction.UpdateName("Alice Updated"))
        viewModel.onAction(NodeEditUserAction.ToggleExclusion("node-2"))

        viewModel.navigationEvents.test {
            viewModel.onAction(NodeEditUserAction.Save)
            testDispatcher.scheduler.advanceUntilIdle()

            val event = awaitItem()
            assertTrue(event is NodeEditNavigationEvent.NodeSavedAndExit)
            val savedNode = (event as NodeEditNavigationEvent.NodeSavedAndExit).node
            assertEquals("node-1", savedNode.id)
            assertEquals("Alice Updated", savedNode.name)
            assertEquals(setOf("node-2"), savedNode.exclusionIds)
            cancelAndIgnoreRemainingEvents()
        }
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
}
