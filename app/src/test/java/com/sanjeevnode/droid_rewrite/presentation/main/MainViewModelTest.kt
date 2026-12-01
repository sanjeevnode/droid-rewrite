package com.sanjeevnode.droid_rewrite.presentation.main

import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeStorageResetter
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.StorageStatus
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.presentation.navigation.MainIntentExtras
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.security.KeyStoreException

class MainViewModelTest {
    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val storageReset = MutableStateFlow(false)
    private val storageStatus = MutableStateFlow(StorageStatus.AVAILABLE)
    private val resetter = FakeStorageResetter()
    private var acknowledged = 0

    private fun viewModel(settings: SettingsRepository = FakeSettingsRepository()) = MainViewModel(
        settingsRepository = settings,
        storageStatus = storageStatus,
        storageResetter = resetter,
        storageReset = storageReset,
        acknowledgeStorageReset = { acknowledged++ },
    )

    /** Settings that never load, as while the store waits for the Keystore. */
    private val pendingSettings = object : SettingsRepository {
        override val settings: Flow<AppSettings> = MutableSharedFlow()
        override suspend fun update(transform: (AppSettings) -> AppSettings) = Unit
    }

    private fun unavailable(app: MainUiState.Ready? = null, reset: StorageResetState = StorageResetState.Idle) =
        MainUiState.StorageUnavailable(reset = reset, app = app)

    /** The app as default settings describe it: a first run, in the system's theme. */
    private val firstRun = MainUiState.Ready(ThemeMode.SYSTEM, matchWallpaperColors = false, onboardingCompleted = false)

    @Test
    fun isLoadingUntilSettingsArrive() = runTest {
        val pending = object : SettingsRepository {
            val source = MutableSharedFlow<AppSettings>()
            override val settings: Flow<AppSettings> = source
            override suspend fun update(transform: (AppSettings) -> AppSettings) = Unit
        }
        val vm = viewModel(pending)
        assertEquals(MainUiState.Loading, vm.uiState.value)
        assertFalse(vm.isReady)

        pending.source.emit(AppSettings(themeMode = ThemeMode.DARK, onboardingCompleted = true))

        assertEquals(MainUiState.Ready(ThemeMode.DARK, matchWallpaperColors = false, onboardingCompleted = true), vm.uiState.value)
        assertTrue(vm.isReady)
    }

    @Test
    fun followsThemeSettings() = runTest {
        val settings = FakeSettingsRepository()
        val vm = viewModel(settings)
        settings.update { it.copy(themeMode = ThemeMode.LIGHT, matchWallpaperColors = true) }
        assertEquals(MainUiState.Ready(ThemeMode.LIGHT, matchWallpaperColors = true, onboardingCompleted = false), vm.uiState.value)
    }

    @Test
    fun aFailingStoreShowsTheNoticeInsteadOfDefaults() = runTest {
        val broken = object : SettingsRepository {
            override val settings: Flow<AppSettings> = flow { error("unreadable") }
            override suspend fun update(transform: (AppSettings) -> AppSettings) = Unit
        }
        val vm = viewModel(broken)
        // Defaults would send a set-up user back to onboarding.
        assertEquals(unavailable(), vm.uiState.value)
    }

    @Test
    fun unavailableStorageShowsTheNoticeBeforeSettingsLoad() = runTest {
        val vm = viewModel(pendingSettings)
        assertFalse(vm.isReady)

        storageStatus.value = StorageStatus.UNAVAILABLE

        assertEquals(unavailable(), vm.uiState.value)
        assertTrue(vm.isReady)
    }

    @Test
    fun theNoticeKeepsTheUsersThemeAndGoesWhenStorageRecovers() = runTest {
        val settings = FakeSettingsRepository(AppSettings(themeMode = ThemeMode.DARK, onboardingCompleted = true))
        val vm = viewModel(settings)

        val app = MainUiState.Ready(ThemeMode.DARK, matchWallpaperColors = false, onboardingCompleted = true)

        storageStatus.value = StorageStatus.UNAVAILABLE
        // The notice covers the app as the settings describe it, so the app stays under it.
        assertEquals(unavailable(app), vm.uiState.value)

        storageStatus.value = StorageStatus.AVAILABLE
        assertEquals(app, vm.uiState.value)
    }

    @Test
    fun resetDeletesTheDataAndThenAsksForARestart() = runTest {
        storageStatus.value = StorageStatus.UNAVAILABLE
        val vm = viewModel(pendingSettings)

        vm.resetAppData()

        assertEquals(1, resetter.resets)
        assertEquals(unavailable(reset = StorageResetState.Done), vm.uiState.value)
    }

    @Test
    fun theNoticeStaysWhileAResetRunsEvenIfStorageRecovers() = runTest {
        storageStatus.value = StorageStatus.UNAVAILABLE
        val gate = CompletableDeferred<Unit>().also { resetter.gate = it }
        val vm = viewModel()

        vm.resetAppData()
        vm.resetAppData()
        storageStatus.value = StorageStatus.AVAILABLE

        assertEquals(unavailable(firstRun, reset = StorageResetState.Resetting), vm.uiState.value)
        gate.complete(Unit)
        runCurrent()
        assertEquals(1, resetter.resets)
        assertEquals(unavailable(firstRun, reset = StorageResetState.Done), vm.uiState.value)
    }

    @Test
    fun aFailedResetSaysSoAndCanBeTriedAgain() = runTest {
        storageStatus.value = StorageStatus.UNAVAILABLE
        resetter.failure = KeyStoreException("Keystore is not answering")
        val vm = viewModel(pendingSettings)

        vm.resetAppData()
        assertEquals(unavailable(reset = StorageResetState.Failed), vm.uiState.value)

        resetter.failure = null
        vm.resetAppData()
        assertEquals(1, resetter.resets)
        assertEquals(unavailable(reset = StorageResetState.Done), vm.uiState.value)
    }

    @Test
    fun openSettingsExtraIsPendingUntilHandled() {
        val vm = viewModel()
        vm.onOpenExtra(null)
        assertFalse(vm.openSettingsRequested.value)
        vm.onOpenExtra("something else")
        assertFalse(vm.openSettingsRequested.value)

        vm.onOpenExtra(MainIntentExtras.OPEN_SETTINGS)
        assertTrue(vm.openSettingsRequested.value)

        vm.onOpenSettingsHandled()
        assertFalse(vm.openSettingsRequested.value)
    }

    @Test
    fun storageResetIsAcknowledgedOnceShown() {
        val vm = viewModel()
        storageReset.value = true
        assertTrue(vm.storageReset.value)
        vm.onStorageResetShown()
        assertEquals(1, acknowledged)
    }
}
