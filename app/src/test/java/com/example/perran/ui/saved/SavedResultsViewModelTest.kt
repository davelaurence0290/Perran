package com.example.perran.ui.saved

import app.cash.turbine.test
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.NodePairing
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.model.PairingResult
import com.example.perran.domain.model.SavedResultSummary
import com.example.perran.testing.FakeSavedResultRepository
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
class SavedResultsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeRepository: FakeSavedResultRepository
    private lateinit var viewModel: SavedResultsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeRepository = FakeSavedResultRepository()
        fakeRepository.seedSavedResult(
            summary = SavedResultSummary(
                id = "res-1",
                name = "Gift Exchange",
                mode = PairingMode.TARGET,
                assignmentCount = 2,
            ),
            result = PairingResult(
                id = "res-1",
                mode = PairingMode.TARGET,
                assignments = listOf(
                    NodePairing(Node("1", "Alice"), Node("2", "Bob")),
                    NodePairing(Node("2", "Bob"), Node("1", "Alice")),
                ),
            ),
        )
        viewModel = SavedResultsViewModel(fakeRepository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun init_loadsSavedResults() = runTest {
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals(1, state.results.size)
        assertEquals("Gift Exchange", state.results.first().name)
    }

    @Test
    fun renameResult_updatesNameInUiState() = runTest {
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onAction(SavedResultsUserAction.RenameResult("res-1", "  Winter 2026  "))
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals("Winter 2026", viewModel.uiState.value.results.first().name)
    }

    @Test
    fun deleteResult_removesItemFromUiState() = runTest {
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onAction(SavedResultsUserAction.DeleteResult("res-1"))
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.results.isEmpty())
    }

    @Test
    fun openResult_emitsNavigateToSavedResultEvent() = runTest {
        viewModel.navigationEvents.test {
            viewModel.onAction(SavedResultsUserAction.OpenResult("res-1"))
            testDispatcher.scheduler.advanceUntilIdle()

            val event = awaitItem()
            assertEquals(SavedResultsNavigationEvent.NavigateToSavedResult("res-1"), event)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun back_emitsNavigateBackEvent() = runTest {
        viewModel.navigationEvents.test {
            viewModel.onAction(SavedResultsUserAction.Back)
            testDispatcher.scheduler.advanceUntilIdle()

            val event = awaitItem()
            assertEquals(SavedResultsNavigationEvent.NavigateBack, event)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
