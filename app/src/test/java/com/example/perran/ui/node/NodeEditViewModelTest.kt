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
    fun save_whenValid_emitsNodeSavedEvent() = runTest {
        viewModel.initialize(nodeToEdit = null, allPoolNodes = listOf(Node(id = "2", name = "Bob")))
        viewModel.onAction(NodeEditUserAction.UpdateName("Alice"))
        viewModel.onAction(NodeEditUserAction.ToggleExclusion("2"))

        viewModel.navigationEvents.test {
            viewModel.onAction(NodeEditUserAction.Save)
            testDispatcher.scheduler.advanceUntilIdle()

            val event = awaitItem()
            assertTrue(event is NodeEditNavigationEvent.NodeSaved)
            val savedNode = (event as NodeEditNavigationEvent.NodeSaved).node
            assertEquals("Alice", savedNode.name)
            assertEquals(setOf("2"), savedNode.exclusionIds)
            cancelAndIgnoreRemainingEvents()
        }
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
