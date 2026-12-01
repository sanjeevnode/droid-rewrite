package com.sanjeevnode.droid_rewrite.presentation.main

import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeStorageResetter
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.StorageStatus
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.presentation.navigation.MainIntentExtras
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.security.KeyStoreException

class MainViewModelTest {
    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val storageReset = MutableStateFlow(false)
    private val storageStatus = MutableStateFlow(StorageStatus.AVAILABLE)
    private val resetter = FakeStorageResetter()
    private var acknowledged = 0

    private val viewModels = mutableListOf<MainViewModel>()

    private fun viewModel(settings: SettingsRepository = FakeSettingsRepository()) = MainViewModel(
        settingsRepository = settings,
        storageStatus = storageStatus,
        storageResetter = resetter,
        storageReset = storageReset,
        acknowledgeStorageReset = { acknowledged++ },
    ).also { viewModels += it }

    /**
     * [runTest] that ends the ViewModels the test made before it returns. A settings read that keeps failing is
     * tried again for as long as its ViewModel lives, on the scheduler runTest shares with Dispatchers.Main, and
     * runTest's clean-up runs that scheduler until it is idle.
     */
    private fun runViewModelTest(body: suspend TestScope.() -> Unit) = runTest {
        try {
            body()
        } finally {
            viewModels.forEach { it.viewModelScope.cancel() }
        }
    }

    /** Settings that never load, as while the store waits for the Keystore. */
    private val pendingSettings = object : SettingsRepository {
        override val settings: Flow<AppSettings> = MutableSharedFlow()
        override suspend fun update(transform: (AppSettings) -> AppSettings) = Unit
    }

    private fun unavailable(
        app: MainUiState.Ready? = null,
        reset: StorageResetState = StorageResetState.Idle,
        problem: StorageProblem = StorageProblem.KeyStore,
    ) = MainUiState.StorageUnavailable(problem = problem, reset = reset, app = app)

    /** Settings whose first [failures] reads fail for a reason that is not the key store's, such as a disk error. */
    private class FailingSettings(private var failures: Int, private val value: AppSettings) : SettingsRepository {
        var reads = 0
            private set

        override val settings: Flow<AppSettings> = flow {
            reads++
            if (failures-- > 0) throw IOException("disk error")
            emit(value)
        }

        override suspend fun update(transform: (AppSettings) -> AppSettings) = Unit
    }

    /** The app as default settings describe it: a first run, in the system's theme. */
    private val firstRun = MainUiState.Ready(ThemeMode.SYSTEM, matchWallpaperColors = false, onboardingCompleted = false)

    @Test
    fun isLoadingUntilSettingsArrive() = runViewModelTest {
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
    fun followsThemeSettings() = runViewModelTest {
        val settings = FakeSettingsRepository()
        val vm = viewModel(settings)
        settings.update { it.copy(themeMode = ThemeMode.LIGHT, matchWallpaperColors = true) }
        assertEquals(MainUiState.Ready(ThemeMode.LIGHT, matchWallpaperColors = true, onboardingCompleted = false), vm.uiState.value)
    }

    @Test
    fun aFailingStoreShowsTheNoticeInsteadOfDefaults() = runViewModelTest {
        val broken = object : SettingsRepository {
            override val settings: Flow<AppSettings> = flow { error("unreadable") }
            override suspend fun update(transform: (AppSettings) -> AppSettings) = Unit
        }
        val vm = viewModel(broken)
        // Defaults would send a set-up user back to onboarding.
        assertEquals(unavailable(problem = StorageProblem.ReadFailed), vm.uiState.value)
    }

    @Test
    fun aSettingsReadThatFailsForAnotherReasonSaysSoAndIsTriedAgain() = runViewModelTest {
        val settings = FailingSettings(failures = 2, AppSettings(themeMode = ThemeMode.DARK, onboardingCompleted = true))
        val vm = viewModel(settings)

        // Not the key store: the notice must not blame it, and the read is tried again after a while.
        assertEquals(unavailable(problem = StorageProblem.ReadFailed), vm.uiState.value)
        advanceTimeBy(1_001)
        assertEquals(2, settings.reads)
        assertEquals(unavailable(problem = StorageProblem.ReadFailed), vm.uiState.value)
        advanceTimeBy(2_001)

        assertEquals(3, settings.reads)
        assertEquals(MainUiState.Ready(ThemeMode.DARK, matchWallpaperColors = false, onboardingCompleted = true), vm.uiState.value)
    }

    @Test
    fun aReadThatFailsAfterTheSettingsLoadedKeepsTheAppUnderTheNotice() = runViewModelTest {
        val saved = AppSettings(themeMode = ThemeMode.DARK, onboardingCompleted = true)
        var reads = 0
        val settings = object : SettingsRepository {
            override val settings: Flow<AppSettings> = flow {
                emit(saved)
                if (++reads == 1) throw IOException("disk error")
                awaitCancellation()
            }

            override suspend fun update(transform: (AppSettings) -> AppSettings) = Unit
        }
        val app = MainUiState.Ready(ThemeMode.DARK, matchWallpaperColors = false, onboardingCompleted = true)
        val vm = viewModel(settings)

        assertEquals(unavailable(app, problem = StorageProblem.ReadFailed), vm.uiState.value)
        advanceTimeBy(1_001)
        assertEquals(app, vm.uiState.value)
    }

    @Test
    fun theKeyStoreIsNamedWhenItIsTheProblemToo() = runViewModelTest {
        storageStatus.value = StorageStatus.UNAVAILABLE
        val vm = viewModel(FailingSettings(failures = Int.MAX_VALUE, AppSettings()))
        assertEquals(unavailable(), vm.uiState.value)
    }

    @Test
    fun unavailableStorageShowsTheNoticeBeforeSettingsLoad() = runViewModelTest {
        val vm = viewModel(pendingSettings)
        assertFalse(vm.isReady)

        storageStatus.value = StorageStatus.UNAVAILABLE

        assertEquals(unavailable(), vm.uiState.value)
        assertTrue(vm.isReady)
    }

    @Test
    fun theNoticeKeepsTheUsersThemeAndGoesWhenStorageRecovers() = runViewModelTest {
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
    fun resetDeletesTheDataAndThenAsksForARestart() = runViewModelTest {
        storageStatus.value = StorageStatus.UNAVAILABLE
        val vm = viewModel(pendingSettings)

        vm.resetAppData()

        assertEquals(1, resetter.resets)
        assertEquals(unavailable(reset = StorageResetState.Done), vm.uiState.value)
    }

    @Test
    fun theNoticeStaysWhileAResetRunsEvenIfStorageRecovers() = runViewModelTest {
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
    fun aFailedResetSaysSoAndCanBeTriedAgain() = runViewModelTest {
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
