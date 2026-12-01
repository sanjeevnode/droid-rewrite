package com.sanjeevnode.droid_rewrite.presentation.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.StorageStatus
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.domain.repository.StorageResetter
import com.sanjeevnode.droid_rewrite.presentation.navigation.NavigationRules
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.runningFold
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
     * Saved data cannot be opened, because of [problem]: the full-screen notice with "Reset app data", over [app], the
     * app as the settings read so far describe it (null when they have not been read). The app stays composed under
     * the notice, so whatever the user was doing (an unsaved personality, onboarding's progress) is still there when
     * it goes. The theme is [app]'s, else the system's.
     */
    data class StorageUnavailable(val problem: StorageProblem, val reset: StorageResetState, val app: Ready?) : MainUiState

    companion object {
        /**
         * The shell's state for the [settings] read so far, the [storage] status and the [reset]. While storage is
         * unavailable, or a reset is under way, the notice shows: never defaults, which would send a set-up user
         * back to onboarding. A settings read that failed for another reason shows the notice too, saying so.
         */
        internal fun of(settings: SettingsRead, storage: StorageStatus, reset: StorageResetState): MainUiState {
            val app = settings.settings?.let { Ready(it.themeMode, it.matchWallpaperColors, it.onboardingCompleted) }
            val resetting = reset == StorageResetState.Resetting || reset == StorageResetState.Done
            val problem = when {
                storage == StorageStatus.UNAVAILABLE -> StorageProblem.KeyStore
                settings.failed -> StorageProblem.ReadFailed
                // The reset was asked for on the notice, which stays until the app restarts.
                resetting -> StorageProblem.KeyStore
                else -> null
            }
            return if (problem != null) StorageUnavailable(problem, reset, app) else app ?: Loading
        }
    }
}

/** Why saved data cannot be opened. */
enum class StorageProblem {
    /** Android's secure key store is not answering, so the stores cannot be decrypted. Reads wait for it. */
    KeyStore,

    /** The settings could not be read for another reason, such as a disk error. The read is tried again. */
    ReadFailed,
}

/** Where "Reset app data" is. [Done] means the data is gone and the app must restart. */
enum class StorageResetState { Idle, Resetting, Failed, Done }

/**
 * The settings as read so far: the last [settings] read (null until a read succeeds), and whether the latest read
 * [failed] for a reason other than the key store (which makes reads wait instead).
 */
internal data class SettingsRead(val settings: AppSettings? = null, val failed: Boolean = false)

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
        .map { Result.success(it) }
        // Not the key store (its reads wait): say so, and read again after a while, for as long as it takes.
        .retryWhen { cause, attempt ->
            emit(Result.failure(cause))
            delay(settingsRetryDelayMillis(attempt))
            true
        }
        // A failure keeps the settings read before it, so the app stays under the notice.
        .runningFold(SettingsRead()) { read, result ->
            result.fold(onSuccess = { SettingsRead(it) }, onFailure = { read.copy(failed = true) })
        }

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

    internal companion object {
        /** The first waits before a failed settings read is tried again; after them, [MAX_SETTINGS_RETRY_DELAY_MILLIS]. */
        val SETTINGS_RETRY_DELAYS_MILLIS: List<Long> = listOf(1_000L, 2_000L, 4_000L, 8_000L)

        /** The longest wait between settings reads that fail. */
        const val MAX_SETTINGS_RETRY_DELAY_MILLIS = 10_000L

        /** The wait before read number [attempt] + 1 (from 0): 1, 2, 4, 8 seconds, then 10 seconds. */
        fun settingsRetryDelayMillis(attempt: Long): Long =
            if (attempt < SETTINGS_RETRY_DELAYS_MILLIS.size) SETTINGS_RETRY_DELAYS_MILLIS[attempt.toInt()] else MAX_SETTINGS_RETRY_DELAY_MILLIS
    }
}
