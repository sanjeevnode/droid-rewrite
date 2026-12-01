package com.sanjeevnode.droid_rewrite.presentation.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.StorageStatus
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.domain.repository.StorageResetter
import com.sanjeevnode.droid_rewrite.presentation.navigation.NavigationRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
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

    /**
     * Saved data cannot be opened: the full-screen notice with "Reset app data" instead of navigation. The theme is
     * the user's when the settings could be read before, else the system's.
     */
    data class StorageUnavailable(
        val themeMode: ThemeMode,
        val matchWallpaperColors: Boolean,
        val reset: StorageResetState,
    ) : MainUiState

    companion object {
        /**
         * The shell's state for the [settings] read so far, the [storage] status and the [reset]. While storage is
         * unavailable, or a reset is under way, the notice shows: never defaults, which would send a set-up user
         * back to onboarding. A settings read that failed for another reason shows the notice too.
         */
        internal fun of(settings: SettingsRead, storage: StorageStatus, reset: StorageResetState): MainUiState {
            val loaded = (settings as? SettingsRead.Loaded)?.settings
            val blocked = storage == StorageStatus.UNAVAILABLE || settings == SettingsRead.Failed ||
                reset == StorageResetState.Resetting || reset == StorageResetState.Done
            return when {
                blocked -> StorageUnavailable(
                    themeMode = loaded?.themeMode ?: ThemeMode.SYSTEM,
                    matchWallpaperColors = loaded?.matchWallpaperColors ?: false,
                    reset = reset,
                )
                loaded == null -> Loading
                else -> Ready(loaded.themeMode, loaded.matchWallpaperColors, loaded.onboardingCompleted)
            }
        }
    }
}

/** Where "Reset app data" is. [Done] means the data is gone and the app must restart. */
enum class StorageResetState { Idle, Resetting, Failed, Done }

/** The settings as read so far. */
internal sealed interface SettingsRead {
    data object Pending : SettingsRead

    data class Loaded(val settings: AppSettings) : SettingsRead

    /** The read failed for a reason other than the key store (which makes it wait instead). */
    data object Failed : SettingsRead
}

/**
 * The app shell's state: the theme from settings, a pending "open settings" request from an intent, the one-time
 * notice after saved data had to be reset ([storageReset], acknowledged with [onStorageResetShown]), and, while
 * [storageStatus] says the data cannot be opened, the way out: [resetAppData].
 */
class MainViewModel(
    settingsRepository: SettingsRepository,
    storageStatus: StateFlow<StorageStatus>,
    private val storageResetter: StorageResetter,
    val storageReset: StateFlow<Boolean>,
    private val acknowledgeStorageReset: () -> Unit,
) : ViewModel() {

    private val resetState = MutableStateFlow(StorageResetState.Idle)

    private val settings: Flow<SettingsRead> = settingsRepository.settings
        .map<AppSettings, SettingsRead> { SettingsRead.Loaded(it) }
        .onStart { emit(SettingsRead.Pending) }
        .catch { emit(SettingsRead.Failed) }

    val uiState: StateFlow<MainUiState> = combine(settings, storageStatus, resetState, MainUiState::of)
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, MainUiState.Loading)

    /** True once the first frame can be drawn in the right theme, or the storage notice can be shown. */
    val isReady: Boolean get() = uiState.value != MainUiState.Loading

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

    /**
     * Deletes all saved data and the encryption key (the user has confirmed). On success the state's reset is
     * [StorageResetState.Done] and the screen restarts the app; on failure it is [StorageResetState.Failed] and
     * nothing was deleted if the key could not be.
     */
    fun resetAppData() {
        if (resetState.value == StorageResetState.Resetting || resetState.value == StorageResetState.Done) return
        resetState.value = StorageResetState.Resetting
        launchWrite(onFailure = { resetState.value = StorageResetState.Failed }) {
            storageResetter.resetAll()
            resetState.value = StorageResetState.Done
        }
    }
}
