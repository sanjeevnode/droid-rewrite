package com.sanjeevnode.droid_rewrite.di

import com.sanjeevnode.droid_rewrite.domain.repository.ApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.repository.HistoryRepository
import com.sanjeevnode.droid_rewrite.domain.repository.ModelRepository
import com.sanjeevnode.droid_rewrite.domain.repository.PersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.repository.RewriteRepository
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.domain.usecase.DeletePersonalityUseCase
import com.sanjeevnode.droid_rewrite.domain.usecase.ObserveActiveSetupUseCase
import com.sanjeevnode.droid_rewrite.domain.usecase.RefreshModelsUseCase
import com.sanjeevnode.droid_rewrite.domain.usecase.RewriteTextUseCase
import com.sanjeevnode.droid_rewrite.domain.usecase.TestApiKeyUseCase
import kotlinx.coroutines.flow.StateFlow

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
