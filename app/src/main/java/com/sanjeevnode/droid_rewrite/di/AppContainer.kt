package com.sanjeevnode.droid_rewrite.di

import android.content.Context
import com.sanjeevnode.droid_rewrite.data.local.ModelCacheDataSourceImpl
import com.sanjeevnode.droid_rewrite.data.local.ModelQuirksDataSourceImpl
import com.sanjeevnode.droid_rewrite.data.local.crypto.AesGcmCipher
import com.sanjeevnode.droid_rewrite.data.local.crypto.AndroidKeystoreKeyProvider
import com.sanjeevnode.droid_rewrite.data.local.datastore.EncryptedDataStores
import com.sanjeevnode.droid_rewrite.data.remote.LlmClient
import com.sanjeevnode.droid_rewrite.data.remote.anthropic.AnthropicClient
import com.sanjeevnode.droid_rewrite.data.remote.gemini.GeminiClient
import com.sanjeevnode.droid_rewrite.data.remote.http.UrlConnectionTransport
import com.sanjeevnode.droid_rewrite.data.remote.openai.OpenAiClient
import com.sanjeevnode.droid_rewrite.data.repository.ApiKeyRepositoryImpl
import com.sanjeevnode.droid_rewrite.data.repository.HistoryRepositoryImpl
import com.sanjeevnode.droid_rewrite.data.repository.ModelRepositoryImpl
import com.sanjeevnode.droid_rewrite.data.repository.PersonalityRepositoryImpl
import com.sanjeevnode.droid_rewrite.data.repository.RewriteRepositoryImpl
import com.sanjeevnode.droid_rewrite.data.repository.SettingsRepositoryImpl
import com.sanjeevnode.droid_rewrite.domain.model.Provider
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Builds and holds the app's single instances. Everything is created lazily on first use, so starting the
 * rewrite sheet only builds what a rewrite needs. Exposes domain types only; the UI never sees the data layer.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    private val storageResetState = MutableStateFlow(false)

    /**
     * True after saved data had to be reset because it could not be decrypted (for example the device's
     * Keystore key was lost after a restore). The UI tells the user once, then calls [acknowledgeStorageReset].
     */
    val storageReset: StateFlow<Boolean> = storageResetState.asStateFlow()

    fun acknowledgeStorageReset() {
        storageResetState.value = false
    }

    // One cipher and one set of stores per process: DataStore allows one active instance per file.
    private val stores by lazy {
        EncryptedDataStores.create(
            context = appContext,
            cipher = AesGcmCipher(AndroidKeystoreKeyProvider()),
            onReset = { storageResetState.value = true },
        )
    }

    private val transport by lazy { UrlConnectionTransport() }

    private val clients: Map<Provider, LlmClient> by lazy {
        mapOf(
            Provider.GEMINI to GeminiClient(transport, ModelQuirksDataSourceImpl(stores.modelQuirks)),
            Provider.OPENAI to OpenAiClient(transport),
            Provider.ANTHROPIC to AnthropicClient(transport),
        )
    }

    val settingsRepository: SettingsRepository by lazy { SettingsRepositoryImpl(stores.settings) }
    val personalityRepository: PersonalityRepository by lazy { PersonalityRepositoryImpl(stores.personalities) }
    val historyRepository: HistoryRepository by lazy { HistoryRepositoryImpl(stores.history) }
    val apiKeyRepository: ApiKeyRepository by lazy { ApiKeyRepositoryImpl(stores.apiKeys) }
    val modelRepository: ModelRepository by lazy { ModelRepositoryImpl(clients, ModelCacheDataSourceImpl(stores.modelCache)) }
    val rewriteRepository: RewriteRepository by lazy { RewriteRepositoryImpl(clients) }

    val rewriteText: RewriteTextUseCase by lazy {
        RewriteTextUseCase(settingsRepository, personalityRepository, apiKeyRepository, modelRepository, rewriteRepository, historyRepository)
    }
    val refreshModels: RefreshModelsUseCase by lazy { RefreshModelsUseCase(settingsRepository, apiKeyRepository, modelRepository) }
    val testApiKey: TestApiKeyUseCase by lazy { TestApiKeyUseCase(settingsRepository, apiKeyRepository, modelRepository) }
    val observeActiveSetup: ObserveActiveSetupUseCase by lazy {
        ObserveActiveSetupUseCase(settingsRepository, personalityRepository, apiKeyRepository, modelRepository)
    }
    val deletePersonality: DeletePersonalityUseCase by lazy { DeletePersonalityUseCase(personalityRepository, settingsRepository) }
}
