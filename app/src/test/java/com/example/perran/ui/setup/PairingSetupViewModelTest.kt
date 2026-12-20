package com.example.perran.ui.setup

import app.cash.turbine.test
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.NodeGroup
import com.example.perran.domain.model.PairingMode
import com.example.perran.testing.FakeNodeGroupRepository
import com.example.perran.testing.FakeUserSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PairingSetupViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeNodeGroupRepository: FakeNodeGroupRepository
    private lateinit var fakeSettingsRepository: FakeUserSettingsRepository
    private lateinit var viewModel: PairingSetupViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeNodeGroupRepository = FakeNodeGroupRepository()
        fakeSettingsRepository = FakeUserSettingsRepository()
        viewModel = PairingSetupViewModel(
            nodeGroupRepository = fakeNodeGroupRepository,
            userSettingsRepository = fakeSettingsRepository,
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initialUiState_isEmptyAndGoIsDisabled() = runTest {
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.nodes.isEmpty())
        assertFalse(state.isGoEnabled)
    }

    @Test
    fun setPairingMode_updatesActiveModeAndPersistsSetting() = runTest {
        viewModel.setPairingMode(PairingMode.TARGET)
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(PairingMode.TARGET, viewModel.uiState.value.mode)
        assertEquals(PairingMode.TARGET, fakeSettingsRepository.getLastSelectedMode())
    }

    @Test
    fun upsertNode_addsNewNodeAndEnablesGoWhenAtLeastTwoNodes() = runTest {
        val node1 = Node(id = "1", name = "Alice")
        val node2 = Node(id = "2", name = "Bob")

        viewModel.upsertNode(node1)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.nodes.size)
        assertFalse(viewModel.uiState.value.isGoEnabled)

        viewModel.upsertNode(node2)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.nodes.size)
        assertTrue(viewModel.uiState.value.isGoEnabled)
    }

    @Test
    fun upsertNode_updatesExistingNodeWhenIdMatches() = runTest {
        val node1 = Node(id = "1", name = "Alice")
        viewModel.upsertNode(node1)
        testDispatcher.scheduler.advanceUntilIdle()

        val updatedNode1 = Node(id = "1", name = "Alice Updated", exclusionIds = setOf("2"))
        viewModel.upsertNode(updatedNode1)
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(1, viewModel.uiState.value.nodes.size)
        assertEquals("Alice Updated", viewModel.uiState.value.nodes.first().name)
        assertEquals(setOf("2"), viewModel.uiState.value.nodes.first().exclusionIds)
    }

    @Test
    fun removeNode_removesNodeAndCleansUpExclusionReferences() = runTest {
        val node1 = Node(id = "1", name = "Alice", exclusionIds = setOf("2"))
        val node2 = Node(id = "2", name = "Bob", exclusionIds = setOf("1"))
        val node3 = Node(id = "3", name = "Charlie", exclusionIds = setOf("2"))

        fakeNodeGroupRepository.seedNodes(listOf(node1, node2, node3))
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(3, viewModel.uiState.value.nodes.size)

        viewModel.onAction(PairingSetupUserAction.RemoveNode("2"))
        testDispatcher.scheduler.advanceUntilIdle()

        val currentNodes = viewModel.uiState.value.nodes
        assertEquals(2, currentNodes.size)
        assertEquals(emptySet<String>(), currentNodes.first { it.id == "1" }.exclusionIds)
        assertEquals(emptySet<String>(), currentNodes.first { it.id == "3" }.exclusionIds)
    }

    @Test
    fun clearAllNodes_removesAllNodesAndDisablesGo() = runTest {
        fakeNodeGroupRepository.seedNodes(listOf(Node(id = "1", name = "Alice"), Node(id = "2", name = "Bob")))
        testDispatcher.scheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isGoEnabled)

        viewModel.onAction(PairingSetupUserAction.ClearAllNodes)
        testDispatcher.scheduler.advanceUntilIdle()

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
        fakeNodeGroupRepository.seedNodes(listOf(Node(id = "1", name = "Alice"), Node(id = "2", name = "Bob")))
        testDispatcher.scheduler.advanceUntilIdle()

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

    @Test
    fun updateQuickAddName_updatesStateAndSubmittableFlag() = runTest {
        testDispatcher.scheduler.advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isQuickAddSubmittable)

        viewModel.onAction(PairingSetupUserAction.UpdateQuickAddName("   "))
        assertFalse(viewModel.uiState.value.isQuickAddSubmittable)

        viewModel.onAction(PairingSetupUserAction.UpdateQuickAddName("Alice"))
        assertEquals("Alice", viewModel.uiState.value.quickAddName)
        assertTrue(viewModel.uiState.value.isQuickAddSubmittable)
    }

    @Test
    fun submitQuickAddNode_whenValid_persistsTrimmedNodeAndClearsInput() = runTest {
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.onAction(PairingSetupUserAction.UpdateQuickAddName("  Alice  "))
        viewModel.onAction(PairingSetupUserAction.SubmitQuickAddNode)
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("", state.quickAddName)
        assertFalse(state.isQuickAddSubmittable)
        assertEquals(1, state.nodes.size)
        assertEquals("Alice", state.nodes.first().name)
        assertTrue(state.nodes.first().id.isNotBlank())
    }

    @Test
    fun submitQuickAddNode_whenBlank_doesNotAddNode() = runTest {
        viewModel.onAction(PairingSetupUserAction.UpdateQuickAddName("   "))
        viewModel.onAction(PairingSetupUserAction.SubmitQuickAddNode)
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.nodes.isEmpty())
    }

    @Test
    fun saveNode_synchronizesMutualExclusionsAcrossPeers() = runTest {
        val bob = Node(id = "2", name = "Bob")
        fakeNodeGroupRepository.seedNodes(listOf(bob))
        testDispatcher.scheduler.advanceUntilIdle()

        val alice = Node(id = "1", name = "Alice", exclusionIds = setOf("2"))
        viewModel.saveNode(
            node = alice,
            mutualExclusionIds = setOf("2"),
            removedMutualExclusionIds = emptySet(),
        )
        testDispatcher.scheduler.advanceUntilIdle()

        val nodesById = viewModel.uiState.value.nodesById
        assertEquals(setOf("2"), nodesById["1"]?.exclusionIds)
        assertEquals(setOf("1"), nodesById["2"]?.exclusionIds)

        // Convert to one-way exclusion: Bob stops excluding Alice, Alice still excludes Bob
        viewModel.saveNode(
            node = alice,
            mutualExclusionIds = emptySet(),
            removedMutualExclusionIds = setOf("2"),
        )
        testDispatcher.scheduler.advanceUntilIdle()

        val updatedNodesById = viewModel.uiState.value.nodesById
        assertEquals(setOf("2"), updatedNodesById["1"]?.exclusionIds)
        assertEquals(emptySet<String>(), updatedNodesById["2"]?.exclusionIds)
    }

    @Test
    fun observeNodes_evaluatesLiveSolvabilityStatus() = runTest {
        val alice = Node(id = "1", name = "Alice", exclusionIds = setOf("2"))
        val bob = Node(id = "2", name = "Bob")

        fakeNodeGroupRepository.seedNodes(listOf(alice, bob))
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.solvability is com.example.perran.domain.pairing.SolvabilityResult.Unsolvable)

        val charlie = Node(id = "3", name = "Charlie")
        viewModel.upsertNode(charlie)
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(
            com.example.perran.domain.pairing.SolvabilityResult.Solvable,
            viewModel.uiState.value.solvability,
        )
    }

    @Test
    fun mutualMode_enablesGoOnlyWhenPoolCountIsNonEmptyMultipleOfGroupSize() = runTest {
        viewModel.setPairingMode(PairingMode.MUTUAL)
        testDispatcher.scheduler.advanceUntilIdle()

        // 0 nodes -> disabled
        assertFalse(viewModel.uiState.value.isGoEnabled)
        assertEquals(2, viewModel.uiState.value.groupSize)

        // 2 nodes (multiple of 2) -> enabled
        fakeNodeGroupRepository.seedNodes(
            listOf(Node(id = "1", name = "Alice"), Node(id = "2", name = "Bob"))
        )
        testDispatcher.scheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isGoEnabled)

        // 3 nodes (not multiple of 2) -> disabled
        fakeNodeGroupRepository.seedNodes(
            listOf(
                Node(id = "1", name = "Alice"),
                Node(id = "2", name = "Bob"),
                Node(id = "3", name = "Charlie"),
            )
        )
        testDispatcher.scheduler.advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isGoEnabled)
        assertFalse(viewModel.uiState.value.isPoolMultipleOfGroupSize)

        // Change group size to 3 -> 3 nodes is now a multiple of 3 -> enabled
        viewModel.onAction(PairingSetupUserAction.UpdateGroupSize(3))
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(3, viewModel.uiState.value.groupSize)
        assertEquals(
            com.example.perran.domain.pairing.PairingConfig.Mutual(groupSize = 3),
            viewModel.uiState.value.pairingConfig,
        )
        assertTrue(viewModel.uiState.value.isGoEnabled)
        assertTrue(viewModel.uiState.value.isPoolMultipleOfGroupSize)

        // Decreasing below minimum clamps to 2
        viewModel.onAction(PairingSetupUserAction.UpdateGroupSize(1))
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.groupSize)
        assertFalse(viewModel.uiState.value.isGoEnabled)
    }

    @Test
    fun init_restoresLastSelectedGroupFromUserSettings() = runTest {
        val group = NodeGroup(id = "g1", name = "Friday League")
        val localRepo = FakeNodeGroupRepository().apply {
            seedGroup(group, listOf(Node(id = "1", name = "Alice"), Node(id = "2", name = "Bob")))
        }
        val localSettings = FakeUserSettingsRepository(initialGroupId = "g1")

        val restoredVm = PairingSetupViewModel(
            nodeGroupRepository = localRepo,
            userSettingsRepository = localSettings,
        )
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals("g1", restoredVm.uiState.value.activeGroupId)
        assertEquals("Friday League", restoredVm.uiState.value.activeGroup?.name)
        assertEquals(listOf("Alice", "Bob"), restoredVm.uiState.value.nodes.map { it.name })
    }

    @Test
    fun init_whenLastSelectedGroupWasDeleted_fallsBackToUnsavedPool() = runTest {
        val localSettings = FakeUserSettingsRepository(initialGroupId = "missing-group")
        val restoredVm = PairingSetupViewModel(
            nodeGroupRepository = FakeNodeGroupRepository(),
            userSettingsRepository = localSettings,
        )
        testDispatcher.scheduler.advanceUntilIdle()

        assertNull(restoredVm.uiState.value.activeGroupId)
        assertNull(localSettings.getLastSelectedGroupId())
    }

    @Test
    fun savePoolAsGroup_rename_editNodesInstantly_swap_andDelete_persistProperly() = runTest {
        fakeNodeGroupRepository.seedNodes(listOf(Node(id = "1", name = "Alice")))
        testDispatcher.scheduler.advanceUntilIdle()

        // Save current unsaved pool as a named group
        viewModel.onAction(PairingSetupUserAction.SavePoolAsNewGroup("Family"))
        testDispatcher.scheduler.advanceUntilIdle()

        val familyGroupId = viewModel.uiState.value.activeGroupId!!
        assertEquals("Family", viewModel.uiState.value.activeGroup?.name)
        assertEquals(familyGroupId, fakeSettingsRepository.getLastSelectedGroupId())
        assertEquals(listOf("Alice"), viewModel.uiState.value.nodes.map { it.name })

        // Quick-adding a node saves directly into the active group
        viewModel.onAction(PairingSetupUserAction.UpdateQuickAddName("Bob"))
        viewModel.onAction(PairingSetupUserAction.SubmitQuickAddNode)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf("Alice", "Bob"), viewModel.uiState.value.nodes.map { it.name })

        // Rename active group
        viewModel.onAction(PairingSetupUserAction.RenameActiveGroup("Holiday Family"))
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals("Holiday Family", viewModel.uiState.value.activeGroup?.name)

        // Create a second empty group and swap back to the first group
        viewModel.onAction(PairingSetupUserAction.CreateNewEmptyGroup("Office"))
        testDispatcher.scheduler.advanceUntilIdle()
        val officeGroupId = viewModel.uiState.value.activeGroupId!!
        assertTrue(viewModel.uiState.value.nodes.isEmpty())
        assertEquals(officeGroupId, fakeSettingsRepository.getLastSelectedGroupId())

        viewModel.onAction(PairingSetupUserAction.SelectGroup(familyGroupId))
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf("Alice", "Bob"), viewModel.uiState.value.nodes.map { it.name })
        assertEquals(familyGroupId, fakeSettingsRepository.getLastSelectedGroupId())

        // Delete active group falls back to unsaved pool
        viewModel.onAction(PairingSetupUserAction.DeleteActiveGroup)
        testDispatcher.scheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.activeGroupId)
        assertNull(fakeSettingsRepository.getLastSelectedGroupId())
        assertEquals(listOf("Office"), viewModel.uiState.value.savedGroups.map { it.name })
    }
}
