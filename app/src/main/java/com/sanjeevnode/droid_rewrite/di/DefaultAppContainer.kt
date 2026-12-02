package com.sanjeevnode.droid_rewrite.di

import android.content.Context
import com.sanjeevnode.droid_rewrite.data.local.LocalStorageResetter
import com.sanjeevnode.droid_rewrite.data.local.ModelCacheDataSourceImpl
import com.sanjeevnode.droid_rewrite.data.local.ModelQuirksDataSourceImpl
import com.sanjeevnode.droid_rewrite.data.local.crypto.AesGcmCipher
import com.sanjeevnode.droid_rewrite.data.local.crypto.AndroidKeystoreKeyProvider
import com.sanjeevnode.droid_rewrite.data.local.datastore.EncryptedDataStores
import com.sanjeevnode.droid_rewrite.data.local.datastore.StoreAvailability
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
import com.sanjeevnode.droid_rewrite.domain.model.StorageStatus
import com.sanjeevnode.droid_rewrite.domain.repository.ApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.repository.HistoryRepository
import com.sanjeevnode.droid_rewrite.domain.repository.ModelRepository
import com.sanjeevnode.droid_rewrite.domain.repository.PersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.repository.RewriteRepository
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.domain.repository.StorageResetter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The app's real container: encrypted DataStore files (AES-256-GCM with a non-exportable Android Keystore key)
 * and the providers' HTTP clients. Everything is created lazily on first use.
 */
class DefaultAppContainer(context: Context) : AppContainer() {
    private val appContext = context.applicationContext

    private val storageResetState = MutableStateFlow(false)

    override val storageReset: StateFlow<Boolean> = storageResetState.asStateFlow()

    override fun acknowledgeStorageReset() {
        storageResetState.value = false
    }

    // Created up front (it is cheap) so the status can be watched before any store is opened.
    private val storeScope = EncryptedDataStores.defaultScope()
    private val availability = StoreAvailability(storeScope)

    override val storageStatus: StateFlow<StorageStatus> = availability.status

    // Building it touches nothing; the Keystore is first used when a store is read.
    private val keyProvider = AndroidKeystoreKeyProvider()

    // One cipher and one set of stores per process: DataStore allows one active instance per file.
    private val stores by lazy {
        EncryptedDataStores.create(
            context = appContext,
            cipher = AesGcmCipher(keyProvider),
            scope = storeScope,
            onReset = { storageResetState.value = true },
            availability = availability,
        )
    }

    override val storageResetter: StorageResetter by lazy {
        LocalStorageResetter(deleteKey = keyProvider::delete, directory = EncryptedDataStores.directory(appContext.filesDir))
    }

    private val transport by lazy { UrlConnectionTransport() }

    private val clients: Map<Provider, LlmClient> by lazy {
        mapOf(
            Provider.GEMINI to GeminiClient(transport, ModelQuirksDataSourceImpl(stores.modelQuirks)),
            Provider.OPENAI to OpenAiClient(transport),
            Provider.ANTHROPIC to AnthropicClient(transport),
        )
    }

    override val settingsRepository: SettingsRepository by lazy { SettingsRepositoryImpl(stores.settings) }
    override val personalityRepository: PersonalityRepository by lazy { PersonalityRepositoryImpl(stores.personalities) }
    override val historyRepository: HistoryRepository by lazy { HistoryRepositoryImpl(stores.history) }
    override val apiKeyRepository: ApiKeyRepository by lazy { ApiKeyRepositoryImpl(stores.apiKeys) }
    override val modelRepository: ModelRepository by lazy { ModelRepositoryImpl(clients, ModelCacheDataSourceImpl(stores.modelCache)) }
    override val rewriteRepository: RewriteRepository by lazy { RewriteRepositoryImpl(clients) }
}
