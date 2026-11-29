package com.example.perran.ui.setup

import app.cash.turbine.test
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.PairingMode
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
class PairingSetupViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var viewModel: PairingSetupViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        viewModel = PairingSetupViewModel()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initialUiState_isEmptyAndGoIsDisabled() {
        val state = viewModel.uiState.value
        assertTrue(state.nodes.isEmpty())
        assertFalse(state.isGoEnabled)
    }

    @Test
    fun setPairingMode_updatesActiveMode() {
        viewModel.setPairingMode(PairingMode.TARGET)
        assertEquals(PairingMode.TARGET, viewModel.uiState.value.mode)
    }

    @Test
    fun upsertNode_addsNewNodeAndEnablesGoWhenAtLeastTwoNodes() {
        val node1 = Node(id = "1", name = "Alice")
        val node2 = Node(id = "2", name = "Bob")

        viewModel.upsertNode(node1)
        assertEquals(1, viewModel.uiState.value.nodes.size)
        assertFalse(viewModel.uiState.value.isGoEnabled)

        viewModel.upsertNode(node2)
        assertEquals(2, viewModel.uiState.value.nodes.size)
        assertTrue(viewModel.uiState.value.isGoEnabled)
    }

    @Test
    fun upsertNode_updatesExistingNodeWhenIdMatches() {
        val node1 = Node(id = "1", name = "Alice")
        viewModel.upsertNode(node1)

        val updatedNode1 = Node(id = "1", name = "Alice Updated", exclusionIds = setOf("2"))
        viewModel.upsertNode(updatedNode1)

        assertEquals(1, viewModel.uiState.value.nodes.size)
        assertEquals("Alice Updated", viewModel.uiState.value.nodes.first().name)
        assertEquals(setOf("2"), viewModel.uiState.value.nodes.first().exclusionIds)
    }

    @Test
    fun removeNode_removesNodeAndCleansUpExclusionReferences() {
        val node1 = Node(id = "1", name = "Alice", exclusionIds = setOf("2"))
        val node2 = Node(id = "2", name = "Bob", exclusionIds = setOf("1"))
        val node3 = Node(id = "3", name = "Charlie", exclusionIds = setOf("2"))

        viewModel.setNodes(listOf(node1, node2, node3))
        assertEquals(3, viewModel.uiState.value.nodes.size)

        // Remove node2 (Bob)
        viewModel.onAction(PairingSetupUserAction.RemoveNode("2"))

        val currentNodes = viewModel.uiState.value.nodes
        assertEquals(2, currentNodes.size)
        // Alice should no longer have Bob (id "2") in exclusions
        assertEquals(emptySet<String>(), currentNodes.first { it.id == "1" }.exclusionIds)
        // Charlie should no longer have Bob (id "2") in exclusions
        assertEquals(emptySet<String>(), currentNodes.first { it.id == "3" }.exclusionIds)
    }

    @Test
    fun clearAllNodes_removesAllNodesAndDisablesGo() {
        val node1 = Node(id = "1", name = "Alice")
        val node2 = Node(id = "2", name = "Bob")
        viewModel.setNodes(listOf(node1, node2))
        assertTrue(viewModel.uiState.value.isGoEnabled)

        viewModel.onAction(PairingSetupUserAction.ClearAllNodes)

        assertTrue(viewModel.uiState.value.nodes.isEmpty())
        assertFalse(viewModel.uiState.value.isGoEnabled)
    }

    @Test
    fun clickBack_emitsNavigateBackEvent() = runTest {
        viewModel.navigationEvents.test {
            viewModel.onAction(PairingSetupUserAction.ClickBack)
            testDispatcher.scheduler.advanceUntilIdle()

            val event = awaitItem()
            assertTrue(event is PairingSetupNavigationEvent.NavigateBack)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun clickAddNode_emitsNavigateToAddNodeEvent() = runTest {
        viewModel.navigationEvents.test {
            viewModel.onAction(PairingSetupUserAction.ClickAddNode)
            testDispatcher.scheduler.advanceUntilIdle()

            val event = awaitItem()
            assertTrue(event is PairingSetupNavigationEvent.NavigateToAddNode)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun clickEditNode_emitsNavigateToEditNodeEventWithCorrectId() = runTest {
        viewModel.navigationEvents.test {
            viewModel.onAction(PairingSetupUserAction.ClickEditNode("node-42"))
            testDispatcher.scheduler.advanceUntilIdle()

            val event = awaitItem()
            assertTrue(event is PairingSetupNavigationEvent.NavigateToEditNode)
            assertEquals("node-42", (event as PairingSetupNavigationEvent.NavigateToEditNode).nodeId)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun clickGo_whenGoIsEnabled_emitsNavigateToResultsEvent() = runTest {
        viewModel.setPairingMode(PairingMode.TARGET)
        viewModel.setNodes(listOf(Node(id = "1", name = "Alice"), Node(id = "2", name = "Bob")))

        viewModel.navigationEvents.test {
            viewModel.onAction(PairingSetupUserAction.ClickGo)
            testDispatcher.scheduler.advanceUntilIdle()

            val event = awaitItem()
            assertTrue(event is PairingSetupNavigationEvent.NavigateToResults)
            assertEquals(PairingMode.TARGET, (event as PairingSetupNavigationEvent.NavigateToResults).mode)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun clickGo_whenGoIsDisabled_doesNotEmitEvent() = runTest {
        viewModel.navigationEvents.test {
            viewModel.onAction(PairingSetupUserAction.ClickGo)
            testDispatcher.scheduler.advanceUntilIdle()

            expectNoEvents()
        }
    }
}
