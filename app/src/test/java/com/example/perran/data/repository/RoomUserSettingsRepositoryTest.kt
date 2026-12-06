package com.example.perran.data.repository

import app.cash.turbine.test
import com.example.perran.data.local.entity.UserSettingsEntity
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.model.UserSettings
import com.example.perran.testing.FakeUserSettingsDao
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RoomUserSettingsRepositoryTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeDao: FakeUserSettingsDao
    private lateinit var repository: RoomUserSettingsRepository

    @Before
    fun setUp() {
        fakeDao = FakeUserSettingsDao()
        repository = RoomUserSettingsRepository(
            userSettingsDao = fakeDao,
            ioDispatcher = testDispatcher,
        )
    }

    @Test
    fun getLastSelectedMode_whenUnset_returnsDefaultMode() = runTest(testDispatcher) {
        assertEquals(PairingMode.DEFAULT_MODE, repository.getLastSelectedMode())
    }

    @Test
    fun setLastSelectedMode_persistsAndEmitsInObserveSettings() = runTest(testDispatcher) {
        repository.observeSettings().test {
            assertEquals(UserSettings(lastSelectedMode = PairingMode.DEFAULT_MODE), awaitItem())

            repository.setLastSelectedMode(PairingMode.TARGET)

            val updated = awaitItem()
            assertEquals(PairingMode.TARGET, updated.lastSelectedMode)
            assertEquals(PairingMode.TARGET, repository.getLastSelectedMode())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun setLastSelectedMode_whenUnavailableModeProvided_fallsBackToDefaultMode() = runTest(testDispatcher) {
        repository.setLastSelectedMode(PairingMode.MUTUAL)

        assertEquals(PairingMode.DEFAULT_MODE, repository.getLastSelectedMode())
    }

    @Test
    fun getLastSelectedMode_whenStoredValueInvalidOrUnavailable_fallsBackToDefault() = runTest(testDispatcher) {
        fakeDao.setSetting(
            UserSettingsEntity(
                key = RoomUserSettingsRepository.KEY_LAST_SELECTED_MODE,
                value = "unknown_mode",
            )
        )
        assertEquals(PairingMode.DEFAULT_MODE, repository.getLastSelectedMode())

        fakeDao.setSetting(
            UserSettingsEntity(
                key = RoomUserSettingsRepository.KEY_LAST_SELECTED_MODE,
                value = PairingMode.MUTUAL.id,
            )
        )
        assertEquals(PairingMode.DEFAULT_MODE, repository.getLastSelectedMode())
    }
}
