package com.example.perran.ui.mode

import app.cash.turbine.test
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
class ModeSelectionViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var viewModel: ModeSelectionViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        viewModel = ModeSelectionViewModel()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initialUiState_hasTargetModeSelectedByDefault() {
        val state = viewModel.uiState.value
        assertEquals(PairingMode.TARGET, state.selectedMode)
        assertTrue(state.isContinueEnabled)
        assertTrue(state.availableModes.contains(PairingMode.TARGET))
    }

    @Test
    fun selectMode_whenModeIsAvailable_updatesSelectedMode() {
        viewModel.onAction(ModeSelectionUserAction.SelectMode(PairingMode.TARGET))

        assertEquals(PairingMode.TARGET, viewModel.uiState.value.selectedMode)
        assertTrue(viewModel.uiState.value.isContinueEnabled)
    }

    @Test
    fun selectMode_whenModeIsUnavailable_doesNotChangeSelection() {
        // PairingMode.MUTUAL is not available yet
        assertFalse(PairingMode.MUTUAL.isAvailable)

        viewModel.onAction(ModeSelectionUserAction.SelectMode(PairingMode.MUTUAL))

        // State should remain on TARGET
        assertEquals(PairingMode.TARGET, viewModel.uiState.value.selectedMode)
    }

    @Test
    fun confirmModeSelection_emitsNavigateToSetupEvent() = runTest {
        viewModel.navigationEvents.test {
            viewModel.onAction(ModeSelectionUserAction.ConfirmModeSelection)
            testDispatcher.scheduler.advanceUntilIdle()

            val event = awaitItem()
            assertTrue(event is ModeSelectionNavigationEvent.NavigateToSetup)
            assertEquals(PairingMode.TARGET, (event as ModeSelectionNavigationEvent.NavigateToSetup).mode)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
