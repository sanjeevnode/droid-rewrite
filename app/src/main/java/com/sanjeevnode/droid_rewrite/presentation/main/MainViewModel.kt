package com.sanjeevnode.droid_rewrite.presentation.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.presentation.navigation.NavigationRules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** What the app shell needs before it can draw anything: the theme and where navigation starts. */
sealed interface MainUiState {
    /** Settings are still loading: draw nothing but the window's surface. */
    data object Loading : MainUiState

    /** Settings are loaded. */
    data class Ready(
        val themeMode: ThemeMode,
        val matchWallpaperColors: Boolean,
        val onboardingCompleted: Boolean,
    ) : MainUiState
}

/**
 * The app shell's state: the theme from settings, a pending "open settings" request from an intent, and the
 * one-time notice after saved data had to be reset ([storageReset], acknowledged with [onStorageResetShown]).
 */
class MainViewModel(
    settingsRepository: SettingsRepository,
    val storageReset: StateFlow<Boolean>,
    private val acknowledgeStorageReset: () -> Unit,
) : ViewModel() {

    val uiState: StateFlow<MainUiState> = settingsRepository.settings
        // The stores reset themselves when they cannot be read; this only guards against an unexpected failure.
        .catch { emit(AppSettings()) }
        .map { MainUiState.Ready(it.themeMode, it.matchWallpaperColors, it.onboardingCompleted) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, MainUiState.Loading)

    /** True once the first frame can be drawn in the right theme. */
    val isReady: Boolean get() = uiState.value is MainUiState.Ready

    private val openSettings = MutableStateFlow(false)

    /** True while a request to show the Settings tab waits to be carried out. */
    val openSettingsRequested: StateFlow<Boolean> = openSettings.asStateFlow()

    /** Handles the [com.sanjeevnode.droid_rewrite.presentation.navigation.MainIntentExtras.OPEN] extra of a launch intent. */
    fun onOpenExtra(extra: String?) {
        if (NavigationRules.opensSettings(extra)) openSettings.value = true
    }

    fun onOpenSettingsHandled() {
        openSettings.value = false
    }

    fun onStorageResetShown() = acknowledgeStorageReset()
}
