package com.example.perran.ui.results

import app.cash.turbine.test
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.model.ResultsViewMode
import com.example.perran.domain.pairing.UnsolvableReason
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PairingResultsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var viewModel: PairingResultsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        viewModel = PairingResultsViewModel()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initialize_computesPairingsForProvidedNodes() {
        val nodes = listOf(
            Node(id = "1", name = "Alice"),
            Node(id = "2", name = "Bob"),
            Node(id = "3", name = "Charlie"),
        )

        viewModel.initialize(mode = PairingMode.TARGET, nodes = nodes)

        val state = viewModel.uiState.value
        assertEquals(PairingMode.TARGET, state.mode)
        assertEquals(ResultsViewMode.ROW, state.viewMode)
        assertEquals(listOf(ResultsViewMode.ROW, ResultsViewMode.NODE), state.availableViewModes)
        assertEquals(3, state.pairings.size)
        assertEquals(3, state.assignments.size)
        assertNull(state.solvabilityError)
        assertNull(state.errorMessage)
    }

    @Test
    fun initialize_whenUnsolvable_exposesStructuredSolvabilityError() {
        val alice = Node(id = "1", name = "Alice", exclusionIds = setOf("2"))
        val bob = Node(id = "2", name = "Bob")

        viewModel.initialize(mode = PairingMode.TARGET, nodes = listOf(alice, bob))

        val state = viewModel.uiState.value
        assertTrue(state.pairings.isEmpty())
        assertNotNull(state.solvabilityError)
        assertEquals(UnsolvableReason.CONSTRAINTS_TOO_RESTRICTIVE, state.solvabilityError?.reason)
        assertNotNull(state.errorMessage)
    }

    @Test
    fun selectViewMode_updatesCurrentViewMode() {
        viewModel.onAction(PairingResultsUserAction.SelectViewMode(ResultsViewMode.ROW))
        assertEquals(ResultsViewMode.ROW, viewModel.uiState.value.viewMode)
    }

    @Test
    fun regenerate_recomputesPairings() {
        val nodes = listOf(
            Node(id = "1", name = "Alice"),
            Node(id = "2", name = "Bob"),
            Node(id = "3", name = "Charlie"),
        )
        viewModel.initialize(mode = PairingMode.TARGET, nodes = nodes)
        assertEquals(3, viewModel.uiState.value.pairings.size)

        viewModel.onAction(PairingResultsUserAction.Regenerate)

        assertEquals(3, viewModel.uiState.value.pairings.size)
    }

    @Test
    fun done_emitsNavigateToDoneEvent() = runTest {
        viewModel.navigationEvents.test {
            viewModel.onAction(PairingResultsUserAction.Done)
            testDispatcher.scheduler.advanceUntilIdle()

            val event = awaitItem()
            assertTrue(event is PairingResultsNavigationEvent.NavigateToDone)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun back_emitsNavigateBackEvent() = runTest {
        viewModel.navigationEvents.test {
            viewModel.onAction(PairingResultsUserAction.Back)
            testDispatcher.scheduler.advanceUntilIdle()

            val event = awaitItem()
            assertTrue(event is PairingResultsNavigationEvent.NavigateBack)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun initialize_inMutualModeSizeTwo_computesMutualPairings() {
        val nodes = listOf(
            Node(id = "1", name = "Alice"),
            Node(id = "2", name = "Bob"),
            Node(id = "3", name = "Charlie"),
            Node(id = "4", name = "Dana"),
        )

        viewModel.initialize(
            mode = PairingMode.MUTUAL,
            nodes = nodes,
            config = com.example.perran.domain.pairing.PairingConfig.Mutual(groupSize = 2),
        )

        val state = viewModel.uiState.value
        assertEquals(PairingMode.MUTUAL, state.mode)
        assertEquals(listOf(ResultsViewMode.ROW), state.availableViewModes)
        assertEquals(2, state.result?.mutualPairings?.size)
        assertTrue(state.result?.groupPairings.orEmpty().isEmpty())
        assertNull(state.errorMessage)
    }

    @Test
    fun initializeAndRegenerate_inMutualModeSizeThree_preservesGroupSizeConfig() {
        val nodes = (1..6).map { Node(id = "$it", name = "Node $it") }

        viewModel.initialize(
            mode = PairingMode.MUTUAL,
            nodes = nodes,
            config = com.example.perran.domain.pairing.PairingConfig.Mutual(groupSize = 3),
        )

        assertEquals(2, viewModel.uiState.value.result?.groupPairings?.size)
        assertTrue(viewModel.uiState.value.result?.groupPairings.orEmpty().all { it.members.size == 3 })

        viewModel.onAction(PairingResultsUserAction.Regenerate)

        assertEquals(2, viewModel.uiState.value.result?.groupPairings?.size)
        assertTrue(viewModel.uiState.value.result?.groupPairings.orEmpty().all { it.members.size == 3 })
    }
}
