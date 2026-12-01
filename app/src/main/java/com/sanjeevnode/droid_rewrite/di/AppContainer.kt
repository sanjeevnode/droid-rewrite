package com.sanjeevnode.droid_rewrite.di

import com.sanjeevnode.droid_rewrite.domain.model.StorageStatus
import com.sanjeevnode.droid_rewrite.domain.repository.ApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.repository.HistoryRepository
import com.sanjeevnode.droid_rewrite.domain.repository.ModelRepository
import com.sanjeevnode.droid_rewrite.domain.repository.PersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.repository.RewriteRepository
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.domain.repository.StorageResetter
import com.sanjeevnode.droid_rewrite.domain.usecase.DeletePersonalityUseCase
import com.sanjeevnode.droid_rewrite.domain.usecase.ObserveActiveSetupUseCase
import com.sanjeevnode.droid_rewrite.domain.usecase.RefreshModelsUseCase
import com.sanjeevnode.droid_rewrite.domain.usecase.RewriteTextUseCase
import com.sanjeevnode.droid_rewrite.domain.usecase.TestApiKeyUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The app's single instances, as domain types only: the UI never sees the data layer. A subclass supplies the
 * repositories and the storage-reset signal ([DefaultAppContainer] in the app, in-memory fakes in tests); the
 * use cases are built here from them, lazily, so starting the rewrite sheet only builds what a rewrite needs.
 */
abstract class AppContainer {
    /**
     * True after saved data had to be reset because it could not be decrypted (for example the device's
     * Keystore key was lost after a restore). The UI tells the user once, then calls [acknowledgeStorageReset].
     */
    abstract val storageReset: StateFlow<Boolean>

    abstract fun acknowledgeStorageReset()

    /**
     * [StorageStatus.UNAVAILABLE] while saved data cannot be decrypted because the device's key store is not
     * answering. Meanwhile the repositories' flows emit nothing (no defaults, no errors) and their writes fail;
     * the data appears on its own once the key store answers again.
     */
    abstract val storageStatus: StateFlow<StorageStatus>

    /** Deletes all saved data and the encryption key: "Reset app data" when [storageStatus] stays unavailable. */
    abstract val storageResetter: StorageResetter

    private val inAppReplacementState = MutableStateFlow<InAppReplacement?>(null)

    /**
     * The last rewrite the sheet sent back into one of this app's own text fields (onboarding's "Try it", Home's
     * playground), or null before the first. Onboarding uses it to tell a real rewrite from typing or pasting over
     * a selection. Kept in memory only.
     */
    val inAppReplacement: StateFlow<InAppReplacement?> = inAppReplacementState.asStateFlow()

    /** Records that the sheet sent [text] back into one of this app's own text fields. */
    fun recordInAppReplacement(text: String) = inAppReplacementState.update { InAppReplacement((it?.number ?: 0) + 1, text) }

    abstract val settingsRepository: SettingsRepository
    abstract val personalityRepository: PersonalityRepository
    abstract val historyRepository: HistoryRepository
    abstract val apiKeyRepository: ApiKeyRepository
    abstract val modelRepository: ModelRepository
    abstract val rewriteRepository: RewriteRepository

    val rewriteText: RewriteTextUseCase by lazy {
        RewriteTextUseCase(settingsRepository, personalityRepository, apiKeyRepository, rewriteRepository, historyRepository)
    }
    val refreshModels: RefreshModelsUseCase by lazy { RefreshModelsUseCase(apiKeyRepository, modelRepository) }
    val testApiKey: TestApiKeyUseCase by lazy { TestApiKeyUseCase(apiKeyRepository, modelRepository) }
    val observeActiveSetup: ObserveActiveSetupUseCase by lazy {
        ObserveActiveSetupUseCase(settingsRepository, personalityRepository, apiKeyRepository, modelRepository)
    }
    val deletePersonality: DeletePersonalityUseCase by lazy { DeletePersonalityUseCase(personalityRepository, settingsRepository) }
}

/** A rewrite the sheet sent back into one of the app's own text fields: the [number]th since the app started. */
data class InAppReplacement(val number: Int, val text: String)
