package com.sanjeevnode.droid_rewrite.presentation.main

import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.presentation.navigation.MainIntentExtras
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MainViewModelTest {
    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val storageReset = MutableStateFlow(false)
    private var acknowledged = 0

    private fun viewModel(settings: SettingsRepository = FakeSettingsRepository()) =
        MainViewModel(settings, storageReset, acknowledgeStorageReset = { acknowledged++ })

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
    fun aFailingStoreStillStartsWithDefaults() = runTest {
        val broken = object : SettingsRepository {
            override val settings: Flow<AppSettings> = flow { error("unreadable") }
            override suspend fun update(transform: (AppSettings) -> AppSettings) = Unit
        }
        val vm = viewModel(broken)
        assertEquals(MainUiState.Ready(ThemeMode.SYSTEM, matchWallpaperColors = false, onboardingCompleted = false), vm.uiState.value)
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
