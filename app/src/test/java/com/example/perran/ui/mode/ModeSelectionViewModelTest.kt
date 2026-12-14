package com.example.perran.ui.mode

import app.cash.turbine.test
import com.example.perran.domain.model.PairingMode
import com.example.perran.testing.FakeUserSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ModeSelectionViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeSettingsRepository: FakeUserSettingsRepository
    private lateinit var viewModel: ModeSelectionViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeSettingsRepository = FakeUserSettingsRepository()
        viewModel = ModeSelectionViewModel(fakeSettingsRepository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initialUiState_hasTargetModeSelectedByDefault() = runTest {
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(PairingMode.TARGET, state.selectedMode)
        assertTrue(state.isContinueEnabled)
        assertTrue(state.availableModes.contains(PairingMode.TARGET))
    }

    @Test
    fun selectMode_whenModeIsAvailable_updatesAndPersistsSelectedMode() = runTest {
        viewModel.onAction(ModeSelectionUserAction.SelectMode(PairingMode.TARGET))
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(PairingMode.TARGET, viewModel.uiState.value.selectedMode)
        assertTrue(viewModel.uiState.value.isContinueEnabled)
        assertEquals(PairingMode.TARGET, fakeSettingsRepository.getLastSelectedMode())
    }

    @Test
    fun selectMode_whenMutualModeSelected_updatesAndPersistsSelectedMode() = runTest {
        assertTrue(PairingMode.MUTUAL.isAvailable)

        viewModel.onAction(ModeSelectionUserAction.SelectMode(PairingMode.MUTUAL))
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(PairingMode.MUTUAL, viewModel.uiState.value.selectedMode)
        assertTrue(viewModel.uiState.value.isContinueEnabled)
        assertEquals(PairingMode.MUTUAL, fakeSettingsRepository.getLastSelectedMode())
    }

    @Test
    fun confirmModeSelection_persistsModeAndEmitsNavigateToSetupEvent() = runTest {
        viewModel.navigationEvents.test {
            viewModel.onAction(ModeSelectionUserAction.ConfirmModeSelection)
            testDispatcher.scheduler.advanceUntilIdle()

            val event = awaitItem()
            assertTrue(event is ModeSelectionNavigationEvent.NavigateToSetup)
            assertEquals(PairingMode.TARGET, (event as ModeSelectionNavigationEvent.NavigateToSetup).mode)
            assertEquals(PairingMode.TARGET, fakeSettingsRepository.getLastSelectedMode())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
